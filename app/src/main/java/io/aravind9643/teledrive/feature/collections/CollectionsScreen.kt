package io.aravind9643.teledrive.feature.collections

import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.data.prefs.UserPreferences
import io.aravind9643.teledrive.data.repository.drive.DriveSnapshot
import io.aravind9643.teledrive.feature.album.DeleteAlbum
import io.aravind9643.teledrive.feature.search.SearchPage
import io.aravind9643.teledrive.feature.timeline.AlbumOrder
import io.aravind9643.teledrive.feature.timeline.FAVOURITES
import io.aravind9643.teledrive.feature.timeline.RECENT
import io.aravind9643.teledrive.feature.timeline.SCREENSHOTS
import io.aravind9643.teledrive.feature.timeline.VIDEOS
import io.aravind9643.teledrive.feature.timeline.albumFiles
import io.aravind9643.teledrive.feature.timeline.gathered
import io.aravind9643.teledrive.feature.timeline.isGathered
import io.aravind9643.teledrive.feature.timeline.sortAlbums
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

internal fun amount(files: List<DriveFile>) = if (files.size == 1) "1 item" else "${files.size} items"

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
internal fun AlbumMenu(album: DriveAlbum, files: List<DriveFile>, actions: DriveActions, show: (Overlay) -> Unit, onDelete: () -> Unit, close: () -> Unit) {
    @Composable fun row(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, go: () -> Unit) = DropdownMenuItem({ Text(text) }, { close(); go() }, leadingIcon = { Icon(icon, null) })
    if (!album.isGathered) row("Rename", Icons.Rounded.Edit) { show(Overlay.RenameAlbum(album)) }
    if (files.isNotEmpty()) {
        row("Download all", Icons.Rounded.Download) { actions.saveToPhone(files) }
        row("Send to a chat", Icons.AutoMirrored.Rounded.Send) { show(Overlay.SendTo(files.sortedBy { it.effectiveDate })) }
    }
    if (!album.isGathered) row("Delete album", Icons.Rounded.Delete, onDelete)
}
