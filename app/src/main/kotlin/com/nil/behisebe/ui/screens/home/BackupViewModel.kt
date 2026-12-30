package com.nil.behisebe.ui.screens.home

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nil.behisebe.BehisebeApp
import com.nil.behisebe.data.backup.BackupCounts
import com.nil.behisebe.data.backup.BackupData
import com.nil.behisebe.data.backup.BackupFormatException
import com.nil.behisebe.data.backup.BackupRepository
import com.nil.behisebe.data.backup.daysBetween
import com.nil.behisebe.data.backup.shouldRemindBackup
import com.nil.behisebe.data.db.DamagedDatabaseNotice
import com.nil.behisebe.utils.withNoun
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "Backup"

/** A checked backup waiting for the user to confirm that it may replace [current]. */
data class PendingRestore(
    val data: BackupData,
    val current: BackupCounts,
    /** [data] is what the last restore replaced, not a file the user picked. */
    val isUndo: Boolean,
)

data class BackupUiState(
    /** A backup or restore is being prepared or carried out, so no other may start. */
    val isWorking: Boolean = false,
    /** All data is being replaced: nothing else may be written until this is over. */
    val isRestoring: Boolean = false,
    val lastBackupAt: Long? = null,
    val canUndoRestore: Boolean = false,
    /** Text of the reminder to back up, or null when none is due. */
    val reminder: String? = null,
    val pendingRestore: PendingRestore? = null,
    val message: String? = null,
    /** The data file was damaged and replaced; the user has not been told yet. */
    val showDamagedNotice: Boolean = false,
)

class BackupViewModel(app: Application) : AndroidViewModel(app) {
    private val repo: BackupRepository = (app as BehisebeApp).backupRepository

    private val damagedNotice = DamagedDatabaseNotice(app)

    private val state = MutableStateFlow(BackupUiState())
    private val now = MutableStateFlow(System.currentTimeMillis())

    val uiState: StateFlow<BackupUiState> = combine(
        state,
        now,
        repo.expenseCount,
    ) { state, now, expenseCount ->
        val lastBackupAt = repo.lastBackupAt
        state.copy(
            lastBackupAt = lastBackupAt,
            // Read here because this first runs once the database has been opened.
            showDamagedNotice = damagedNotice.isPending,
            canUndoRestore = repo.canUndoRestore(now),
            reminder = if (
                shouldRemindBackup(now, lastBackupAt, repo.reminderSnoozedUntil, expenseCount)
            ) {
                lastBackupAt?.let { "Last backup was ${daysBetween(it, now)} days ago" }
                    ?: "Your expenses are only on this phone"
            } else {
                null
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BackupUiState())

    /** Re-evaluates everything that depends on the time or on the stored backup preferences. */
    fun refresh() {
        now.value = System.currentTimeMillis()
    }

    fun snoozeReminder() {
        repo.snoozeReminder(System.currentTimeMillis())
        refresh()
    }

    fun onDamagedNoticeRead() {
        damagedNotice.clear()
        refresh()
    }

    fun onMessageShown() = state.update { it.copy(message = null) }

    fun onPickerMissing() = showMessage("This phone has no app for choosing files.")

    fun backUp(uri: Uri) = work("Backup failed. Nothing on this phone was changed.") {
        val data = repo.backUp(uri)
        showMessage("Backed up ${data.counts.expenses.withNoun("expense")}")
    }

    fun openBackup(uri: Uri) = work("Couldn't read that file. Nothing was changed.") {
        prepareRestore(repo.read(uri), isUndo = false)
    }

    fun openUndo() = work("Couldn't read the earlier data. Nothing was changed.") {
        prepareRestore(repo.readSafetyCopy(), isUndo = true)
    }

    fun cancelRestore() = state.update { it.copy(pendingRestore = null) }

    fun confirmRestore() {
        val pending = state.value.pendingRestore ?: return
        if (state.value.isWorking) return
        // Set together with closing the dialog, so there is no moment when the app accepts input.
        state.update { it.copy(pendingRestore = null, isRestoring = true) }
        work("Restore failed. Your data is unchanged.") {
            repo.restore(pending.data)
            if (!pending.isUndo) repo.markRestoredFrom(pending.data)
            showMessage("Restored ${pending.data.counts.expenses.withNoun("expense")}")
        }
    }

    private suspend fun prepareRestore(data: BackupData, isUndo: Boolean) {
        val pending = PendingRestore(data, repo.currentCounts(), isUndo)
        state.update { it.copy(pendingRestore = pending) }
    }

    private fun showMessage(message: String) = state.update { it.copy(message = message) }

    private fun work(failureMessage: String, block: suspend () -> Unit) {
        if (state.value.isWorking) return
        state.update { it.copy(isWorking = true) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, failureMessage, e)
                showMessage(
                    when {
                        e !is BackupFormatException -> failureMessage
                        e.isNewerVersion ->
                            "This backup was made by a newer version of Behisebe. Nothing was changed."
                        else -> "This isn't a valid Behisebe backup. Nothing was changed."
                    }
                )
            } finally {
                refresh()
                state.update { it.copy(isWorking = false, isRestoring = false) }
            }
        }
    }
}
