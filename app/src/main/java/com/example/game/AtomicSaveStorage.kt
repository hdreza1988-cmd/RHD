package com.example.game

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Atomic file persistence helper with per-file coroutine serialization.
 *
 * Write protocol:
 * 1. Write full UTF-8 content to `<target>.tmp`.
 * 2. Flush and call `fd.sync()` so bytes hit storage before swapping.
 * 3. Copy the previous primary file to `<target>.bak` (preserving last good snapshot).
 * 4. Atomically rename `<target>.tmp` onto `<target>` (with copy-fallback if cross-fs rename fails).
 * 5. Clean up leftover `.tmp` on any failure without corrupting the existing primary file.
 */
object AtomicSaveStorage {
    private val fileLocks = ConcurrentHashMap<String, Mutex>()

    private fun lockFor(file: File): Mutex =
        fileLocks.computeIfAbsent(file.absolutePath) { Mutex() }

    fun backupFileFor(primary: File): File = File(primary.parentFile, "${primary.name}.bak")
    fun tempFileFor(primary: File): File = File(primary.parentFile, "${primary.name}.tmp")

    suspend fun writeAtomic(primary: File, content: String): Result<Unit> = lockFor(primary).withLock {
        runCatching {
            val parent = primary.parentFile ?: error("Save file has no parent directory")
            if (!parent.exists() && !parent.mkdirs()) {
                error("Failed to create save directory: ${parent.absolutePath}")
            }

            val tmp = tempFileFor(primary)
            val bak = backupFileFor(primary)
            val bytes = content.toByteArray(Charsets.UTF_8)

            // 1 + 2: Write to temp file and fsync.
            FileOutputStream(tmp).use { out ->
                out.write(bytes)
                out.flush()
                runCatching { out.fd.sync() }
            }

            // 3: Snapshot existing primary to backup before replacing.
            if (primary.exists() && primary.length() > 0L) {
                runCatching {
                    primary.copyTo(bak, overwrite = true)
                    FileOutputStream(bak, true).use { runCatching { it.fd.sync() } }
                }
            }

            // 4: Promote temp file to primary.
            val renamed = tmp.renameTo(primary)
            if (!renamed) {
                // Fallback for filesystems where renameTo refuses to overwrite an existing file.
                if (primary.exists() && !primary.delete()) {
                    tmp.delete()
                    error("Failed to replace existing save file: ${primary.absolutePath}")
                }
                if (!tmp.renameTo(primary)) {
                    tmp.copyTo(primary, overwrite = true)
                    tmp.delete()
                }
            }
            Unit
        }.onFailure {
            runCatching { tempFileFor(primary).delete() }
        }
    }

    suspend fun <T> readWithBackupRecovery(
        primary: File,
        parseAndValidate: (String) -> Result<T>
    ): BackupReadOutcome<T> = lockFor(primary).withLock {
        val bak = backupFileFor(primary)
        val primaryExists = primary.exists() && primary.length() > 0L
        var primaryError: String? = null

        if (primaryExists) {
            val primaryAttempt = runCatching {
                val text = primary.readText(Charsets.UTF_8)
                parseAndValidate(text).getOrThrow()
            }
            if (primaryAttempt.isSuccess) {
                return@withLock BackupReadOutcome.Primary(primaryAttempt.getOrThrow())
            }
            primaryError = primaryAttempt.exceptionOrNull()?.message ?: "Primary save unreadable"
        }

        val bakExists = bak.exists() && bak.length() > 0L
        if (bakExists) {
            val bakAttempt = runCatching {
                val text = bak.readText(Charsets.UTF_8)
                parseAndValidate(text).getOrThrow()
            }
            if (bakAttempt.isSuccess) {
                val recovered = bakAttempt.getOrThrow()
                return@withLock BackupReadOutcome.Backup(
                    value = recovered,
                    primaryError = primaryError ?: "Primary save missing"
                )
            }
            val bakError = bakAttempt.exceptionOrNull()?.message ?: "Backup save unreadable"
            return@withLock BackupReadOutcome.Unrecoverable(
                reason = "Primary failed ($primaryError); Backup failed ($bakError)"
            )
        }

        if (primaryExists) {
            BackupReadOutcome.Unrecoverable(primaryError ?: "Primary save corrupted and no backup available")
        } else {
            BackupReadOutcome.Missing
        }
    }

    suspend fun deletePair(primary: File) = lockFor(primary).withLock {
        runCatching { primary.delete() }
        runCatching { backupFileFor(primary).delete() }
        runCatching { tempFileFor(primary).delete() }
    }
}

sealed interface BackupReadOutcome<out T> {
    data class Primary<T>(val value: T) : BackupReadOutcome<T>
    data class Backup<T>(val value: T, val primaryError: String) : BackupReadOutcome<T>
    data object Missing : BackupReadOutcome<Nothing>
    data class Unrecoverable(val reason: String) : BackupReadOutcome<Nothing>
}
