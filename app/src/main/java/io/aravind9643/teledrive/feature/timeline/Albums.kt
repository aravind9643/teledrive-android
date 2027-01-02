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

/** Stand in for albums: what the drive can gather by itself. */
val FAVOURITES = DriveAlbum("*favourites", "Favourites")
val VIDEOS = DriveAlbum("*videos", "Videos")
val SCREENSHOTS = DriveAlbum("*screenshots", "Screenshots")
val RECENT = DriveAlbum("*recent", "Recently added")
internal fun year(file: DriveFile) = java.time.Instant.ofEpochMilli(file.effectiveDate).atZone(java.time.ZoneId.systemDefault()).year

/** Albums TeleDrive fills by itself. They can't be renamed, deleted or added to. */
internal val DriveAlbum.isGathered get() = id.startsWith("*")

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
