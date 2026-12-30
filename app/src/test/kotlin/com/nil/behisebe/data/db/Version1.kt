package com.nil.behisebe.data.db

import android.database.sqlite.SQLiteDatabase
import java.io.File

/** Creates a version 1 database with the SQL in app/schemas/.../1.json. */
internal fun createVersion1(file: File, fill: SQLiteDatabase.() -> Unit = {}) {
    file.parentFile!!.mkdirs()
    SQLiteDatabase.openOrCreateDatabase(file, null).use { v1 ->
        v1.execSQL("CREATE TABLE IF NOT EXISTS `categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `icon` TEXT NOT NULL, `color` INTEGER NOT NULL)")
        v1.execSQL("CREATE TABLE IF NOT EXISTS `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `amount` REAL NOT NULL, `note` TEXT NOT NULL, `categoryId` INTEGER, `date` TEXT NOT NULL, FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )")
        v1.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_categoryId` ON `expenses` (`categoryId`)")
        v1.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        v1.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '85c4f1b3a15292052eb42362f52f0c40')")
        v1.version = 1
        v1.fill()
    }
}
