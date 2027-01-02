package io.aravind9643.teledrive.ui

import io.aravind9643.core.ui.motion.pop
import io.aravind9643.teledrive.ui.more.SettingsPageScreen
import io.aravind9643.teledrive.ui.more.SettingsPage
import androidx.compose.ui.text.style.TextOverflow
import io.aravind9643.teledrive.ui.library.AccountButton
import io.aravind9643.teledrive.ui.viewer.EditorScreen
import io.aravind9643.teledrive.ui.timeline.albumOf
import io.aravind9643.teledrive.ui.timeline.CollectionLinks
import io.aravind9643.teledrive.ui.timeline.CollectionsScreen
import androidx.compose.material.icons.rounded.PhotoLibrary
import io.aravind9643.core.ui.motion.Motion
import io.aravind9643.core.ui.motion.PageSwitch
import io.aravind9643.core.ui.theme.LocalReduceMotion
import androidx.navigation.NavHostController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavBackStackEntry
import androidx.lifecycle.Lifecycle
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import io.aravind9643.teledrive.ui.timeline.BackupState
import io.aravind9643.teledrive.ui.library.LibrarySection
import io.aravind9643.teledrive.ui.library.LibraryLinks
import io.aravind9643.teledrive.ui.activity.moving
import io.aravind9643.teledrive.data.protocol.Formatters
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Home
import io.aravind9643.teledrive.data.model.LocalMediaFolder
import io.aravind9643.teledrive.ui.components.LocalNewFolder
import io.aravind9643.teledrive.data.backup.BackupFolders
import io.aravind9643.teledrive.ui.components.LocalOnPhone
import io.aravind9643.teledrive.ui.more.OfflineScreen
import androidx.lifecycle.compose.LifecycleStartEffect
import android.content.Intent
import io.aravind9643.teledrive.ui.more.WatchedScreen
import io.aravind9643.teledrive.ui.more.SpaceScreen
import io.aravind9643.teledrive.ui.more.ProxyActions
import io.aravind9643.teledrive.ui.more.ImportActions
import io.aravind9643.teledrive.ui.more.HealthActions
import io.aravind9643.teledrive.ui.more.ConnectionScreen
import io.aravind9643.teledrive.ui.more.BackupQueueScreen
import io.aravind9643.teledrive.ui.more.BackupLinks
import io.aravind9643.teledrive.ui.chat.SaveFromChatScreen
import io.aravind9643.teledrive.ui.library.LocalContentSearch
import io.aravind9643.teledrive.ui.components.QuestionDialog
import io.aravind9643.teledrive.ui.components.PhoneAlbumPicker
import io.aravind9643.teledrive.ui.components.LocalChatSearch
import io.aravind9643.teledrive.ui.components.LocalRecentFolders
import io.aravind9643.teledrive.ui.components.LocalOfflineFolders
import io.aravind9643.teledrive.ui.components.LocalCamera
import io.aravind9643.teledrive.ui.components.CameraActions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import kotlinx.coroutines.delay
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.DriveFolderUpload
import androidx.compose.material.icons.rounded.PhotoAlbum
import android.app.Activity
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.aravind9643.teledrive.data.local.UserPreferences
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.TransferStatus
import io.aravind9643.teledrive.data.telegram.AuthStep
import io.aravind9643.teledrive.ui.activity.ActivityScreen
import io.aravind9643.teledrive.ui.activity.ActivityState
import io.aravind9643.teledrive.ui.components.FolderPicker
import io.aravind9643.teledrive.ui.components.LocalThumbnails
import io.aravind9643.teledrive.ui.components.Overlay
import io.aravind9643.teledrive.ui.components.OverlayHost
import io.aravind9643.teledrive.ui.components.ShapeIcon
import io.aravind9643.teledrive.ui.library.FolderScreen
import io.aravind9643.teledrive.ui.library.LibraryScreen
import io.aravind9643.teledrive.ui.library.LibraryState
import io.aravind9643.teledrive.ui.more.BackupScreen
import io.aravind9643.teledrive.ui.more.FreeUpScreen
import io.aravind9643.teledrive.ui.more.HealthScreen
import io.aravind9643.teledrive.ui.more.ImportScreen
import io.aravind9643.teledrive.ui.more.PrivateScreen
import io.aravind9643.teledrive.ui.more.SettingsActions
import io.aravind9643.teledrive.ui.more.SettingsScreen
import io.aravind9643.teledrive.ui.more.TrashScreen
import io.aravind9643.teledrive.ui.more.WaitingScreen
import io.aravind9643.teledrive.ui.timeline.AlbumScreen
import io.aravind9643.teledrive.ui.timeline.TimelineScreen
import io.aravind9643.teledrive.ui.viewer.ViewerScreen
import io.aravind9643.teledrive.ui.viewer.ViewerSource
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable object HomeRoute
@Serializable data class FolderRoute(val id: String, val highlight: String? = null)
@Serializable data class AlbumRoute(val id: String)
@Serializable data class ViewerRoute(val id: String)
@Serializable data class EditRoute(val id: String)
@Serializable object ActivityRoute
@Serializable object SettingsRoute
@Serializable data class SettingsPageRoute(val page: String)
@Serializable object BackupRoute
@Serializable object FreeUpRoute
@Serializable object ImportRoute
@Serializable data class TrashRoute(val private: Boolean = false)
@Serializable object OfflineRoute
@Serializable object PrivateRoute
@Serializable object HealthRoute
@Serializable object WaitingRoute
@Serializable object BackupQueueRoute
@Serializable object WatchedRoute
@Serializable object SpaceRoute
@Serializable object ConnectionRoute
@Serializable object ChatsRoute

enum class HomeTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    STARRED("Starred", Icons.Rounded.Star),
    FILES("Files", Icons.Rounded.Folder),
    PHOTOS("Photos", Icons.Rounded.Photo),
    COLLECTIONS("Collections", Icons.Rounded.PhotoLibrary),
}

/** Something a launcher shortcut or a notification asked for. */
sealed interface Request {
    data object Upload : Request
    data object Timeline : Request
    data object Search : Request
    data object Activity : Request
    data class Folder(val id: String) : Request
}

@Composable
fun DriveRoot(
    vm: DriveViewModel, more: MoreViewModel, viewerSource: ViewerSource,
    request: Request?, onRequestHandled: () -> Unit,
    confirmOwner: (reason: String, then: () -> Unit) -> Unit,
) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbars = remember { SnackbarHostState() }
    val drive by vm.snapshot.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val connection by vm.connection.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val auth by vm.auth.collectAsStateWithLifecycle()
    val transfers by vm.transfers.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val edits by vm.pendingEdits.collectAsStateWithLifecycle()
    val backedUp by vm.backedUp.collectAsStateWithLifecycle()
    val privateOpen by vm.privateOpen.collectAsStateWithLifecycle()
    val shared by vm.shared.collectAsStateWithLifecycle()
    val question by vm.question.collectAsStateWithLifecycle()
    val offlineFolders by vm.offlineFolders.collectAsStateWithLifecycle()
    val unfinished by vm.unfinished.collectAsStateWithLifecycle()
    val leaving by vm.leaving.collectAsStateWithLifecycle()
    val onPhone by vm.onPhone.collectAsStateWithLifecycle()
    val lowSpace = remember(transfers.count { it.isActive }) { context.filesDir.usableSpace in 1..500_000_000L }
    val prefs = vm.preferences.collectAsStateWithLifecycle().value ?: UserPreferences()
    val user = (auth.step as? AuthStep.SignedIn)?.user

    /** Opens a screen from a tap. One made while the last screen is still moving in is dropped, so tapping twice opens it once. */
    fun go(route: Any) { if (nav.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) nav.navigate(route) }

    var tab by rememberSaveable { mutableStateOf(HomeTab.HOME) }
    val menu = rememberDrawerState(DrawerValue.Closed)
    val asked = remember { context.getSharedPreferences("asked", android.content.Context.MODE_PRIVATE) }
    var backupTurnedDown by remember { mutableStateOf(asked.getBoolean("backup", false)) }
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    var uploadFolder by rememberSaveable { mutableStateOf<String?>(null) }
    var copying by remember { mutableStateOf<DriveFile?>(null) }

    // From an open folder they go right in. From anywhere else the person says where.
    fun chosen(files: List<Uri>) = uploadFolder.let { if (it == null) vm.receive(files) else vm.upload(files, it) }
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { chosen(it) }
    val pickPhotos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { chosen(it) }
    val pickTree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { it?.let { tree -> vm.uploadFolder(tree, uploadFolder) } }
    var capturing by rememberSaveable { mutableStateOf<String?>(null) }
    fun captured(ok: Boolean) {
        val file = capturing?.let(::File) ?: return
        capturing = null
        if (ok) vm.uploadCaptured(file, uploadFolder) else file.delete()
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { captured(it) }
    val takeVideo = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { captured(it) }
    val scanned = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.pdf?.uri?.let { vm.uploadScan(it, uploadFolder) }
    }
    fun capture(folder: String?, name: String, launch: (Uri) -> Unit) {
        uploadFolder = folder
        val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())
        val file = File(File(context.filesDir, "import").apply { mkdirs() }, name.replace("*", stamp))
        capturing = file.path
        // Not every phone has a camera app.
        runCatching { launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)) }.onFailure { capturing = null; vm.say("No camera app answered.") }
    }
    fun scan(folder: String?) {
        uploadFolder = folder
        val options = GmsDocumentScannerOptions.Builder().setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_PDF).setGalleryImportAllowed(true).build()
        GmsDocumentScanning.getClient(options).getStartScanIntent(context as Activity)
            .addOnSuccessListener { scanned.launch(IntentSenderRequest.Builder(it).build()) }
            .addOnFailureListener { vm.say("Scanning needs Google Play services, which didn't answer.") }
    }
    var highlight by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(highlight) { if (highlight != null) { delay(4_000); highlight = null } }
    val saveCopy = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { target ->
        val file = copying
        if (target != null && file != null) vm.saveCopy(file, target)
        copying = null
    }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun askNotifications() {
        if (Build.VERSION.SDK_INT >= 33) notifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    fun chooseFiles(folder: String?) { uploadFolder = folder; askedOnce(context) { askNotifications() }; pickFiles.launch(arrayOf("*/*")) }
    fun choosePhotos(folder: String?) { uploadFolder = folder; askedOnce(context) { askNotifications() }; pickPhotos.launch(PickVisualMediaRequest()) }

    val allowAlbums = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (more.canReadPhotos) more.loadFolders() else { overlay = null; vm.say("Allow photos for TeleDrive in Android's settings to upload an album.") }
    }
    val show = { next: Overlay? ->
        when (next) {
            is Overlay.SaveCopy -> {
                overlay = null
                copying = next.file
                saveCopy.launch(next.file.name)
            }
            is Overlay.ShowInFolder -> {
                overlay = null
                highlight = next.file.id
                val folder = drive.folder(next.file.folderId)
                if (folder != null) nav.navigate(FolderRoute(folder.id, next.file.id)) else { nav.popBackStack(HomeRoute, false); tab = HomeTab.FILES }
            }
            is Overlay.PhoneAlbum -> {
                overlay = next
                if (more.canReadPhotos) more.loadFolders() else allowAlbums.launch(more.permissions)
            }
            else -> overlay = next
        }
    }
    val add: @Composable (String?) -> Unit = { folder ->
        AddMenu(
            { chooseFiles(folder) }, { choosePhotos(folder) }, { show(Overlay.NewFolder(folder)) },
            onTree = { uploadFolder = folder; askedOnce(context) { askNotifications() }; pickTree.launch(null) },
            onAlbum = { show(Overlay.PhoneAlbum(folder)) }, onCamera = { show(Overlay.Camera(folder)) },
        )
    }
    val open = { file: DriveFile, files: List<DriveFile> ->
        vm.viewing = files.map { it.id }
        go(ViewerRoute(file.id))
    }
    val back: () -> Unit = { if (nav.previousBackStackEntry != null) nav.popBackStack() }

    LaunchedEffect(Unit) {
        vm.messages.collect { message ->
            scope.launch {
                snackbars.currentSnackbarData?.dismiss()
                if (snackbars.showSnackbar(message.text, message.action, withDismissAction = message.action == null, duration = if (message.action != null) SnackbarDuration.Long else SnackbarDuration.Short) == SnackbarResult.ActionPerformed) message.onAction()
            }
        }
    }
    LaunchedEffect(Unit) {
        vm.intents.collect { runCatching { context.startActivity(it) }.onFailure { vm.say("No app on this phone can open that.") } }
    }
    val removeFromPhone = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {}
    LaunchedEffect(Unit) { vm.removals.collect { removeFromPhone.launch(IntentSenderRequest.Builder(it.intentSender).build()) } }
    LaunchedEffect(request) {
        when (val asked = request ?: return@LaunchedEffect) {
            Request.Upload -> chooseFiles(null)
            Request.Timeline -> { nav.popBackStack(HomeRoute, false); tab = HomeTab.PHOTOS }
            is Request.Folder -> nav.navigate(FolderRoute(asked.id))
            Request.Activity -> { nav.popBackStack(HomeRoute, false); nav.navigate(ActivityRoute) }
            Request.Search -> { nav.popBackStack(HomeRoute, false); tab = HomeTab.HOME }
        }
        onRequestHandled()
    }
    // Whatever was opened from Private space goes with it when it locks.
    LaunchedEffect(privateOpen) {
        if (!privateOpen && nav.popBackStack(PrivateRoute, true)) overlay = null
    }

    val camera = CameraActions(
        photo = { capture(it, "IMG_*.jpg", takePhoto::launch) }, video = { capture(it, "VID_*.mp4", takeVideo::launch) }, scan = ::scan,
    )
    CompositionLocalProvider(
        LocalThumbnails provides vm::thumbnail, LocalOfflineFolders provides offlineFolders, LocalRecentFolders provides prefs.recentFolders, LocalNewFolder provides vm::makeFolder,
        LocalChatSearch provides more::findChats, LocalContentSearch provides vm::findInside, LocalCamera provides camera, LocalOnPhone provides onPhone,
    ) {
        Box(Modifier.fillMaxSize()) {
            val library = LibraryState(drive, status, connection, prefs, recent, user?.initials.orEmpty(), unfinished, highlight, moving(transfers, progress), vm.preferences.collectAsStateWithLifecycle().value?.backupEnabled == false && !backupTurnedDown, lowSpace)
            val settings = SettingsActions(
                back, look = { new -> more.themes.update { new } },
                appLock = { on -> confirmOwner(if (on) "Lock TeleDrive" else "Turn off app lock") { vm.unlock(); more.setAppLock(on) } },
                autoLock = more::setAutoLock,
                privateSpace = { confirmOwner("Open Private space") { vm.openPrivate(); nav.navigate(PrivateRoute) } },
                health = { go(HealthRoute) },
                rebuild = { vm.refresh(full = true) }, signOut = { more.signOut { vm.say(it) } },
                connection = { go(ConnectionRoute) }, holdLarge = more::setHoldLarge, showRecent = more::setShowRecent,
                autoUpdate = more::setAutoUpdateCheck,
                inPicker = more::setShowInPicker, saveMemory = more::setSaveMemory, channel = vm::openChannel,
                page = { go(SettingsPageRoute(it.name)) }, backup = { go(BackupRoute) }, storage = { go(SpaceRoute) }, offline = { go(OfflineRoute) },
            )
            DriveNavHost(nav, HomeRoute) {
                composable<HomeRoute> {
                    // A selection stays behind in its tab.
                    var selecting by remember(tab) { mutableStateOf(false) }
                    BackHandler(tab != HomeTab.HOME && !selecting) { tab = HomeTab.HOME }
                    val openMenu = { scope.launch { menu.open() }; Unit }
                    val links = LibraryLinks(
                        openMenu, { go(SettingsRoute) }, { chooseFiles(null) }, { go(ActivityRoute) }, { go(BackupRoute) },
                        noBackup = { asked.edit().putBoolean("backup", true).apply(); backupTurnedDown = true },
                    )
                    val account = @Composable { AccountButton(user?.initials.orEmpty(), links.settings) }
                    val openPrivate = { confirmOwner("Open Private space") { vm.openPrivate(); nav.navigate(PrivateRoute) } }
                    val stored = remember(drive) { Formatters.formatBytes(drive.files.sumOf { it.sizeBytes }) }
                    DriveMenu(
                        menu,
                        MenuNotes(
                            transfers.count { it.status == TransferStatus.RUNNING || it.status == TransferStatus.FAILED },
                            if (!prefs.backupEnabled) "Off" else if (prefs.isBackupPaused) "Paused" else "On", stored, drive.files.size,
                            drive.offlineFiles.size, drive.trashedFiles.count { !drive.isPrivate(it) } + drive.trashedFolders.count { !it.isPrivate && !drive.isPrivate(it.parentId) }, user,
                        ),
                        MenuLinks(
                            links.activity, { go(OfflineRoute) }, { go(TrashRoute()) }, links.backup, { go(WatchedRoute) }, { go(ChatsRoute) },
                            { go(ImportRoute) }, { go(FreeUpRoute) }, { go(SpaceRoute) }, links.settings, openPrivate,
                        ),
                    ) {
                        Home(tab, { tab = it }, fab = {
                            AnimatedVisibility(tab != HomeTab.PHOTOS && tab != HomeTab.COLLECTIONS && !selecting, enter = fadeIn() + scaleIn(initialScale = 0.8f), exit = fadeOut() + scaleOut(targetScale = 0.8f)) { add(null) }
                        }) {
                            @Composable fun files(section: LibrarySection) = LibraryScreen(
                                section, library, vm, open, { f -> go(FolderRoute(f.id)) }, links, show,
                                onSelecting = { on -> selecting = on }, startInSearch = section == LibrarySection.HOME && request == Request.Search,
                            )
                            when (it) {
                                HomeTab.HOME -> files(LibrarySection.HOME)
                                HomeTab.STARRED -> files(LibrarySection.STARRED)
                                HomeTab.FILES -> files(LibrarySection.FILES)
                                HomeTab.PHOTOS -> TimelineScreen(
                                    drive, vm, open, links.backup, show, { on -> selecting = on }, prefs = prefs, onMenu = openMenu,
                                    backup = BackupState(backedUp, transfers.count { t -> t.isBackup && t.isActive }),
                                    onAdd = { choosePhotos(null) }, account = account,
                                )
                                HomeTab.COLLECTIONS -> CollectionsScreen(
                                    drive, CollectionLinks(openMenu, { go(TrashRoute()) }, openPrivate, { go(OfflineRoute) }),
                                    { a -> go(AlbumRoute(a.id)) }, { show(Overlay.NewAlbum()) }, account, vm, open, show,
                                )
                            }
                        }
                    }
                }
                composable<ActivityRoute> {
                    ActivityScreen(ActivityState(drive, transfers, progress, edits.size, backedUp, connection, prefs), vm, back) { go(WaitingRoute) }
                }
                composable<FolderRoute> { entry ->
                    val id = entry.toRoute<FolderRoute>().id
                    val folder = drive.folder(id)?.takeIf { it.trashedAt == null }
                    if (folder != null) FolderScreen(
                        folder, library, vm, back, open, { go(FolderRoute(it.id)) }, show,
                        floatingActionButton = { add(id) },
                    ) else if (drive.loaded) LaunchedEffect(Unit) { back() }
                }
                composable<AlbumRoute> { entry ->
                    val album = albumOf(entry.toRoute<AlbumRoute>().id, drive)
                    if (album != null) AlbumScreen(album, drive, vm, back, open, show) else if (drive.loaded) LaunchedEffect(Unit) { back() }
                }
                composable<ViewerRoute> { entry ->
                    val byId = remember(drive) { drive.files.associateBy { it.id } }
                    val id = entry.toRoute<ViewerRoute>().id
                    val files = vm.viewing.ifEmpty { listOf(id) }.mapNotNull(byId::get).filter { !it.isTrashed }
                    if (drive.loaded) ViewerScreen(files, id, viewerSource, vm, back, vm::opened, show) { go(EditRoute(it.id)) }
                }
                composable<EditRoute> { entry ->
                    val file = drive.file(entry.toRoute<EditRoute>().id)
                    if (file != null) EditorScreen(file, viewerSource, back) { vm.saveEdited(file, it) } else if (drive.loaded) LaunchedEffect(Unit) { back() }
                }
                composable<SettingsRoute> {
                    val update by more.updater.state.collectAsStateWithLifecycle()
                    val look by more.themes.settings.collectAsStateWithLifecycle()
                    SettingsScreen(user, drive, status, prefs, edits.size, settings, update, look)
                }
                composable<SettingsPageRoute> { entry ->
                    val update by more.updater.state.collectAsStateWithLifecycle()
                    val look by more.themes.settings.collectAsStateWithLifecycle()
                    SettingsPageScreen(SettingsPage.valueOf(entry.toRoute<SettingsPageRoute>().page), status, prefs, settings, update, look, more.updater)
                }
                composable<BackupRoute> {
                    val folders by more.folders.collectAsStateWithLifecycle()
                    var canRead by remember { mutableStateOf(more.canReadPhotos) }
                    val allow = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                        canRead = more.canReadPhotos
                        if (canRead) { more.loadFolders(); more.setBackup(BackupChange.Enabled(true)) }
                        else vm.say("Allow photos for TeleDrive in Android's settings to use backup.")
                    }
                    LaunchedEffect(Unit) { if (canRead) more.loadFolders() }
                    // Looked at again on the way back from Android's settings.
                    var limited by remember { mutableStateOf(false) }
                    var silent by remember { mutableStateOf(false) }
                    LifecycleStartEffect(Unit) {
                        limited = context.getSystemService(android.os.PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == false
                        silent = !androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
                        onStopOrDispose {}
                    }
                    fun settings(intent: Intent) { runCatching { context.startActivity(intent) }.onFailure { vm.say("Android's settings didn't open.") } }
                    val home = drive.visibleFolders.filter { it.role == BackupFolders.HOME }.minByOrNull { it.addedAt }
                    var placing by remember { mutableStateOf<LocalMediaFolder?>(null) }
                    placing?.let { folder ->
                        FolderPicker(
                            "Back up ${folder.name} to", drive, { placing = null }, prefs.backupPlaces[folder.bucketId], hasCurrent = true,
                            home = "${home?.name ?: BackupFolders.NAME}, sorted by type", homeNote = "The usual place, with photos and videos apart", confirm = "Back up here",
                        ) { more.setBackup(BackupChange.Place(folder.bucketId, it)) }
                    }
                    val places = prefs.backupPlaces.mapNotNull { (bucket, id) ->
                        drive.folder(id)?.takeIf { drive.path(id).none { up -> up.trashedAt != null } }?.let { bucket to if (drive.isPrivate(id)) "Private space" else it.name }
                    }.toMap()
                    BackupScreen(prefs, folders, canRead, backedUp, back, { allow.launch(more.permissions) }, more::setBackup, { more.backUpNow(); vm.say("Checking for new photos") },
                        waiting = transfers.count { it.isBackup && it.status != TransferStatus.COMPLETED },
                        dataUsed = more.dataUsed.collectAsStateWithLifecycle().value, links = BackupLinks(
                            more::pauseBackup, { go(BackupQueueRoute) },
                            if (limited) { { settings(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } } else null,
                            if (silent) { { settings(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)) } } else null,
                            home?.let { { go(FolderRoute(it.id)) } }, { go(WatchedRoute) }, { placing = it },
                        ), home = home?.name ?: "Backup", places = places,
                    )
                }
                composable<FreeUpRoute> {
                    val removable by more.removable.collectAsStateWithLifecycle()
                    val remove = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
                        if (it.resultCode == Activity.RESULT_OK) { vm.say("Space freed up"); more.findRemovable() }
                    }
                    LaunchedEffect(Unit) { more.findRemovable() }
                    FreeUpScreen(removable, Build.VERSION.SDK_INT >= 30, back, more::findRemovable) { media ->
                        if (Build.VERSION.SDK_INT >= 30) {
                            val ask = MediaStore.createDeleteRequest(context.contentResolver, media.map { it.uri })
                            remove.launch(IntentSenderRequest.Builder(ask.intentSender).build())
                        }
                    }
                }
                composable<ImportRoute> {
                    val state by more.importStatus.collectAsStateWithLifecycle()
                    val parts by more.importParts.collectAsStateWithLifecycle()
                    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { more.addZips(it) }
                    ImportScreen(
                        state, parts, back,
                        ImportActions(
                            { pick.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) },
                            more::startImport, more::pauseImport, more::removeZip, { more.deleteZip(it) { text -> vm.say(text) } },
                        ),
                    )
                }
                composable<TrashRoute> { TrashScreen(drive, leaving, prefs, vm, back, show, it.toRoute<TrashRoute>().private) }
                composable<OfflineRoute> { OfflineScreen(drive, offlineFolders, prefs.offlineOnWifi, vm, back, more::setOfflineOnWifi) }
                composable<PrivateRoute> { if (privateOpen) PrivateScreen(drive, prefs, vm, back, open, { go(FolderRoute(it.id)) }, show) { go(TrashRoute(private = true)) } }
                composable<HealthRoute> {
                    val health by more.health.collectAsStateWithLifecycle()
                    LaunchedEffect(Unit) { more.checkHealth() }
                    val making by more.previewProgress.collectAsStateWithLifecycle()
                    HealthScreen(
                        health, making, back,
                        HealthActions(
                            more::checkHealth, more::pinMarker, more::turnOffAutoDelete, { vm.refresh(full = true); vm.say("Reading your drive again") },
                            { more.makePreviews(it) { text -> vm.say(text) } }, { more.sendLostAgain(); vm.say("Looking for them on this phone") }, { go(TrashRoute()) },
                            more::makeChannelPrivate, more::setAccountLife, { show(Overlay.DeleteForever(listOf(it))) },
                        ),
                    )
                }
                composable<WaitingRoute> { WaitingScreen(edits, drive, back) }
                composable<BackupQueueRoute> { BackupQueueScreen(transfers, vm, back) }
                composable<WatchedRoute> {
                    val watched by more.watched.collectAsStateWithLifecycle()
                    WatchedScreen(watched, drive, back, more::checkWatched, { tree, options -> more.watch(tree, options) { vm.say(it) } }, onChange = more::changeWatched) { more.unwatch(it.treeUri); vm.say("No longer watching ${it.name}") }
                }
                composable<SpaceRoute> {
                    val usage by more.usage.collectAsStateWithLifecycle()
                    LaunchedEffect(Unit) { more.measureUsage() }
                    SpaceScreen(drive, usage, vm, back, more::clearOpened, { go(FolderRoute(it.id)) }, show, more::clearPreviews) { go(OfflineRoute) }
                }
                composable<ConnectionRoute> { ProxyPage(more, back) }
                composable<ChatsRoute> {
                    SaveFromChatScreen(drive, back, more::chatMedia) { chat, items, folder ->
                        vm.say("Saving ${items.size} from ${chat.title}")
                        more.saveFromChat(chat.id, items, folder) { vm.say(it) }
                    }
                }
            }
            SnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 72.dp))
        }
        OverlayHost(overlay, drive, vm, show)
        (overlay as? Overlay.PhoneAlbum)?.let { target ->
            val albums by more.folders.collectAsStateWithLifecycle()
            PhoneAlbumPicker(albums, { overlay = null }) { vm.uploadAlbum(it.bucketId, target.folderId) }
        }
        question?.let { QuestionDialog(it) }
        if (shared.isNotEmpty() && drive.loaded) {
            val files = shared
            FolderPicker(if (shared.size == 1) "Upload 1 file to" else "Upload ${shared.size} files to", drive, { vm.receive(emptyList()) }, confirm = "Upload here") { vm.upload(files, it) }
        }
    }
}

@Composable
fun ProxyPage(more: MoreViewModel, onBack: () -> Unit) {
    val proxies by more.proxies.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { more.loadProxies() }
    ConnectionScreen(proxies, onBack, ProxyActions(more::addProxy, more::useProxy, more::removeProxy, more::pingProxy, more::loadProxies))
}

/** Notification permission is asked for once, when the first upload gives it a reason. */
private fun askedOnce(context: android.content.Context, ask: () -> Unit) {
    val store = context.getSharedPreferences("asked", android.content.Context.MODE_PRIVATE)
    if (store.getBoolean("notifications", false)) return
    store.edit().putBoolean("notifications", true).apply()
    ask()
}

/** The app's screens, moving the way every app of the family does: deeper pages come from the end side, back goes the other way. */
@Composable
fun DriveNavHost(nav: NavHostController, start: Any, screens: NavGraphBuilder.() -> Unit) {
    val still = LocalReduceMotion.current
    NavHost(
        nav, start, Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
        enterTransition = { Motion.forward(still) }, exitTransition = { Motion.forwardGone(still) },
        popEnterTransition = { Motion.back(still) }, popExitTransition = { Motion.backGone(still) },
        builder = screens,
    )
}

@Composable
fun Home(tab: HomeTab, onTab: (HomeTab) -> Unit, fab: @Composable () -> Unit, content: @Composable (HomeTab) -> Unit) {
    NavigationSuiteScaffold(
        navigationItems = {
            HomeTab.entries.forEach { item ->
                NavigationSuiteItem(
                    selected = item == tab, onClick = { onTab(item) }, icon = { Icon(item.icon, null, Modifier.pop(item == tab)) }, label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        },
    ) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Box(Modifier.fillMaxSize()) {
                // Tabs are neighbours with no order between them, so they only fade.
                PageSwitch(tab, { 0 }, Modifier.fillMaxSize()) { shown -> content(shown) }
                Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) { fab() }
            }
        }
    }
}

@Composable
fun AddMenu(onFiles: () -> Unit, onPhotos: () -> Unit, onFolder: () -> Unit, onTree: () -> Unit = {}, onAlbum: () -> Unit = {}, onCamera: () -> Unit = {}) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SmallFloatingActionButton(onCamera, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, contentColor = MaterialTheme.colorScheme.primary) { Icon(Icons.Rounded.PhotoCamera, "Scan or take a photo") }
        ExtendedFloatingActionButton({ Text("New") }, { Icon(Icons.Rounded.Add, null) }, { open = true }, Modifier.semantics { contentDescription = "Add to your drive" })
    }
    if (open) ModalBottomSheet({ open = false }) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 24.dp), Arrangement.spacedBy(20.dp)) {
            Text("Add to your drive", Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.titleLargeEmphasized)
            listOf(
                Triple("New folder", Icons.Rounded.CreateNewFolder, onFolder),
                Triple("Files", Icons.Rounded.UploadFile, onFiles),
                Triple("Photos and videos", Icons.Rounded.AddPhotoAlternate, onPhotos),
                Triple("Camera and scanner", Icons.Rounded.PhotoCamera, onCamera),
                Triple("Album from this phone", Icons.Rounded.PhotoAlbum, onAlbum),
                Triple("Folder from this phone", Icons.Rounded.DriveFolderUpload, onTree),
            ).chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { (label, icon, action) ->
                        Column(
                            Modifier.weight(1f).clip(MaterialTheme.shapes.large).clickable(role = Role.Button) { open = false; action() }.padding(8.dp),
                            Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer) }
                            Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LockScreen(onUnlock: () -> Unit) {
    LaunchedEffect(Unit) { onUnlock() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            ShapeIcon(Icons.Rounded.Lock, MaterialShapes.Cookie9Sided, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, size = 144.dp)
            Text("TeleDrive is locked", style = MaterialTheme.typography.headlineMediumEmphasized)
            Button(onUnlock, Modifier.semantics { contentDescription = "Unlock TeleDrive" }) { Text("Unlock") }
        }
    }
}
