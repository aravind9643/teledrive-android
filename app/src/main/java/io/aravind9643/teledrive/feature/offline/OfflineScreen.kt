package io.aravind9643.teledrive.feature.offline

import io.aravind9643.teledrive.data.local.phone.OfflineKeeper
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.repository.drive.DriveSnapshot
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.teledrive.ui.components.FileLead
import io.aravind9643.teledrive.ui.components.FolderBadge
import io.aravind9643.teledrive.ui.components.Group
import io.aravind9643.teledrive.ui.components.RowIcon
import io.aravind9643.teledrive.ui.components.ScrollColumn
import io.aravind9643.teledrive.ui.components.SectionTitle
import io.aravind9643.teledrive.util.Formatters
import io.aravind9643.core.ui.components.CorePage
import io.aravind9643.core.ui.components.EmptyState
import io.aravind9643.core.ui.components.InfoRow
import io.aravind9643.core.ui.components.SettingsGroup
import io.aravind9643.core.format.formatFileSize
import io.aravind9643.core.ui.components.SwitchRow
import io.aravind9643.core.ui.components.SectionLabel
import io.aravind9643.core.ui.components.ConfirmDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Everything kept on this phone to open without a connection. */
@Composable
fun OfflineScreen(drive: DriveSnapshot, held: Set<String>, onWifi: Boolean, actions: DriveActions, onBack: () -> Unit, onWifiChange: (Boolean) -> Unit) {
    var removing by remember { mutableStateOf(false) }
    val files = drive.offlineFiles.sortedByDescending { it.sizeBytes }
    val folders = drive.visibleFolders.filter { it.id in held }
    val everything = OfflineKeeper.EVERYTHING in held
    fun count(number: Int) = if (number == 1) "1 file" else "$number files"
    fun size(files: List<DriveFile>) = formatFileSize(files.sumOf { it.sizeBytes })
    CorePage("Offline copies", onBack, subtitle = if (files.isEmpty()) null else "${count(files.size)}, ${size(files)}") { padding ->
        ScrollColumn(padding) {
            Group(Modifier.padding(top = 8.dp)) {
                SwitchRow(Icons.Rounded.Wifi, "Only over Wi-Fi", onWifi, 0, 2, subtitle = "Offline copies wait for it, new files in kept folders too", onChange = onWifiChange)
                SwitchRow(Icons.Rounded.DownloadForOffline, "Keep the whole drive", everything, 1, 2, subtitle = "${count(drive.visibleFiles.size)}, ${size(drive.visibleFiles)}. New ones follow by themselves", onChange = actions::keepEverything)
            }
            if (folders.isNotEmpty()) {
                SettingsGroup("Folders") {
                    folders.forEachIndexed { index, folder ->
                        val inside = drive.branch(folder.id).flatMap { drive.filesIn(it) }
                        InfoRow(folder.name, index, folders.size, subtitle = "${inside.count { it.isOffline }} of ${count(inside.size)} here, ${size(inside)}", leading = { FolderBadge() }, trailing = { IconButton({ actions.setHeldOffline(folder, false) }) { Icon(Icons.Rounded.RemoveCircleOutline, "Stop keeping ${folder.name}") } })
                    }
                }
            }
            if (files.isEmpty() && folders.isEmpty()) EmptyState(Icons.Rounded.DownloadForOffline, "Nothing kept offline", "Open the menu of any file or folder and choose Keep offline.", fill = false)
            else {
                SettingsGroup("Files") {
                    val shown = files.take(50)
                    shown.forEachIndexed { index, file ->
                        InfoRow(file.name, index, shown.size, subtitle = formatFileSize(file.sizeBytes), leading = { FileLead(file) }, trailing = { IconButton({ actions.removeOffline(listOf(file)) }) { Icon(Icons.Rounded.RemoveCircleOutline, "Remove the offline copy of ${file.name}") } })
                    }
                }
                Column(Modifier.padding(vertical = 16.dp)) {
                    if (files.size > 50) Text("The 50 largest are listed.", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilledTonalButton({ removing = true }, Modifier.fillMaxWidth()) { Text("Remove all") }
                }
            }
        }
    }
    if (removing) ConfirmDialog("Remove every offline copy?", "They leave this phone only. The files stay in your drive.", "Remove all", { removing = false }, actions::removeAllOffline)
}
