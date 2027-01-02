package io.aravind9643.teledrive.feature.space

import io.aravind9643.teledrive.app.Load
import io.aravind9643.teledrive.data.local.phone.PhoneUsage
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.repository.drive.DriveSnapshot
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.teledrive.ui.components.FileLead
import io.aravind9643.teledrive.ui.components.FolderBadge
import io.aravind9643.teledrive.ui.components.Group
import io.aravind9643.teledrive.ui.components.Overlay
import io.aravind9643.teledrive.ui.components.RowIcon
import io.aravind9643.teledrive.ui.components.ScrollColumn
import io.aravind9643.teledrive.ui.components.SectionTitle
import io.aravind9643.teledrive.ui.components.grow
import io.aravind9643.teledrive.util.Formatters
import io.aravind9643.core.ui.components.CorePage
import io.aravind9643.core.ui.components.SettingsGroup
import io.aravind9643.core.format.formatFileSize
import io.aravind9643.core.ui.components.ActionRow
import io.aravind9643.core.ui.components.SectionLabel
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Files with the same size and the same name, "(2)" aside, oldest first in each group. */
fun duplicates(files: List<DriveFile>): List<List<DriveFile>> = files.filter { it.sizeBytes > 0 }
    .groupBy { it.sizeBytes to it.name.replace(Regex(" ?\\(\\d+\\)(?=\\.[^.]*$|$)"), "").lowercase() }
    .values.filter { it.size > 1 }.map { group -> group.sortedBy { it.addedAt } }
    .sortedByDescending { it.first().sizeBytes * (it.size - 1) }

@Composable
fun SpaceScreen(
    drive: DriveSnapshot, usage: Load<PhoneUsage>, actions: DriveActions, onBack: () -> Unit, onClear: () -> Unit,
    onFolder: (DriveFolder) -> Unit, show: (Overlay) -> Unit, onClearPreviews: () -> Unit = {}, onOffline: () -> Unit = {},
) = CorePage("Storage", onBack) { padding ->
    val biggest = remember(drive) { drive.visibleFiles.sortedByDescending { it.sizeBytes }.take(8) }
    val copies = remember(drive) { duplicates(drive.visibleFiles) }
    val folders = remember(drive) {
        drive.visibleFolders.filter { it.parentId == null }.map { folder ->
            val branch = drive.branch(folder.id)
            folder to drive.visibleFiles.filter { it.folderId in branch }.sumOf { it.sizeBytes }
        }.filter { it.second > 0 }.sortedByDescending { it.second }.take(8)
    }
    ScrollColumn(padding) {
        SectionLabel("In Telegram")
            StorageCard(drive)
            SectionLabel("On this phone")
        when (usage) {
            Load.Busy -> LoadingIndicator(Modifier.padding(24.dp).size(56.dp))
            is Load.Failed -> Text(usage.reason, color = MaterialTheme.colorScheme.error)
            is Load.Ready -> {
                val it = usage.value
                Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.secondaryContainer) {
                    Column(Modifier.padding(20.dp), Arrangement.spacedBy(12.dp)) {
                        Text(formatFileSize(it.total), style = MaterialTheme.typography.displaySmallEmphasized)
                        listOf(
                            "Files you opened" to it.opened, "Kept offline" to it.offline, "Previews" to it.pictures,
                            "Your drive's index" to it.index, "Telegram's own data" to it.telegram,
                        ).forEach { (label, bytes) -> Text("$label: ${formatFileSize(bytes)}", style = MaterialTheme.typography.bodyLarge) }
                        Button(onClear, enabled = it.opened > 0) { Text("Clear opened files") }
                        androidx.compose.foundation.layout.FlowRow {
                            TextButton(onClearPreviews) { Text("Clear previews") }
                            TextButton(onOffline) { Text("Offline copies") }
                        }
                    }
                }
                Text("Opened files are also trimmed every day. Offline copies stay until you remove them.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (copies.isNotEmpty()) {
            val extra = copies.flatMap { it.drop(1) }
            SectionTitle("Look the same") { FilledTonalButton({ actions.trash(extra) }) { Text("Trash ${extra.size} copies") } }
            Text("Same name and size. The oldest of each stays, and the trash keeps the rest for 30 days.", Modifier.padding(bottom = 12.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Group {
                val shown = copies.take(20)
                shown.forEachIndexed { index, group ->
                    val places = group.joinToString { f -> drive.folder(f.folderId)?.name ?: "My drive" }
                    ActionRow(Icons.Rounded.FileCopy, group.first().name, index, shown.size, subtitle = "${group.size} times ${formatFileSize(group.first().sizeBytes)}, in $places") { show(Overlay.FileMenu(group.last())) }
                }
            }
        }
        if (biggest.isNotEmpty()) {
            SettingsGroup("Biggest files") { biggest.forEachIndexed { index, file -> ActionRow(null, file.name, index, biggest.size, subtitle = formatFileSize(file.sizeBytes), leading = { FileLead(file) }) { show(Overlay.FileMenu(file)) } } }
        }
        if (folders.isNotEmpty()) {
            SectionLabel("Folders")
            val most = folders.first().second.toFloat()
            Group {
                folders.forEachIndexed { index, (folder, bytes) ->
                    ActionRow(null, folder.name, index, folders.size, subtitle = formatFileSize(bytes), leading = { FolderBadge() }, trailing = { LinearProgressIndicator(grow(bytes / most), Modifier.size(72.dp, 8.dp)) }) { onFolder(folder) }
                }
            }
        }
    }
}
