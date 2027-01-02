package io.aravind9643.teledrive.feature.settings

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
import io.aravind9643.teledrive.ui.components.ScrollColumn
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

class SettingsActions(
    val back: () -> Unit = {},
    val look: (ThemeSettings) -> Unit = {},
    val privateSpace: () -> Unit = {},
    val health: () -> Unit = {},
    val rebuild: () -> Unit = {},
    val signOut: () -> Unit = {},
    val connection: () -> Unit = {},
    val holdLarge: (Boolean) -> Unit = {},
    val showRecent: (Boolean) -> Unit = {},
    val autoUpdate: (Boolean) -> Unit = {},
    val inPicker: (Boolean) -> Unit = {},
    val saveMemory: (Boolean) -> Unit = {},
    val channel: () -> Unit = {},
    val page: (SettingsPage) -> Unit = {},
    val backup: () -> Unit = {},
    val storage: () -> Unit = {},
    val offline: () -> Unit = {},
    val tour: () -> Unit = {},
)

/** The pages behind the first one, which only says how each is set. */
enum class SettingsPage(val title: String, val icon: ImageVector) {
    LOOK("Appearance", Icons.Rounded.Palette),
    DATA("Data and network", Icons.Rounded.SignalCellularAlt),
    PRIVACY("Privacy and security", Icons.Rounded.Shield),
    DRIVE("Your drive", Icons.Rounded.Cloud),
    UPDATES("Updates", Icons.Rounded.SystemUpdate),
    ABOUT("Help and about", Icons.AutoMirrored.Rounded.HelpOutline),
}

@Composable
fun SettingsScreen(
    user: TelegramUser?, drive: DriveSnapshot, status: DriveStatus, prefs: UserPreferences, waitingEdits: Int, actions: SettingsActions,
    update: UpdateState = UpdateState.Idle, look: ThemeSettings = ThemeSettings(), lockOn: Boolean = false,
) {
    var signingOut by remember { mutableStateOf(false) }
    CorePage("Settings", actions.back) { padding ->
        ScrollColumn(padding) {
            val stored = remember(drive) { "${formatFileSize(drive.files.sumOf { it.sizeBytes })} in ${if (drive.files.size == 1) "1 file" else "${drive.files.size} files"}" }
            if (user != null) Account(user)

            Group(Modifier.padding(top = 16.dp)) {
                Topic("Backup", if (!prefs.backupEnabled) "Off" else if (prefs.isBackupPaused) "Paused" else "On", Icons.Rounded.PhotoCamera, 0, 3, actions.backup)
                Topic("Storage", stored, Icons.Rounded.DonutLarge, 1, 3, actions.storage)
                Topic("Offline copies", drive.offlineFiles.size.let { if (it == 0) "Nothing kept on this phone" else if (it == 1) "1 file on this phone" else "$it files on this phone" }, Icons.Rounded.DownloadDone, 2, 3, actions.offline)
            }
            Group(Modifier.padding(top = 16.dp)) {
                SettingsPage.entries.forEachIndexed { index, page -> Topic(page.title, page.summary(status, prefs, update, look, lockOn), page.icon, index, SettingsPage.entries.size) { actions.page(page) } }
            }
            Group(Modifier.padding(top = 16.dp)) {
                Topic("Sign out", "Your files stay in Telegram", Icons.AutoMirrored.Rounded.Logout, 0, 1) { signingOut = true }
            }
            Text("TeleDrive ${BuildConfig.VERSION_NAME}", Modifier.fillMaxWidth().padding(24.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
    if (signingOut) ConfirmDialog(
        "Sign out?",
        (if (waitingEdits > 0) "$waitingEdits changes haven't reached Telegram and will be lost. " else "") +
            "Offline copies and unfinished transfers are removed from this phone. Your files stay in Telegram.",
        "Sign out", { signingOut = false }, icon = Icons.AutoMirrored.Rounded.Logout, destructive = true, onConfirm = actions.signOut,
    )
}

/** How a page is set, so most questions are answered without opening it. */
private fun SettingsPage.summary(status: DriveStatus, prefs: UserPreferences, update: UpdateState, look: ThemeSettings, lockOn: Boolean): String = when (this) {
    SettingsPage.LOOK -> (if (look.mode == ThemeMode.SYSTEM) "Theme follows your phone" else "${look.mode.label} theme") + if (look.dynamicColor && Build.VERSION.SDK_INT >= 31) ", wallpaper colours" else ""
    SettingsPage.DATA -> if (prefs.holdLargeOnMobile) "Large files wait for Wi-Fi" else "Large files use mobile data too"
    SettingsPage.PRIVACY -> if (lockOn) "App lock is on" else "App lock is off"
    SettingsPage.DRIVE -> if (status.syncing) "Reading, ${status.messagesRead} items so far" else "Channel, health and sync"
    SettingsPage.UPDATES -> update.summary
    SettingsPage.ABOUT -> "How it works, problems and licences"
}

@Composable
private fun Topic(title: String, now: String, icon: ImageVector, index: Int, count: Int, onClick: () -> Unit) = ActionRow(null, title, index, count, subtitle = now, leading = { IconTile(icon) }, onClick = onClick)

private val UpdateState.summary: String
    get() = when (this) {
        UpdateState.Idle -> "You have ${BuildConfig.VERSION_NAME}"
        UpdateState.Checking -> "Checking"
        UpdateState.UpToDate -> "${BuildConfig.VERSION_NAME} is the latest version"
        is UpdateState.Available -> "${update.version} is out"
        is UpdateState.Downloading -> "Downloading ${update.version}"
        is UpdateState.Installing -> "Installing ${update.version}"
        is UpdateState.Failed -> message
    }

@Composable
private fun Account(user: TelegramUser) = Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surface) {
    Row(Modifier.padding(20.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        Avatar(user.initials, 64.dp)
        Column {
            Text(user.name, style = MaterialTheme.typography.titleLargeEmphasized)
            user.detail?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
