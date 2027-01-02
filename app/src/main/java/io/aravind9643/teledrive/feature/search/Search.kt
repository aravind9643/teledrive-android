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
import io.aravind9643.teledrive.ui.components.grow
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
