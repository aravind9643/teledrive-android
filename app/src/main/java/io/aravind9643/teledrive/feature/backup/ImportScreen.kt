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

class ImportActions(
    val pick: () -> Unit = {}, val start: () -> Unit = {}, val pause: () -> Unit = {},
    val remove: (ImportPartEntity) -> Unit = {}, val delete: (ImportPartEntity) -> Unit = {},
)

@Composable
fun ImportScreen(status: ImportStatus, parts: List<ImportPartEntity>, onBack: () -> Unit, actions: ImportActions) = CorePage("Google Photos", onBack, subtitle = "Import from a Takeout archive") { padding ->
    ScrollColumn(padding) {
        if (parts.isEmpty()) Group(Modifier.padding(top = 8.dp)) {
            listOf(
                "Ask Google for your photos" to "On takeout.google.com choose Google Photos only, and the .zip format.",
                "Download it to this phone" to "Google mails you a link. All parts at once or one after another, both work.",
                "Pick the .zip files here" to "Dates, stars and albums come along. Photos already in your drive aren't sent twice.",
            ).forEachIndexed { index, (title, body) ->
                InfoRow(title, index, 3, subtitle = body, leading = { Text("${index + 1}", style = MaterialTheme.typography.headlineSmallEmphasized, color = MaterialTheme.colorScheme.primary) })
            }
        }
        if (status.running || status.message != null) Surface(Modifier.fillMaxWidth().padding(top = 16.dp), MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.primaryContainer) {
            Row(Modifier.padding(20.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                if (status.running) LoadingIndicator(Modifier.size(40.dp), color = MaterialTheme.colorScheme.onPrimaryContainer) else RowIcon(Icons.Rounded.PhotoLibrary)
                Text(status.message ?: "${status.found} found so far, ${status.alreadyThere} already in your drive", style = MaterialTheme.typography.bodyLarge)
            }
        }
        if (parts.isNotEmpty()) {
            SettingsGroup("Archives") {
                parts.forEachIndexed { index, part ->
                    val text = when (part.state) {
                        "DONE" -> "Done. You can delete the zip once its uploads have finished"
                        "FAILED" -> part.message ?: "Couldn't be read"
                        else -> "${formatFileSize(part.sizeBytes)}, ${if (status.running) "in line" else "waiting"}"
                    }
                    InfoRow(part.name, index, parts.size, subtitle = text, leading = { RowIcon(if (part.state == "DONE") Icons.Rounded.Verified else if (part.state == "FAILED") Icons.Rounded.ErrorOutline else Icons.Rounded.FolderZip) }, trailing = {
                            if (part.state == "DONE") TextButton({ actions.delete(part) }) { Text("Delete zip") }
                            else if (!status.running) IconButton({ actions.remove(part) }) { Icon(Icons.Rounded.Close, "Take ${part.name} off the list") }
                        })
                }
            }
        }
        if (status.running) {
            Text("You can leave the app. The import carries on from the same part after a restart.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilledTonalButton(actions.pause, Modifier.fillMaxWidth()) { Text("Pause") }
        } else {
            if (parts.any { it.state != "DONE" }) Button(actions.start, Modifier.fillMaxWidth().padding(top = 16.dp)) { Text("Carry on") }
            FilledTonalButton(actions.pick, Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Icon(Icons.Rounded.MoveToInbox, null, Modifier.padding(end = 8.dp))
                Text(if (parts.isEmpty()) "Pick the archives" else "Add more archives")
            }
        }
    }
}
