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
import io.aravind9643.teledrive.feature.search.SearchPage
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.teledrive.ui.components.Count
import io.aravind9643.teledrive.ui.components.FileLead
import io.aravind9643.teledrive.ui.components.Group
import io.aravind9643.teledrive.ui.components.Gutter
import io.aravind9643.teledrive.ui.components.LocalOnPhone
import io.aravind9643.teledrive.ui.components.LocalUpdater
import io.aravind9643.teledrive.ui.components.Mark
import io.aravind9643.teledrive.ui.components.Overlay
import io.aravind9643.teledrive.ui.components.SectionTitle
import io.aravind9643.teledrive.ui.components.Selection
import io.aravind9643.teledrive.ui.components.SelectionToolbar
import io.aravind9643.teledrive.ui.components.Thumbnail
import io.aravind9643.teledrive.ui.components.Tick
import io.aravind9643.teledrive.ui.components.Turn
import io.aravind9643.teledrive.ui.components.driveItems
import io.aravind9643.teledrive.ui.components.fileOrder
import io.aravind9643.teledrive.ui.components.folderOrder
import io.aravind9643.teledrive.ui.components.full
import io.aravind9643.teledrive.ui.components.grow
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

/** Scrolls to a file and leaves it tinted, so it's easy to spot among the rest. */
@Composable
internal fun PointOut(grid: LazyGridState, id: String?, folders: Int, files: List<DriveFile>, lead: Int) = LaunchedEffect(id) {
    val at = files.indexOfFirst { it.id == id }
    if (id != null && at >= 0) grid.animateScrollToItem(lead + 1 + folders + at)
}

@Composable
internal fun ForwardedCard(all: List<DriveFile>, actions: DriveActions, show: (Overlay) -> Unit) = Column {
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
