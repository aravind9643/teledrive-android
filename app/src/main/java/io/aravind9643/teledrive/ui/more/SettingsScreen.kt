package io.aravind9643.teledrive.ui.more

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
import io.aravind9643.teledrive.ui.components.grow
import io.aravind9643.teledrive.ui.components.Mark
import io.aravind9643.teledrive.ui.detail
import io.aravind9643.teledrive.ui.Avatar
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
import io.aravind9643.teledrive.BuildConfig
import io.aravind9643.teledrive.data.drive.DriveSnapshot
import io.aravind9643.teledrive.data.drive.DriveStatus
import io.aravind9643.teledrive.data.local.UserPreferences
import io.aravind9643.teledrive.data.protocol.Formatters
import io.aravind9643.teledrive.data.telegram.TelegramUser
import io.aravind9643.teledrive.ui.components.Group
import io.aravind9643.teledrive.ui.components.Gutter
import io.aravind9643.teledrive.ui.components.RowIcon
import io.aravind9643.teledrive.ui.components.SectionTitle
import io.aravind9643.teledrive.ui.theme.style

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

/** One subject from the first page of settings. */
@Composable
fun SettingsPageScreen(
    page: SettingsPage, status: DriveStatus, prefs: UserPreferences, actions: SettingsActions,
    update: UpdateState = UpdateState.Idle, look: ThemeSettings = ThemeSettings(), updater: AppUpdater? = null, lock: AppLock? = null,
) {
    var licences by remember { mutableStateOf(false) }
    var how by remember { mutableStateOf(false) }
    val browser = androidx.compose.ui.platform.LocalUriHandler.current
    if (how) HowDialog { how = false }
    if (licences) LicencesDialog { licences = false }
    CorePage(page.title, actions.back) { padding ->
        ScrollColumn(padding) {
            when (page) {
                SettingsPage.LOOK -> {
                    AppearanceSection(look, actions.look)
                    SettingsGroup("Home") {
                SwitchRow(Icons.Rounded.History, "Show opened files on Home", prefs.showRecent, 0, 1, onChange = actions.showRecent)
            }
                }
                SettingsPage.DATA -> {
            Group {
                SwitchRow(Icons.Rounded.SignalCellularAlt, "Hold large files for Wi-Fi", prefs.holdLargeOnMobile, 0, 3, subtitle = "From 200 MB, unless you say go", onChange = actions.holdLarge)
                SwitchRow(Icons.Rounded.Memory, "Save memory", prefs.saveMemory, 1, 3, subtitle = "One transfer at a time. Pictures use less room after the next start", onChange = actions.saveMemory)
                ActionRow(Icons.Rounded.VpnLock, "Connection", 2, 3, subtitle = "Use a proxy where Telegram is blocked", onClick = actions.connection)
            }
                }
                SettingsPage.PRIVACY -> {
            Group {
                val lockOn = lock?.enabled?.collectAsState()?.value ?: false
                val rows = if (lockOn) 4 else 3
                if (lock != null) LockRow(lock, 0, rows)
                androidx.compose.animation.AnimatedVisibility(lockOn) { if (lock != null) AutoLockRow(lock, 1, 4) }
                SwitchRow(Icons.Rounded.AttachFile, "Show the drive in other apps", prefs.showInPicker && !lockOn, rows - 2, rows, subtitle = if (lockOn) "Off while app lock is on" else "Attach drive files from Android's file picker", enabled = !lockOn, onChange = actions.inPicker)
                ActionRow(Icons.Rounded.Lock, "Private space", rows - 1, rows, subtitle = "Files kept out of Home, Photos and search", onClick = actions.privateSpace)
            }
                }
                SettingsPage.DRIVE -> {
            Group {
                ActionRow(Icons.AutoMirrored.Rounded.OpenInNew, "Open channel in Telegram", 0, 3, subtitle = status.anchor?.title?.let { "$it, the private channel that holds your files" } ?: "The private channel that holds your files", onClick = actions.channel)
                ActionRow(Icons.Rounded.HealthAndSafety, "Drive health", 1, 3, subtitle = "Check the channel that holds your files", onClick = actions.health)
                ActionRow(Icons.Rounded.Sync, "Read the drive again", 2, 3, subtitle = if (status.syncing) "Reading, ${status.messagesRead} items so far" else "If something looks missing or out of date", enabled = !status.syncing, onClick = actions.rebuild)
            }
                }
                SettingsPage.UPDATES -> Group {
                    updater?.let { UpdateRow(it, update, BuildConfig.VERSION_NAME, 0, 2) }
                    SwitchRow(Icons.Rounded.EventRepeat, "Check once a day", prefs.autoUpdateCheck, 1, 2, subtitle = "Asks GitHub when you open the app", onChange = actions.autoUpdate)
                }
                SettingsPage.ABOUT -> {
            Group {
                val project = updater?.projectPage ?: "https://github.com/aravind9643/teledrive-android"
                ActionRow(Icons.Rounded.Lightbulb, "How TeleDrive works", 0, 5) { how = true }
                ActionRow(Icons.Rounded.BugReport, "Report a problem", 1, 5, subtitle = "On GitHub") { browser.openUri("$project/issues/new") }
                ActionRow(Icons.Rounded.Code, "Source code", 2, 5, subtitle = "On GitHub") { browser.openUri(project) }
                ActionRow(Icons.Rounded.Info, "Licences", 3, 5, subtitle = "The open source work TeleDrive is built on") { licences = true }
                TutorialRow(4, 5, actions.tour)
            }
                }
            }
        }
    }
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
private fun HowDialog(onClose: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text("How TeleDrive works") },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
            listOf(
                "Your drive is a private channel" to "Each file is a message in a channel only you can see. Delete the channel and the drive goes with it.",
                "Any device can open it" to "Names and folders are kept with the files, so signing in on another phone brings everything back.",
                "Large files travel in parts" to "Anything over 512 MB goes up in parts and is joined again when you open or download it.",
                "Forwarding adds files" to "Forward anything to the channel in Telegram and it turns up in your library.",
                "It's as safe as your account" to "The channel isn't end-to-end encrypted. A two-step password in Telegram protects it best.",
            ).forEach { (title, body) ->
                Column {
                    Text(title, style = MaterialTheme.typography.titleSmallEmphasized)
                    Text(body, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    },
    confirmButton = { TextButton(onClose) { Text("Close") } },
)

@Composable
private fun LicencesDialog(onClose: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text("Licences") },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
            listOf(
                "TDLib by Telegram" to "Boost Software License 1.0",
                "AndroidX, Jetpack Compose, Media3, Room and WorkManager" to "Apache License 2.0",
                "Kotlin, kotlinx.coroutines and kotlinx.serialization" to "Apache License 2.0",
                "Coil" to "Apache License 2.0",
                "ZXing" to "Apache License 2.0",
                "Google ML Kit text recognition and document scanner" to "ML Kit Terms of Service",
            ).forEach { (name, licence) ->
                Column {
                    Text(name, style = MaterialTheme.typography.titleSmallEmphasized)
                    Text(licence, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    },
    confirmButton = { TextButton(onClose) { Text("Close") } },
)

@Composable
fun ScrollColumn(padding: PaddingValues, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 720.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).padding(horizontal = Gutter).padding(bottom = 32.dp),
            content = content,
        )
    }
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

@Composable
private fun AutoLockRow(lock: AppLock, index: Int, count: Int) {
    var open by remember { mutableStateOf(false) }
    var minutes by remember { mutableStateOf((lock.lockAfterMillis / 60_000L).toInt()) }
    val onPick = { value: Int -> minutes = value; lock.lockAfterMillis = value * 60_000L }
    fun label(value: Int) = when (value) { 0 -> "Right away"; 1 -> "After 1 minute"; else -> "After $value minutes" }
    Box {
        ActionRow(Icons.Rounded.Timer, "Lock again", index, count, subtitle = "${label(minutes)} outside the app") { open = true }
        DropdownMenu(open, { open = false }) {
            listOf(0, 1, 5, 15, 30).forEach { DropdownMenuItem({ Text(label(it)) }, { open = false; onPick(it) }) }
        }
    }
}
