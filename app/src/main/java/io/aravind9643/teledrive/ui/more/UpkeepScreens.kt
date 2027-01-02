package io.aravind9643.teledrive.ui.more

import io.aravind9643.core.ui.components.CorePage
import io.aravind9643.core.ui.components.EmptyState
import io.aravind9643.core.ui.components.InfoRow
import io.aravind9643.core.ui.components.ActionRow
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material.icons.rounded.Close
import androidx.activity.compose.BackHandler
import io.aravind9643.teledrive.ui.library.driveItems
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import io.aravind9643.teledrive.data.drive.PreviewMaker
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.aravind9643.teledrive.data.drive.DriveRepository
import io.aravind9643.teledrive.data.drive.DriveSnapshot
import io.aravind9643.teledrive.data.local.PendingEditEntity
import io.aravind9643.teledrive.data.local.UserPreferences
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.model.DriveHealth
import io.aravind9643.teledrive.data.model.EditAction
import io.aravind9643.teledrive.data.protocol.Formatters
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.teledrive.ui.Load
import io.aravind9643.teledrive.ui.components.Group
import io.aravind9643.teledrive.ui.components.Gutter
import io.aravind9643.teledrive.ui.components.Overlay
import io.aravind9643.teledrive.ui.library.Selection
import io.aravind9643.teledrive.ui.library.SelectionToolbar
import io.aravind9643.teledrive.ui.library.fileOrder
import io.aravind9643.teledrive.ui.library.full
import io.aravind9643.teledrive.ui.library.rememberSelection

@Composable
fun TrashScreen(drive: DriveSnapshot, leaving: Set<String>, prefs: UserPreferences, actions: DriveActions, onBack: () -> Unit, show: (Overlay) -> Unit, withPrivate: Boolean = false) {
    fun secret(folder: DriveFolder) = folder.isPrivate || drive.isPrivate(folder.parentId)
    val files = drive.trashedFiles.filter { it.id !in leaving && (withPrivate || !drive.isPrivate(it)) }
    val folders = drive.trashedFolders.filter { it.id !in leaving && (withPrivate || !secret(it)) }
    val kept = if (withPrivate) 0 else drive.trashedFiles.count(drive::isPrivate) + drive.trashedFolders.count(::secret)
    // Nothing here opens, so a tap brings up the same menu as the dots.
    val selection = rememberSelection()
    Box(Modifier.fillMaxSize()) {
    CorePage(
        "Trash", onBack, subtitle = "Deleted for good after ${DriveRepository.TRASH_DAYS} days",
        actions = { if (files.isNotEmpty() || folders.isNotEmpty()) TextButton({ show(Overlay.DeleteForever(files, folders)) }) { Text("Empty") } },
    ) { padding ->
        ItemGrid(padding) {
            driveItems("Files", folders, files, drive, prefs, selection, actions, { show(Overlay.FolderMenu(it)) }, { show(Overlay.FileMenu(it)) }, show)
            if (files.isEmpty() && folders.isEmpty()) full("empty") { EmptyState(Icons.Rounded.Delete, "Trash is empty", "Things you delete wait here in case you change your mind.", fill = false) }
            if (kept > 0) full("kept") { Text("$kept more from Private space. Open its trash from there to see them.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
        TrashToolbar(selection, files.filter { it.id in selection.ids }, folders.filter { it.id in selection.ids }, actions, show)
    }
}

/** Things in the trash can only go back or go for good. */
@Composable
private fun TrashToolbar(selection: Selection, files: List<DriveFile>, folders: List<DriveFolder>, actions: DriveActions, show: (Overlay) -> Unit) {
    BackHandler(!selection.isEmpty) { selection.clear() }
    if (files.isEmpty() && folders.isEmpty()) return
    Box(Modifier.fillMaxSize().padding(bottom = 24.dp), Alignment.BottomCenter) {
        HorizontalFloatingToolbar(true, colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors()) {
            IconButton(selection::clear) { Icon(Icons.Rounded.Close, "Stop selecting") }
            Text("${files.size + folders.size}", Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.titleMediumEmphasized)
            TextButton({ actions.restoreAll(files, folders); selection.clear() }) { Text("Restore", color = MaterialTheme.colorScheme.onPrimaryContainer) }
            TextButton({ show(Overlay.DeleteForever(files, folders)); selection.clear() }) { Text("Delete forever", color = MaterialTheme.colorScheme.onPrimaryContainer) }
        }
    }
}

@Composable
fun PrivateScreen(
    drive: DriveSnapshot, prefs: UserPreferences, actions: DriveActions, onBack: () -> Unit,
    onOpen: (DriveFile, List<DriveFile>) -> Unit, onFolder: (DriveFolder) -> Unit, show: (Overlay) -> Unit, onTrash: () -> Unit = {},
) {
    val files = remember(drive, prefs) { drive.privateFiles.sortedWith(prefs.fileOrder()) }
    val selection = rememberSelection()
    Box(Modifier.fillMaxSize()) {
        CorePage("Private space", onBack, subtitle = "Locks when you leave the app", actions = { IconButton(onTrash) { Icon(Icons.Rounded.Delete, "Trash") } }) { padding ->
            ItemGrid(padding) {
                driveItems("Files", drive.privateFolders, files, drive, prefs, selection, actions, onFolder, { onOpen(it, files) }, show)
                if (files.isEmpty() && drive.privateFolders.isEmpty()) full("empty") {
                    EmptyState(Icons.Rounded.Lock, "Nothing private yet", "Open the menu of any file or folder and choose Move to Private space.", fill = false)
                }
                full("note") {
                    Text(
                        "This hides files in TeleDrive. Anyone who can open your Telegram account can still see them in the channel.",
                        Modifier.padding(vertical = 24.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        SelectionToolbar(selection, files, actions, show, drive.privateFolders)
    }
}

@Composable
private fun ItemGrid(padding: PaddingValues, content: androidx.compose.foundation.lazy.grid.LazyGridScope.() -> Unit) = LazyVerticalGrid(
    GridCells.Adaptive(164.dp), Modifier.fillMaxSize(),
    contentPadding = PaddingValues(Gutter, padding.calculateTopPadding(), Gutter, padding.calculateBottomPadding() + 104.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap), content = content,
)

class HealthActions(
    val retry: () -> Unit = {}, val pin: () -> Unit = {}, val keepMessages: () -> Unit = {}, val readAgain: () -> Unit = {},
    val makePreviews: (List<DriveFile>) -> Unit = {}, val sendLost: () -> Unit = {}, val trash: () -> Unit = {},
    val makePrivate: () -> Unit = {}, val accountLife: (Int) -> Unit = {}, val deleteBroken: (DriveFile) -> Unit = {},
)

private class Finding(val good: Boolean, val title: String, val body: String, val fix: String? = null, val onFix: () -> Unit = {})

private fun findings(it: DriveHealth, actions: HealthActions, onLife: () -> Unit): List<Finding> = buildList {
    add(
        if (it.autoDeleteSeconds == 0) Finding(true, "Messages are kept", "Telegram never deletes them by itself")
        else Finding(false, "Telegram deletes your files", "Auto-delete is set to ${it.autoDeleteSeconds / 86_400} days in this channel", "Turn off", actions.keepMessages),
    )
    add(
        if (it.channelIsPrivate) Finding(true, "The channel is private", "Nobody can find it by a public link")
        else Finding(false, "The channel has a public link", "Anyone who has it can read your files", "Make private", actions.makePrivate),
    )
    add(
        if (it.missingParts.isEmpty()) Finding(true, "Large files are complete", "Every part of every split file is there")
        else Finding(false, "${it.missingParts.size} files miss a part", it.missingParts.take(3).joinToString { f -> f.name } + ". Read the drive again. If that doesn't help, upload them once more", "Read again", actions.readAgain),
    )
    it.missingParts.take(5).forEach { file -> add(Finding(false, file.name, "It can't be put together without the missing part. What's left of it only takes up room", "Delete") { actions.deleteBroken(file) }) }
    add(
        if (it.lostBackups == 0) Finding(true, "Backups are where they should be", "No photo or video from this phone has gone missing")
        else Finding(true, "${it.lostBackups} backed up photos and videos were deleted", "They're no longer in your drive. Those still on this phone can go up again", "Send again", actions.sendLost),
    )
    add(
        if (it.markerPinned) Finding(true, "Easy to find", "The marker that identifies your drive is pinned")
        else Finding(false, "Marker isn't pinned", "Other devices find your drive faster with it pinned", "Pin it", actions.pin),
    )
    add(
        when (it.twoStepEnabled) {
            null -> Finding(true, "Two-step password unknown", "Telegram didn't say")
            true -> Finding(true, "Two-step password is on", "Your Telegram account guards these files")
            false -> Finding(false, "No two-step password", "Add one in Telegram, under Settings, Privacy and Security")
        },
    )
    if (it.withoutPreview.isNotEmpty()) add(Finding(false, "${it.withoutPreview.size} photos and videos lack a preview", "Making them downloads each file and sends it back, so use Wi-Fi", "Make them") { actions.makePreviews(it.withoutPreview) })
    if (it.leavingTrashSoon > 0) add(Finding(false, "${it.leavingTrashSoon} files leave the trash within a week", "After that they're gone for good", "Open trash", actions.trash))
    it.accountTtlDays?.let { days -> add(Finding(days >= 365, "Your account lasts ${days / 30} months unused", "Telegram deletes accounts nobody opens for that long, and the files with them. Opening TeleDrive counts", "Change", onLife)) }
    add(Finding(true, "Saved index", it.snapshotUpdatedAt?.let(Formatters::formatFullDate) ?: "Not written yet"))
    add(Finding(true, "Last full read", it.lastFullSyncAt?.let(Formatters::formatFullDate) ?: "Not yet"))
}

@Composable
fun HealthScreen(health: Load<DriveHealth>, making: PreviewMaker.Progress?, onBack: () -> Unit, actions: HealthActions) =
    CorePage("Drive health", onBack, subtitle = (health as? Load.Ready)?.value?.let { "Channel: ${it.channelTitle}" }) { padding ->
        var choosing by remember { mutableStateOf(false) }
        if (choosing) LifeDialog({ choosing = false }, actions.accountLife)
        ScrollColumn(padding) {
            if (making != null) InfoRow("Making previews", 0, 1, subtitle = "${making.done} of ${making.total}", leading = { LoadingIndicator(Modifier.size(40.dp)) })
            when (health) {
                Load.Busy -> LoadingIndicator(Modifier.padding(48.dp).size(72.dp).align(Alignment.CenterHorizontally))
                is Load.Failed -> EmptyState(Icons.Rounded.Warning, "Couldn't check", health.reason, action = "Try again", onAction = actions.retry, fill = false)
                is Load.Ready -> Group(Modifier.padding(top = 8.dp)) {
                    // What needs a hand comes first.
                    val list = findings(health.value, actions) { choosing = true }.sortedBy { it.good }
                    list.forEachIndexed { index, it ->
                        InfoRow(it.title, index, list.size, subtitle = it.body, leading = { StateIcon(it.good, minor = it.onFix == actions.trash || it.title.endsWith("lack a preview")) }, trailing = if (it.fix != null) { { Button(it.onFix, enabled = making == null) { Text(it.fix) } } } else null)
                    }
                }
            }
        }
    }

@Composable
private fun LifeDialog(onClose: () -> Unit, onPick: (Int) -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text("Delete my Telegram account if I'm away for") },
    text = {
        Column {
            val choices = listOf(180 to "6 months", 365 to "1 year", 548 to "18 months", 730 to "2 years")
            choices.forEachIndexed { index, (days, label) -> ActionRow(null, label, index, choices.size) { onClose(); onPick(days) } }
            Text("This is your Telegram account's own setting and holds in every app.", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium)
        }
    },
    confirmButton = { TextButton(onClose) { Text("Cancel") } },
)

@Composable
private fun StateIcon(good: Boolean, minor: Boolean = false) = if (minor) Icon(Icons.Rounded.Info, "Worth knowing", tint = MaterialTheme.colorScheme.primary) else if (good) Icon(Icons.Rounded.CheckCircle, "Fine", tint = MaterialTheme.colorScheme.tertiary)
else Icon(Icons.Rounded.Warning, "Needs attention", tint = MaterialTheme.colorScheme.error)

@Composable
fun WaitingScreen(edits: List<PendingEditEntity>, drive: DriveSnapshot, onBack: () -> Unit) = CorePage("Waiting changes", onBack) { padding ->
    ScrollColumn(padding) {
        if (edits.isEmpty()) EmptyState(Icons.Rounded.CloudDone, "All caught up", "Every change you made is in Telegram.", fill = false)
        else {
            Text("Saved on this phone and sent in order as soon as Telegram can be reached.", Modifier.padding(bottom = 16.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val shown = edits.take(100)
            Group { shown.forEachIndexed { index, edit -> InfoRow(if (drive.file(edit.targetId)?.let(drive::isPrivate) == true || drive.isPrivate(edit.targetId)) "Something in Private space" else edit.targetName, index, shown.size, subtitle = edit.describe(drive), leading = { Icon(Icons.Rounded.Info, null) }) } }
        }
    }
}

private fun PendingEditEntity.describe(drive: DriveSnapshot): String = when (EditAction.entries.firstOrNull { it.name == action }) {
    EditAction.RENAME -> "Rename to $payload"
    EditAction.MOVE -> "Move to ${drive.folder(payload)?.name ?: "My drive"}"
    EditAction.STAR -> "Add star"
    EditAction.UNSTAR -> "Remove star"
    EditAction.TRASH -> "Move to trash"
    EditAction.RESTORE -> "Restore from trash"
    EditAction.SET_ALBUMS -> "Change albums"
    EditAction.SET_PRIVATE -> if (payload == "1") "Move to Private space" else "Take out of Private space"
    EditAction.SET_NO_PHOTOS -> if (payload == "1") "Hide from Photos" else "Show in Photos"
    EditAction.SET_ROLE -> "Use for backup"
    EditAction.REPLACE -> "Make way for a newer version"
    EditAction.CREATE -> "Create"
    null -> action
}
