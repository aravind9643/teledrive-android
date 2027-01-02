package io.aravind9643.teledrive.feature.health

import io.aravind9643.teledrive.app.Load
import io.aravind9643.teledrive.data.local.PendingEditEntity
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.model.DriveHealth
import io.aravind9643.teledrive.data.model.EditAction
import io.aravind9643.teledrive.data.prefs.UserPreferences
import io.aravind9643.teledrive.data.repository.drive.DriveRepository
import io.aravind9643.teledrive.data.repository.drive.DriveSnapshot
import io.aravind9643.teledrive.data.repository.drive.PreviewMaker
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.teledrive.ui.components.Group
import io.aravind9643.teledrive.ui.components.Gutter
import io.aravind9643.teledrive.ui.components.Overlay
import io.aravind9643.teledrive.ui.components.ScrollColumn
import io.aravind9643.teledrive.ui.components.Selection
import io.aravind9643.teledrive.ui.components.SelectionToolbar
import io.aravind9643.teledrive.ui.components.driveItems
import io.aravind9643.teledrive.ui.components.fileOrder
import io.aravind9643.teledrive.ui.components.full
import io.aravind9643.teledrive.ui.components.rememberSelection
import io.aravind9643.teledrive.util.Formatters
import io.aravind9643.core.ui.components.CorePage
import io.aravind9643.core.ui.components.EmptyState
import io.aravind9643.core.ui.components.InfoRow
import io.aravind9643.core.ui.components.ActionRow
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material.icons.rounded.Close
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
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
