package com.nil.behisebe.data.backup

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.edit
import androidx.room.withTransaction
import com.nil.behisebe.data.db.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

private const val MAX_FILE_BYTES = 20 * 1024 * 1024
private const val KEY_LAST_BACKUP = "lastBackupAt"
private const val KEY_SNOOZED_UNTIL = "reminderSnoozedUntil"
private val UNDO_MILLIS = TimeUnit.DAYS.toMillis(7)

/**
 * Backs up all data to a file and restores it. Every function that fails throws and leaves the
 * database as it was.
 */
class BackupRepository(private val context: Context, private val db: AppDatabase) {
    private val preferences = context.getSharedPreferences("backup", Context.MODE_PRIVATE)
    private val safetyCopy = File(context.noBackupFilesDir, "before-restore.json")
    private val previousSafetyCopy = File(context.noBackupFilesDir, "before-restore.old.json")

    private val restoring = MutableStateFlow(false)

    /** While true, nothing else may start writing or open a form. */
    val isRestoring: StateFlow<Boolean> = restoring.asStateFlow()

    val expenseCount: Flow<Int> = db.expenseDao().count()

    /** Epoch milliseconds, or null if there has never been a backup. */
    val lastBackupAt: Long? get() = preferences.millis(KEY_LAST_BACKUP)
    val reminderSnoozedUntil: Long? get() = preferences.millis(KEY_SNOOZED_UNTIL)

    fun snoozeReminder(now: Long) = preferences.edit {
        putLong(KEY_SNOOZED_UNTIL, now + TimeUnit.DAYS.toMillis(BACKUP_REMINDER_DAYS))
    }

    fun canUndoRestore(now: Long): Boolean =
        safetyCopy.exists() && now - safetyCopy.lastModified() < UNDO_MILLIS

    /** Writes everything to [uri] and returns what was written, once it has been read back intact. */
    suspend fun backUp(uri: Uri): BackupData = withContext(Dispatchers.IO + NonCancellable) {
        val data = db.withTransaction { snapshot() }
        // Before opening the file: the user may have picked an older backup, which opening erases.
        val bytes = encodeChecked(data)
        val output = context.contentResolver.openOutputStream(uri, "wt")
            ?: throw IOException("Cannot open the backup file")
        try {
            output.use { it.write(bytes) }
            val written = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Cannot read the backup file back")
            written.use { requireSame(it, data) }
        } catch (e: Exception) {
            runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
                .onFailure(e::addSuppressed)
            throw e
        }
        preferences.edit { putLong(KEY_LAST_BACKUP, data.exportedAt.toInstant().toEpochMilli()) }
        data
    }

    /** Reads and checks a backup without changing anything. */
    suspend fun read(uri: Uri): BackupData = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Cannot open the file")
        input.use(::decode)
    }

    /** The data that the last restore replaced. */
    suspend fun readSafetyCopy(): BackupData = withContext(Dispatchers.IO) {
        safetyCopy.inputStream().use(::decode)
    }

    suspend fun currentCounts(): BackupCounts =
        withContext(Dispatchers.IO) { db.withTransaction { snapshot() }.counts }

    /**
     * Replaces all data with [data], after saving the current data as the safety copy. The copy is
     * written inside the transaction, so nothing can be saved between the copy and the replacement.
     */
    suspend fun restore(data: BackupData) {
        restoring.value = true
        try {
            withContext(Dispatchers.IO + NonCancellable) { replaceAll(data) }
        } finally {
            restoring.value = false
        }
    }

    private suspend fun replaceAll(data: BackupData) {
        var replaced: BackupData? = null
        try {
            db.withTransaction {
                val current = snapshot()
                writeSafetyCopy(current)
                replaced = current
                db.expenseDao().deleteAll()
                db.categoryDao().deleteAll()
                db.investmentDao().deleteAll()
                db.categoryDao().insertAll(data.categories)
                db.expenseDao().insertAll(data.expenses)
                db.investmentDao().insertAll(data.investments)
                db.markReplaced()
            }
        } catch (e: Exception) {
            runCatching { replaced?.let { discardSafetyCopyOf(it) } }.onFailure(e::addSuppressed)
            throw e
        }
        previousSafetyCopy.delete()
    }

    /** Records that the data on the phone is as old as the backup it was restored from. */
    fun markRestoredFrom(data: BackupData) = preferences.edit {
        putLong(KEY_LAST_BACKUP, data.exportedAt.toInstant().toEpochMilli())
    }

    private suspend fun snapshot() = BackupData(
        exportedAt = OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS),
        categories = db.categoryDao().getAllOnce(),
        expenses = db.expenseDao().getAllOnce(),
        investments = db.investmentDao().getAllOnce(),
    )

    private fun writeSafetyCopy(data: BackupData) {
        val temporary = File(context.noBackupFilesDir, "before-restore.tmp")
        FileOutputStream(temporary).use {
            it.write(encodeChecked(data))
            it.fd.sync()
        }
        temporary.inputStream().use { requireSame(it, data) }
        // Left over only if the app was killed during an earlier restore.
        previousSafetyCopy.delete()
        if (safetyCopy.exists()) safetyCopy.moveTo(previousSafetyCopy)
        try {
            temporary.moveTo(safetyCopy)
        } catch (e: IOException) {
            previousSafetyCopy.renameTo(safetyCopy)
            throw e
        }
    }

    /**
     * After a failed restore, makes "Undo last restore" mean the restore before it again. The copy
     * is only discarded once the database is confirmed to still hold the same [data].
     */
    private suspend fun discardSafetyCopyOf(data: BackupData) {
        val current = db.withTransaction { snapshot() }
        if (current.copy(exportedAt = data.exportedAt) != data) return
        if (previousSafetyCopy.exists()) {
            previousSafetyCopy.moveTo(safetyCopy)
        } else {
            safetyCopy.delete()
        }
    }

    private fun File.moveTo(target: File) {
        if (!renameTo(target)) throw IOException("Cannot rename $name to ${target.name}")
    }

    /** Encodes [data], making sure first that the result could be restored. */
    private fun encodeChecked(data: BackupData): ByteArray {
        val bytes = BackupCodec.encode(data).toByteArray()
        requireSame(bytes.inputStream(), data)
        return bytes
    }

    /** Throws an [IOException], since a bad copy here is a failed write and not a bad input file. */
    private fun requireSame(copy: InputStream, data: BackupData) {
        val decoded = try {
            decode(copy)
        } catch (e: BackupFormatException) {
            throw IOException("The copy cannot be read back", e)
        }
        if (decoded != data) throw IOException("The copy differs from the data")
    }

    private fun decode(input: InputStream): BackupData {
        val bytes = input.readUpTo(MAX_FILE_BYTES + 1)
        if (bytes.size > MAX_FILE_BYTES) throw BackupFormatException("The file is too large")
        val text = try {
            // Unlike String(bytes), this rejects damaged text instead of replacing it.
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: CharacterCodingException) {
            throw BackupFormatException("Not UTF-8 text", cause = e)
        }
        return BackupCodec.decode(text)
    }
}

private fun InputStream.readUpTo(limit: Int): ByteArray {
    val result = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (result.size() < limit) {
        val count = read(buffer, 0, minOf(buffer.size, limit - result.size()))
        if (count < 0) break
        result.write(buffer, 0, count)
    }
    return result.toByteArray()
}

private fun SharedPreferences.millis(key: String): Long? =
    if (contains(key)) getLong(key, 0) else null
