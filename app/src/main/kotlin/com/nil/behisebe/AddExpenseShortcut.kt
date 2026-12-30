package com.nil.behisebe

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

private const val ACTION_ADD_EXPENSE = "com.nil.behisebe.action.ADD_EXPENSE"

/**
 * Offers "Add expense" when the app icon is long-pressed, from where it can be pinned. Set in code
 * because shortcuts in XML have a fixed package name.
 */
internal fun publishAddExpenseShortcut(context: Context) {
    // Returns to the running app, closing only a system file picker on top of it. CLEAR_TASK
    // would instead throw away a half-filled form.
    val intent = Intent(context, MainActivity::class.java)
        .setAction(ACTION_ADD_EXPENSE)
        .addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        )
    val shortcut = ShortcutInfoCompat.Builder(context, "add_expense")
        .setShortLabel("Add expense")
        .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_add))
        .setIntent(intent)
        .build()
    try {
        ShortcutManagerCompat.setDynamicShortcuts(context, listOf(shortcut))
    } catch (e: RuntimeException) {
        // The system refuses this before the phone is first unlocked. The app works without it.
        Log.w("Shortcut", "Could not publish the shortcut", e)
    }
}

/** Whether this launch asks for a new expense, as opposed to reopening the app from Recents. */
internal fun Intent.isAddExpenseRequest(): Boolean =
    action == ACTION_ADD_EXPENSE && flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0
