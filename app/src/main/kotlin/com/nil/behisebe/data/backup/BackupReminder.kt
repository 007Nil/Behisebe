package com.nil.behisebe.data.backup

import java.util.concurrent.TimeUnit

const val BACKUP_REMINDER_DAYS = 30L
private const val MIN_EXPENSES_FOR_REMINDER = 10

/** Whether to suggest a backup. Times are epoch milliseconds; null means it never happened. */
fun shouldRemindBackup(
    now: Long,
    lastBackupAt: Long?,
    snoozedUntil: Long?,
    expenseCount: Int,
): Boolean {
    if (expenseCount < MIN_EXPENSES_FOR_REMINDER) return false
    if (snoozedUntil != null && now < snoozedUntil) return false
    return lastBackupAt == null || daysBetween(lastBackupAt, now) >= BACKUP_REMINDER_DAYS
}

/** Whole days from [start] to [end], both in epoch milliseconds. */
fun daysBetween(start: Long, end: Long): Long = TimeUnit.MILLISECONDS.toDays(end - start)
