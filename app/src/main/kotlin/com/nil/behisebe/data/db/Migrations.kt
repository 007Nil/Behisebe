package com.nil.behisebe.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Stores expense amounts as whole paise instead of floating-point rupees, and adds investments.
 *
 * Room runs this in one transaction and checks the resulting schema, so any failure throws and
 * leaves the version 1 file as it was. The tables are created without IF NOT EXISTS on purpose:
 * an unexpected leftover table must stop the migration, not end up mixed into the data.
 */
internal val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE `expenses_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`amountMinor` INTEGER NOT NULL, `note` TEXT NOT NULL, `categoryId` INTEGER, " +
                "`date` TEXT NOT NULL, FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE SET NULL )"
        )
        // The inner ROUND undoes binary error first, so 1.005 (100.49999999999999 paise) becomes
        // 101, the ₹ 1.01 that version 1 displayed. Infinite and absurd amounts, which old
        // versions accepted, become 0: the row stays, with its note and date, to be corrected.
        db.execSQL(
            "INSERT INTO `expenses_new` (`id`, `amountMinor`, `note`, `categoryId`, `date`) " +
                "SELECT `id`, CASE WHEN ABS(`amount`) < 1e13 " +
                "THEN CAST(ROUND(ROUND(`amount` * 100, 6)) AS INTEGER) ELSE 0 END, " +
                "`note`, `categoryId`, `date` FROM `expenses`"
        )
        // Carry over the AUTOINCREMENT counter, so ids of deleted expenses are not reused either.
        db.execSQL("DELETE FROM `sqlite_sequence` WHERE `name` = 'expenses_new'")
        db.execSQL(
            "INSERT INTO `sqlite_sequence` (`name`, `seq`) " +
                "SELECT 'expenses_new', `seq` FROM `sqlite_sequence` WHERE `name` = 'expenses'"
        )
        db.execSQL("DROP TABLE `expenses`")
        db.execSQL("ALTER TABLE `expenses_new` RENAME TO `expenses`")
        // After the drop, because index names are unique per database.
        db.execSQL("CREATE INDEX `index_expenses_categoryId` ON `expenses` (`categoryId`)")

        db.execSQL(
            "CREATE TABLE `investments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`amountMinor` INTEGER NOT NULL, `name` TEXT NOT NULL, `date` TEXT NOT NULL)"
        )
    }
}
