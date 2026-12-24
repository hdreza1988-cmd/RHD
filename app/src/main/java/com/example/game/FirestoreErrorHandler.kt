package com.example.game

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val user = runCatching { Firebase.auth.currentUser }.getOrNull()
    val errorPayload = JSONObject().apply {
        put("error", exception.javaClass.simpleName)
        put("operationType", operationType.name.lowercase())
        put("path", path ?: "")
        put(
            "authInfo",
            JSONObject().apply {
                put("hasUser", user != null)
                put("emailVerified", user?.isEmailVerified ?: false)
                put("isAnonymous", user?.isAnonymous ?: false)
            }
        )
    }

    Log.e("FirestoreError", errorPayload.toString())

    val rawMsg = exception.message.orEmpty()
    return when {
        rawMsg.contains("PERMISSION_DENIED", ignoreCase = true) || rawMsg.contains("permission_denied", ignoreCase = true) ->
            "FIRESTORE_PERMISSION_DENIED: Action rejected by server security validation."
        rawMsg.contains("UNAVAILABLE", ignoreCase = true) || rawMsg.contains("unavailable", ignoreCase = true) ->
            "FIRESTORE_UNAVAILABLE: Cloud server temporarily unavailable. Check your connection."
        rawMsg.contains("ALREADY_EXISTS", ignoreCase = true) ->
            "PROFILE_MIGRATION_CONFLICT: Profile collision detected during synchronization."
        else -> "PROFILE_SYNC_FAILED: ${exception.localizedMessage ?: "Unable to verify cloud transaction"}"
    }
}
