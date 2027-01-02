package io.aravind9643.teledrive.feature.activity

import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.data.model.TransferItem
import io.aravind9643.teledrive.data.model.TransferStatus
import io.aravind9643.teledrive.data.model.TransferType
import io.aravind9643.teledrive.data.prefs.UserPreferences
import io.aravind9643.teledrive.data.remote.telegram.ConnectionStatus
import io.aravind9643.teledrive.data.repository.drive.DriveSnapshot
import io.aravind9643.teledrive.data.repository.network.DataRules
import io.aravind9643.teledrive.data.repository.transfer.LiveProgress
import io.aravind9643.teledrive.feature.library.Moving
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.teledrive.ui.components.Gutter
import io.aravind9643.teledrive.ui.components.KindBadge
import io.aravind9643.teledrive.ui.components.RowIcon
import io.aravind9643.teledrive.ui.components.SectionTitle
import io.aravind9643.teledrive.ui.components.ShapeIcon
import io.aravind9643.teledrive.util.Formatters
import io.aravind9643.core.ui.motion.arrive
import io.aravind9643.core.format.formatFileSize
import io.aravind9643.core.ui.components.ActionRow
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import io.aravind9643.core.ui.motion.pop
import io.aravind9643.core.ui.motion.IconSwap
import io.aravind9643.core.ui.motion.glide
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

data class ActivityState(
    val drive: DriveSnapshot = DriveSnapshot(),
    val transfers: List<TransferItem> = emptyList(),
    val progress: Map<String, LiveProgress> = emptyMap(),
    val waitingEdits: Int = 0,
    val backedUp: Int = 0,
    val connection: ConnectionStatus = ConnectionStatus.READY,
    val prefs: UserPreferences = UserPreferences(),
)

/** What Home says while files are on their way, or null when there is nothing to say. */
fun moving(transfers: List<TransferItem>, progress: Map<String, LiveProgress>): Moving? {
    val failed = transfers.count { it.status == TransferStatus.FAILED }
    val active = if (transfers.none { it.status == TransferStatus.RUNNING }) emptyList() else transfers.filter { it.status == TransferStatus.RUNNING || it.status == TransferStatus.QUEUED }
    if (failed == 0 && active.isEmpty()) return null
    val total = active.sumOf { it.totalBytes }
    val moved = active.sumOf { progress[it.id]?.bytes ?: it.transferredBytes }
    fun files(count: Int) = if (count == 1) "1 file" else "$count files"
    val verb = when { active.all { it.type == TransferType.UPLOAD } -> "Uploading"; active.all { it.type == TransferType.DOWNLOAD } -> "Downloading"; else -> "Moving" }
    val text = listOfNotNull(if (failed > 0) "${files(failed)} didn't make it" else null, if (active.isNotEmpty()) "$verb ${files(active.size)}" else null).joinToString(". ")
    return Moving(text, active.size, failed, if (total > 0) (moved.toFloat() / total).coerceIn(0f, 1f) else 0f)
}

/** Long queues are summed up rather than listed: a first photo backup can hold thousands. */
private const val LISTED = 40

@Composable
fun ActivityScreen(state: ActivityState, actions: DriveActions, onBack: () -> Unit, onWaiting: () -> Unit = {}) {
    val by = state.transfers.groupBy { it.status }
    val failed = by[TransferStatus.FAILED].orEmpty()
    val running = by[TransferStatus.RUNNING].orEmpty()
    val queued = by[TransferStatus.QUEUED].orEmpty()
    val paused = by[TransferStatus.PAUSED].orEmpty()
    val done = by[TransferStatus.COMPLETED].orEmpty()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) { Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        TopAppBar({ Text("Activity") }, navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } })
        LazyColumn(
            Modifier.widthIn(max = 720.dp).fillMaxSize(),
            contentPadding = PaddingValues(Gutter, 0.dp, Gutter, 32.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            item("hero") { SafetyCard(state, failed.size, running, queued) }
            if (state.waitingEdits > 0) item("waiting") {
                ActionRow(Icons.Rounded.Schedule, "Waiting changes", 0, 1, Modifier.padding(top = 12.dp), subtitle = "${state.waitingEdits} still to reach Telegram", onClick = onWaiting)
            }
            section("Couldn't finish", failed, state, actions) { TextButton(actions::retryFailed) { Text("Retry all") } }
            section("Moving now", running, state, actions) { TextButton(actions::pauseAll) { Text("Pause all") } }
            section("Up next", queued, state, actions)
            section("Paused", paused, state, actions) { TextButton(actions::resumeAll) { Text("Resume all") } }
            section("Finished", done, state, actions) { TextButton(actions::clearFinished) { Text("Clear") } }
        }
    } }
}

private fun LazyListScope.section(title: String, items: List<TransferItem>, state: ActivityState, actions: DriveActions, action: @Composable () -> Unit = {}) {
    if (items.isEmpty()) return
    item("title-$title") { SectionTitle(title) { action() } }
    val shown = items.take(LISTED)
    itemsIndexed(shown, key = { _, it -> it.id }) { index, item ->
        TransferRow(item, state, actions, index, shown.size, Modifier.animateItem())
    }
    if (items.size > shown.size) item("rest-$title") {
        Text("and ${items.size - shown.size} more", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Answers one question first: is my stuff safe? */
@Composable
private fun SafetyCard(state: ActivityState, failed: Int, running: List<TransferItem>, queued: List<TransferItem>) {
    val active = running + queued
    val colors = MaterialTheme.colorScheme
    val offline = state.connection == ConnectionStatus.OFFLINE
    val unsent = active.isNotEmpty() || state.waitingEdits > 0
    val (title, body) = when {
        failed > 0 -> (if (failed == 1) "1 file didn't make it" else "$failed files didn't make it") to "They're still on this phone. See why below, then retry."
        offline && unsent -> "Waiting for a connection" to "Everything carries on by itself once you're online."
        active.isNotEmpty() -> (if (active.size == 1) "Moving 1 file" else "Moving ${active.size} files") to "You can leave the app. This keeps going."
        state.waitingEdits > 0 -> "Sending your changes" to "A few edits are on their way to Telegram."
        else -> "Everything is in Telegram" to "Nothing is waiting on this phone."
    }
    val safe = failed == 0 && !unsent
    val (container, content) = when {
        failed > 0 -> colors.errorContainer to colors.onErrorContainer
        safe -> colors.tertiaryContainer to colors.onTertiaryContainer
        else -> colors.primaryContainer to colors.onPrimaryContainer
    }
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.extraLargeIncreased, animateColorAsState(container, label = "state").value, animateColorAsState(content, label = "state").value) {
        Column(Modifier.animateContentSize().padding(24.dp), Arrangement.spacedBy(20.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(4.dp)) {
                    Text(title, style = MaterialTheme.typography.headlineMediumEmphasized)
                    Text(body, style = MaterialTheme.typography.bodyLarge)
                }
                ShapeIcon(
                    when { failed > 0 -> Icons.Rounded.PriorityHigh; safe -> Icons.Rounded.CloudDone; offline -> Icons.Rounded.CloudOff; else -> Icons.Rounded.CloudUpload },
                    if (failed > 0) MaterialShapes.SoftBurst else if (safe) MaterialShapes.Cookie12Sided else MaterialShapes.Cookie7Sided,
                    content, container, Modifier.pop(Triple(failed > 0, safe, offline)), size = 88.dp,
                )
            }
            if (active.isNotEmpty() && !offline) {
                val total = active.sumOf { it.totalBytes }
                val moved = active.sumOf { state.progress[it.id]?.bytes ?: it.transferredBytes }
                val speed = running.sumOf { state.progress[it.id]?.bytesPerSecond ?: 0L }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearWavyProgressIndicator(glide(if (total > 0) (moved.toFloat() / total).coerceIn(0f, 1f) else 0f)::value, Modifier.fillMaxWidth(), color = content, trackColor = content.copy(alpha = 0.24f))
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Text("${formatFileSize(moved)} of ${formatFileSize(total)}", style = MaterialTheme.typography.labelLarge)
                        if (speed > 0) Text(Formatters.formatSpeed(speed), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Stat("${state.drive.files.size}", "files")
                Stat(formatFileSize(state.drive.files.sumOf { it.sizeBytes }), "in your channel")
                if (state.backedUp > 0) Stat("${state.backedUp}", "backed up")
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) = Column {
    Text(value, style = MaterialTheme.typography.titleLargeEmphasized)
    Text(label, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun TransferRow(item: TransferItem, state: ActivityState, actions: DriveActions, index: Int, count: Int, modifier: Modifier = Modifier) {
    val live = state.progress[item.id]
    val running = item.status == TransferStatus.RUNNING
    val moved = live?.bytes ?: item.transferredBytes
    val name = if (item.isPrivate || state.drive.isPrivate(item.folderId) || state.drive.file(item.fileId)?.let(state.drive::isPrivate) == true) "Something in Private space" else item.fileName
    val forWifi = item.options.wifiOnly || state.prefs.offlineOnWifi && item.type == TransferType.DOWNLOAD && item.options.saveTo == null && !item.options.anyNetwork
    val held = item.status == TransferStatus.QUEUED && !item.isBackup && (forWifi || state.prefs.holdLargeOnMobile && item.totalBytes >= DataRules.LARGE && !item.options.anyNetwork)
    val way = if (item.type == TransferType.UPLOAD) "Upload" else if (item.options.saveTo != null) "Download to phone" else "Offline copy"
    val text = when (item.status) {
        TransferStatus.QUEUED -> if (item.isBackup) "Backup, waits for its Wi-Fi and charging rules" else if (forWifi) "Waits for Wi-Fi, ${formatFileSize(item.totalBytes)}" else "$way, ${formatFileSize(item.totalBytes)}"
        TransferStatus.RUNNING -> listOfNotNull(
            "${formatFileSize(moved)} of ${formatFileSize(item.totalBytes)}",
            live?.bytesPerSecond?.takeIf { it > 0 }?.let(Formatters::formatSpeed),
        ).joinToString(" · ")
        TransferStatus.PAUSED -> "Paused at ${formatFileSize(moved)} of ${formatFileSize(item.totalBytes)}"
        TransferStatus.COMPLETED -> "$way, ${formatFileSize(item.totalBytes)}"
        TransferStatus.FAILED -> item.errorMessage ?: "That didn't work."
        TransferStatus.CANCELLED -> "Cancelled"
    }
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index, count),
        modifier = modifier,
        leadingContent = { KindBadge(FileKind.from(item.fileName, item.mimeType), size = 44.dp) },
        supportingContent = {
            Column(Modifier.animateContentSize(), Arrangement.spacedBy(8.dp)) {
                Text(text, color = if (item.status == TransferStatus.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                if (running) {
                    val fraction = if (item.totalBytes > 0) (moved.toFloat() / item.totalBytes).coerceIn(0f, 1f) else 0f
                    if (moved > 0) LinearWavyProgressIndicator(glide(fraction)::value, Modifier.fillMaxWidth()) else LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        },
        trailingContent = {
            Row {
                if (held) IconButton({ actions.sendNow(item.id) }) { Icon(Icons.Rounded.Bolt, "Send $name now, on any network") }
                when (item.status) {
                    TransferStatus.RUNNING, TransferStatus.QUEUED, TransferStatus.PAUSED, TransferStatus.FAILED -> {
                        val going = item.status == TransferStatus.RUNNING || item.status == TransferStatus.QUEUED
                        val (icon, word) = if (going) Icons.Rounded.Pause to "Pause" else if (item.status == TransferStatus.PAUSED) Icons.Rounded.PlayArrow to "Resume" else Icons.Rounded.Refresh to "Retry"
                        IconButton({ if (going) actions.pause(item.id) else actions.resume(item.id) }) { IconSwap(icon, "$word $name") }
                    }
                    TransferStatus.COMPLETED -> Icon(Icons.Rounded.CheckCircle, "Finished", Modifier.padding(12.dp).arrive(0), tint = MaterialTheme.colorScheme.tertiary)
                    TransferStatus.CANCELLED -> Unit
                }
                if (item.status != TransferStatus.COMPLETED && item.status != TransferStatus.CANCELLED) {
                    IconButton({ actions.cancel(item.id) }) { Icon(Icons.Rounded.Close, "Cancel $name") }
                }
            }
        },
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) { Text(name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis) }
}
