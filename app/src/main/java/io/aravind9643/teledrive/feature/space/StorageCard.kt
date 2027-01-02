package io.aravind9643.teledrive.feature.space

import io.aravind9643.teledrive.BuildConfig
import io.aravind9643.teledrive.app.Avatar
import io.aravind9643.teledrive.app.detail
import io.aravind9643.teledrive.data.prefs.UserPreferences
import io.aravind9643.teledrive.data.remote.telegram.TelegramUser
import io.aravind9643.teledrive.data.repository.drive.DriveSnapshot
import io.aravind9643.teledrive.data.repository.drive.DriveStatus
import io.aravind9643.teledrive.ui.components.Group
import io.aravind9643.teledrive.ui.components.Gutter
import io.aravind9643.teledrive.ui.components.Mark
import io.aravind9643.teledrive.ui.components.RowIcon
import io.aravind9643.teledrive.ui.components.SectionTitle
import io.aravind9643.teledrive.ui.components.grow
import io.aravind9643.teledrive.ui.theme.style
import io.aravind9643.teledrive.util.Formatters
import io.aravind9643.core.ui.intro.TutorialRow
import io.aravind9643.core.lock.AppLock
import io.aravind9643.core.lock.LockRow
import androidx.compose.runtime.collectAsState
import io.aravind9643.core.ui.components.ConfirmDialog
import io.aravind9643.core.ui.components.CorePage
import io.aravind9643.core.ui.components.SettingsGroup
import io.aravind9643.core.format.formatFileSize
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.border
import androidx.compose.material3.Icon
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.SystemUpdate
import io.aravind9643.core.update.AppUpdater
import io.aravind9643.core.update.UpdateRow
import io.aravind9643.core.update.UpdateState
import io.aravind9643.core.ui.components.ActionRow
import io.aravind9643.core.ui.components.AppearanceSection
import io.aravind9643.core.ui.components.IconTile
import io.aravind9643.core.ui.components.SectionLabel
import io.aravind9643.core.ui.components.SwitchRow
import io.aravind9643.core.ui.theme.ThemeMode
import io.aravind9643.core.ui.theme.ThemeSettings
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.History
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp

@Composable
fun StorageCard(drive: DriveSnapshot) {
    val total = drive.files.sumOf { it.sizeBytes }
    val kinds = remember(drive) {
        drive.files.groupBy { it.kind }.map { (kind, files) -> kind to files.sumOf { it.sizeBytes } }.filter { it.second > 0 }.sortedByDescending { it.second }
    }
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(16.dp)) {
            Column {
                Text(formatFileSize(total), style = MaterialTheme.typography.displaySmallEmphasized)
                Text("${drive.files.size} files, trash included", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (kinds.isNotEmpty()) {
                val wide = grow(1f)
                Row(Modifier.fillMaxWidth().height(20.dp).graphicsLayer { scaleX = wide(); transformOrigin = TransformOrigin(0f, 0.5f) }, Arrangement.spacedBy(3.dp)) {
                    // Slivers get a minimum width, so a kind in the legend can also be found in the bar.
                    kinds.forEach { (kind, bytes) -> Box(Modifier.weight((bytes.toFloat() / total).coerceAtLeast(0.02f)).fillMaxHeight().clip(CircleShape).background(kind.style.content)) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    kinds.forEach { (kind, bytes) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(14.dp).clip(kind.style.polygon.toShape()).background(kind.style.content))
                            Text("${kind.style.label} ${formatFileSize(bytes)}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
