package com.nil.behisebe.data.backup

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class BackupReminderTest {
    private val now = 1_800_000_000_000L
    private fun daysAgo(days: Long) = now - TimeUnit.DAYS.toMillis(days)

    @Test
    fun `needs at least ten expenses`() {
        assertFalse(shouldRemindBackup(now, null, null, expenseCount = 9))
        assertTrue(shouldRemindBackup(now, null, null, expenseCount = 10))
    }

    @Test
    fun `is due once the last backup is thirty days old`() {
        assertFalse(shouldRemindBackup(now, daysAgo(29), null, expenseCount = 10))
        assertFalse(shouldRemindBackup(now, daysAgo(30) + 1, null, expenseCount = 10))
        assertTrue(shouldRemindBackup(now, daysAgo(30), null, expenseCount = 10))
    }

    @Test
    fun `stays quiet while snoozed`() {
        assertFalse(shouldRemindBackup(now, null, snoozedUntil = now + 1, expenseCount = 10))
        assertTrue(shouldRemindBackup(now, null, snoozedUntil = now, expenseCount = 10))
    }
}
