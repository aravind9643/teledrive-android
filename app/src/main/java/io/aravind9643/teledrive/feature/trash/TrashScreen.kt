package io.aravind9643.teledrive.feature.trash

import io.aravind9643.teledrive.app.Load
import io.aravind9643.teledrive.data.local.PendingEditEntity
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.model.DriveHealth
import io.aravind9643.teledrive.data.model.EditAction
import io.aravind9643.teledrive.data.prefs.UserPreferences
import io.aravind9643.teledrive.data.repository.drive.DriveRepository
import io.aravind9643.teledrive.data.repository.drive.DriveSnapshot
import io.aravind9643.teledrive.data.repository.drive.PreviewMaker
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.teledrive.ui.components.Group
import io.aravind9643.teledrive.ui.components.Gutter
import io.aravind9643.teledrive.ui.components.ItemGrid
import io.aravind9643.teledrive.ui.components.Overlay
import io.aravind9643.teledrive.ui.components.Selection
import io.aravind9643.teledrive.ui.components.SelectionToolbar
import io.aravind9643.teledrive.ui.components.driveItems
import io.aravind9643.teledrive.ui.components.fileOrder
import io.aravind9643.teledrive.ui.components.full
import io.aravind9643.teledrive.ui.components.rememberSelection
import io.aravind9643.teledrive.util.Formatters
import io.aravind9643.core.ui.components.CorePage
import io.aravind9643.core.ui.components.EmptyState
import io.aravind9643.core.ui.components.InfoRow
import io.aravind9643.core.ui.components.ActionRow
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material.icons.rounded.Close
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun TrashScreen(drive: DriveSnapshot, leaving: Set<String>, prefs: UserPreferences, actions: DriveActions, onBack: () -> Unit, show: (Overlay) -> Unit, withPrivate: Boolean = false) {
    fun secret(folder: DriveFolder) = folder.isPrivate || drive.isPrivate(folder.parentId)
    val files = drive.trashedFiles.filter { it.id !in leaving && (withPrivate || !drive.isPrivate(it)) }
    val folders = drive.trashedFolders.filter { it.id !in leaving && (withPrivate || !secret(it)) }
    val kept = if (withPrivate) 0 else drive.trashedFiles.count(drive::isPrivate) + drive.trashedFolders.count(::secret)
    // Nothing here opens, so a tap brings up the same menu as the dots.
    val selection = rememberSelection()
    Box(Modifier.fillMaxSize()) {
    CorePage(
        "Trash", onBack, subtitle = "Deleted for good after ${DriveRepository.TRASH_DAYS} days",
        actions = { if (files.isNotEmpty() || folders.isNotEmpty()) TextButton({ show(Overlay.DeleteForever(files, folders)) }) { Text("Empty") } },
    ) { padding ->
        ItemGrid(padding) {
            driveItems("Files", folders, files, drive, prefs, selection, actions, { show(Overlay.FolderMenu(it)) }, { show(Overlay.FileMenu(it)) }, show)
            if (files.isEmpty() && folders.isEmpty()) full("empty") { EmptyState(Icons.Rounded.Delete, "Trash is empty", "Things you delete wait here in case you change your mind.", fill = false) }
            if (kept > 0) full("kept") { Text("$kept more from Private space. Open its trash from there to see them.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
        TrashToolbar(selection, files.filter { it.id in selection.ids }, folders.filter { it.id in selection.ids }, actions, show)
    }
}

/** Things in the trash can only go back or go for good. */
@Composable
private fun TrashToolbar(selection: Selection, files: List<DriveFile>, folders: List<DriveFolder>, actions: DriveActions, show: (Overlay) -> Unit) {
    BackHandler(!selection.isEmpty) { selection.clear() }
    if (files.isEmpty() && folders.isEmpty()) return
    Box(Modifier.fillMaxSize().padding(bottom = 24.dp), Alignment.BottomCenter) {
        HorizontalFloatingToolbar(true, colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors()) {
            IconButton(selection::clear) { Icon(Icons.Rounded.Close, "Stop selecting") }
            Text("${files.size + folders.size}", Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.titleMediumEmphasized)
            TextButton({ actions.restoreAll(files, folders); selection.clear() }) { Text("Restore", color = MaterialTheme.colorScheme.onPrimaryContainer) }
            TextButton({ show(Overlay.DeleteForever(files, folders)); selection.clear() }) { Text("Delete forever", color = MaterialTheme.colorScheme.onPrimaryContainer) }
        }
    }
}
