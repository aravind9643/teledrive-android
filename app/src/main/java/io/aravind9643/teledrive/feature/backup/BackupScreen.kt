package io.aravind9643.teledrive.feature.backup

import io.aravind9643.teledrive.app.BackupChange
import io.aravind9643.teledrive.app.Load
import io.aravind9643.teledrive.app.toggleBucket
import io.aravind9643.teledrive.data.local.ImportPartEntity
import io.aravind9643.teledrive.data.local.phone.LocalMedia
import io.aravind9643.teledrive.data.model.LocalMediaFolder
import io.aravind9643.teledrive.data.model.TransferItem
import io.aravind9643.teledrive.data.model.TransferStatus
import io.aravind9643.teledrive.data.prefs.UserPreferences
import io.aravind9643.teledrive.data.repository.backup.ImportStatus
import io.aravind9643.teledrive.data.repository.network.MobileBackup
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.teledrive.ui.components.Group
import io.aravind9643.teledrive.ui.components.Gutter
import io.aravind9643.teledrive.ui.components.RowIcon
import io.aravind9643.teledrive.ui.components.ScrollColumn
import io.aravind9643.teledrive.ui.components.SectionTitle
import io.aravind9643.teledrive.ui.components.ShapeIcon
import io.aravind9643.teledrive.util.Formatters
import io.aravind9643.core.ui.components.CorePage
import io.aravind9643.core.ui.components.EmptyState
import io.aravind9643.core.ui.components.InfoRow
import io.aravind9643.core.ui.components.SettingsGroup
import io.aravind9643.core.format.formatFileSize
import io.aravind9643.core.format.formatRelativeTime
import io.aravind9643.core.ui.components.ActionRow
import io.aravind9643.core.ui.components.SwitchRow
import io.aravind9643.core.ui.components.SectionLabel
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.PhotoSizeSelectSmall
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.MoveToInbox
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

class BackupLinks(val pause: (Long) -> Unit = {}, val queue: () -> Unit = {},
    /** Set when Android may stop backup to save battery, and when it hides our notifications. */
    val battery: (() -> Unit)? = null, val notifications: (() -> Unit)? = null,
    /** Opens the folder backup fills. Null until there is one. */
    val folder: (() -> Unit)? = null,
    val watched: () -> Unit = {},
    /** Asks which folder of the drive a folder on this phone should go to. */
    val place: (LocalMediaFolder) -> Unit = {},
)

@Composable
fun BackupScreen(
    prefs: UserPreferences, folders: Load<List<LocalMediaFolder>>, canRead: Boolean, backedUp: Int,
    onBack: () -> Unit, onAllow: () -> Unit, onChange: (BackupChange) -> Unit, onRunNow: () -> Unit,
    waiting: Int = 0, dataUsed: Long = 0L, links: BackupLinks = BackupLinks(), home: String = "Backup", places: Map<String, String> = emptyMap(),
) = CorePage("Backup", onBack) { padding ->
    ScrollColumn(padding) {
        val colors = MaterialTheme.colorScheme
        Surface(
            { if (!canRead) onAllow() else onChange(BackupChange.Enabled(!prefs.backupEnabled)) },
            Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLargeIncreased,
            color = androidx.compose.animation.animateColorAsState(if (prefs.isBackupPaused && prefs.backupEnabled) colors.secondaryContainer else if (prefs.backupEnabled) colors.tertiaryContainer else colors.surfaceContainerHigh, label = "state").value,
        ) {
            Row(Modifier.padding(24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (prefs.isBackupPaused) "Backup is on hold" else if (prefs.backupEnabled) "Backup is on" else "Backup is off", style = MaterialTheme.typography.headlineSmallEmphasized)
                    Text(
                        when {
                            !canRead -> "Tap to let TeleDrive see your photos"
                            prefs.backupEnabled -> "$backedUp photos and videos confirmed in Telegram"
                            else -> "Tap to keep new photos in Telegram"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                androidx.compose.material3.Switch(prefs.backupEnabled, null)
            }
        }
        if (prefs.backupEnabled && canRead) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Text(
                    if (prefs.lastBackupAt == 0L) "Not run yet" else "Last checked ${formatRelativeTime(prefs.lastBackupAt).lowercase()}",
                    Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                )
                FilledTonalButton(onRunNow) { Text("Back up now") }
            }
        }
        if (prefs.backupEnabled && canRead) {
            PauseRow(prefs, links.pause)
            Group(Modifier.padding(top = 12.dp)) {
                ActionRow(Icons.Rounded.HourglassTop, "Not in Telegram yet", 0, 1, subtitle = if (waiting == 0) "Nothing is left on this phone alone" else "$waiting waiting, skipped or stuck", onClick = links.queue)
            }
        }
        val hints = listOfNotNull(
            links.battery?.let { Triple("Android may stop backup", "Allow TeleDrive to run without battery limits, so photos go up while it's closed", it) },
            links.notifications?.let { Triple("Notifications are off", "Turn them on to see how backup and transfers are doing", it) },
        )
        if (prefs.backupEnabled && canRead && hints.isNotEmpty()) Group(Modifier.padding(top = 12.dp)) {
            hints.forEachIndexed { index, (title, body, fix) -> ActionRow(Icons.Rounded.ErrorOutline, title, index, hints.size, subtitle = body, onClick = fix) }
        }
        if (canRead) {
            SectionLabel("Folders on this phone")
            Text("Tick what to back up, and choose where each one goes. What's already backed up stays where it is.", Modifier.padding(bottom = 12.dp), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            when (folders) {
                Load.Busy -> LoadingIndicator(Modifier.padding(24.dp).size(56.dp).align(Alignment.CenterHorizontally))
                is Load.Failed -> Text(folders.reason, color = colors.error)
                is Load.Ready -> {
                    if (folders.value.isEmpty()) Text("There are no photos TeleDrive may see on this phone.", style = MaterialTheme.typography.bodyLarge)
                    val all = folders.value.map { it.bucketId }.toSet()
                    val chosen = prefs.backupBuckets.ifEmpty { all }
                    Group {
                        folders.value.forEachIndexed { index, folder ->
                            val on = folder.bucketId in chosen
                            PhoneFolderRow(folder, index, folders.value.size, on, enabled = !(on && chosen.size == 1), places[folder.bucketId] ?: home, { links.place(folder) }) {
                                onChange(BackupChange.Folders(toggleBucket(prefs.backupBuckets, all, folder.bucketId)))
                            }
                        }
                    }
                }
            }
        }
        SettingsGroup("Where it goes") {
            ActionRow(Icons.Rounded.PhotoCamera, "Photos and videos", 0, 2, subtitle = if (prefs.backupVideos) "$home / Photos and $home / Videos, in folders named like the ones on your phone" else "$home / Photos, in folders named like the ones on your phone", enabled = links.folder != null) { links.folder?.invoke() }
            ActionRow(Icons.Rounded.FolderOpen, "Audio, documents and other files", 1, 2, subtitle = "Pick folders on your phone. New files in them go up by themselves, each type to its own place in $home", enabled = links.watched != null) { links.watched?.invoke() }
        }
        var options by rememberSaveable { mutableStateOf(false) }
        Group(Modifier.padding(top = 12.dp)) {
            ActionRow(Icons.Rounded.Tune, "Backup options", 0, 1, subtitle = "Mobile data, charging and videos", trailing = { Icon(if (options) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, if (options) "Hide" else "Show") }) { options = !options }
        }
        if (options) {
        SettingsGroup("When") {
            val rows = if (prefs.backupMobile == MobileBackup.NEVER) 3 else 5
            ChoiceRow("On mobile data", prefs.backupMobile.label, 0, rows, Icons.Rounded.SignalCellularAlt, MobileBackup.entries.map { it.label to { onChange(BackupChange.Mobile(it)) } })
            if (rows == 5) {
                val limits = listOf(0L, 500L, 1_024L, 2_048L, 5_120L, 10_240L).map { it * 1_024 * 1_024 }
                fun label(bytes: Long) = if (bytes == 0L) "No limit" else formatFileSize(bytes)
                ChoiceRow("Mobile data a month", "${label(prefs.dataLimit)}. ${formatFileSize(dataUsed)} used so far", 1, rows, Icons.Rounded.DataUsage, limits.map { label(it) to { onChange(BackupChange.Limit(it)) } })
                ChoiceRow("Your plan renews on", "Day ${prefs.dataRenewalDay} of the month", 2, rows, Icons.Rounded.EventRepeat, (1..31).map { "Day $it" to { onChange(BackupChange.RenewalDay(it)) } })
            }
            SwitchRow(Icons.Rounded.BatteryChargingFull, "Only while charging", prefs.backupChargingOnly, rows - 2, rows) { onChange(BackupChange.ChargingOnly(it)) }
            SwitchRow(Icons.Rounded.PhotoSizeSelectSmall, "Small copies first", prefs.smallCopiesFirst, rows - 1, rows, subtitle = "On mobile data, photos go up small right away. The originals follow on Wi-Fi") { onChange(BackupChange.SmallCopies(it)) }
        }
        SectionLabel("What")
        SwitchRow(Icons.Rounded.Videocam, "Back up videos", prefs.backupVideos, 0, 1, subtitle = "Videos already in your drive stay there") { onChange(BackupChange.Videos(it)) }
        }
    }
}

@Composable
private fun PhoneFolderRow(folder: LocalMediaFolder, index: Int, count: Int, on: Boolean, enabled: Boolean, place: String, onPlace: () -> Unit, onToggle: () -> Unit) = SegmentedListItem(
    onToggle, ListItemDefaults.segmentedShapes(index, count), Modifier, enabled,
    leadingContent = { AsyncImage(folder.coverUri, null, Modifier.size(48.dp).clip(MaterialTheme.shapes.medium), contentScale = ContentScale.Crop) },
    trailingContent = { Checkbox(on, null) },
    supportingContent = {
        Column {
            Text("${folder.itemCount} items")
            if (on) Row(
                Modifier.clip(MaterialTheme.shapes.small).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onPlace).semantics { contentDescription = "Choose where ${folder.name} goes, now $place" }.heightIn(min = 36.dp),
                Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
            ) {
                Text("Goes to $place", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                Icon(Icons.Rounded.ArrowDropDown, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    },
    colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
) { Text(folder.name) }

@Composable
private fun PauseRow(prefs: UserPreferences, onPause: (Long) -> Unit) = Group(Modifier.padding(top = 12.dp)) {
    if (prefs.isBackupPaused) {
        val until = if (prefs.backupPausedUntil == Long.MAX_VALUE) "Until you turn it back on" else "Until ${Formatters.formatFullDate(prefs.backupPausedUntil)}"
        InfoRow("Paused", 0, 1, subtitle = until, leading = { RowIcon(Icons.Rounded.PauseCircle) }, trailing = { Button({ onPause(0L) }) { Text("Resume") } })
    } else ChoiceRow(
        "Pause backup", "For a while, or until you turn it back on", 0, 1, Icons.Rounded.PauseCircle,
        listOf(
            "For an hour" to { onPause(System.currentTimeMillis() + 3_600_000L) },
            "Until 8 tomorrow" to { onPause(java.time.LocalDate.now().plusDays(1).atTime(8, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()) },
            "Until I turn it back on" to { onPause(Long.MAX_VALUE) },
        ),
    )
}

@Composable
fun ChoiceRow(title: String, value: String, index: Int, count: Int, icon: ImageVector, choices: List<Pair<String, () -> Unit>>) {
    var open by remember { mutableStateOf(false) }
    Box {
        ActionRow(icon, title, index, count, subtitle = value) { open = true }
        DropdownMenu(open, { open = false }) { choices.forEach { (label, pick) -> DropdownMenuItem({ Text(label) }, { open = false; pick() }) } }
    }
}
