package com.example.game

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Modular, atomic local save repository with strict scope isolation between
 * live production accounts and Local Development Sandbox sessions.
 *
 * NOTE: This repository provides safe persistence primitives and the [schedulePolicy]
 * extension point without modifying existing save timing or inventing automatic save triggers.
 */
class LocalSaveRepository(
    private val baseDir: File,
    val schedulePolicy: SaveSchedulePolicy = PreserveExistingSavePolicy
) {
    constructor(
        context: Context,
        schedulePolicy: SaveSchedulePolicy = PreserveExistingSavePolicy
    ) : this(File(context.filesDir, ROOT_DIR_NAME), schedulePolicy)

    fun saveFileFor(scope: SaveScope, accountId: String): File {
        require(accountId.isNotBlank()) { "accountId must not be blank" }
        enforceScopeIdentity(scope, accountId)
        val hashed = LocalSaveMigration.computeChecksum("${scope.name}:$accountId").take(24)
        val scopeDir = File(baseDir, scope.folderName)
        return File(File(scopeDir, hashed), SAVE_FILE_NAME)
    }

    suspend fun saveProfile(
        scope: SaveScope,
        accountId: String,
        payload: LocalSavePayload,
        trigger: SaveTrigger = SaveTrigger.MANUAL_EXPLICIT
    ): Result<LocalSaveEnvelope> = withContext(Dispatchers.IO) {
        runCatching {
            enforceScopeIdentity(scope, accountId)
            enforceScopeIdentity(scope, payload.userId)
            val decision = schedulePolicy.evaluate(trigger, isDirty = true)
            if (decision is SaveScheduleDecision.Defer) {
                error("Save deferred by schedule policy for trigger=$trigger")
            }
            LocalSaveMigration.validatePayload(payload).getOrThrow()

            val accountKey = LocalSaveMigration.computeChecksum("${scope.name}:$accountId").take(24)
            val payloadJson = LocalSaveJsonCodec.encodePayload(payload).toString()
            val envelope = LocalSaveEnvelope(
                schemaVersion = LocalSaveMigration.CURRENT_SCHEMA_VERSION,
                scope = scope,
                accountKey = accountKey,
                savedAtEpochMs = System.currentTimeMillis(),
                checksumSha256 = LocalSaveMigration.computeChecksum(payloadJson),
                payload = payload
            )
            val encoded = LocalSaveJsonCodec.encodeEnvelope(envelope)
            val target = saveFileFor(scope, accountId)
            AtomicSaveStorage.writeAtomic(target, encoded).getOrThrow()
            envelope
        }
    }

    suspend fun loadProfile(
        scope: SaveScope,
        accountId: String
    ): LocalSaveLoadResult = withContext(Dispatchers.IO) {
        enforceScopeIdentity(scope, accountId)
        val target = saveFileFor(scope, accountId)
        when (
            val outcome = AtomicSaveStorage.readWithBackupRecovery(target) { raw ->
                LocalSaveJsonCodec.decodeAndVerifyEnvelope(raw, expectedScope = scope)
            }
        ) {
            is BackupReadOutcome.Primary -> LocalSaveLoadResult.LoadedPrimary(outcome.value)
            is BackupReadOutcome.Backup -> LocalSaveLoadResult.RecoveredFromBackup(
                envelope = outcome.value,
                primaryError = outcome.primaryError
            )
            BackupReadOutcome.Missing -> LocalSaveLoadResult.NotFound
            is BackupReadOutcome.Unrecoverable -> LocalSaveLoadResult.CorruptedUnrecoverable(outcome.reason)
        }
    }

    suspend fun deleteScopeData(scope: SaveScope, accountId: String) = withContext(Dispatchers.IO) {
        enforceScopeIdentity(scope, accountId)
        val target = saveFileFor(scope, accountId)
        AtomicSaveStorage.deletePair(target)
        runCatching { target.parentFile?.delete() }
    }

    private fun enforceScopeIdentity(scope: SaveScope, userId: String) {
        val isSandboxId = userId == DevelopmentAccessConfig.SANDBOX_USER_ID
        when (scope) {
            SaveScope.PRODUCTION_ACCOUNT -> {
                if (isSandboxId) {
                    throw SecurityException("Sandbox identity cannot read or write PRODUCTION_ACCOUNT save scope")
                }
            }
            SaveScope.SANDBOX_ISOLATED -> {
                if (!isSandboxId) {
                    throw SecurityException("Production identity cannot read or write SANDBOX_ISOLATED save scope")
                }
            }
        }
    }

    companion object {
        const val ROOT_DIR_NAME = "rhd_local_saves"
        const val SAVE_FILE_NAME = "profile_save.json"
    }
}
