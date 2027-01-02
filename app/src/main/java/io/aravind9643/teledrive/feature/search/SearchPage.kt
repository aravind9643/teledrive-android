package io.aravind9643.teledrive.feature.search

import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.data.model.SortDirection
import io.aravind9643.teledrive.data.model.SortField
import io.aravind9643.teledrive.data.model.ViewMode
import io.aravind9643.teledrive.data.prefs.UserPreferences
import io.aravind9643.teledrive.data.remote.telegram.ConnectionStatus
import io.aravind9643.teledrive.data.repository.backup.BackupFolders
import io.aravind9643.teledrive.data.repository.drive.DriveSnapshot
import io.aravind9643.teledrive.data.repository.drive.DriveStatus
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.teledrive.ui.components.Count
import io.aravind9643.teledrive.ui.components.FileLead
import io.aravind9643.teledrive.ui.components.FileRow
import io.aravind9643.teledrive.ui.components.Group
import io.aravind9643.teledrive.ui.components.Gutter
import io.aravind9643.teledrive.ui.components.LocalOnPhone
import io.aravind9643.teledrive.ui.components.LocalUpdater
import io.aravind9643.teledrive.ui.components.Mark
import io.aravind9643.teledrive.ui.components.Overlay
import io.aravind9643.teledrive.ui.components.SectionTitle
import io.aravind9643.teledrive.ui.components.Thumbnail
import io.aravind9643.teledrive.ui.components.Tick
import io.aravind9643.teledrive.ui.components.Turn
import io.aravind9643.teledrive.ui.components.folderItems
import io.aravind9643.teledrive.ui.components.full
import io.aravind9643.teledrive.ui.components.grow
import io.aravind9643.teledrive.ui.components.label
import io.aravind9643.teledrive.ui.components.rememberSelection
import io.aravind9643.teledrive.ui.components.squeeze
import io.aravind9643.teledrive.ui.components.summary
import io.aravind9643.teledrive.ui.theme.style
import io.aravind9643.teledrive.util.Formatters
import io.aravind9643.teledrive.util.Formatters.fold
import io.aravind9643.core.ui.components.NoticeCard
import io.aravind9643.core.ui.components.NoticeTone
import io.aravind9643.core.update.UpdateCard
import androidx.compose.runtime.collectAsState
import io.aravind9643.core.ui.components.CorePage
import io.aravind9643.core.ui.components.EmptyState
import io.aravind9643.core.ui.components.SettingsGroup
import io.aravind9643.core.format.formatFileSize
import io.aravind9643.core.format.formatRelativeTime
import io.aravind9643.core.ui.components.ActionRow
import io.aravind9643.core.ui.components.SectionLabel
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.animateColorAsState
import io.aravind9643.core.ui.motion.Appear
import io.aravind9643.core.ui.motion.glide
import io.aravind9643.core.ui.motion.IconSwap
import io.aravind9643.core.ui.motion.PageSwitch
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Add
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.material3.OutlinedTextField
import kotlinx.coroutines.delay
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.produceState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExpandedFullScreenSearchBar
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** A page of its own for searching one folder, or only photos and videos. */
@Composable
fun SearchPage(
    hint: String, drive: DriveSnapshot, onClose: () -> Unit,
    onOpen: (DriveFile, List<DriveFile>) -> Unit, onFolder: (DriveFolder) -> Unit, show: (Overlay) -> Unit, scope: DriveFolder? = null, media: Boolean = false,
) {
    BackHandler { onClose() }
    var text by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            OutlinedTextField(
                text, { text = it }, Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 8.dp).focusRequester(focus),
                placeholder = { Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true, shape = MaterialTheme.shapes.extraLarge,
                leadingIcon = { IconButton(onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close search") } },
                trailingIcon = if (text.isEmpty()) null else { { IconButton({ text = "" }) { Icon(Icons.Rounded.Close, "Clear") } } },
            )
            SearchResults(text, drive, onOpen, onFolder, show, scope, media)
        }
    }
}

@Composable
fun SearchResults(text: String, drive: DriveSnapshot, onOpen: (DriveFile, List<DriveFile>) -> Unit, onFolder: (DriveFolder) -> Unit, show: (Overlay) -> Unit, scope: DriveFolder? = null, media: Boolean = false) {
    var kind by rememberSaveable { mutableStateOf<FileKind?>(null) }
    var time by rememberSaveable { mutableStateOf<SearchTime?>(null) }
    var starred by rememberSaveable { mutableStateOf(false) }
    var offline by rememberSaveable { mutableStateOf(false) }
    val narrowed = time != null || starred || offline
    val find = LocalContentSearch.current
    // Names show at once, and matches inside documents join them a moment later.
    val inside by produceState(emptySet<String>(), text) {
        delay(200)
        val query = SearchQuery.of(text)
        value = if (query.words.sumOf { it.length } < 3) emptySet() else find(query.words)
    }
    val (folders, files) = remember(text, kind, drive, inside, scope, time, starred, offline) {
        val from = time?.range()
        search(drive, text, kind, inside, scope, narrowed) {
            (!media || it.isMedia) && (from == null || it.effectiveDate in from) && (!starred || it.starred) && (!offline || it.isOffline)
        }
    }
    val selection = rememberSelection()
    LazyVerticalGrid(
        GridCells.Adaptive(164.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(Gutter, 8.dp, Gutter, 48.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        full("kinds") {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
                Narrow("Type", if (media) listOf(FileKind.IMAGE, FileKind.VIDEO) else FileKind.entries, kind, { it.style.label }) { kind = it }
                Narrow("Date", SearchTime.entries, time, { it.label }) { time = it }
                FilterChip(starred, { starred = !starred }, { Text("Starred") })
                FilterChip(offline, { offline = !offline }, { Text("Offline") })
            }
        }
        if (text.isBlank() && kind == null && !narrowed) {
            full("hint") { EmptyState(Icons.Rounded.Search, "Find anything", "Search by name, by words inside a document, or by time: “lisbon last year”, “dec 2025”.", fill = false) }
        } else if (folders.isEmpty() && files.isEmpty()) {
            full("none") { EmptyState(Icons.Rounded.SearchOff, "No matches", "Nothing in your drive matches. Try fewer words or another kind.", fill = false) }
        } else {
            if (!media) folderItems(folders, drive, true, null, onFolder) { show(Overlay.FolderMenu(it)) }
            if (files.isNotEmpty()) full("found") { SectionLabel(if (files.size == 1) "1 file" else "${files.size} files") }
            if (media) full("pictures") {
                FoundMedia(files) { onOpen(it, files) }
            } else itemsIndexed(files, { _, it -> it.id }, { _, _ -> GridItemSpan(maxLineSpan) }) { index, file ->
                FileRow(file, index, files.size, false, !selection.isEmpty, { onOpen(file, files) }, { show(Overlay.FileMenu(file)) }, { show(Overlay.FileMenu(file)) })
            }
        }
    }
}

@Composable
private fun <T> Narrow(label: String, options: List<T>, current: T?, name: (T) -> String, onPick: (T?) -> Unit) = Box {
    var open by remember { mutableStateOf(false) }
    FilterChip(current != null, { open = true }, { Text(current?.let(name) ?: label) }, trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null, Modifier.size(18.dp)) })
    DropdownMenu(open, { open = false }) {
        if (current != null) DropdownMenuItem({ Text("Any") }, { open = false; onPick(null) })
        options.forEach { option -> DropdownMenuItem({ Text(name(option)) }, { open = false; onPick(option) }) }
    }
}

/** Pictures found, three to a row as in Photos. */
@Composable
private fun FoundMedia(files: List<DriveFile>, onOpen: (DriveFile) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    files.take(300).chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            row.forEach { file -> Thumbnail(file, Modifier.weight(1f).aspectRatio(1f).clip(MaterialTheme.shapes.extraSmall).combinedClickable { onOpen(file) }.semantics { contentDescription = file.name }) }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}
