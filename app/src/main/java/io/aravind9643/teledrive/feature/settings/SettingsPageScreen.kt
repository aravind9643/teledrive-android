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
