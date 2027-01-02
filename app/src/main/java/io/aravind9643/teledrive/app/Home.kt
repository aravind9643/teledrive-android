package io.aravind9643.teledrive.app

import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.LocalMediaFolder
import io.aravind9643.teledrive.data.model.TransferStatus
import io.aravind9643.teledrive.data.prefs.UserPreferences
import io.aravind9643.teledrive.data.remote.telegram.AuthStep
import io.aravind9643.teledrive.data.repository.backup.BackupFolders
import io.aravind9643.teledrive.feature.activity.ActivityScreen
import io.aravind9643.teledrive.feature.activity.ActivityState
import io.aravind9643.teledrive.feature.activity.moving
import io.aravind9643.teledrive.feature.album.AlbumScreen
import io.aravind9643.teledrive.feature.backup.BackupLinks
import io.aravind9643.teledrive.feature.backup.BackupQueueScreen
import io.aravind9643.teledrive.feature.backup.BackupScreen
import io.aravind9643.teledrive.feature.backup.FreeUpScreen
import io.aravind9643.teledrive.feature.backup.ImportActions
import io.aravind9643.teledrive.feature.backup.ImportScreen
import io.aravind9643.teledrive.feature.chat.SaveFromChatScreen
import io.aravind9643.teledrive.feature.collections.CollectionLinks
import io.aravind9643.teledrive.feature.collections.CollectionsScreen
import io.aravind9643.teledrive.feature.connection.ConnectionScreen
import io.aravind9643.teledrive.feature.connection.ProxyActions
import io.aravind9643.teledrive.feature.editor.EditorScreen
import io.aravind9643.teledrive.feature.health.HealthActions
import io.aravind9643.teledrive.feature.health.HealthScreen
import io.aravind9643.teledrive.feature.library.FolderScreen
import io.aravind9643.teledrive.feature.library.LibraryLinks
import io.aravind9643.teledrive.feature.library.LibraryScreen
import io.aravind9643.teledrive.feature.library.LibrarySection
import io.aravind9643.teledrive.feature.library.LibraryState
import io.aravind9643.teledrive.feature.offline.OfflineScreen
import io.aravind9643.teledrive.feature.privatespace.PrivateScreen
import io.aravind9643.teledrive.feature.search.LocalContentSearch
import io.aravind9643.teledrive.feature.settings.SettingsActions
import io.aravind9643.teledrive.feature.settings.SettingsPage
import io.aravind9643.teledrive.feature.settings.SettingsPageScreen
import io.aravind9643.teledrive.feature.settings.SettingsScreen
import io.aravind9643.teledrive.feature.space.SpaceScreen
import io.aravind9643.teledrive.feature.timeline.BackupState
import io.aravind9643.teledrive.feature.timeline.TimelineScreen
import io.aravind9643.teledrive.feature.timeline.albumOf
import io.aravind9643.teledrive.feature.trash.TrashScreen
import io.aravind9643.teledrive.feature.viewer.ViewerScreen
import io.aravind9643.teledrive.feature.viewer.ViewerSource
import io.aravind9643.teledrive.feature.waiting.WaitingScreen
import io.aravind9643.teledrive.feature.watched.WatchedScreen
import io.aravind9643.teledrive.ui.components.AccountButton
import io.aravind9643.teledrive.ui.components.CameraActions
import io.aravind9643.teledrive.ui.components.FolderPicker
import io.aravind9643.teledrive.ui.components.LocalCamera
import io.aravind9643.teledrive.ui.components.LocalChatSearch
import io.aravind9643.teledrive.ui.components.LocalNewFolder
import io.aravind9643.teledrive.ui.components.LocalOfflineFolders
import io.aravind9643.teledrive.ui.components.LocalOnPhone
import io.aravind9643.teledrive.ui.components.LocalRecentFolders
import io.aravind9643.teledrive.ui.components.LocalThumbnails
import io.aravind9643.teledrive.ui.components.Overlay
import io.aravind9643.teledrive.ui.components.OverlayHost
import io.aravind9643.teledrive.ui.components.PhoneAlbumPicker
import io.aravind9643.teledrive.ui.components.QuestionDialog
import io.aravind9643.teledrive.ui.components.ShapeIcon
import io.aravind9643.teledrive.util.Formatters
import io.aravind9643.core.format.formatFileSize
import io.aravind9643.core.ui.motion.pop
import androidx.compose.ui.text.style.TextOverflow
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
import androidx.lifecycle.compose.LifecycleStartEffect
import android.content.Intent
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
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable


enum class HomeTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    STARRED("Starred", Icons.Rounded.Star),
    FILES("Files", Icons.Rounded.Folder),
    PHOTOS("Photos", Icons.Rounded.Photo),
    COLLECTIONS("Collections", Icons.Rounded.PhotoLibrary),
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
