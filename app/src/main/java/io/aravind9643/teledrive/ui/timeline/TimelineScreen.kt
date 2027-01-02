package io.aravind9643.teledrive.ui.timeline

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
import io.aravind9643.teledrive.ui.components.squeeze
import io.aravind9643.teledrive.ui.components.Mark
import io.aravind9643.core.ui.motion.IconSwap
import io.aravind9643.core.ui.motion.PageSwitch
import androidx.compose.ui.layout.layout
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.ui.platform.LocalContext
import io.aravind9643.teledrive.ui.library.SearchPage
import io.aravind9643.teledrive.ui.library.PhotoPicks
import io.aravind9643.teledrive.ui.components.SectionTitle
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
import io.aravind9643.teledrive.data.local.UserPreferences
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
import io.aravind9643.teledrive.data.drive.DriveSnapshot
import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.data.protocol.Formatters
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.core.ui.components.EmptyState
import io.aravind9643.teledrive.ui.components.Gutter
import io.aravind9643.teledrive.ui.components.Overlay
import io.aravind9643.teledrive.ui.components.ShapeIcon
import io.aravind9643.teledrive.ui.components.Thumbnail
import io.aravind9643.teledrive.ui.library.Selection
import io.aravind9643.teledrive.ui.library.SelectionToolbar
import io.aravind9643.teledrive.ui.library.full
import io.aravind9643.teledrive.ui.library.rememberSelection
import kotlinx.coroutines.launch

/** Stand in for albums: what the drive can gather by itself. */
val FAVOURITES = DriveAlbum("*favourites", "Favourites")
val VIDEOS = DriveAlbum("*videos", "Videos")
val SCREENSHOTS = DriveAlbum("*screenshots", "Screenshots")
val RECENT = DriveAlbum("*recent", "Recently added")
private const val YEAR = "*year:"
private fun year(file: DriveFile) = java.time.Instant.ofEpochMilli(file.effectiveDate).atZone(java.time.ZoneId.systemDefault()).year

/** Albums TeleDrive fills by itself. They can't be renamed, deleted or added to. */
private val DriveAlbum.isGathered get() = id.startsWith("*")

fun albumOf(id: String, drive: DriveSnapshot): DriveAlbum? = when {
    id.startsWith(YEAR) -> DriveAlbum(id, id.removePrefix(YEAR))
    else -> listOf(FAVOURITES, VIDEOS, SCREENSHOTS, RECENT).firstOrNull { it.id == id } ?: drive.albums.firstOrNull { it.id == id }
}

/** What fills itself, leaving out anything still empty except favourites, which people look for first. */
fun gathered(drive: DriveSnapshot): List<Pair<DriveAlbum, List<DriveFile>>> =
    (listOf(FAVOURITES, RECENT, VIDEOS, SCREENSHOTS).map { it to albumFiles(it, drive) } +
        drive.timeline.groupBy(::year).toSortedMap(reverseOrder()).map { (year, files) -> DriveAlbum("$YEAR$year", "$year") to files })
        .filter { (album, files) -> album.id == FAVOURITES.id || files.isNotEmpty() }

enum class AlbumOrder(val label: String) { LATEST("Latest photo"), NAME("Name"), SIZE("Most items") }

fun sortAlbums(albums: List<Pair<DriveAlbum, List<DriveFile>>>, order: AlbumOrder): List<Pair<DriveAlbum, List<DriveFile>>> = when (order) {
    AlbumOrder.LATEST -> albums.sortedByDescending { (album, files) -> files.firstOrNull()?.effectiveDate ?: album.addedAt }
    AlbumOrder.NAME -> albums.sortedBy { it.first.name.lowercase() }
    AlbumOrder.SIZE -> albums.sortedByDescending { it.second.size }
}

fun albumFiles(album: DriveAlbum, drive: DriveSnapshot): List<DriveFile> = when (album.id) {
    FAVOURITES.id -> drive.timeline.filter { it.starred }
    VIDEOS.id -> drive.timeline.filter { it.kind == FileKind.VIDEO }
    SCREENSHOTS.id -> drive.timeline.filter { it.name.startsWith("screenshot", true) || drive.folder(it.folderId)?.name.equals("screenshots", true) }
    RECENT.id -> (System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000).let { since -> drive.timeline.filter { it.addedAt >= since }.sortedByDescending { it.addedAt } }
    else -> if (album.id.startsWith(YEAR)) drive.timeline.filter { "${year(it)}" == album.name } else drive.visibleFiles.filter { album.id in it.albumIds }.sortedByDescending { it.effectiveDate }
}

/** Pictures under one heading. [month] is set on the first of each month. */
class MediaGroup(val title: String, val month: String?, val files: List<DriveFile>)

/** As many as fit in one row on a phone. */
private const val QUIET = 3

/** By day while pictures are big enough to look at, by month once they're only for finding one. */
fun mediaGroups(files: List<DriveFile>, byDay: Boolean, now: Long = System.currentTimeMillis()): List<MediaGroup> {
    var last: String? = null
    val days = files.groupBy { if (byDay) Formatters.formatDayHeader(it.effectiveDate, now) else Formatters.formatMonthHeader(it.effectiveDate) }.map { (title, inside) ->
        val month = Formatters.formatMonthHeader(inside.first().effectiveDate)
        MediaGroup(title, month.takeIf { byDay && it != last }, inside).also { last = month }
    }
    // Quiet days share a row with the days beside them, so a photo here and there doesn't leave the page empty.
    val joined = ArrayList<MediaGroup>()
    for (day in days) {
        val before = joined.lastOrNull()
        val recent = day.title == "Today" || day.title == "Yesterday" || before?.title == "Today" || before?.title == "Yesterday"
        if (!byDay || before == null || day.month != null || recent || before.files.size + day.files.size > QUIET) { joined += day; continue }
        val all = before.files + day.files
        val (from, to) = all.map { it.effectiveDate }.let { it.min() to it.max() }
        joined[joined.lastIndex] = MediaGroup(Formatters.formatDayRange(from, to), before.month, all)
    }
    return joined
}

/** What was taken on this day in earlier years, latest year first, with how many years ago it was. */
fun onThisDay(files: List<DriveFile>, now: Long = System.currentTimeMillis()): List<Pair<Int, List<DriveFile>>> {
    val zone = java.time.ZoneId.systemDefault()
    fun day(at: Long) = java.time.Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    val today = day(now)
    return files.groupBy { day(it.effectiveDate) }.filterKeys { it.year < today.year && it.monthValue == today.monthValue && it.dayOfMonth == today.dayOfMonth }
        .map { (then, inside) -> today.year - then.year to inside }.sortedBy { it.first }
}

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

private fun LazyGridScope.mediaTiles(files: List<DriveFile>, selection: Selection, onClick: (DriveFile) -> Unit) =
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

class CollectionLinks(val menu: () -> Unit = {}, val trash: () -> Unit = {}, val private: () -> Unit = {}, val offline: () -> Unit = {})

/** Everything photos are gathered into: what TeleDrive sorts out by itself, then the albums made by hand. */
@Composable
fun CollectionsScreen(
    drive: DriveSnapshot, links: CollectionLinks, onAlbum: (DriveAlbum) -> Unit, onNew: () -> Unit, account: @Composable () -> Unit = {},
    actions: DriveActions = DriveActions.None, onOpen: (DriveFile, List<DriveFile>) -> Unit = { _, _ -> }, show: (Overlay) -> Unit = {},
) {
    var searching by rememberSaveable { mutableStateOf(false) }
    PageSwitch(searching, { if (it) 1 else 0 }) { instead -> if (instead) SearchPage("Search your photos", drive, { searching = false }, onOpen, {}, show, media = true)
    else {
    val store = LocalContext.current.let { remember(it) { it.getSharedPreferences("collections", android.content.Context.MODE_PRIVATE) } }
    var order by remember { mutableStateOf(AlbumOrder.entries.firstOrNull { it.name == store.getString("order", null) } ?: AlbumOrder.LATEST) }
    val ready = remember(drive) { gathered(drive) }
    val albums = remember(drive, order) { sortAlbums(drive.albums.map { it to albumFiles(it, drive) }, order) }
    var deleting by remember { mutableStateOf<DriveAlbum?>(null) }
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            { Text("Collections") }, navigationIcon = { IconButton(links.menu) { Icon(Icons.Rounded.Menu, "Menu") } },
            actions = {
                IconButton({ searching = true }) { Icon(Icons.Rounded.Search, "Search photos") }
                IconButton(onNew) { Icon(Icons.Rounded.Add, "New album") }
                account()
            },
        )
        LazyVerticalGrid(
            GridCells.Adaptive(156.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(Gutter, 8.dp, Gutter, 48.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            full("gathered") {
                // Runs to both edges of the screen, past the grid's own margins.
                LazyRow(
                    Modifier.layout { row, room ->
                        val margin = Gutter.roundToPx()
                        val placed = row.measure(room.copy(minWidth = 0, maxWidth = room.maxWidth + 2 * margin))
                        layout(room.maxWidth, placed.height) { placed.place(-margin, 0) }
                    },
                    contentPadding = PaddingValues(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(ready, { it.first.id }) { (album, files) -> Gathered(album, files) { onAlbum(album) } }
                }
            }
            full("places") {
                Row(Modifier.padding(top = 4.dp), Arrangement.spacedBy(8.dp)) {
                    Place("Private", Icons.Rounded.Lock, links.private)
                    Place("Offline", Icons.Rounded.DownloadDone, links.offline)
                    Place("Trash", Icons.Rounded.Delete, links.trash)
                }
            }
            full("albums") {
                SectionTitle(if (albums.isEmpty()) "Albums" else "Albums (${albums.size})") {
                    if (albums.size > 1) Box {
                        var open by remember { mutableStateOf(false) }
                        TextButton({ open = true }) { Text(order.label); Icon(Icons.Rounded.ArrowDropDown, "Sort albums") }
                        DropdownMenu(open, { open = false }) {
                            AlbumOrder.entries.forEach { item ->
                                DropdownMenuItem({ Text(item.label) }, { open = false; order = item; store.edit().putString("order", item.name).apply() }, trailingIcon = { if (item == order) Icon(Icons.Rounded.Check, "Chosen") })
                            }
                        }
                    }
                }
            }
            if (albums.isEmpty()) full("none") { EmptyState(Icons.Rounded.PhotoAlbum, "Make your first album", "Gather photos from a trip or of a person. They stay in Photos too.", action = "New album", onAction = onNew, fill = false) }
            items(albums, { it.first.id }) { (album, files) ->
                AlbumCard(album, files, Modifier.animateItem(), { onAlbum(album) }, actions, show) { deleting = album }
            }
        }
    }
    deleting?.let { album -> DeleteAlbum({ deleting = null }) { actions.deleteAlbum(album) } }
    } }
}

private fun amount(files: List<DriveFile>) = if (files.size == 1) "1 item" else "${files.size} items"

/** A wide row of these sits on top, each with its latest picture behind its name. */
@Composable
private fun Gathered(album: DriveAlbum, files: List<DriveFile>, onClick: () -> Unit) {
    val icon = when (album.id) { FAVOURITES.id -> Icons.Rounded.Star; VIDEOS.id -> Icons.Rounded.PlayCircle; SCREENSHOTS.id -> Icons.Rounded.Screenshot; RECENT.id -> Icons.Rounded.Schedule; else -> Icons.Rounded.CalendarMonth }
    val cover = files.firstOrNull()
    val touch = remember { MutableInteractionSource() }
    Box(Modifier.size(132.dp, 168.dp).squeeze(touch).clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.secondaryContainer).combinedClickable(touch, LocalIndication.current, role = Role.Button, onClick = onClick)) {
        if (cover != null) {
            Thumbnail(cover, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.72f))))
        }
        val ink = if (cover != null) Color.White else MaterialTheme.colorScheme.onSecondaryContainer
        Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
            Icon(icon, null, Modifier.padding(bottom = 4.dp).size(20.dp), tint = ink)
            Text(album.name, color = ink, style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(amount(files), color = ink, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Place(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) =
    Surface(onClick, Modifier.weight(1f), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 8.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }

@Composable
private fun AlbumCard(album: DriveAlbum, files: List<DriveFile>, modifier: Modifier, onClick: () -> Unit, actions: DriveActions, show: (Overlay) -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val touch = remember { MutableInteractionSource() }
    Column(modifier.squeeze(touch).clip(MaterialTheme.shapes.extraLarge).combinedClickable(touch, LocalIndication.current, onLongClickLabel = "Album menu", onLongClick = { menu = true }, onClick = onClick)) {
        Row(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.surfaceContainerHigh), Arrangement.spacedBy(2.dp)) {
            if (files.isEmpty()) Box(Modifier.fillMaxSize(), Alignment.Center) { Icon(Icons.Rounded.PhotoAlbum, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            else {
                Thumbnail(files[0], Modifier.weight(2f).fillMaxHeight(), badge = 72.dp)
                // Two more beside it once there are enough to tell.
                if (files.size > 2) Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) { files.subList(1, 3).forEach { Thumbnail(it, Modifier.weight(1f).fillMaxWidth()) } }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Text(album.name, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(amount(files), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
                IconButton({ menu = true }) { Icon(Icons.Rounded.MoreVert, "Menu for ${album.name}") }
                DropdownMenu(menu, { menu = false }) { AlbumMenu(album, files, actions, show, onDelete) { menu = false } }
            }
        }
    }
}

/** The same choices on an album's card and inside it. */
@Composable
private fun AlbumMenu(album: DriveAlbum, files: List<DriveFile>, actions: DriveActions, show: (Overlay) -> Unit, onDelete: () -> Unit, close: () -> Unit) {
    @Composable fun row(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, go: () -> Unit) = DropdownMenuItem({ Text(text) }, { close(); go() }, leadingIcon = { Icon(icon, null) })
    if (!album.isGathered) row("Rename", Icons.Rounded.Edit) { show(Overlay.RenameAlbum(album)) }
    if (files.isNotEmpty()) {
        row("Download all", Icons.Rounded.Download) { actions.saveToPhone(files) }
        row("Send to a chat", Icons.AutoMirrored.Rounded.Send) { show(Overlay.SendTo(files.sortedBy { it.effectiveDate })) }
    }
    if (!album.isGathered) row("Delete album", Icons.Rounded.Delete, onDelete)
}

@Composable
private fun DeleteAlbum(onClose: () -> Unit, onDelete: () -> Unit) =
    ConfirmDialog("Delete this album?", "Only the album goes. Its photos and videos stay in your drive.", "Delete album", onClose, onDelete)

@Composable
private fun AddToAlbum(album: DriveAlbum, drive: DriveSnapshot, onClose: () -> Unit, onAdd: (List<DriveFile>) -> Unit) {
    BackHandler { onClose() }
    val selection = rememberSelection()
    val files = remember(drive, album.id) { drive.timeline.filter { album.id !in it.albumIds } }
    CorePage(
        "Add to ${album.name}", onClose, subtitle = if (selection.isEmpty) "Tap what belongs in it" else "${selection.ids.size} chosen",
        floatingActionButton = {
            if (!selection.isEmpty) ExtendedFloatingActionButton({ onAdd(files.filter { it.id in selection.ids }); onClose() }) { Text("Add ${selection.ids.size}") }
        },
    ) { padding ->
        LazyVerticalGrid(
            GridCells.Adaptive(104.dp), Modifier.fillMaxSize(),
            contentPadding = PaddingValues(Gutter, padding.calculateTopPadding(), Gutter, padding.calculateBottomPadding() + 104.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (files.isEmpty()) full("empty") { EmptyState(Icons.Rounded.PhotoAlbum, "Nothing left to add", "Every photo and video in your timeline is in this album.", fill = false) }
            mediaTiles(files, selection) { selection.toggle(it.id) }
        }
    }
}

@Composable
fun AlbumScreen(
    album: DriveAlbum, drive: DriveSnapshot, actions: DriveActions,
    onBack: () -> Unit, onOpen: (DriveFile, List<DriveFile>) -> Unit, show: (Overlay) -> Unit,
) {
    val selection = rememberSelection()
    val own = !album.isGathered
    val files = remember(drive, album.id) { albumFiles(album, drive) }
    var deleting by remember { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    PageSwitch(adding, { if (it) 1 else 0 }) { instead -> if (instead) AddToAlbum(album, drive, { adding = false }) { actions.addToAlbum(it, album) }
    else {
    Box(Modifier.fillMaxSize()) {
        CorePage(
            album.name, onBack, subtitle = amount(files) + span(files),
            actions = {
                if (own) IconButton({ adding = true }) { Icon(Icons.Rounded.AddPhotoAlternate, "Add photos") }
                if (own || files.isNotEmpty()) Box {
                    var menu by remember { mutableStateOf(false) }
                    IconButton({ menu = true }) { Icon(Icons.Rounded.MoreVert, "Album menu") }
                    DropdownMenu(menu, { menu = false }) { AlbumMenu(album, files, actions, show, { deleting = true }) { menu = false } }
                }
            },
        ) { padding ->
            LazyVerticalGrid(
                GridCells.Adaptive(104.dp), Modifier.fillMaxSize(),
                contentPadding = PaddingValues(Gutter, padding.calculateTopPadding(), Gutter, padding.calculateBottomPadding() + 104.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (files.isEmpty()) full("empty") { if (own) EmptyState(Icons.Rounded.PhotoAlbum, "Nothing in this album", "Pick photos and videos to fill it.", action = "Add photos", onAction = { adding = true }, fill = false)
                    else EmptyState(Icons.Rounded.PhotoAlbum, "Nothing here yet", if (album == FAVOURITES) "Photos and videos you star show up here." else "They show up here by themselves once they're in your drive.", fill = false) }
                mediaTiles(files, selection) { if (selection.isEmpty) onOpen(it, files) else selection.toggle(it.id) }
            }
        }
        SelectionToolbar(selection, files, actions, show, photos = PhotoPicks({ show(Overlay.PickAlbum(it)) }, if (own) { { actions.removeFromAlbum(it, album) } } else null))
    }
    if (deleting) DeleteAlbum({ deleting = false }) { onBack(); actions.deleteAlbum(album) }
    } }
}

/** The months an album covers. */
private fun span(files: List<DriveFile>): String {
    if (files.isEmpty()) return ""
    val from = Formatters.formatMonthHeader(files.minOf { it.effectiveDate })
    val to = Formatters.formatMonthHeader(files.maxOf { it.effectiveDate })
    return if (from == to) ", $to" else ", $from – $to"
}
