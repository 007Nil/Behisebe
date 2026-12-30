package com.nil.behisebe.ui.screens.home

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nil.behisebe.data.backup.BackupCounts
import com.nil.behisebe.ui.components.ConfirmDialog
import com.nil.behisebe.utils.toDisplayDate
import com.nil.behisebe.utils.toIso
import com.nil.behisebe.utils.withNoun
import java.time.LocalDate

private const val JSON_TYPE = "application/json"

// File managers disagree about the type of a .json file.
private val openableTypes = arrayOf(JSON_TYPE, "application/octet-stream", "text/plain")

/** Opens the system file pickers; cancelling one does nothing. */
class BackupPickers(val backUp: () -> Unit, val restore: () -> Unit)

@Composable
fun rememberBackupPickers(viewModel: BackupViewModel): BackupPickers {
    val create = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(JSON_TYPE)
    ) { uri -> if (uri != null) viewModel.backUp(uri) }
    val open = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.openBackup(uri) }

    return remember(create, open, viewModel) {
        fun launchPicker(launch: () -> Unit) = try {
            launch()
        } catch (e: ActivityNotFoundException) {
            viewModel.onPickerMissing()
        }
        BackupPickers(
            backUp = {
                launchPicker { create.launch("behisebe-${LocalDate.now().toIso()}.json") }
            },
            restore = { launchPicker { open.launch(openableTypes) } },
        )
    }
}

/** Overflow menu for the top bar. */
@Composable
fun BackupMenu(state: BackupUiState, pickers: BackupPickers, onUndoRestore: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val enabled = !state.isWorking

    @Composable
    fun Item(title: String, supporting: String? = null, onClick: () -> Unit) = DropdownMenuItem(
        text = {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Text(title)
                if (supporting != null) {
                    Text(
                        text = supporting,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        onClick = {
            expanded = false
            onClick()
        },
        enabled = enabled,
    )

    IconButton(onClick = { expanded = true }) {
        Icon(Icons.Filled.MoreVert, contentDescription = "More options")
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        Item(
            title = "Back up",
            supporting = state.lastBackupAt?.let { "Last backup ${it.toDisplayDate()}" }
                ?: "Never backed up",
            onClick = pickers.backUp,
        )
        Item("Restore from backup", onClick = pickers.restore)
        if (state.canUndoRestore) Item("Undo last restore", onClick = onUndoRestore)
    }
}

/** Notice of a damaged data file, confirmation of a restore, and progress while it runs. */
@Composable
fun BackupDialogs(state: BackupUiState, viewModel: BackupViewModel) {
    if (state.showDamagedNotice) {
        AlertDialog(
            // Only the button closes it: this is shown once and must not be missed.
            onDismissRequest = {},
            title = { Text("Your data file was damaged") },
            text = {
                Text(
                    "Behisebe could not read it, so the app has started with an empty one. " +
                        "A copy of the damaged file was kept on this phone.\n\n" +
                        "If you have a backup, choose \"Restore from backup\" in the menu on the " +
                        "Home screen."
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::onDamagedNoticeRead) { Text("OK") }
            },
        )
    }
    val pending = state.pendingRestore
    if (pending != null) {
        val date = pending.data.exportedAt.toInstant().toEpochMilli().toDisplayDate()
        val source = if (pending.isUndo) "Data from before the last restore" else "Backup"
        ConfirmDialog(
            title = "Replace everything on this phone?",
            message = "$source from $date: ${pending.data.counts.describe()}.\n\n" +
                "This phone has ${pending.current.describe()}, which will be replaced.",
            confirmLabel = "Replace",
            onConfirm = viewModel::confirmRestore,
            onDismiss = viewModel::cancelRestore,
        )
    }
    if (state.isRestoring) {
        // Cannot be dismissed: it keeps the rest of the app from writing to data being replaced.
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Restoring…") },
            text = { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) },
            confirmButton = {},
        )
    }
}

private fun BackupCounts.describe(): String = listOf(
    expenses.withNoun("expense"),
    categories.withNoun("category", "categories"),
    investments.withNoun("investment"),
).joinToString()

@Composable
fun BackupReminderRow(
    text: String,
    enabled: Boolean,
    onBackUp: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
            .padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onBackUp, enabled = enabled) { Text("Back up") }
        IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Remind me later")
        }
    }
}
