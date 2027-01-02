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
import io.aravind9643.teledrive.ui.components.ScrollColumn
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

@Composable
fun FreeUpScreen(removable: Load<List<LocalMedia>>, supported: Boolean, onBack: () -> Unit, onRetry: () -> Unit, onRemove: (List<LocalMedia>) -> Unit) =
    CorePage("Free up space", onBack) { padding ->
        ScrollColumn(padding) {
            when {
                !supported -> EmptyState(Icons.Rounded.CleaningServices, "Needs Android 11 or newer", "On this version, delete photos you no longer need in your gallery app.", fill = false)
                removable is Load.Busy -> Column(Modifier.fillMaxWidth().padding(48.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
                    LoadingIndicator(Modifier.size(72.dp))
                    Text("Checking each photo with Telegram", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                removable is Load.Failed -> EmptyState(Icons.Rounded.CleaningServices, "Couldn't check", "${removable.reason} Nothing was removed.", action = "Try again", onAction = onRetry, fill = false)
                removable is Load.Ready && removable.value.isEmpty() ->
                    EmptyState(Icons.Rounded.Verified, "Nothing to remove", "Photos show up here once Telegram confirms it has them.", fill = false)
                removable is Load.Ready -> {
                    var keepDays by rememberSaveable { mutableIntStateOf(30) }
                    val cutoff = System.currentTimeMillis() - keepDays * 86_400_000L
                    val old = removable.value.filter { keepDays == 0 || it.takenAt < cutoff }
                    Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
                        listOf(30 to "Keep last 30 days", 90 to "90 days", 0 to "None").forEach { (days, label) -> FilterChip(keepDays == days, { keepDays = days }, { Text(label) }) }
                    }
                    if (old.isEmpty()) return@ScrollColumn EmptyState(Icons.Rounded.Verified, "Nothing older than that", "${removable.value.size} newer photos are safely in Telegram too.", fill = false)
                    val batch = old.sortedBy { it.takenAt }.take(500) // Android's dialog gets unreliable beyond this.
                    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                        ShapeIcon(Icons.Rounded.CleaningServices, MaterialShapes.Cookie12Sided, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, size = 128.dp)
                        Text(formatFileSize(batch.sumOf { it.sizeBytes }), style = MaterialTheme.typography.displayMediumEmphasized)
                        Text("in ${batch.size} photos and videos, all confirmed in Telegram just now", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                    FlowRow(Modifier.fillMaxWidth().padding(bottom = 16.dp), Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally), Arrangement.spacedBy(4.dp)) {
                        batch.take(12).forEach { AsyncImage(it.uri, it.name, Modifier.size(80.dp).clip(MaterialTheme.shapes.medium), contentScale = ContentScale.Crop) }
                    }
                    Button({ onRemove(batch) }, Modifier.fillMaxWidth()) { Text("Remove from this phone") }
                    Text(
                        "Android asks once more before anything goes. The copies in Telegram stay." +
                            if (batch.size < old.size) " There are ${old.size - batch.size} more to do after these." else "",
                        Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
