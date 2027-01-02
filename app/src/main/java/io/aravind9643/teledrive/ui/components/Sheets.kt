package io.aravind9643.teledrive.ui.components

import io.aravind9643.core.ui.components.SectionLabel
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.activity.compose.BackHandler
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.automirrored.rounded.Send
import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.data.model.DriveAlbum
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhotoAlbum
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.aravind9643.teledrive.data.drive.DriveRepository
import io.aravind9643.teledrive.data.drive.DriveSnapshot
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.protocol.Formatters
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.teledrive.ui.theme.style
import kotlinx.coroutines.launch

/** What is open on top of the screen. There is one at a time, held at the root. */
sealed interface Overlay {
    data class FileMenu(val file: DriveFile) : Overlay
    data class FolderMenu(val folder: DriveFolder) : Overlay
    data class RenameFile(val file: DriveFile) : Overlay
    data class RenameFolder(val folder: DriveFolder) : Overlay
    data class NewFolder(val parentId: String?) : Overlay
    data class NewAlbum(val files: List<DriveFile> = emptyList()) : Overlay
    data class Move(val files: List<DriveFile>, val folders: List<DriveFolder> = emptyList()) : Overlay
    data class PickAlbum(val files: List<DriveFile>) : Overlay
    data class Details(val file: DriveFile) : Overlay
    data class RenameAlbum(val album: DriveAlbum) : Overlay
    data class SendTo(val files: List<DriveFile>) : Overlay
    data class ShowInFolder(val file: DriveFile) : Overlay
    data class Camera(val folderId: String?) : Overlay
    data class PhoneAlbum(val folderId: String?) : Overlay
    data class SaveCopy(val file: DriveFile) : Overlay
    data class DeleteForever(val files: List<DriveFile>, val folders: List<DriveFolder> = emptyList()) : Overlay
}

@Composable
fun OverlayHost(overlay: Overlay?, drive: DriveSnapshot, actions: DriveActions, show: (Overlay?) -> Unit) {
    val close = { show(null) }
    when (overlay) {
        null -> Unit
        is Overlay.FileMenu -> FileMenu(overlay.file, drive, actions, show)
        is Overlay.FolderMenu -> FolderMenu(overlay.folder, drive, actions, show)
        is Overlay.RenameFile -> NameDialog("Rename file", "Rename", close, overlay.file.name) { actions.rename(overlay.file, it) }
        is Overlay.RenameFolder -> NameDialog("Rename folder", "Rename", close, overlay.folder.name) { actions.rename(overlay.folder, it) }
        is Overlay.NewFolder -> NameDialog("New folder", "Create", close) { actions.createFolder(it, overlay.parentId) }
        is Overlay.NewAlbum -> NameDialog("New album", "Create", close) { actions.createAlbum(it, overlay.files) }
        is Overlay.Move -> {
            val folders = overlay.folders
            // Only what is being moved out of Private space may see its folders.
            val fromPrivate = folders.any { it.isPrivate || drive.isPrivate(it.parentId) } || overlay.files.any(drive::isPrivate)
            val places = (folders.map { it.parentId } + overlay.files.map { it.folderId }).distinct()
            val count = folders.size + overlay.files.size
            FolderPicker(if (count == 1) "Move ${(folders.map { it.name } + overlay.files.map { it.name }).single()}" else "Move $count items", drive, close, places.singleOrNull(), places.size == 1, fromPrivate, folders.flatMap { drive.branch(it.id) }.toSet(), confirm = "Move here") {
                actions.moveAll(overlay.files, folders, it)
            }
        }
        is Overlay.RenameAlbum -> NameDialog("Rename album", "Rename", close, overlay.album.name) { actions.renameAlbum(overlay.album, it) }
        is Overlay.SendTo -> ChatPicker(if (overlay.files.size == 1) "Send to" else "Send ${overlay.files.size} files to", { it.canSend }, close) { actions.send(overlay.files, it) }
        is Overlay.ShowInFolder, is Overlay.SaveCopy, is Overlay.PhoneAlbum -> Unit // The root answers these.
        is Overlay.Camera -> {
            val camera = LocalCamera.current
            MenuSheet(
                { Text("Straight into your drive", style = MaterialTheme.typography.titleLargeEmphasized) },
                listOf(
                    listOf(
                        MenuItem(Icons.Rounded.PhotoCamera, "Take a photo") { camera.photo(overlay.folderId) },
                        MenuItem(Icons.Rounded.Videocam, "Record a video") { camera.video(overlay.folderId) },
                        MenuItem(Icons.Rounded.DocumentScanner, "Scan a document") { camera.scan(overlay.folderId) },
                    ),
                ),
                close,
            )
        }
        is Overlay.PickAlbum -> AlbumPicker(overlay.files, drive, actions, show)
        is Overlay.Details -> DetailsSheet(overlay.file, drive, close)
        is Overlay.DeleteForever -> {
            val total = overlay.files.size + overlay.folders.size
            AlertDialog(
                onDismissRequest = close,
                icon = { Icon(Icons.Rounded.DeleteForever, null) },
                title = { Text(if (total == 1) "Delete forever?" else "Delete $total items forever?") },
                text = {
                    val what = if (total == 1) overlay.files.firstOrNull()?.name ?: overlay.folders.first().name else "These items"
                    Text(
                        "$what will be deleted from your Telegram channel and every device." +
                            (if (overlay.folders.isNotEmpty()) " Everything inside the folders goes too." else "") + " This can't be undone.",
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { close(); actions.deleteForever(overlay.files, overlay.folders) },
                        colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError),
                    ) { Text("Delete forever") }
                },
                dismissButton = { TextButton(close) { Text("Keep") } },
            )
        }
    }
}

class CameraActions(val photo: (String?) -> Unit = {}, val video: (String?) -> Unit = {}, val scan: (String?) -> Unit = {})

val LocalCamera = staticCompositionLocalOf { CameraActions() }

private class MenuItem(val icon: ImageVector, val label: String, val note: String? = null, val onClick: () -> Unit)

@Composable
private fun MenuSheet(header: @Composable () -> Unit, groups: List<List<MenuItem>>, onClose: () -> Unit, quick: List<MenuItem> = emptyList()) {
    val state = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onClose, sheetState = state) {
        // Close first: the item may open another sheet.
        fun run(item: MenuItem) { scope.launch { state.hide() }.invokeOnCompletion { onClose(); item.onClick() } }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Box(Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp)) { header() }
            if (quick.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 8.dp)) {
                quick.forEach { item ->
                    Column(
                        Modifier.weight(1f).clip(MaterialTheme.shapes.large).clickable(role = Role.Button) { run(item) }.padding(vertical = 8.dp),
                        Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), Alignment.Center) { Icon(item.icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer) }
                        Text(item.label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
            groups.filter { it.isNotEmpty() }.forEach { items ->
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                items.forEach { item ->
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button) { run(item) }.heightIn(min = 52.dp).padding(horizontal = 24.dp, vertical = 8.dp),
                        Arrangement.spacedBy(24.dp), Alignment.CenterVertically,
                    ) {
                        RowIcon(item.icon)
                        Column {
                            Text(item.label, style = MaterialTheme.typography.bodyLarge)
                            item.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuHeader(title: String, subtitle: String, lead: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        lead()
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FileMenu(file: DriveFile, drive: DriveSnapshot, actions: DriveActions, show: (Overlay?) -> Unit) {
    val one = listOf(file)
    val onPhone = android.os.Build.VERSION.SDK_INT >= 30 && file.id in LocalOnPhone.current
    val details = MenuItem(Icons.Rounded.Info, "Details") { show(Overlay.Details(file)) }
    val groups = if (file.isTrashed) listOf(
        listOf(
            MenuItem(Icons.Rounded.RestoreFromTrash, "Restore") { actions.restore(one) },
            details,
            MenuItem(Icons.Rounded.DeleteForever, "Delete forever") { show(Overlay.DeleteForever(one)) },
        ),
    ) else listOf(
        listOf(
            if (file.isOffline) MenuItem(Icons.Rounded.DownloadDone, "Remove offline copy", "It stays in your drive") { actions.removeOffline(one) }
            else MenuItem(Icons.Rounded.DownloadForOffline, "Keep offline", "Opens in TeleDrive without a connection") { actions.keepOffline(one) },
            MenuItem(Icons.AutoMirrored.Rounded.Send, "Send to a chat") { show(Overlay.SendTo(one)) },
            MenuItem(Icons.Rounded.SaveAlt, "Save to another place", "You choose the folder and the name") { show(Overlay.SaveCopy(file)) },
        ),
        listOfNotNull(
            MenuItem(Icons.Rounded.PlayCircle, "Open in another player") { actions.playElsewhere(file) }.takeIf { file.kind == FileKind.VIDEO || file.kind == FileKind.AUDIO },
            MenuItem(Icons.Rounded.FolderOpen, "Show in folder") { show(Overlay.ShowInFolder(file)) }.takeIf { !drive.isPrivate(file) },
            MenuItem(Icons.AutoMirrored.Rounded.Chat, "Show in Telegram") { actions.showInTelegram(file) }.takeIf { file.messageId != 0L },
            MenuItem(Icons.Rounded.Edit, "Rename") { show(Overlay.RenameFile(file)) },
            MenuItem(Icons.Rounded.PhotoAlbum, "Add to album") { show(Overlay.PickAlbum(one)) }.takeIf { file.isMedia && !drive.isPrivate(file) },
            (if (file.noPhotos) MenuItem(Icons.Rounded.Visibility, "Show in Photos") { actions.setHiddenFromTimeline(one, false) }
            else MenuItem(Icons.Rounded.VisibilityOff, "Hide from Photos") { actions.setHiddenFromTimeline(one, true) }).takeIf { file.isMedia },
            (if (file.isPrivate) MenuItem(Icons.Rounded.LockOpen, "Take out of Private space") { actions.setPrivate(one, false) }
            else MenuItem(Icons.Rounded.Lock, "Move to Private space") { actions.setPrivate(one, true) }).takeIf { file.isPrivate || !drive.isPrivate(file) },
        ),
        listOfNotNull(
            drive.previousVersion(file)?.let { old -> MenuItem(Icons.Rounded.History, "Restore the previous version") { actions.restorePrevious(file, old) } },
            details, MenuItem(Icons.Rounded.Delete, "Move to trash") { actions.trash(one) },
            MenuItem(Icons.Rounded.DeleteSweep, "Trash, and remove from phone") { actions.trashEverywhere(one) }.takeIf { onPhone },
        ),
    )
    val quick = if (file.isTrashed) emptyList() else listOf(
        MenuItem(Icons.Rounded.Share, "Share") { actions.share(one) },
        MenuItem(Icons.Rounded.Download, "Download") { actions.saveToPhone(one) },
        if (file.starred) MenuItem(Icons.Rounded.StarOutline, "Unstar") { actions.star(one, false) } else MenuItem(Icons.Rounded.Star, "Star") { actions.star(one, true) },
        MenuItem(Icons.AutoMirrored.Rounded.DriveFileMove, "Move") { show(Overlay.Move(one)) },
    )
    MenuSheet({ MenuHeader(file.name, file.summary()) { FileLead(file) } }, groups, { show(null) }, quick)
}

@Composable
private fun FolderMenu(folder: DriveFolder, drive: DriveSnapshot, actions: DriveActions, show: (Overlay?) -> Unit) {
    val inside = remember(drive, folder.id) { drive.branch(folder.id).flatMap { drive.filesIn(it) } }
    val groups = if (folder.trashedAt != null) listOf(
        listOf(
            MenuItem(Icons.Rounded.RestoreFromTrash, "Restore") { actions.restore(emptyList(), folder) },
            MenuItem(Icons.Rounded.DeleteForever, "Delete forever") { show(Overlay.DeleteForever(emptyList(), listOf(folder))) },
        ),
    ) else listOf(
        listOf(
            if (folder.id in LocalOfflineFolders.current) MenuItem(Icons.Rounded.DownloadDone, "Remove offline copy") { actions.setHeldOffline(folder, false) }
            else MenuItem(Icons.Rounded.DownloadForOffline, "Keep offline", Formatters.formatBytes(inside.sumOf { it.sizeBytes })) { actions.setHeldOffline(folder, true) },
            MenuItem(Icons.AutoMirrored.Rounded.Send, "Send its files to a chat") { show(Overlay.SendTo(drive.filesIn(folder.id))) },
        ),
        listOfNotNull(
            if (folder.noPhotos) MenuItem(Icons.Rounded.Visibility, "Show in Photos") { actions.setHiddenFromTimeline(folder, false) }
            else MenuItem(Icons.Rounded.VisibilityOff, "Hide from Photos") { actions.setHiddenFromTimeline(folder, true) },
            (if (folder.isPrivate) MenuItem(Icons.Rounded.LockOpen, "Take out of Private space") { actions.setPrivate(folder, false) }
            else MenuItem(Icons.Rounded.Lock, "Move to Private space") { actions.setPrivate(folder, true) })
                .takeIf { folder.isPrivate || !drive.isPrivate(folder.parentId) },
        ),
        listOf(MenuItem(Icons.Rounded.Delete, "Move to trash") { actions.trash(emptyList(), folder) }),
    )
    val quick = if (folder.trashedAt != null) emptyList() else listOf(
        MenuItem(Icons.Rounded.Edit, "Rename") { show(Overlay.RenameFolder(folder)) },
        MenuItem(Icons.Rounded.Download, "Download") { actions.saveToPhone(emptyList(), folder) },
        if (folder.starred) MenuItem(Icons.Rounded.StarOutline, "Unstar") { actions.star(folder, false) } else MenuItem(Icons.Rounded.Star, "Star") { actions.star(folder, true) },
        MenuItem(Icons.AutoMirrored.Rounded.DriveFileMove, "Move") { show(Overlay.Move(emptyList(), listOf(folder))) },
    )
    MenuSheet({ MenuHeader(folder.name, "Folder, changed ${Formatters.formatRelativeDate(folder.changedAt).lowercase()}") { FolderBadge() } }, groups, { show(null) }, quick)
}

@Composable
fun NameDialog(title: String, confirm: String, onClose: () -> Unit, initial: String = "", onConfirm: (String) -> Unit) {
    // Renaming starts with the name selected and the extension left alone.
    val stem = initial.lastIndexOf('.').takeIf { it > 0 } ?: initial.length
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, stem))) }
    val focus = remember { FocusRequester() }
    val ready = value.text.isNotBlank() && value.text.trim() != initial
    val submit = { if (ready) { onClose(); onConfirm(value.text.trim()) } }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value, { value = it }, Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text("Name") }, singleLine = true,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions { submit() },
            )
        },
        confirmButton = { Button(submit, enabled = ready) { Text(confirm) } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
    )
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/** Walks through the drive to one folder. [home] is what choosing no folder is called. */
@Composable
fun FolderPicker(
    title: String,
    drive: DriveSnapshot,
    onClose: () -> Unit,
    current: String? = null,
    hasCurrent: Boolean = false,
    fromPrivate: Boolean = false,
    excluded: Set<String> = emptySet(),
    home: String = "My drive",
    homeNote: String? = null,
    confirm: String = "Choose",
    onPick: (String?) -> Unit,
) {
    val targets = remember(drive, excluded) { (if (fromPrivate) drive.folders.filter { it.trashedAt == null } else drive.visibleFolders).filter { it.id !in excluded } }
    var at by remember { mutableStateOf(current?.takeIf { id -> targets.any { it.id == id } }) }
    var query by remember { mutableStateOf("") }
    val here = targets.firstOrNull { it.id == at }
    val inside = remember(targets, at, query) {
        targets.filter { if (query.isBlank()) it.parentId == at || at == null && it.parentId != null && targets.none { up -> up.id == it.parentId } else it.name.contains(query.trim(), true) }
            .sortedBy { it.name.lowercase() }
    }
    val recentIds = LocalRecentFolders.current
    val recent = remember(targets, recentIds) { recentIds.mapNotNull { id -> targets.firstOrNull { it.id == id } }.take(3) }
    val make = LocalNewFolder.current
    var making by remember { mutableStateOf(false) }
    if (making) NameDialog(here?.let { "New folder in ${it.name}" } ?: "New folder", "Create", { making = false }) { name ->
        make?.invoke(name, at) { onClose(); onPick(it) }
    }
    fun enter(id: String?) { at = id; query = "" }
    ModalBottomSheet(onClose, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        BackHandler(at != null) { enter(here?.parentId) }
        Column(Modifier.fillMaxHeight(0.86f)) {
            Text(title, Modifier.padding(horizontal = 24.dp).padding(bottom = 4.dp), style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (at != null) IconButton({ enter(here?.parentId) }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Up one folder") }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(here?.name ?: home, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val note = if (here == null) homeNote else (listOf(home) + drive.path(here.parentId).map { it.name }).joinToString(" / ")
                    if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (make != null) IconButton({ making = true }) { Icon(Icons.Rounded.CreateNewFolder, here?.let { "New folder in ${it.name}" } ?: "New folder") }
            }
            if (targets.size > 8) OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), placeholder = { Text("Find a folder") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) }, singleLine = true, shape = MaterialTheme.shapes.extraLarge,
            )
            HorizontalDivider(Modifier.padding(top = 8.dp))
            LazyColumn(Modifier.weight(1f)) {
                @Composable fun row(folder: DriveFolder, note: String?) = Row(
                    Modifier.fillMaxWidth().clickable { enter(folder.id) }.heightIn(min = 56.dp).padding(horizontal = 24.dp, vertical = 8.dp),
                    Arrangement.spacedBy(20.dp), Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Folder, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f)) {
                        Text(folder.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (!note.isNullOrEmpty()) Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                fun where(folder: DriveFolder) = drive.path(folder.parentId).joinToString(" / ") { it.name }
                if (at == null && query.isBlank() && recent.isNotEmpty()) {
                    item("recent-title") { SectionLabel("Used lately", Modifier.padding(horizontal = 24.dp)) }
                    items(recent, { "recent-${it.id}" }) { row(it, where(it)) }
                    item("all-title") { SectionLabel("All folders", Modifier.padding(horizontal = 24.dp)) }
                }
                items(inside, { it.id }) { row(it, if (query.isBlank()) null else where(it)) }
                if (inside.isEmpty()) item("none") { Text(if (query.isBlank()) "No folders in here" else "No folder has that in its name", Modifier.padding(24.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), Arrangement.spacedBy(8.dp, Alignment.End), Alignment.CenterVertically) {
                TextButton(onClose) { Text("Cancel") }
                val same = hasCurrent && current == at
                Button({ onClose(); onPick(at) }, enabled = !same) { Text(if (same) "It's here now" else confirm) }
            }
        }
    }
}

@Composable
private fun AlbumPicker(files: List<DriveFile>, drive: DriveSnapshot, actions: DriveActions, show: (Overlay?) -> Unit) {
    val items = listOf(MenuItem(Icons.Rounded.Add, "New album") { show(Overlay.NewAlbum(files)) }) +
        drive.albums.map { album -> MenuItem(Icons.Rounded.PhotoAlbum, album.name) { actions.addToAlbum(files, album) } }
    MenuSheet({ Text("Add to album", style = MaterialTheme.typography.titleLargeEmphasized) }, listOf(items), { show(null) })
}

@Composable
private fun DetailsSheet(file: DriveFile, drive: DriveSnapshot, onClose: () -> Unit) {
    val rows = listOfNotNull(
        "Kind" to file.mimeType,
        "Size" to Formatters.formatBytes(file.sizeBytes) + if (file.partCount > 1) ", in ${file.partCount} parts" else "",
        "Where" to (listOf("My drive") + drive.path(file.folderId).map { it.name }).joinToString(" / "),
        file.takenAt?.let { "Taken" to Formatters.formatFullDate(it) },
        "Added" to Formatters.formatFullDate(file.addedAt),
        "Changed" to Formatters.formatFullDate(file.changedAt),
        file.durationSec?.let { "Length" to Formatters.formatDuration(it) },
        drive.albums.filter { it.id in file.albumIds }.takeIf { it.isNotEmpty() }?.let { "Albums" to it.joinToString { a -> a.name } },
        ("On this phone" to if (file.isOffline) "Yes, as an offline copy" else "Yes, in the gallery").takeIf { file.isOffline || file.id in LocalOnPhone.current },
        file.trashedAt?.let { "In trash" to "${Formatters.daysUntilTrashPurge(it)} of ${DriveRepository.TRASH_DAYS} days left" },
    )
    ModalBottomSheet(onClose, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Gutter).padding(bottom = 24.dp), Arrangement.spacedBy(12.dp)) {
            MenuHeader(file.name, file.kind.style.label) { FileLead(file) }
            Group { rows.forEachIndexed { index, (label, value) -> InfoRow(value, index, rows.size, subtitle = label) } }
        }
    }
}

fun DriveFile.summary(): String = buildList {
    if (trashedAt != null) add("${Formatters.daysUntilTrashPurge(trashedAt)} days left")
    add(Formatters.formatBytes(sizeBytes))
    durationSec?.let { add(Formatters.formatDuration(it)) }
    add(Formatters.formatRelativeDate(effectiveDate))
}.joinToString(" · ")
