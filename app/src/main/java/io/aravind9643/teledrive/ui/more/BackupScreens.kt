package io.aravind9643.teledrive.ui.more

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
import io.aravind9643.teledrive.ui.components.Gutter
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.teledrive.data.model.TransferStatus
import io.aravind9643.teledrive.data.model.TransferItem
import io.aravind9643.teledrive.data.local.ImportPartEntity
import io.aravind9643.teledrive.data.network.MobileBackup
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
import io.aravind9643.teledrive.data.backup.ImportStatus
import io.aravind9643.teledrive.data.backup.LocalMedia
import io.aravind9643.teledrive.data.local.UserPreferences
import io.aravind9643.teledrive.data.model.LocalMediaFolder
import io.aravind9643.teledrive.data.protocol.Formatters
import io.aravind9643.teledrive.ui.BackupChange
import io.aravind9643.teledrive.ui.Load
import io.aravind9643.teledrive.ui.components.Group
import io.aravind9643.teledrive.ui.components.RowIcon
import io.aravind9643.teledrive.ui.components.SectionTitle
import io.aravind9643.teledrive.ui.components.ShapeIcon
import io.aravind9643.teledrive.ui.toggleBucket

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
fun FreeUpScreen(removable: Load<List<LocalMedia>>, supported: Boolean, onBack: () -> Unit, onRetry: () -> Unit, onRemove: (List<LocalMedia>) -> Unit) =
    CorePage("Free up space", onBack) { padding ->
        ScrollColumn(padding) {
            when {
                !supported -> EmptyState(Icons.Rounded.CleaningServices, "Needs Android 11 or newer", "On this version, delete photos you no longer need in your gallery app.", fill = false)
                removable is Load.Busy -> Column(Modifier.fillMaxWidth().padding(48.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
                    LoadingIndicator(Modifier.size(72.dp))
                    Text("Checking each photo with Telegram", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                removable is Load.Failed -> EmptyState(Icons.Rounded.CleaningServices, "Couldn't check", "${removable.reason} Nothing was removed.", action = "Try again", onAction = onRetry, fill = false)
                removable is Load.Ready && removable.value.isEmpty() ->
                    EmptyState(Icons.Rounded.Verified, "Nothing to remove", "Photos show up here once Telegram confirms it has them.", fill = false)
                removable is Load.Ready -> {
                    var keepDays by rememberSaveable { mutableIntStateOf(30) }
                    val cutoff = System.currentTimeMillis() - keepDays * 86_400_000L
                    val old = removable.value.filter { keepDays == 0 || it.takenAt < cutoff }
                    Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
                        listOf(30 to "Keep last 30 days", 90 to "90 days", 0 to "None").forEach { (days, label) -> FilterChip(keepDays == days, { keepDays = days }, { Text(label) }) }
                    }
                    if (old.isEmpty()) return@ScrollColumn EmptyState(Icons.Rounded.Verified, "Nothing older than that", "${removable.value.size} newer photos are safely in Telegram too.", fill = false)
                    val batch = old.sortedBy { it.takenAt }.take(500) // Android's dialog gets unreliable beyond this.
                    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                        ShapeIcon(Icons.Rounded.CleaningServices, MaterialShapes.Cookie12Sided, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, size = 128.dp)
                        Text(formatFileSize(batch.sumOf { it.sizeBytes }), style = MaterialTheme.typography.displayMediumEmphasized)
                        Text("in ${batch.size} photos and videos, all confirmed in Telegram just now", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                    FlowRow(Modifier.fillMaxWidth().padding(bottom = 16.dp), Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally), Arrangement.spacedBy(4.dp)) {
                        batch.take(12).forEach { AsyncImage(it.uri, it.name, Modifier.size(80.dp).clip(MaterialTheme.shapes.medium), contentScale = ContentScale.Crop) }
                    }
                    Button({ onRemove(batch) }, Modifier.fillMaxWidth()) { Text("Remove from this phone") }
                    Text(
                        "Android asks once more before anything goes. The copies in Telegram stay." +
                            if (batch.size < old.size) " There are ${old.size - batch.size} more to do after these." else "",
                        Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

class ImportActions(
    val pick: () -> Unit = {}, val start: () -> Unit = {}, val pause: () -> Unit = {},
    val remove: (ImportPartEntity) -> Unit = {}, val delete: (ImportPartEntity) -> Unit = {},
)

@Composable
fun ImportScreen(status: ImportStatus, parts: List<ImportPartEntity>, onBack: () -> Unit, actions: ImportActions) = CorePage("Google Photos", onBack, subtitle = "Import from a Takeout archive") { padding ->
    ScrollColumn(padding) {
        if (parts.isEmpty()) Group(Modifier.padding(top = 8.dp)) {
            listOf(
                "Ask Google for your photos" to "On takeout.google.com choose Google Photos only, and the .zip format.",
                "Download it to this phone" to "Google mails you a link. All parts at once or one after another, both work.",
                "Pick the .zip files here" to "Dates, stars and albums come along. Photos already in your drive aren't sent twice.",
            ).forEachIndexed { index, (title, body) ->
                InfoRow(title, index, 3, subtitle = body, leading = { Text("${index + 1}", style = MaterialTheme.typography.headlineSmallEmphasized, color = MaterialTheme.colorScheme.primary) })
            }
        }
        if (status.running || status.message != null) Surface(Modifier.fillMaxWidth().padding(top = 16.dp), MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.primaryContainer) {
            Row(Modifier.padding(20.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                if (status.running) LoadingIndicator(Modifier.size(40.dp), color = MaterialTheme.colorScheme.onPrimaryContainer) else RowIcon(Icons.Rounded.PhotoLibrary)
                Text(status.message ?: "${status.found} found so far, ${status.alreadyThere} already in your drive", style = MaterialTheme.typography.bodyLarge)
            }
        }
        if (parts.isNotEmpty()) {
            SettingsGroup("Archives") {
                parts.forEachIndexed { index, part ->
                    val text = when (part.state) {
                        "DONE" -> "Done. You can delete the zip once its uploads have finished"
                        "FAILED" -> part.message ?: "Couldn't be read"
                        else -> "${formatFileSize(part.sizeBytes)}, ${if (status.running) "in line" else "waiting"}"
                    }
                    InfoRow(part.name, index, parts.size, subtitle = text, leading = { RowIcon(if (part.state == "DONE") Icons.Rounded.Verified else if (part.state == "FAILED") Icons.Rounded.ErrorOutline else Icons.Rounded.FolderZip) }, trailing = {
                            if (part.state == "DONE") TextButton({ actions.delete(part) }) { Text("Delete zip") }
                            else if (!status.running) IconButton({ actions.remove(part) }) { Icon(Icons.Rounded.Close, "Take ${part.name} off the list") }
                        })
                }
            }
        }
        if (status.running) {
            Text("You can leave the app. The import carries on from the same part after a restart.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilledTonalButton(actions.pause, Modifier.fillMaxWidth()) { Text("Pause") }
        } else {
            if (parts.any { it.state != "DONE" }) Button(actions.start, Modifier.fillMaxWidth().padding(top = 16.dp)) { Text("Carry on") }
            FilledTonalButton(actions.pick, Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Icon(Icons.Rounded.MoveToInbox, null, Modifier.padding(end = 8.dp))
                Text(if (parts.isEmpty()) "Pick the archives" else "Add more archives")
            }
        }
    }
}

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

/** What backup still has only on this phone, and why. */
@Composable
fun BackupQueueScreen(transfers: List<TransferItem>, actions: DriveActions, onBack: () -> Unit) = CorePage("Not in Telegram yet", onBack) { padding ->
    val groups = listOf(
        Triple("Waiting", TransferStatus.entries.filter { it == TransferStatus.QUEUED || it == TransferStatus.RUNNING || it == TransferStatus.PAUSED }, "Send now"),
        Triple("Couldn't upload", listOf(TransferStatus.FAILED), "Retry"),
        Triple("Skipped", listOf(TransferStatus.CANCELLED), "Back up"),
    ).map { (title, states, action) -> Triple(title, transfers.filter { it.isBackup && it.status in states }, action) }.filter { it.second.isNotEmpty() }
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(Gutter, padding.calculateTopPadding(), Gutter, padding.calculateBottomPadding() + 32.dp),
        verticalArrangement = Arrangement.spacedBy(androidx.compose.material3.ListItemDefaults.SegmentedGap),
    ) {
        if (groups.isEmpty()) item("empty") { EmptyState(Icons.Rounded.Verified, "All backed up", "Every photo backup knows of is in Telegram.", fill = false) }
        groups.forEach { (title, items, action) ->
            item(title) { SectionLabel("$title, ${items.size}") }
            itemsIndexed(items, key = { _, it -> it.id }) { index, item ->
                InfoRow(item.fileName, index, items.size, subtitle = item.errorMessage ?: formatFileSize(item.totalBytes), leading = { AsyncImage(item.sourceUri, null, Modifier.size(48.dp).clip(MaterialTheme.shapes.medium), contentScale = ContentScale.Crop) }, trailing = {
                        Row {
                            TextButton({ if (item.status == TransferStatus.QUEUED || item.status == TransferStatus.PAUSED) actions.sendNow(item.id) else actions.resume(item.id) }) { Text(action) }
                            if (item.status == TransferStatus.QUEUED) IconButton({ actions.cancel(item.id) }) { Icon(Icons.Rounded.Close, "Skip ${item.fileName}") }
                        }
                    })
            }
        }
    }
}
