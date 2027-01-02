package io.aravind9643.teledrive.feature.watched

import io.aravind9643.teledrive.data.local.WatchedFolderEntity
import io.aravind9643.teledrive.data.local.phone.WatchFilter
import io.aravind9643.teledrive.data.local.phone.WatchOptions
import io.aravind9643.teledrive.data.repository.backup.BackupFolders
import io.aravind9643.teledrive.data.repository.backup.BackupShelf
import io.aravind9643.teledrive.data.repository.drive.DriveSnapshot
import io.aravind9643.teledrive.ui.components.FolderPicker
import io.aravind9643.teledrive.ui.components.Group
import io.aravind9643.teledrive.ui.components.RowIcon
import io.aravind9643.teledrive.ui.components.ScrollColumn
import io.aravind9643.teledrive.util.Formatters
import io.aravind9643.core.ui.components.CorePage
import io.aravind9643.core.ui.components.EmptyState
import io.aravind9643.core.format.formatRelativeTime
import io.aravind9643.core.ui.components.ActionRow
import io.aravind9643.core.ui.components.SwitchRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun WatchedScreen(
    folders: List<WatchedFolderEntity>, drive: DriveSnapshot, onBack: () -> Unit, onCheck: () -> Unit,
    onAdd: (Uri, WatchOptions) -> Unit, onChange: (WatchedFolderEntity, WatchOptions) -> Unit = { _, _ -> }, onRemove: (WatchedFolderEntity) -> Unit,
) {
    val backup = drive.visibleFolders.filter { it.role == BackupFolders.HOME }.minByOrNull { it.addedAt }?.name ?: BackupFolders.NAME
    var tree by remember { mutableStateOf<Uri?>(null) }
    var filter by remember { mutableStateOf<WatchFilter?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree = it }
    var changing by remember { mutableStateOf<WatchedFolderEntity?>(null) }
    val close = { tree = null; filter = null; changing = null }
    CorePage("Watched folders", onBack, actions = { if (folders.isNotEmpty()) IconButton(onCheck) { Icon(Icons.Rounded.Refresh, "Check now") } }) { padding ->
        ScrollColumn(padding) {
            if (folders.isEmpty()) EmptyState(Icons.Rounded.Visibility, "Uploads that start themselves", "Pick a folder on this phone. New files in it go to your drive, each one once. Deleting them on the phone changes nothing in your drive.", action = "Pick a folder", onAction = { pick.launch(null) }, fill = false) else {
                Group(Modifier.padding(top = 8.dp)) {
                    folders.forEachIndexed { index, folder ->
                        val place = folder.folderId?.let { drive.folder(it)?.name } ?: "$backup, sorted by type"
                        val checked = if (folder.checkedAt == 0L) "Checking now" else "${folder.note}. Checked ${formatRelativeTime(folder.checkedAt).lowercase()}"
                        ActionRow(Icons.Rounded.Visibility, folder.name, index, folders.size, subtitle = "${WatchFilter.entries.first { it.name == folder.filter }.label}${if (folder.subfolders) "" else ", without the folders inside"}, to $place\n$checked", trailing = { IconButton({ onRemove(folder) }) { Icon(Icons.Rounded.RemoveCircleOutline, "Stop watching ${folder.name}") } }) { changing = folder }
                    }
                }
                Button({ pick.launch(null) }, Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    Icon(Icons.Rounded.CreateNewFolder, null, Modifier.padding(end = 8.dp))
                    Text("Watch another folder")
                }
                Text("Folders are checked when TeleDrive opens and during backup's regular runs.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    val old = changing
    // Held here because closing the picker clears it before the choice arrives.
    val picked = tree
    if (picked == null && old == null) return
    val kind = filter
    var subfolders by remember { mutableStateOf(old?.subfolders ?: true) }
    var existing by remember { mutableStateOf(true) }
    var inTimeline by remember { mutableStateOf(old?.let { was ->
        if (was.folderId != null) drive.folder(was.folderId)?.noPhotos else drive.folders.firstOrNull { it.trashedAt == null && it.role == BackupFolders.role(was.name, BackupShelf.PHOTOS) }?.noPhotos
    } != true) }
    if (kind == null) {
        var choice by remember { mutableStateOf(WatchFilter.entries.firstOrNull { it.name == old?.filter } ?: WatchFilter.ALL) }
        val rows = if (old == null) 3 else 2
        AlertDialog(
            onDismissRequest = close,
            title = { Text("What should go up?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    WatchFilter.entries.forEachIndexed { index, it -> ActionRow(null, it.label, index, WatchFilter.entries.size, leading = { RadioButton(choice == it, null) }) { choice = it } }
                    Group(Modifier.padding(top = 12.dp)) {
                        SwitchRow(null, "Folders inside it too", subfolders, 0, rows) { subfolders = it }
                        if (old == null) SwitchRow(null, "Files already there", existing, 1, 3) { existing = it }
                        SwitchRow(null, "Show in Photos", inTimeline, rows - 1, rows) { inTimeline = it }
                    }
                }
            },
            confirmButton = { Button({ filter = choice }) { Text("Next") } },
            dismissButton = { TextButton(close) { Text("Cancel") } },
        )
    } else FolderPicker("Put its files in", drive, close, home = "$backup, sorted by type", homeNote = "Photos, videos, audio, documents and the rest each get a folder") {
        val options = WatchOptions(kind, it, subfolders, existing, inTimeline)
        if (old != null) onChange(old, options) else if (picked != null) onAdd(picked, options)
    }
}
