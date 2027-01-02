package io.aravind9643.teledrive.feature.timeline

import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.data.prefs.UserPreferences
import io.aravind9643.teledrive.data.repository.drive.DriveSnapshot
import io.aravind9643.teledrive.feature.search.SearchPage
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.teledrive.ui.components.Gutter
import io.aravind9643.teledrive.ui.components.Mark
import io.aravind9643.teledrive.ui.components.Overlay
import io.aravind9643.teledrive.ui.components.PhotoPicks
import io.aravind9643.teledrive.ui.components.SectionTitle
import io.aravind9643.teledrive.ui.components.Selection
import io.aravind9643.teledrive.ui.components.SelectionToolbar
import io.aravind9643.teledrive.ui.components.ShapeIcon
import io.aravind9643.teledrive.ui.components.Thumbnail
import io.aravind9643.teledrive.ui.components.full
import io.aravind9643.teledrive.ui.components.rememberSelection
import io.aravind9643.teledrive.ui.components.squeeze
import io.aravind9643.teledrive.util.Formatters
import io.aravind9643.core.ui.components.CorePage
import io.aravind9643.core.format.formatFileSize
import io.aravind9643.core.format.formatDuration
import io.aravind9643.core.ui.components.ConfirmDialog
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import io.aravind9643.core.ui.motion.IconSwap
import io.aravind9643.core.ui.motion.PageSwitch
import androidx.compose.ui.layout.layout
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.activity.compose.BackHandler
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PhotoAlbum
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.aravind9643.core.ui.components.EmptyState
import kotlinx.coroutines.launch

internal const val YEAR = "*year:"
/** As many as fit in one row on a phone. */
internal const val QUIET = 3

/** What the top of Photos says about backup. */
data class BackupState(val done: Int = 0, val waiting: Int = 0)

@Composable
fun TimelineScreen(
    drive: DriveSnapshot,
    actions: DriveActions,
    onOpen: (DriveFile, List<DriveFile>) -> Unit,
    onBackup: () -> Unit,
    show: (Overlay) -> Unit,
    onSelecting: (Boolean) -> Unit = {},
    prefs: UserPreferences = UserPreferences(),
    onMenu: () -> Unit = {},
    backup: BackupState = BackupState(),
    onAdd: () -> Unit = {},
    account: @Composable () -> Unit = {},
) {
    var searching by rememberSaveable { mutableStateOf(false) }
    PageSwitch(searching, { if (it) 1 else 0 }) { instead -> if (instead) SearchPage("Search your photos", drive, { searching = false }, onOpen, {}, show, media = true)
    else {
    val selection = rememberSelection(onSelecting)
    val grid = rememberLazyGridState()
    var showHidden by rememberSaveable { mutableStateOf(false) }
    val hidden = drive.hiddenMedia
    val files = remember(drive, prefs.timelineNewestFirst, showHidden) {
        val shown = drive.timeline.let { if (showHidden) (it + hidden).distinctBy { f -> f.id } else it }
        if (prefs.timelineNewestFirst) shown.sortedByDescending { it.effectiveDate } else shown.sortedBy { it.effectiveDate }
    }
    val groups = remember(files, prefs.timelineTile) { mediaGroups(files, byDay = prefs.timelineTile >= 104) }
    val memories = remember(drive) { onThisDay(drive.timeline) }
    val lead = 1 + (if (memories.isEmpty()) 0 else 1) + if (hidden.isEmpty()) 0 else 1

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopAppBar(
                title = { Text("Photos") },
                navigationIcon = { IconButton(onMenu) { Icon(Icons.Rounded.Menu, "Menu") } },
                actions = {
                    IconButton({ searching = true }) { Icon(Icons.Rounded.Search, "Search photos") }
                    IconButton(onAdd) { Icon(Icons.Rounded.Add, "Upload photos") }
                    if (files.isNotEmpty()) PhotosMenu(groups, grid, lead, prefs.timelineNewestFirst, files, actions)
                    account()
                },
            )
            when {
                files.isEmpty() && hidden.isEmpty() && drive.loaded -> EmptyState(
                    Icons.Rounded.PhotoLibrary, "No photos yet",
                    "Turn on backup and everything on this phone lands here by date.", action = "Set up backup", onAction = onBackup,
                )
                else -> Box(Modifier.fillMaxSize()) { LazyVerticalGrid(
                    GridCells.Adaptive(prefs.timelineTile.dp), Modifier.fillMaxSize().pinchToResize(prefs.timelineTile, actions::setTimelineTile).dragToSelect(grid, files, selection, 0.dp), grid,
                    PaddingValues(0.dp, 8.dp, 0.dp, 120.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    full("backup") { BackupLine(prefs, backup, onBackup) }
                    if (memories.isNotEmpty()) full("memories") { Memories(memories, onOpen) }
                    if (hidden.isNotEmpty()) full("hidden") {
                        Row(Modifier.fillMaxWidth().padding(horizontal = Gutter), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(if (showHidden) "Showing hidden ones too" else "${hidden.size} hidden from Photos", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton({ showHidden = !showHidden }) { Text(if (showHidden) "Hide" else "Show") }
                        }
                    }
                    groups.forEach { group(it, files, selection, onOpen) }
                }
                    DateScroller(grid, groups, lead, Modifier.align(Alignment.TopEnd))
                }
            }
        }
        SelectionToolbar(selection, files, actions, show, photos = PhotoPicks({ show(Overlay.PickAlbum(it)) }))
    }
    } }
}

private val TILES = listOf(76, 104, 148, 220)

/** Two fingers apart make the pictures bigger, together smaller. One finger still scrolls. */
private fun Modifier.pinchToResize(size: Int, onSize: (Int) -> Unit) = pointerInput(size) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var zoom = 1f
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.size > 1) {
                zoom *= event.calculateZoom()
                event.changes.forEach { it.consume() }
                val at = TILES.indexOfFirst { it >= size }.coerceAtLeast(0)
                val next = if (zoom > 1.3f) at + 1 else if (zoom < 0.77f) at - 1 else at
                if (next != at && next in TILES.indices) {
                    onSize(TILES[next])
                    zoom = 1f
                }
            }
        } while (event.changes.any { it.pressed })
    }
}

/** Holding a picture selects it, and sliding on from there takes in everything on the way. */
private fun Modifier.dragToSelect(grid: LazyGridState, files: List<DriveFile>, selection: Selection, inset: androidx.compose.ui.unit.Dp = Gutter) = pointerInput(files) {
    val order = files.withIndex().associate { it.value.id to it.index }
    fun at(point: Offset): Int? {
        val x = point.x - inset.toPx()
        val y = point.y - grid.layoutInfo.beforeContentPadding
        return grid.layoutInfo.visibleItemsInfo.firstOrNull { x >= it.offset.x && x < it.offset.x + it.size.width && y >= it.offset.y && y < it.offset.y + it.size.height }?.let { order[it.key] }
    }
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var anchor: Int? = null
        var before = emptySet<String>()
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            val start = anchor
            if (start == null) {
                val held = change.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis
                if (!held) {
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break // This is a scroll.
                    continue
                }
                anchor = at(down.position) ?: break
                before = selection.ids
            } else {
                change.consume()
                val here = at(change.position) ?: continue
                selection.set(before + files.subList(minOf(start, here), maxOf(start, here) + 1).map { it.id })
            }
        }
    }
}

private fun LazyGridScope.group(group: MediaGroup, all: List<DriveFile>, selection: Selection, onOpen: (DriveFile, List<DriveFile>) -> Unit) {
    val click = { file: DriveFile -> if (selection.isEmpty) onOpen(file, all) else selection.toggle(file.id) }
    full("group-${group.files.first().id}") {
        Column(Modifier.fillMaxWidth().padding(horizontal = Gutter)) {
            group.month?.let { Text(it, Modifier.padding(top = 20.dp).semantics { heading() }, style = MaterialTheme.typography.headlineSmallEmphasized) }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(
                    group.title,
                    Modifier.clip(MaterialTheme.shapes.small).combinedClickable(onLongClickLabel = "Select these", onLongClick = { selection.toggleAll(group.files) }) { if (!selection.isEmpty) selection.toggleAll(group.files) }.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                )
                run {
                    val all = group.files.all { it.id in selection.ids }
                    IconButton({ selection.toggleAll(group.files) }) {
                        IconSwap(if (all) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, if (all) "Unselect ${group.title}" else "Select ${group.title}", tint = if (all) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
    }
    mediaTiles(group.files, selection, click)
}

@Composable
private fun BackupLine(prefs: UserPreferences, backup: BackupState, onOpen: () -> Unit) {
    val (icon, text) = when {
        !prefs.backupEnabled -> Icons.Rounded.CloudOff to "Backup is off. Tap to turn it on"
        prefs.isBackupPaused -> Icons.Rounded.PauseCircle to "Backup is paused"
        backup.waiting > 0 -> Icons.Rounded.CloudUpload to "Backup is on, ${backup.waiting} waiting to go up"
        else -> Icons.Rounded.CloudDone to if (backup.done > 0) "Backup is on, ${backup.done} safe in Telegram" else "Backup is on"
    }
    Row(Modifier.fillMaxWidth().combinedClickable(onClick = onOpen).padding(horizontal = Gutter, vertical = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        val tint = if (prefs.backupEnabled && !prefs.isBackupPaused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        Icon(icon, null, Modifier.size(20.dp), tint = tint)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Memories(memories: List<Pair<Int, List<DriveFile>>>, onOpen: (DriveFile, List<DriveFile>) -> Unit) = Column {
    Text("On this day", Modifier.padding(horizontal = Gutter, vertical = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleMediumEmphasized)
    LazyRow(contentPadding = PaddingValues(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(memories, { it.first }) { (years, files) ->
            Box(Modifier.size(156.dp, 212.dp).clip(MaterialTheme.shapes.extraLarge).combinedClickable { onOpen(files.first(), files) }) {
                Thumbnail(files.first(), Modifier.fillMaxSize())
                Text(
                    if (years == 1) "1 year ago" else "$years years ago",
                    Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)))).padding(12.dp),
                    color = Color.White, style = MaterialTheme.typography.titleSmallEmphasized,
                )
            }
        }
    }
}

/** A handle at the edge that runs through the whole timeline, saying where it is. It shows while scrolling. */
@Composable
private fun DateScroller(grid: LazyGridState, groups: List<MediaGroup>, lead: Int, modifier: Modifier = Modifier) {
    // The month each group falls in, by the place of its heading in the grid.
    val starts = remember(groups, lead) { var at = lead; groups.map { group -> (at to Formatters.formatMonthHeader(group.files.first().effectiveDate)).also { at += 1 + group.files.size } } }
    val count = lead + groups.sumOf { 1 + it.files.size }
    if (count < 60) return
    val scope = rememberCoroutineScope()
    var dragged by remember { mutableStateOf<Float?>(null) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(grid.isScrollInProgress, dragged != null) { if (grid.isScrollInProgress || dragged != null) shown = true else { delay(1_500); shown = false } }
    AnimatedVisibility(shown, modifier.fillMaxHeight().padding(top = 8.dp, bottom = 24.dp), enter = fadeIn(), exit = fadeOut()) {
        BoxWithConstraints(Modifier.fillMaxHeight()) {
            val track = constraints.maxHeight - with(LocalDensity.current) { 48.dp.toPx() }
            val part by remember(count) { derivedStateOf { grid.firstVisibleItemIndex / (count - grid.layoutInfo.visibleItemsInfo.size).coerceAtLeast(1).toFloat() } }
            val at = (dragged ?: part).coerceIn(0f, 1f)
            Row(
                Modifier.align(Alignment.TopEnd).offset { IntOffset(0, (at * track).roundToInt()) }.height(48.dp)
                    .semantics { contentDescription = "Scroll by date" }
                    .draggable(
                        rememberDraggableState { delta ->
                            val next = ((dragged ?: part) + delta / track).coerceIn(0f, 1f)
                            dragged = next
                            scope.launch { grid.scrollToItem((next * (count - 1)).roundToInt()) }
                        },
                        Orientation.Vertical, startDragImmediately = true, onDragStarted = { dragged = part }, onDragStopped = { dragged = null },
                    ),
                Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
            ) {
                if (dragged != null) Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.inverseSurface) {
                    Text(starts.lastOrNull { it.first <= grid.firstVisibleItemIndex }?.second ?: starts.first().second, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge)
                }
                Surface(Modifier.size(32.dp, 48.dp), RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp), MaterialTheme.colorScheme.primaryContainer) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.UnfoldMore, null) }
                }
            }
        }
    }
}

internal fun LazyGridScope.mediaTiles(files: List<DriveFile>, selection: Selection, onClick: (DriveFile) -> Unit) =
    items(files, { it.id }, contentType = { "media" }) { file ->
        MediaTile(file, file.id in selection.ids, { onClick(file) }, { selection.toggle(file.id) }, Modifier.animateItem().aspectRatio(1f))
    }

@Composable
private fun MediaTile(
    file: DriveFile, isSelected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier,
    corner: androidx.compose.ui.unit.Dp = 4.dp, badge: androidx.compose.ui.unit.Dp = 48.dp,
) {
    Box(
        modifier.clip(RoundedCornerShape(corner)).background(animateColorAsState(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent, label = "picked").value)
            .combinedClickable(onLongClick = onLongClick, onLongClickLabel = "Select", onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "${file.name}, ${Formatters.formatFullDate(file.effectiveDate)}"
                selected = isSelected
            },
    ) {
        // A picked picture steps back, leaving its colour around it.
        val back by animateFloatAsState(if (isSelected) 0.84f else 1f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMedium), label = "picked")
        Thumbnail(file, Modifier.fillMaxSize().graphicsLayer { scaleX = back; scaleY = back }.clip(MaterialTheme.shapes.medium.takeIf { isSelected } ?: RoundedCornerShape(corner)), badge = badge)
        file.durationSec?.let {
            Text(
                formatDuration((it) * 1000L),
                Modifier.align(Alignment.TopEnd).padding(6.dp).background(Color.Black.copy(alpha = 0.6f), MaterialTheme.shapes.small).padding(horizontal = 6.dp, vertical = 2.dp),
                color = Color.White, style = MaterialTheme.typography.labelSmall,
            )
        }
        Box(Modifier.align(Alignment.TopStart).padding(4.dp)) {
            Mark(isSelected) { ShapeIcon(Icons.Rounded.Check, MaterialShapes.Cookie9Sided, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, size = 32.dp) }
        }
    }
}

@Composable
private fun PhotosMenu(groups: List<MediaGroup>, grid: LazyGridState, first: Int, newest: Boolean, files: List<DriveFile>, actions: DriveActions) = Box {
    var open by remember { mutableStateOf(false) }
    var months by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    IconButton({ open = true }) { Icon(Icons.Rounded.MoreVert, "More for Photos") }
    DropdownMenu(open, { open = false }) {
        DropdownMenuItem({ Text("Jump to a month") }, { open = false; months = true })
        DropdownMenuItem({ Text(if (newest) "Show oldest first" else "Show newest first") }, { open = false; actions.setTimelineOrder(!newest) })
        DropdownMenuItem({ Text("Download everything, ${formatFileSize(files.sumOf { it.sizeBytes })}") }, { open = false; actions.saveToPhone(files) })
    }
    DropdownMenu(months, { months = false }) {
        var index = first
        var last: String? = null
        groups.forEach { group ->
            val target = index
            index += 1 + group.files.size
            val month = Formatters.formatMonthHeader(group.files.first().effectiveDate)
            if (month != last) DropdownMenuItem({ Text(month) }, { months = false; scope.launch { grid.scrollToItem(target) } })
            last = month
        }
    }
}
