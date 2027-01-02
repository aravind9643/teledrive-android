package io.aravind9643.teledrive.feature.album

import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.data.prefs.UserPreferences
import io.aravind9643.teledrive.data.repository.drive.DriveSnapshot
import io.aravind9643.teledrive.feature.collections.AlbumMenu
import io.aravind9643.teledrive.feature.collections.amount
import io.aravind9643.teledrive.feature.search.SearchPage
import io.aravind9643.teledrive.feature.timeline.FAVOURITES
import io.aravind9643.teledrive.feature.timeline.albumFiles
import io.aravind9643.teledrive.feature.timeline.isGathered
import io.aravind9643.teledrive.feature.timeline.mediaTiles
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

@Composable
internal fun DeleteAlbum(onClose: () -> Unit, onDelete: () -> Unit) =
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
