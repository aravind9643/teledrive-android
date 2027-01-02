package io.aravind9643.teledrive.app

import io.aravind9643.teledrive.data.remote.telegram.TelegramUser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.material3.toShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Surface
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.rounded.Lock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.MoveToInbox
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.DrawerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** What the menu says beside its rows. */
data class MenuNotes(
    val busy: Int = 0, val backup: String = "", val storage: String = "", val files: Int = 0,
    val offline: Int = 0, val trash: Int = 0, val user: TelegramUser? = null,
)

class MenuLinks(
    val activity: () -> Unit = {}, val offline: () -> Unit = {}, val trash: () -> Unit = {},
    val backup: () -> Unit = {}, val watched: () -> Unit = {}, val chats: () -> Unit = {}, val import: () -> Unit = {},
    val freeUp: () -> Unit = {}, val storage: () -> Unit = {}, val settings: () -> Unit = {}, val private: () -> Unit = {},
)

/** Everything that isn't one of the tabs. */
@Composable
fun DriveMenu(state: DrawerState, notes: MenuNotes, links: MenuLinks, content: @Composable () -> Unit) {
    // The menu is out of the way before the next screen moves in.
    val scope = rememberCoroutineScope()
    fun leave(go: () -> Unit) { scope.launch { state.close(); go() } }
    BackHandler(state.isOpen) { scope.launch { state.close() } }
    // A swipe from the side is Android's back gesture and the photo grid's own, so only the button opens the menu.
    ModalNavigationDrawer(
        drawerState = state, gesturesEnabled = state.isOpen,
        drawerContent = {
            ModalDrawerSheet {
                @Composable fun row(text: String, icon: ImageVector, note: String = "", go: () -> Unit) = NavigationDrawerItem(
                    label = { Text(text) }, selected = false, onClick = { leave(go) }, icon = { Icon(icon, null) },
                    badge = if (note.isEmpty()) null else { { Text(note, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding).height(52.dp),
                )
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
                    Row(
                        Modifier.padding(horizontal = 12.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).clickable(onClickLabel = "Open settings", role = Role.Button) { leave(links.settings) }.padding(16.dp),
                        Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
                    ) {
                        Avatar(notes.user?.initials ?: "T", 48.dp)
                        Column {
                            Text(notes.user?.name ?: "TeleDrive", style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            notes.user?.detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                    Label("Your files")
                    row("Activity", Icons.Rounded.SwapVert, if (notes.busy > 0) "${notes.busy}" else "", links.activity)
                    row("Offline copies", Icons.Rounded.DownloadDone, if (notes.offline > 0) "${notes.offline}" else "", links.offline)
                    row("Private space", Icons.Rounded.Lock, go = links.private)
                    row("Trash", Icons.Rounded.Delete, if (notes.trash > 0) "${notes.trash}" else "", links.trash)
                    Label("Bring files in")
                    row("Backup", Icons.Rounded.PhotoCamera, notes.backup, links.backup)
                    row("Watched folders", Icons.Rounded.Visibility, go = links.watched)
                    row("Save from a chat", Icons.AutoMirrored.Rounded.Chat, go = links.chats)
                    row("Import from Google Photos", Icons.Rounded.MoveToInbox, go = links.import)
                    Label("Manage")
                    row("Free up space", Icons.Rounded.CleaningServices, go = links.freeUp)
                    row("Settings", Icons.Rounded.Settings, go = links.settings)
                }
                // Always in sight, however far the rows have been scrolled.
                Surface({ leave(links.storage) }, Modifier.padding(12.dp).fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Cloud, null)
                        Column {
                            Text("Storage", style = MaterialTheme.typography.titleSmallEmphasized)
                            Text("${notes.storage} in Telegram, ${if (notes.files == 1) "1 file" else "${notes.files} files"}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        content = content,
    )
}

@Composable
private fun Label(text: String) = Text(text, Modifier.padding(start = 28.dp, top = 16.dp, bottom = 8.dp).semantics { heading() }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** The person's initials, in the same shape wherever they stand for the account. */
@Composable
fun Avatar(initials: String, size: Dp) = Box(Modifier.size(size).clip(MaterialShapes.Cookie9Sided.toShape()).background(MaterialTheme.colorScheme.primaryContainer), Alignment.Center) {
    Text(initials, style = if (size > 56.dp) MaterialTheme.typography.titleLargeEmphasized else MaterialTheme.typography.titleMediumEmphasized, color = MaterialTheme.colorScheme.onPrimaryContainer)
}

/** How to tell one account from another. */
val TelegramUser.detail: String? get() = if (handle.isNotBlank()) "@$handle" else phone.takeIf { it.isNotBlank() }?.let { "+$it" }
