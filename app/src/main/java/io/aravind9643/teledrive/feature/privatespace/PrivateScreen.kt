package io.aravind9643.teledrive.feature.privatespace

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
fun PrivateScreen(
    drive: DriveSnapshot, prefs: UserPreferences, actions: DriveActions, onBack: () -> Unit,
    onOpen: (DriveFile, List<DriveFile>) -> Unit, onFolder: (DriveFolder) -> Unit, show: (Overlay) -> Unit, onTrash: () -> Unit = {},
) {
    val files = remember(drive, prefs) { drive.privateFiles.sortedWith(prefs.fileOrder()) }
    val selection = rememberSelection()
    Box(Modifier.fillMaxSize()) {
        CorePage("Private space", onBack, subtitle = "Locks when you leave the app", actions = { IconButton(onTrash) { Icon(Icons.Rounded.Delete, "Trash") } }) { padding ->
            ItemGrid(padding) {
                driveItems("Files", drive.privateFolders, files, drive, prefs, selection, actions, onFolder, { onOpen(it, files) }, show)
                if (files.isEmpty() && drive.privateFolders.isEmpty()) full("empty") {
                    EmptyState(Icons.Rounded.Lock, "Nothing private yet", "Open the menu of any file or folder and choose Move to Private space.", fill = false)
                }
                full("note") {
                    Text(
                        "This hides files in TeleDrive. Anyone who can open your Telegram account can still see them in the channel.",
                        Modifier.padding(vertical = 24.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        SelectionToolbar(selection, files, actions, show, drive.privateFolders)
    }
}
