package io.aravind9643.teledrive.feature.intro

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.aravind9643.core.format.countOf
import io.aravind9643.core.ui.components.ActionRow
import io.aravind9643.core.ui.components.InfoRow
import io.aravind9643.core.ui.intro.Intro
import io.aravind9643.core.ui.intro.IntroPage
import io.aravind9643.core.ui.intro.IntroStore
import io.aravind9643.core.ui.notify.canPostNotifications
import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.ui.components.FolderBadge
import io.aravind9643.teledrive.ui.components.KindBadge
import io.aravind9643.teledrive.ui.theme.style
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Whether the tour is on screen: the first time the app opens, and again when Settings asks for it. */
class Tour(private val store: IntroStore) {
    private val mutableShowing = MutableStateFlow(store.shouldShow)
    val showing: StateFlow<Boolean> = mutableShowing.asStateFlow()

    fun finish() {
        store.markSeen()
        mutableShowing.value = false
    }

    fun replay() {
        mutableShowing.value = true
    }
}

/** The first thing TeleDrive shows: how the drive works, then on to signing in with Telegram. */
@Composable
fun IntroScreen(onFinish: () -> Unit) = Intro(
    listOf(
        IntroPage(
            "Your drive lives in Telegram",
            "Files you add go to a private channel in your own Telegram account. Only you can see it, there's no storage limit of ours, and any phone you sign in on finds everything again.",
            Icons.Rounded.Cloud,
        ),
        IntroPage(
            "Folders, like any drive",
            "Each kind of file has its own shape, so you can tell them apart at a glance. Try it: tap a shape to add that file to the folder.",
            visual = { FolderDemo() },
        ),
        IntroPage(
            "Photos back up by themselves",
            "Turn on Backup and new photos and videos go to your drive as you take them. Pick the folders, and whether it waits for Wi-Fi or charging.",
            Icons.Rounded.PhotoCamera,
        ),
        IntroPage(
            "Keep what you need offline",
            "Keep files or whole folders on this phone to open them without a connection. Changes you make offline are sent as soon as Telegram can be reached.",
            Icons.Rounded.DownloadForOffline,
        ),
        IntroPage(
            "Sign in with Telegram",
            "Next you sign in with your phone number, or scan a code from Telegram on another device. TeleDrive makes your private channel, or finds the one you already have.",
            Icons.Rounded.Send,
            content = { NotificationsRow() },
        ),
    ),
    onFinish,
    finishLabel = "Sign in with Telegram",
)

/** A folder that fills as the person taps the shapes of file kinds: the real badges and rows of the app. */
@Composable
private fun FolderDemo() {
    val added = remember { mutableStateListOf<FileKind>() }
    val kinds = listOf(FileKind.IMAGE, FileKind.VIDEO, FileKind.DOCUMENT, FileKind.AUDIO)
    Column(Modifier.widthIn(max = 320.dp).fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            kinds.forEach { kind ->
                KindBadge(
                    kind,
                    Modifier.clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Add ${kind.style.label.lowercase()}") {
                        if (added.size == 3) added.removeAt(0)
                        added += kind
                    },
                    size = 56.dp,
                )
            }
        }
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(2.dp)) {
            val count = added.size + 1
            InfoRow("Trip", 0, count, subtitle = countOf(added.size, "file"), leading = { FolderBadge(size = 40.dp) })
            added.forEachIndexed { index, kind ->
                InfoRow(name(kind, index), index + 1, count, subtitle = kind.style.label, leading = { KindBadge(kind, size = 40.dp) })
            }
        }
    }
}

private fun name(kind: FileKind, index: Int) = when (kind) {
    FileKind.IMAGE -> "Beach ${index + 1}.jpg"
    FileKind.VIDEO -> "Sunset ${index + 1}.mp4"
    FileKind.AUDIO -> "Voice note ${index + 1}.m4a"
    else -> "Tickets ${index + 1}.pdf"
}

/** Transfers say how far they are in a notification, which Android 13 asks about first. */
@Composable
private fun NotificationsRow() {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(canPostNotifications(context)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    ActionRow(
        Icons.Rounded.Notifications, if (allowed) "Notifications are on" else "Allow notifications", 0, 1,
        subtitle = "To see uploads and downloads while TeleDrive is in the background", enabled = !allowed,
    ) { ask.launch(Manifest.permission.POST_NOTIFICATIONS) }
    Text("You can change this later in Settings.", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
}
