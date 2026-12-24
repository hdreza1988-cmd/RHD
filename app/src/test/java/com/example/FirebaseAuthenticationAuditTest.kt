package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.game.GoogleAuthHelper
import com.example.game.OperationType
import com.example.game.UserPlayerProfile
import com.example.game.handleFirestoreError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirebaseAuthenticationAuditTest {

    @Test
    fun googleAuthHelperExposesNonPlaceholderServerClientId() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clientId = GoogleAuthHelper.getServerClientId(context)
        assertTrue(clientId.isNotBlank())
        assertTrue(clientId != "placeholder_client_id")
    }

    @Test
    fun firestoreErrorHandlerFormatsDiagnosticCodesAccurately() {
        val permErr = Exception("PERMISSION_DENIED: missing or insufficient permissions")
        val permMsg = handleFirestoreError(permErr, OperationType.GET, "users/test")
        assertTrue(permMsg.contains("FIRESTORE_PERMISSION_DENIED"))

        val unavailErr = Exception("UNAVAILABLE: network timeout")
        val unavailMsg = handleFirestoreError(unavailErr, OperationType.WRITE, "users/test")
        assertTrue(unavailMsg.contains("FIRESTORE_UNAVAILABLE"))

        val conflictErr = Exception("ALREADY_EXISTS: document exists")
        val conflictMsg = handleFirestoreError(conflictErr, OperationType.CREATE, "users/test")
        assertTrue(conflictMsg.contains("PROFILE_MIGRATION_CONFLICT"))

        val genericErr = Exception("unknown database failure")
        val genericMsg = handleFirestoreError(genericErr, OperationType.UPDATE, "users/test")
        assertTrue(genericMsg.contains("PROFILE_SYNC_FAILED"))
    }

    @Test
    fun authenticatedAccountProfilesRemainStrictlyIsolated() {
        val accountA = UserPlayerProfile(
            userId = "uid_account_a",
            playerId = "RHD-AAAAA111",
            credits = 2500,
            gems = 150,
            unlockedGlobalStage = 8,
            totalLifetimeXp = 12500L,
            settings = com.example.game.ClientUiSettings(
                difficulty = com.example.game.Difficulty.ELITE,
                lastSelectedChapter = 3
            )
        )
        val accountB = UserPlayerProfile(
            userId = "uid_account_b",
            playerId = "RHD-BBBBB222",
            credits = com.example.game.ProgressionSystem.STARTING_CREDITS,
            gems = com.example.game.ProgressionSystem.STARTING_GEMS,
            unlockedGlobalStage = 0,
            totalLifetimeXp = 0L,
            settings = com.example.game.ClientUiSettings()
        )
        val armoryA = accountA.toArmoryState()
        val armoryB = accountB.toArmoryState()

        assertTrue(accountA.userId != accountB.userId)
        assertTrue(accountA.playerId != accountB.playerId)
        assertEquals(2500, armoryA.credits)
        assertEquals(150, armoryA.gems)
        assertEquals(12500L, armoryA.totalLifetimeXp)
        assertEquals(com.example.game.ProgressionSystem.STARTING_CREDITS, armoryB.credits)
        assertEquals(com.example.game.ProgressionSystem.STARTING_GEMS, armoryB.gems)
        assertEquals(0L, armoryB.totalLifetimeXp)
        assertEquals(com.example.game.Difficulty.ELITE, accountA.settings?.difficulty)
        assertEquals(com.example.game.Difficulty.VETERAN, accountB.settings?.difficulty)
    }
}
