package io.aravind9643.teledrive.ui.components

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

internal fun LazyGridScope.folderItems(folders: List<DriveFolder>, drive: DriveSnapshot, list: Boolean, selection: Selection?, onOpen: (DriveFolder) -> Unit, after: Int = 0, onMenu: (DriveFolder) -> Unit) =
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

internal val SortField.label get() = when (this) {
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
