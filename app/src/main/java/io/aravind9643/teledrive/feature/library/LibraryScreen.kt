package io.aravind9643.teledrive.feature.library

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
import io.aravind9643.teledrive.feature.search.SearchResults
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.teledrive.ui.components.AccountButton
import io.aravind9643.teledrive.ui.components.Count
import io.aravind9643.teledrive.ui.components.FileLead
import io.aravind9643.teledrive.ui.components.Group
import io.aravind9643.teledrive.ui.components.Gutter
import io.aravind9643.teledrive.ui.components.Loading
import io.aravind9643.teledrive.ui.components.LocalOnPhone
import io.aravind9643.teledrive.ui.components.LocalUpdater
import io.aravind9643.teledrive.ui.components.Mark
import io.aravind9643.teledrive.ui.components.Overlay
import io.aravind9643.teledrive.ui.components.SectionTitle
import io.aravind9643.teledrive.ui.components.SelectionToolbar
import io.aravind9643.teledrive.ui.components.Thumbnail
import io.aravind9643.teledrive.ui.components.Tick
import io.aravind9643.teledrive.ui.components.Turn
import io.aravind9643.teledrive.ui.components.driveItems
import io.aravind9643.teledrive.ui.components.fileOrder
import io.aravind9643.teledrive.ui.components.folderOrder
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
