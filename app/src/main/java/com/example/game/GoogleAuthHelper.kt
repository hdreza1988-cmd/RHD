package com.example.game

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    trySend(currentUser)
    awaitClose { removeAuthStateListener(listener) }
}

object GoogleAuthHelper {
    private const val TAG = "GoogleAuthHelper"

    fun getFirebaseAuth(context: Context): FirebaseAuth? {
        return runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
                    ?: throw IllegalStateException("FIREBASE_CONFIG_MISSING: Failed to initialize FirebaseApp. Ensure google-services.json is configured correctly.")
            }
            Firebase.auth
        }.onFailure { err ->
            Log.e(TAG, "Firebase initialization error: ${err.message}", err)
        }.getOrNull()
    }

    fun getServerClientId(context: Context): String {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        if (resId == 0) return ""
        return runCatching { context.getString(resId) }
            .getOrDefault("")
            .trim()
    }

    suspend fun attemptAutoSignIn(context: Context): Boolean {
        val auth = getFirebaseAuth(context) ?: return false
        if (auth.currentUser != null) return true
        val activity = context.findActivity() ?: return false
        val serverClientId = getServerClientId(context)
        if (serverClientId.isBlank()) return false

        return try {
            val credentialManager = CredentialManager.create(context)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(serverClientId)
                .setAutoSelectEnabled(true)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(googleIdToken.idToken, null)
                auth.signInWithCredential(firebaseCredential).await()
                true
            } else {
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            false
        } catch (_: GetCredentialCancellationException) {
            false
        } catch (e: GetCredentialException) {
            Log.d(TAG, "Silent auto sign-in unavailable: ${e.message}")
            false
        } catch (e: Exception) {
            Log.w(TAG, "Silent auto sign-in failed", e)
            false
        }
    }

    suspend fun signInWithGoogleInteractive(context: Context): Result<FirebaseUser> {
        val activity = context.findActivity()
            ?: return Result.failure(IllegalStateException("GOOGLE_AUTH_FAILED: Unable to locate foreground Activity for Google Sign-In."))
        val serverClientId = getServerClientId(context)
        if (serverClientId.isBlank()) {
            return Result.failure(IllegalStateException("GOOGLE_OAUTH_CONFIG_MISSING: Missing OAuth Web Client ID (default_web_client_id) configuration."))
        }
        val auth = getFirebaseAuth(context)
            ?: return Result.failure(IllegalStateException("FIREBASE_CONFIG_MISSING: Firebase is not initialized or google-services.json is missing/invalid."))

        return try {
            val credentialManager = CredentialManager.create(context)
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(serverClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()

            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                return Result.failure(IllegalStateException("GOOGLE_AUTH_FAILED: Unsupported credential type returned."))
            }

            val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdToken.idToken, null)
            val authResult = auth.signInWithCredential(firebaseCredential).await()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("GOOGLE_AUTH_FAILED: Firebase sign-in returned no user."))
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "User cancelled Google Sign-In", e)
            Result.failure(GoogleSignInCancelledException())
        } catch (e: FirebaseAuthUserCollisionException) {
            Log.w(TAG, "Duplicate email identity / credential collision during sign-in", e)
            Result.failure(
                IllegalStateException(
                    "ACCOUNT_COLLISION: An account already exists with this email under another sign-in method. Sign in with your original method to access your existing profile.",
                    e
                )
            )
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Google Credential Manager error", e)
            Result.failure(IllegalStateException("GOOGLE_AUTH_FAILED: ${e.errorMessage?.toString() ?: "Google Sign-In failed."}", e))
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected Google Sign-In failure", e)
            Result.failure(IllegalStateException("GOOGLE_AUTH_FAILED: ${e.localizedMessage ?: "Unexpected error during Google Sign-In."}", e))
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            runCatching {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            }.onFailure { err ->
                Log.w(TAG, "Failed to clear credential state on sign-out", err)
            }
            runCatching { getFirebaseAuth(context)?.signOut() }
        }
    }
}

class GoogleSignInCancelledException : Exception("Sign-in cancelled.")
