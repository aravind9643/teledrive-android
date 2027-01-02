package io.aravind9643.teledrive.ui.library

import io.aravind9643.core.ui.components.NoticeCard
import io.aravind9643.core.ui.components.NoticeTone
import io.aravind9643.core.update.UpdateCard
import io.aravind9643.teledrive.ui.components.LocalUpdater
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
import io.aravind9643.teledrive.ui.components.squeeze
import io.aravind9643.teledrive.ui.components.grow
import io.aravind9643.core.ui.motion.glide
import io.aravind9643.teledrive.ui.components.Count
import io.aravind9643.core.ui.motion.IconSwap
import io.aravind9643.teledrive.ui.components.Mark
import io.aravind9643.teledrive.ui.components.Tick
import io.aravind9643.teledrive.ui.components.Turn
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
import io.aravind9643.teledrive.data.backup.BackupFolders
import io.aravind9643.teledrive.ui.components.LocalOnPhone
import io.aravind9643.teledrive.data.protocol.Formatters.fold
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.material3.OutlinedTextField
import kotlinx.coroutines.delay
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.produceState
import io.aravind9643.teledrive.ui.components.Group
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
import io.aravind9643.teledrive.data.drive.DriveSnapshot
import io.aravind9643.teledrive.data.drive.DriveStatus
import io.aravind9643.teledrive.data.local.UserPreferences
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.data.model.SortDirection
import io.aravind9643.teledrive.data.model.SortField
import io.aravind9643.teledrive.data.model.ViewMode
import io.aravind9643.teledrive.data.protocol.Formatters
import io.aravind9643.teledrive.data.telegram.ConnectionStatus
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.teledrive.ui.components.FileLead
import io.aravind9643.teledrive.ui.components.Gutter
import io.aravind9643.teledrive.ui.components.Overlay
import io.aravind9643.teledrive.ui.components.SectionTitle
import io.aravind9643.teledrive.ui.components.Thumbnail
import io.aravind9643.teledrive.ui.components.summary
import io.aravind9643.teledrive.ui.theme.style
import kotlinx.coroutines.launch

/** What the library is narrowed to. */
sealed interface LibraryFilter {
    data object Offline : LibraryFilter
    data class Kind(val kind: FileKind) : LibraryFilter
}

/** Transfers under way, summed up. */
data class Moving(val text: String, val count: Int, val failed: Int, val part: Float)

data class LibraryState(
    val drive: DriveSnapshot = DriveSnapshot(),
    val status: DriveStatus = DriveStatus(),
    val connection: ConnectionStatus = ConnectionStatus.READY,
    val prefs: UserPreferences = UserPreferences(),
    val recent: List<DriveFile> = emptyList(),
    val initials: String = "",
    /** Films and recordings stopped halfway, with how far they got. */
    val unfinished: List<Pair<DriveFile, Float>> = emptyList(),
    /** A file to point out, for someone who asked where it is. */
    val highlight: String? = null,
    val moving: Moving? = null,
    /** Backup is off and hasn't been turned down yet. */
    val offerBackup: Boolean = false,
    /** The phone is about to run out of room. */
    val lowSpace: Boolean = false,
)

/** The three places files are listed. Home is what was used lately, Files is the drive as it is filed. */
enum class LibrarySection { HOME, STARRED, FILES }

class LibraryLinks(val menu: () -> Unit = {}, val settings: () -> Unit = {}, val upload: () -> Unit = {}, val activity: () -> Unit = {}, val backup: () -> Unit = {}, val noBackup: () -> Unit = {})

/** How many files Home lists before it's better to go to Files. */
private const val LATELY = 30

@Composable
fun LibraryScreen(
    section: LibrarySection,
    state: LibraryState,
    actions: DriveActions,
    onOpen: (DriveFile, List<DriveFile>) -> Unit,
    onFolder: (DriveFolder) -> Unit,
    links: LibraryLinks,
    show: (Overlay) -> Unit,
    onSelecting: (Boolean) -> Unit = {},
    startInSearch: Boolean = false,
) {
    var filter by remember { mutableStateOf<LibraryFilter?>(null) }
    val selection = rememberSelection(onSelecting)
    val drive = state.drive
    val home = section == LibrarySection.HOME
    val folders = remember(drive, section, state.prefs) {
        when (section) {
            LibrarySection.HOME -> emptyList()
            LibrarySection.STARRED -> drive.visibleFolders.filter { it.starred }
            LibrarySection.FILES -> drive.foldersIn(null)
        }.sortedWith(state.prefs.folderOrder())
    }
    val files = remember(drive, section, filter, state.prefs, state.recent) {
        when (section) {
            LibrarySection.STARRED -> drive.starredFiles.sortedWith(state.prefs.fileOrder())
            LibrarySection.FILES -> drive.filesIn(null).sortedWith(state.prefs.fileOrder())
            LibrarySection.HOME -> when (val f = filter) {
                null -> ((if (state.prefs.showRecent) state.recent else emptyList()) + drive.visibleFiles.sortedByDescending { it.effectiveDate }).distinctBy { it.id }.take(LATELY)
                LibraryFilter.Offline -> drive.offlineFiles.sortedWith(state.prefs.fileOrder())
                is LibraryFilter.Kind -> drive.visibleFiles.filter { it.kind == f.kind }.sortedWith(state.prefs.fileOrder())
            }
        }
    }
    val lately = home && filter == null
    val unfinished = if (lately) state.unfinished.take(3) else emptyList()
    val forwarded = if (lately) drive.forwarded else emptyList()
    val grid = rememberLazyGridState()
    if (section == LibrarySection.FILES) PointOut(grid, state.highlight, folders.size, files, 1)
    val opened = remember(state.recent) { state.recent.map { it.id }.toSet() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
        LibrarySearch(state, startInSearch, onOpen, onFolder, links, show)
        PullRefresh(state, actions) {
            LazyVerticalGrid(
                GridCells.Adaptive(164.dp),
                Modifier.fillMaxSize(),
                grid,
                contentPadding = PaddingValues(Gutter, 0.dp, Gutter, 160.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                full("status") {
                    Column {
                        StatusStrip(state) { actions.refresh() }
                        state.moving?.let { MovingStrip(it, links.activity) }
                    }
                }
                if (home) full("filters") { FilterRow(drive, filter) { filter = if (filter == it) null else it } }
                if (lately && state.offerBackup) full("backup") { BackupOffer(links) }
                if (unfinished.isNotEmpty()) full("unfinished") {
                    Column {
                        SettingsGroup("Continue playing") {
                            unfinished.forEachIndexed { index, (file, part) ->
                                ActionRow(null, file.name, index, unfinished.size, leading = { FileLead(file) }, trailing = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        LinearProgressIndicator(grow(part), Modifier.width(56.dp))
                                        IconButton({ actions.markFinished(file) }) { Icon(Icons.Rounded.Close, "Mark ${file.name} as finished") }
                                    }
                                }) { onOpen(file, listOf(file)) }
                            }
                        }
                    }
                }
                if (forwarded.isNotEmpty()) full("forwarded") { ForwardedCard(forwarded, actions, show) }
                driveItems(
                    when (section) { LibrarySection.HOME -> if (lately) "Recent" else "Files"; LibrarySection.STARRED -> "Starred"; LibrarySection.FILES -> "My drive" },
                    folders, files, drive, state.prefs, selection, actions, onFolder, { onOpen(it, files) }, show, state.highlight, sortable = !lately,
                    reason = if (lately) { { if (it.id in opened) "Opened recently" else "Added ${formatRelativeTime(it.addedAt).replaceFirstChar { c -> c.lowercase() }.let { day -> if (day.first().isLetter() && day.any(Char::isDigit) && !day.endsWith("ago")) day.replaceFirstChar(Char::uppercase) else day }}" } } else null,
                )
                if (folders.isEmpty() && files.isEmpty() && drive.loaded) {
                    full("empty") {
                        when {
                            filter != null -> EmptyState(Icons.Rounded.SearchOff, "No matches", "No files in your drive fit this filter.", action = "Show everything", onAction = { filter = null }, fill = false)
                            state.status.syncing -> Loading(state.status.messagesRead)
                            section == LibrarySection.STARRED -> EmptyState(Icons.Rounded.Star, "Nothing starred yet", "Open the menu of any file or folder and choose Add star to find it here.", fill = false)
                            else -> EmptyState(Icons.Rounded.UploadFile, "Your drive is ready", "Add a file and it's kept in a private channel in your own Telegram account.", action = "Upload files", onAction = links.upload, fill = false)
                        }
                    }
                }
            }
        }
    }
    SelectionToolbar(selection, files, actions, show, folders)
}

/** What is being sent or fetched right now, in one line that leads to the rest. */
@Composable
private fun MovingStrip(moving: Moving, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val failed = moving.failed > 0
    Surface(onOpen, Modifier.fillMaxWidth().padding(vertical = 8.dp), shape = MaterialTheme.shapes.large, color = if (failed) colors.errorContainer else colors.secondaryContainer) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            IconSwap(if (failed) Icons.Rounded.ErrorOutline else Icons.Rounded.CloudUpload, null)
            Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
                Text(moving.text, style = MaterialTheme.typography.titleSmall)
                if (moving.count > 0) LinearProgressIndicator(glide(moving.part)::value, Modifier.fillMaxWidth())
            }
            Text("View", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun BackupOffer(links: LibraryLinks) = Surface(Modifier.fillMaxWidth().padding(top = 12.dp), MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.secondaryContainer) {
    Column(Modifier.padding(20.dp), Arrangement.spacedBy(8.dp)) {
        Text("Keep your photos safe", style = MaterialTheme.typography.titleMediumEmphasized)
        Text("Backup sends new photos and videos to your private Telegram channel by itself. You choose which folders.", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(links.backup) { Text("Set up backup") }
            TextButton(links.noBackup) { Text("Not now", color = MaterialTheme.colorScheme.onSecondaryContainer) }
        }
    }
}

@Composable
fun FolderScreen(
    folder: DriveFolder,
    state: LibraryState,
    actions: DriveActions,
    onBack: () -> Unit,
    onOpen: (DriveFile, List<DriveFile>) -> Unit,
    onFolder: (DriveFolder) -> Unit,
    show: (Overlay) -> Unit,
    floatingActionButton: @Composable () -> Unit = {},
) {
    val drive = state.drive
    val selection = rememberSelection()
    val folders = remember(drive, folder.id, state.prefs) { drive.foldersIn(folder.id).sortedWith(state.prefs.folderOrder()) }
    val files = remember(drive, folder.id, state.prefs) { drive.filesIn(folder.id).sortedWith(state.prefs.fileOrder()) }
    // Counts the folders inside too, so one that only holds folders doesn't look empty.
    val all = remember(drive, folder.id) { drive.branch(folder.id).let { branch -> drive.files.filter { it.trashedAt == null && it.folderId in branch } } }
    val parents = drive.path(folder.parentId)
    val grid = rememberLazyGridState()
    PointOut(grid, state.highlight, folders.size, files, if (BackupFolders.about(folder) == null) 0 else 1)
    var searching by rememberSaveable { mutableStateOf(false) }
    PageSwitch(searching, { if (it) 1 else 0 }) { instead -> if (instead) SearchPage("Search in ${folder.name}", drive, { searching = false }, onOpen, onFolder, show, folder)
    else {
    Box(Modifier.fillMaxSize()) {
        CorePage(
            folder.name, onBack,
            subtitle = if (parents.isEmpty()) "${if (all.size == 1) "1 file" else "${all.size} files"} · ${formatFileSize(all.sumOf { it.sizeBytes })}" else "in ${parents.joinToString(" / ") { it.name }}",
            actions = { IconButton({ searching = true }) { Icon(Icons.Rounded.Search, "Search in this folder") }; IconButton({ show(Overlay.FolderMenu(folder)) }) { Icon(Icons.Rounded.MoreVert, "Folder options") } },
            floatingActionButton = { if (selection.isEmpty) floatingActionButton() },
        ) { padding ->
            LazyVerticalGrid(
                GridCells.Adaptive(164.dp),
                Modifier.fillMaxSize(),
                grid,
                contentPadding = PaddingValues(Gutter, padding.calculateTopPadding(), Gutter, padding.calculateBottomPadding() + 104.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                BackupFolders.about(folder)?.let { about ->
                    full("about") {
                        Row(Modifier.padding(vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PhoneAndroid, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(about, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                driveItems("Files", folders, files, drive, state.prefs, selection, actions, onFolder, { onOpen(it, files) }, show, state.highlight)
                if (folders.isEmpty() && files.isEmpty()) full("empty") {
                    EmptyState(Icons.Rounded.CreateNewFolder, "This folder is empty", "Use the add button to upload files or make a folder in here.", fill = false)
                }
            }
        }
        SelectionToolbar(selection, files, actions, show, folders)
    }
    } }
}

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

/** Scrolls to a file and leaves it tinted, so it's easy to spot among the rest. */
@Composable
private fun PointOut(grid: LazyGridState, id: String?, folders: Int, files: List<DriveFile>, lead: Int) = LaunchedEffect(id) {
    val at = files.indexOfFirst { it.id == id }
    if (id != null && at >= 0) grid.animateScrollToItem(lead + 1 + folders + at)
}

@Composable
private fun ForwardedCard(all: List<DriveFile>, actions: DriveActions, show: (Overlay) -> Unit) = Column {
    var query by rememberSaveable { mutableStateOf("") }
    val words = query.fold().split(' ').filter { it.isNotEmpty() }
    val files = all.filter { file -> file.name.fold().let { name -> words.all { it in name } } }
    val some = files.size < all.size
    SectionLabel(if (some) "Forwarded from Telegram, ${files.size} of ${all.size}" else "Forwarded from Telegram")
    if (all.size >= 10) OutlinedTextField(
        query, { query = it }, Modifier.fillMaxWidth().padding(bottom = 8.dp), placeholder = { Text("Search forwarded files") },
        leadingIcon = { Icon(Icons.Rounded.Search, null) }, singleLine = true, shape = MaterialTheme.shapes.extraLarge,
    )
    if (files.isEmpty()) return@Column Text("No forwarded file has that in its name.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(12.dp)) {
            Text(files.take(2).joinToString { it.name } + if (files.size > 2) " and ${files.size - 2} more" else "", style = MaterialTheme.typography.titleMediumEmphasized)
            Text("Tip: write a folder's name as the comment when you forward, and files go straight into it.", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ show(Overlay.Move(files)) }) { Text(if (some) "Move these" else "Move all") }
                TextButton({ actions.move(files, null, null) }) { Text(if (some) "Keep these" else "Keep here", color = MaterialTheme.colorScheme.onSecondaryContainer) }
            }
        }
    }
}

// Selection

class Selection(private val onChange: (Boolean) -> Unit) {
    var ids by mutableStateOf(emptySet<String>())
        private set
    val isEmpty get() = ids.isEmpty()

    fun toggle(id: String) = set(if (id in ids) ids - id else ids + id)
    fun toggleAll(files: List<DriveFile>) = files.map { it.id }.toSet().let { set(if (ids.containsAll(it)) ids - it else ids + it) }
    fun clear() = set(emptySet())
    fun set(next: Set<String>) {
        ids = next
        onChange(next.isNotEmpty())
    }
}

@Composable
fun rememberSelection(onSelecting: (Boolean) -> Unit = {}) = remember { Selection(onSelecting) }

/** What can be done with picked photos beyond what any file allows. */
class PhotoPicks(val onAdd: (List<DriveFile>) -> Unit, val onRemove: ((List<DriveFile>) -> Unit)? = null)

/**
 * Takes the place of the page's top bar while something is picked. Files get their actions up there, photos get
 * them as labelled buttons along the bottom.
 */
@Composable
fun SelectionToolbar(selection: Selection, files: List<DriveFile>, actions: DriveActions, show: (Overlay) -> Unit, folders: List<DriveFolder> = emptyList(), photos: PhotoPicks? = null) {
    val chosen = files.filter { it.id in selection.ids }
    val held = folders.filter { it.id in selection.ids }
    val everything = chosen.size + held.size == files.size + folders.size
    BackHandler(!selection.isEmpty) { selection.clear() }
    fun act(block: () -> Unit): () -> Unit = { block(); selection.clear() }
    val colors = MaterialTheme.colorScheme
    // Some things work on files only, so they step aside while a folder is picked.
    val plain = held.isEmpty()
    val star = chosen.any { !it.starred } || held.any { !it.starred }
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(!selection.isEmpty, Modifier.align(Alignment.TopCenter), enter = fadeIn() + slideInVertically { -it / 3 }, exit = fadeOut() + slideOutVertically { -it / 3 }) {
            Surface(Modifier.fillMaxWidth(), color = colors.surfaceContainerHigh) {
                Row(Modifier.statusBarsPadding().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(selection::clear) { Icon(Icons.Rounded.Close, "Stop selecting") }
                    Box(Modifier.weight(1f).padding(start = 8.dp).clearAndSetSemantics { contentDescription = "${selection.ids.size} selected" }) { Count(selection.ids.size, style = MaterialTheme.typography.titleLarge) }
                    if (photos == null) {
                        if (plain) IconButton(act { actions.share(chosen) }) { Icon(Icons.Rounded.Share, "Share") }
                        IconButton(act { show(Overlay.Move(chosen, held)) }) { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, "Move") }
                        IconButton(act { actions.trashAll(chosen, held) }) { Icon(Icons.Rounded.Delete, "Move to trash") }
                    }
                    Box {
                        var more by remember { mutableStateOf(false) }
                        IconButton({ more = true }) { Icon(Icons.Rounded.MoreVert, "More for the selection") }
                        DropdownMenu(more, { more = false }) {
                            DropdownMenuItem({ Text(if (everything) "Select none" else "Select all") }, { more = false; selection.set(if (everything) emptySet() else (files.map { it.id } + folders.map { it.id }).toSet()) })
                            DropdownMenuItem({ Text(if (star) "Add star" else "Remove star") }, act { actions.starAll(chosen, held, star) })
                            if (photos != null) DropdownMenuItem({ Text("Move to folder") }, act { show(Overlay.Move(chosen)) })
                            if (plain) {
                                val media = chosen.filter { it.isMedia }
                                val hide = media.any { !it.noPhotos }
                                val private = chosen.any { !it.isPrivate }
                                DropdownMenuItem({ Text("Keep offline") }, act { actions.keepOffline(chosen) })
                                if (photos == null) DropdownMenuItem({ Text("Download") }, act { actions.saveToPhone(chosen) })
                                val here = LocalOnPhone.current
                                if (chosen.any { it.id in here } && android.os.Build.VERSION.SDK_INT >= 30) DropdownMenuItem({ Text("Trash, and remove from phone") }, act { actions.trashEverywhere(chosen) })
                                DropdownMenuItem({ Text("Send to a chat") }, act { show(Overlay.SendTo(chosen)) })
                                if (media.isNotEmpty()) DropdownMenuItem({ Text(if (hide) "Hide from Photos" else "Show in Photos") }, act { actions.setHiddenFromTimeline(media, hide) })
                                DropdownMenuItem({ Text(if (private) "Move to Private space" else "Take out of Private space") }, act { actions.setPrivate(chosen, private) })
                            }
                        }
                    }
                }
            }
        }
        if (photos != null) AnimatedVisibility(!selection.isEmpty, Modifier.align(Alignment.BottomCenter), enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it }) {
            Surface(Modifier.fillMaxWidth(), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), colors.surfaceContainerHigh) {
                Row(Modifier.navigationBarsPadding().padding(horizontal = 8.dp, vertical = 12.dp)) {
                    LabelledAction("Share", Icons.Rounded.Share, act { actions.share(chosen) })
                    LabelledAction("Add to", Icons.Rounded.Add, act { photos.onAdd(chosen) })
                    photos.onRemove?.let { LabelledAction("Remove", Icons.Rounded.RemoveCircleOutline, act { it(chosen) }) }
                    LabelledAction("Download", Icons.Rounded.Download, act { actions.saveToPhone(chosen) })
                    LabelledAction("Trash", Icons.Rounded.Delete, act { actions.trash(chosen) })
                }
            }
        }
    }
}

/** An icon over its name, sharing the row evenly with the ones beside it. */
@Composable
fun RowScope.LabelledAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    Column(
    Modifier.weight(1f).squeeze(touch).clip(MaterialTheme.shapes.large).clickable(touch, LocalIndication.current, role = Role.Button, onClick = onClick).padding(vertical = 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally,
) {
    Icon(icon, null)
    Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

// Grid sections

fun LazyGridScope.full(key: String, content: @Composable () -> Unit) = item(key, { GridItemSpan(maxLineSpan) }, key) { content() }

/** Folders first, then files, in one list under one heading. */
fun LazyGridScope.driveItems(
    title: String, folders: List<DriveFolder>, files: List<DriveFile>, drive: DriveSnapshot, prefs: UserPreferences, selection: Selection, actions: DriveActions,
    onFolder: (DriveFolder) -> Unit, onOpen: (DriveFile) -> Unit, show: (Overlay) -> Unit, highlight: String? = null, sortable: Boolean = true, reason: ((DriveFile) -> String)? = null,
) {
    if (folders.isEmpty() && files.isEmpty()) return
    full("files-title") { SectionTitle(title) { SortAndView(prefs, actions, sortable) } }
    folderItems(folders, drive, prefs.viewMode == ViewMode.LIST, selection, onFolder, files.size) { show(Overlay.FolderMenu(it)) }
    fileItems(files, prefs, selection, onOpen, highlight, folders.size, reason) { show(Overlay.FileMenu(it)) }
}

private fun LazyGridScope.folderItems(folders: List<DriveFolder>, drive: DriveSnapshot, list: Boolean, selection: Selection?, onOpen: (DriveFolder) -> Unit, after: Int = 0, onMenu: (DriveFolder) -> Unit) =
    itemsIndexed(folders, { _, it -> "d${it.id}" }, { _, _ -> GridItemSpan(if (list) maxLineSpan else 1) }, { _, _ -> if (list) "folder-row" else "folder" }) { index, folder ->
        val on = selection != null && folder.id in selection.ids
        val picking = selection != null && !selection.isEmpty
        val click = { if (selection == null || selection.isEmpty) onOpen(folder) else selection.toggle(folder.id) }
        val hold = { if (selection == null) onMenu(folder) else selection.toggle(folder.id) }
        if (list) FolderRow(folder, drive.filesIn(folder.id).size + drive.foldersIn(folder.id).size, index, folders.size + after, on, picking, click, hold, { onMenu(folder) }, Modifier.animateItem())
        else FolderTile(folder, on, picking, click, hold, { onMenu(folder) }, Modifier.animateItem())
    }

@Composable
private fun FolderRow(folder: DriveFolder, count: Int, index: Int, of: Int, on: Boolean, picking: Boolean, onOpen: () -> Unit, onHold: () -> Unit, onMenu: () -> Unit, modifier: Modifier = Modifier) = SegmentedListItem(
    selected = on,
    onClick = onOpen,
    shapes = ListItemDefaults.segmentedShapes(index, of),
    modifier = modifier,
    leadingContent = { FolderIcon() },
    trailingContent = {
        Turn(picking, { Tick(on) }) { IconButton(onMenu) { Icon(Icons.Rounded.MoreVert, "Options for ${folder.name}") } }
    },
    supportingContent = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (count == 1) "1 item" else "$count items")
            Marks(folder.starred, false, folder.pendingEdit)
        }
    },
    onLongClick = onHold,
    onLongClickLabel = "Select",
    colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surface),
) { Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }

@Composable
private fun FolderIcon() = Box(Modifier.size(48.dp), Alignment.Center) { Icon(Icons.Rounded.Folder, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary) }

@Composable
private fun FolderTile(folder: DriveFolder, on: Boolean, picking: Boolean, onOpen: () -> Unit, onHold: () -> Unit, onMenu: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth().padding(bottom = 10.dp).semantics { selected = on }, MaterialTheme.shapes.large, animateColorAsState(if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface, label = "picked").value) {
        Row(Modifier.combinedClickable(onLongClick = onHold, onLongClickLabel = "Select", onClick = onOpen).padding(start = 16.dp, top = 4.dp, bottom = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Icon(Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.primary)
            Text(folder.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Marks(folder.starred, false, folder.pendingEdit)
            Turn(picking, { Tick(on, Modifier.padding(12.dp)) }) { IconButton(onMenu) { Icon(Icons.Rounded.MoreVert, "Options for ${folder.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant) } }
        }
    }
}

private fun LazyGridScope.fileItems(
    files: List<DriveFile>,
    prefs: UserPreferences,
    selection: Selection,
    onOpen: (DriveFile) -> Unit,
    highlight: String? = null,
    before: Int = 0,
    reason: ((DriveFile) -> String)? = null,
    onMenu: (DriveFile) -> Unit,
) {
    val click = { file: DriveFile -> if (selection.isEmpty) onOpen(file) else selection.toggle(file.id) }
    if (prefs.viewMode == ViewMode.LIST) {
        itemsIndexed(files, { _, it -> it.id }, { _, _ -> GridItemSpan(maxLineSpan) }, { _, _ -> "row" }) { index, file ->
            FileRow(file, before + index, before + files.size, file.id in selection.ids || file.id == highlight, !selection.isEmpty, { click(file) }, { selection.toggle(file.id) }, { onMenu(file) }, Modifier.animateItem(), reason?.invoke(file))
        }
    } else {
        itemsIndexed(files, { _, it -> it.id }, contentType = { _, _ -> "tile" }) { _, file ->
            FileTile(file, file.id in selection.ids || file.id == highlight, { click(file) }, { selection.toggle(file.id) }, { onMenu(file) }, Modifier.animateItem())
        }
    }
}

@Composable
fun FileRow(
    file: DriveFile, index: Int, count: Int, selected: Boolean, selecting: Boolean,
    onClick: () -> Unit, onLongClick: () -> Unit, onMenu: () -> Unit, modifier: Modifier = Modifier, reason: String? = null,
) {
    SegmentedListItem(
        selected = selected,
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        modifier = modifier,
        leadingContent = { FileLead(file) },
        trailingContent = {
            Turn(selecting, { Tick(selected) }) { IconButton(onMenu) { Icon(Icons.Rounded.MoreVert, "Options for ${file.name}") } }
        },
        supportingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(reason ?: file.summary(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Marks(file.starred, file.isOffline, file.pendingEdit)
            }
        },
        onLongClick = onLongClick,
        onLongClickLabel = "Select",
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surface),
    ) { Text(file.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis) }
}

@Composable
private fun FileTile(file: DriveFile, isSelected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit, onMenu: () -> Unit, modifier: Modifier = Modifier) {
    val color by animateColorAsState(if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface, label = "picked")
    Surface(modifier.fillMaxWidth().padding(bottom = 10.dp).semantics { selected = isSelected }, MaterialTheme.shapes.extraLarge, color) {
        Column(Modifier.combinedClickable(onLongClick = onLongClick, onLongClickLabel = "Select", onClick = onClick)) {
            Thumbnail(file, Modifier.fillMaxWidth().padding(8.dp).aspectRatio(1.25f), MaterialTheme.shapes.largeIncreased, 64.dp)
            Row(Modifier.padding(start = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(file.name, style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                    Text(formatFileSize(file.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onMenu) { Icon(Icons.Rounded.MoreVert, "Options for ${file.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun Marks(starred: Boolean, offline: Boolean, waiting: Boolean) {
    val size = Modifier.size(16.dp)
    Mark(starred) { Icon(Icons.Rounded.Star, "Starred", size, tint = MaterialTheme.colorScheme.primary) }
    Mark(offline) { Icon(Icons.Rounded.DownloadDone, "Kept offline", size, tint = MaterialTheme.colorScheme.tertiary) }
    Mark(waiting) { Icon(Icons.Rounded.Schedule, "Waiting to reach Telegram", size, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
private fun SortAndView(prefs: UserPreferences, actions: DriveActions, sortable: Boolean) {
    var open by remember { mutableStateOf(false) }
    val ascending = prefs.sortDirection == SortDirection.ASC
    if (sortable) Box {
        TextButton({ open = true }) {
            Text(prefs.sortField.label)
            IconSwap(if (ascending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward, if (ascending) "Ascending" else "Descending", Modifier.padding(start = 4.dp).size(18.dp))
        }
        DropdownMenu(open, { open = false }) {
            SortField.entries.forEach { field ->
                DropdownMenuItem(
                    text = { Text(field.label) },
                    onClick = {
                        open = false
                        // Picking the same field again turns it round.
                        val natural = if (field == SortField.NAME || field == SortField.TYPE) SortDirection.ASC else SortDirection.DESC
                        val turned = if (ascending) SortDirection.DESC else SortDirection.ASC
                        actions.setSort(field, if (field == prefs.sortField) turned else natural)
                    },
                    trailingIcon = { if (field == prefs.sortField) Icon(if (ascending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward, null) },
                )
            }
        }
    }
    val list = prefs.viewMode == ViewMode.LIST
    IconButton({ actions.setView(if (list) ViewMode.GRID else ViewMode.LIST) }) {
        IconSwap(if (list) Icons.Rounded.GridView else Icons.Rounded.ViewAgenda, if (list) "Show as grid" else "Show as list")
    }
}

private val SortField.label get() = when (this) {
    SortField.NAME -> "Name"
    SortField.DATE -> "Date"
    SortField.SIZE -> "Size"
    SortField.TYPE -> "Kind"
}

fun UserPreferences.fileOrder(): Comparator<DriveFile> {
    val base: Comparator<DriveFile> = when (sortField) {
        SortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        SortField.DATE -> compareBy { it.effectiveDate }
        SortField.SIZE -> compareBy { it.sizeBytes }
        SortField.TYPE -> compareBy<DriveFile> { it.kind }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
    }
    return if (sortDirection == SortDirection.ASC) base else base.reversed()
}

/** Folders have no size or kind to go by, so only a sort by name can turn them round. */
fun UserPreferences.folderOrder(): Comparator<DriveFolder> {
    val base = compareBy<DriveFolder, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
    return if (sortField == SortField.NAME && sortDirection == SortDirection.DESC) base.reversed() else base
}

// Top of the library

@Composable
private fun LibrarySearch(state: LibraryState, startOpen: Boolean, onOpen: (DriveFile, List<DriveFile>) -> Unit, onFolder: (DriveFolder) -> Unit, links: LibraryLinks, show: (Overlay) -> Unit) {
    val bar = rememberSearchBarState()
    val query = rememberTextFieldState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(startOpen) { if (startOpen) bar.animateToExpanded() }
    val expanded = bar.currentValue == SearchBarValue.Expanded
    val field = @Composable {
        SearchBarDefaults.InputField(
            textFieldState = query,
            searchBarState = bar,
            onSearch = {},
            placeholder = { Text("Search in TeleDrive") },
            leadingIcon = {
                if (expanded) IconButton({ scope.launch { bar.animateToCollapsed() } }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close search") }
                else IconButton(links.menu) { Icon(Icons.Rounded.Menu, "Menu") }
            },
            trailingIcon = if (query.text.isEmpty()) null else { { IconButton({ query.edit { replace(0, length, "") } }) { Icon(Icons.Rounded.Close, "Clear") } } },
        )
    }
    AppBarWithSearch(
        state = bar,
        inputField = field,
        actions = {
            AccountButton(state.initials, links.settings)
        },
        colors = SearchBarDefaults.appBarWithSearchColors(appBarContainerColor = MaterialTheme.colorScheme.surfaceContainer, searchBarColors = SearchBarDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)),
    )
    ExpandedFullScreenSearchBar(state = bar, inputField = field) {
        SearchResults(query.text.toString(), state.drive, onOpen, onFolder, show)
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

enum class SearchTime(val label: String) {
    TODAY("Today"), WEEK("Last 7 days"), MONTH("Last 30 days"), YEAR("This year"), LAST_YEAR("Last year");

    fun range(now: java.time.ZonedDateTime = java.time.ZonedDateTime.now()): LongRange {
        val day = now.toLocalDate()
        fun start(at: java.time.LocalDate) = at.atStartOfDay(now.zone).toInstant().toEpochMilli()
        return when (this) {
            TODAY -> start(day)..Long.MAX_VALUE
            WEEK -> start(day.minusDays(6))..Long.MAX_VALUE
            MONTH -> start(day.minusDays(29))..Long.MAX_VALUE
            YEAR -> start(day.withDayOfYear(1))..Long.MAX_VALUE
            LAST_YEAR -> start(day.withDayOfYear(1).minusYears(1)) until start(day.withDayOfYear(1))
        }
    }
}

/** Files whose text holds every one of the words. */
val LocalContentSearch = staticCompositionLocalOf<suspend (List<String>) -> Set<String>> { { emptySet() } }

/** What someone typed, split into the time they mean, if any, and the words left over. */
class SearchQuery(val words: List<String>, val dates: Pair<Long, Long>?) {
    companion object {
        fun of(text: String): SearchQuery {
            val all = text.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
            // The longest run that reads as a date wins, so "dec 2025" isn't taken for all of 2025.
            for (length in minOf(2, all.size) downTo 1) for (start in 0..all.size - length) {
                val dates = Formatters.parseDateRange(all.subList(start, start + length).joinToString(" ")) ?: continue
                return SearchQuery(all.subList(0, start) + all.subList(start + length, all.size), dates)
            }
            return SearchQuery(all, null)
        }
    }
}

/**
 * Every word has to appear in the name, or in the document itself for files in [inside]. Words that
 * read as a date narrow the results to that time, unless the name holds them as they are.
 */
fun search(drive: DriveSnapshot, text: String, kind: FileKind?, inside: Set<String> = emptySet(), scope: DriveFolder? = null, narrowed: Boolean = false, only: (DriveFile) -> Boolean = { true }): Pair<List<DriveFolder>, List<DriveFile>> {
    val words = text.fold().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val branch = scope?.let { drive.branch(it.id) }
    // A folder in Private space is searched from inside it, and nowhere else.
    val open = scope != null && drive.isPrivate(scope.id)
    val allFiles = if (branch == null) drive.visibleFiles else (if (open) drive.files.filter { it.trashedAt == null } else drive.visibleFiles).filter { it.folderId in branch }
    val allFolders = if (branch == null) drive.visibleFolders else (if (open) drive.folders.filter { it.trashedAt == null } else drive.visibleFolders).filter { it.parentId in branch }
    if (words.isEmpty() && kind == null && !narrowed) return emptyList<DriveFolder>() to emptyList()
    val query = SearchQuery.of(text)
    fun holds(name: String, wanted: List<String>) = name.fold().let { plain -> wanted.all { it.fold() in plain } }
    val folders = if (kind == null && !narrowed && words.isNotEmpty()) allFolders.filter { holds(it.name, words) } else emptyList()
    val files = allFiles.filter { file ->
        only(file) && (kind == null || file.kind == kind) && (
            holds(file.name, words) ||
                (query.dates == null || file.effectiveDate in query.dates.first..query.dates.second) && (file.id in inside || query.dates != null && holds(file.name, query.words))
            )
    }
    return folders to files.sortedByDescending { it.effectiveDate }
}

@Composable
private fun PullRefresh(state: LibraryState, actions: DriveActions, content: @Composable () -> Unit) {
    val pull = rememberPullToRefreshState()
    var asked by remember { mutableStateOf(false) }
    if (!state.status.syncing) asked = false
    PullToRefreshBox(
        isRefreshing = asked, onRefresh = { asked = true; actions.refresh() }, state = pull,
        indicator = { PullToRefreshDefaults.LoadingIndicator(pull, asked, Modifier.align(Alignment.TopCenter)) },
    ) { content() }
}

@Composable
private fun StatusStrip(state: LibraryState, onRetry: () -> Unit) {
    val error = state.status.error
    val notice = when {
        error != null -> Triple("Couldn't read your drive", error, NoticeTone.Error)
        state.connection == ConnectionStatus.OFFLINE -> Triple("You're offline", "Changes you make will be sent later.", NoticeTone.Info)
        state.lowSpace -> Triple("This phone is nearly full", "Free up space, in the menu, removes photos that are safe in Telegram.", NoticeTone.Warning)
        else -> null
    }
    Appear(notice) { (title, text, tone) ->
        NoticeCard(
            Icons.Rounded.CloudOff, title, text, Modifier.padding(vertical = 8.dp), tone,
            action = if (tone == NoticeTone.Error) "Retry" to onRetry else null,
        )
    }
    UpdateCard(LocalUpdater.current ?: return, LocalUpdater.current!!.state.collectAsState().value, Modifier.padding(vertical = 8.dp))
}
@Composable
private fun FilterRow(drive: DriveSnapshot, current: LibraryFilter?, onPick: (LibraryFilter) -> Unit) {
    val kinds = remember(drive) { drive.visibleFiles.groupingBy { it.kind }.eachCount().entries.sortedByDescending { it.value }.map { it.key } }
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        FilterChip(current == LibraryFilter.Offline, { onPick(LibraryFilter.Offline) }, { Text("Offline") }, leadingIcon = { Icon(Icons.Rounded.DownloadDone, null, Modifier.size(18.dp)) })
        kinds.forEach { kind ->
            val filter = LibraryFilter.Kind(kind)
            FilterChip(current == filter, { onPick(filter) }, { Text(kind.style.label) }, leadingIcon = { Icon(kind.style.icon, null, Modifier.size(18.dp)) })
        }
    }
}

@Composable
fun Loading(messagesRead: Int, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(64.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
        LoadingIndicator(Modifier.size(72.dp).clip(MaterialTheme.shapes.large))
        Text(if (messagesRead > 0) "Reading your drive, $messagesRead items so far" else "Getting your drive ready", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun AccountButton(initials: String, onClick: () -> Unit) = FilledTonalIconButton(onClick, Modifier.semantics { contentDescription = "Account and settings" }) {
    Text(initials, style = MaterialTheme.typography.labelLargeEmphasized)
}
