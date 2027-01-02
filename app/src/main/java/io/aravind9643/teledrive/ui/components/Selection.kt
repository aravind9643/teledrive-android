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
