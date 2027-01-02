package io.aravind9643.teledrive.feature.waiting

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
import io.aravind9643.teledrive.ui.components.Overlay
import io.aravind9643.teledrive.ui.components.ScrollColumn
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
fun WaitingScreen(edits: List<PendingEditEntity>, drive: DriveSnapshot, onBack: () -> Unit) = CorePage("Waiting changes", onBack) { padding ->
    ScrollColumn(padding) {
        if (edits.isEmpty()) EmptyState(Icons.Rounded.CloudDone, "All caught up", "Every change you made is in Telegram.", fill = false)
        else {
            Text("Saved on this phone and sent in order as soon as Telegram can be reached.", Modifier.padding(bottom = 16.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val shown = edits.take(100)
            Group { shown.forEachIndexed { index, edit -> InfoRow(if (drive.file(edit.targetId)?.let(drive::isPrivate) == true || drive.isPrivate(edit.targetId)) "Something in Private space" else edit.targetName, index, shown.size, subtitle = edit.describe(drive), leading = { Icon(Icons.Rounded.Info, null) }) } }
        }
    }
}

private fun PendingEditEntity.describe(drive: DriveSnapshot): String = when (EditAction.entries.firstOrNull { it.name == action }) {
    EditAction.RENAME -> "Rename to $payload"
    EditAction.MOVE -> "Move to ${drive.folder(payload)?.name ?: "My drive"}"
    EditAction.STAR -> "Add star"
    EditAction.UNSTAR -> "Remove star"
    EditAction.TRASH -> "Move to trash"
    EditAction.RESTORE -> "Restore from trash"
    EditAction.SET_ALBUMS -> "Change albums"
    EditAction.SET_PRIVATE -> if (payload == "1") "Move to Private space" else "Take out of Private space"
    EditAction.SET_NO_PHOTOS -> if (payload == "1") "Hide from Photos" else "Show in Photos"
    EditAction.SET_ROLE -> "Use for backup"
    EditAction.REPLACE -> "Make way for a newer version"
    EditAction.CREATE -> "Create"
    null -> action
}
