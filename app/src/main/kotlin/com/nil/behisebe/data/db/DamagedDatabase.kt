package com.nil.behisebe.data.db

import android.annotation.SuppressLint
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import java.io.File
import java.io.FileOutputStream

private const val TAG = "DamagedDatabase"
private const val KEY_NOTICE = "damagedFileNotice"

/** Remembers, until the user has seen it, that a damaged database file was set aside. */
class DamagedDatabaseNotice(context: Context) {
    private val preferences = context.getSharedPreferences("database", Context.MODE_PRIVATE)

    val isPending: Boolean get() = preferences.getBoolean(KEY_NOTICE, false)

    @SuppressLint("ApplySharedPref") // Must be on disk before the damaged file is deleted.
    internal fun raise() {
        check(preferences.edit().putBoolean(KEY_NOTICE, true).commit()) { "Cannot save the notice" }
    }

    fun clear() = preferences.edit().remove(KEY_NOTICE).apply()
}

/**
 * Opens the database like Room does by default, except that a file SQLite reports as corrupt is
 * copied to noBackupFilesDir/damaged-<time> before it is deleted. If it cannot be copied it stays
 * where it is, and opening the database fails.
 */
internal class KeepDamagedDatabaseFactory : SupportSQLiteOpenHelper.Factory {
    override fun create(
        configuration: SupportSQLiteOpenHelper.Configuration,
    ): SupportSQLiteOpenHelper = FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(configuration.context)
            .name(configuration.name)
            .callback(KeepDamagedCallback(configuration.context, configuration.callback))
            .noBackupDirectory(configuration.useNoBackupDirectory)
            .allowDataLossOnRecovery(configuration.allowDataLossOnRecovery)
            .build()
    )
}

internal class KeepDamagedCallback(
    private val context: Context,
    private val room: SupportSQLiteOpenHelper.Callback,
) : SupportSQLiteOpenHelper.Callback(room.version) {
    override fun onConfigure(db: SupportSQLiteDatabase) = room.onConfigure(db)
    override fun onCreate(db: SupportSQLiteDatabase) = room.onCreate(db)
    override fun onOpen(db: SupportSQLiteDatabase) = room.onOpen(db)

    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
        room.onUpgrade(db, oldVersion, newVersion)

    override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
        room.onDowngrade(db, oldVersion, newVersion)

    override fun onCorruption(db: SupportSQLiteDatabase) {
        val file = File(db.path ?: return)
        try {
            // Before closing: closing writes the -wal file back into the damaged one.
            copyAside(file)
            DamagedDatabaseNotice(context).raise()
        } catch (e: Exception) {
            Log.e(TAG, "Damaged database could not be copied, so it was not deleted", e)
            return
        }
        Log.e(TAG, "Damaged database was copied and will be replaced by a new one")
        runCatching { db.close() }
        SQLiteDatabase.deleteDatabase(file)
    }

    private fun copyAside(database: File) {
        val folder = File(context.noBackupFilesDir, "damaged-${System.currentTimeMillis()}")
        check(folder.mkdirs()) { "Cannot create ${folder.name}" }
        try {
            listOf("", "-wal", "-shm", "-journal")
                .map { File(database.path + it) }
                .filter { it.exists() }
                .also { check(it.isNotEmpty()) { "There is no database file" } }
                .forEach { source ->
                    val target = File(folder, source.name)
                    FileOutputStream(target).use { output ->
                        source.inputStream().use { it.copyTo(output) }
                        output.fd.sync()
                    }
                    check(target.length() == source.length()) { "Incomplete copy" }
                }
        } catch (e: Exception) {
            folder.deleteRecursively()
            throw e
        }
    }
}
