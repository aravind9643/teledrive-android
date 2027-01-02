package io.aravind9643.teledrive.feature.backup

import io.aravind9643.teledrive.app.BackupChange
import io.aravind9643.teledrive.app.Load
import io.aravind9643.teledrive.app.toggleBucket
import io.aravind9643.teledrive.data.local.ImportPartEntity
import io.aravind9643.teledrive.data.local.phone.LocalMedia
import io.aravind9643.teledrive.data.model.LocalMediaFolder
import io.aravind9643.teledrive.data.model.TransferItem
import io.aravind9643.teledrive.data.model.TransferStatus
import io.aravind9643.teledrive.data.prefs.UserPreferences
import io.aravind9643.teledrive.data.repository.backup.ImportStatus
import io.aravind9643.teledrive.data.repository.network.MobileBackup
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.teledrive.ui.components.Group
import io.aravind9643.teledrive.ui.components.Gutter
import io.aravind9643.teledrive.ui.components.RowIcon
import io.aravind9643.teledrive.ui.components.SectionTitle
import io.aravind9643.teledrive.ui.components.ShapeIcon
import io.aravind9643.teledrive.util.Formatters
import io.aravind9643.core.ui.components.CorePage
import io.aravind9643.core.ui.components.EmptyState
import io.aravind9643.core.ui.components.InfoRow
import io.aravind9643.core.ui.components.SettingsGroup
import io.aravind9643.core.format.formatFileSize
import io.aravind9643.core.format.formatRelativeTime
import io.aravind9643.core.ui.components.ActionRow
import io.aravind9643.core.ui.components.SwitchRow
import io.aravind9643.core.ui.components.SectionLabel
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.PhotoSizeSelectSmall
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.MoveToInbox
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

/** What backup still has only on this phone, and why. */
@Composable
fun BackupQueueScreen(transfers: List<TransferItem>, actions: DriveActions, onBack: () -> Unit) = CorePage("Not in Telegram yet", onBack) { padding ->
    val groups = listOf(
        Triple("Waiting", TransferStatus.entries.filter { it == TransferStatus.QUEUED || it == TransferStatus.RUNNING || it == TransferStatus.PAUSED }, "Send now"),
        Triple("Couldn't upload", listOf(TransferStatus.FAILED), "Retry"),
        Triple("Skipped", listOf(TransferStatus.CANCELLED), "Back up"),
    ).map { (title, states, action) -> Triple(title, transfers.filter { it.isBackup && it.status in states }, action) }.filter { it.second.isNotEmpty() }
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(Gutter, padding.calculateTopPadding(), Gutter, padding.calculateBottomPadding() + 32.dp),
        verticalArrangement = Arrangement.spacedBy(androidx.compose.material3.ListItemDefaults.SegmentedGap),
    ) {
        if (groups.isEmpty()) item("empty") { EmptyState(Icons.Rounded.Verified, "All backed up", "Every photo backup knows of is in Telegram.", fill = false) }
        groups.forEach { (title, items, action) ->
            item(title) { SectionLabel("$title, ${items.size}") }
            itemsIndexed(items, key = { _, it -> it.id }) { index, item ->
                InfoRow(item.fileName, index, items.size, subtitle = item.errorMessage ?: formatFileSize(item.totalBytes), leading = { AsyncImage(item.sourceUri, null, Modifier.size(48.dp).clip(MaterialTheme.shapes.medium), contentScale = ContentScale.Crop) }, trailing = {
                        Row {
                            TextButton({ if (item.status == TransferStatus.QUEUED || item.status == TransferStatus.PAUSED) actions.sendNow(item.id) else actions.resume(item.id) }) { Text(action) }
                            if (item.status == TransferStatus.QUEUED) IconButton({ actions.cancel(item.id) }) { Icon(Icons.Rounded.Close, "Skip ${item.fileName}") }
                        }
                    })
            }
        }
    }
}
