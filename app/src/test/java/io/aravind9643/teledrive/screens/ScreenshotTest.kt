package io.aravind9643.teledrive.screens

import io.aravind9643.teledrive.R
import io.aravind9643.teledrive.app.AddMenu
import io.aravind9643.teledrive.app.DriveMenu
import io.aravind9643.teledrive.app.DriveNavHost
import io.aravind9643.teledrive.app.Home
import io.aravind9643.teledrive.app.HomeTab
import io.aravind9643.teledrive.app.Load
import io.aravind9643.teledrive.app.MenuLinks
import io.aravind9643.teledrive.app.MenuNotes
import io.aravind9643.teledrive.app.Question
import io.aravind9643.teledrive.data.local.ImportPartEntity
import io.aravind9643.teledrive.data.local.WatchedFolderEntity
import io.aravind9643.teledrive.data.local.phone.PhoneUsage
import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.model.DriveHealth
import io.aravind9643.teledrive.data.model.LocalMediaFolder
import io.aravind9643.teledrive.data.model.TransferItem
import io.aravind9643.teledrive.data.model.TransferStatus
import io.aravind9643.teledrive.data.model.TransferType
import io.aravind9643.teledrive.data.model.ViewMode
import io.aravind9643.teledrive.data.prefs.UserPreferences
import io.aravind9643.teledrive.data.remote.telegram.AuthState
import io.aravind9643.teledrive.data.remote.telegram.AuthStep
import io.aravind9643.teledrive.data.remote.telegram.TelegramUser
import io.aravind9643.teledrive.data.repository.TelegramChat
import io.aravind9643.teledrive.data.repository.TelegramChats
import io.aravind9643.teledrive.data.repository.backup.ImportStatus
import io.aravind9643.teledrive.data.repository.drive.DriveSnapshot
import io.aravind9643.teledrive.data.repository.drive.DriveStatus
import io.aravind9643.teledrive.data.repository.network.MobileBackup
import io.aravind9643.teledrive.data.repository.network.SavedProxy
import io.aravind9643.teledrive.data.repository.transfer.LiveProgress
import io.aravind9643.teledrive.feature.activity.ActivityScreen
import io.aravind9643.teledrive.feature.activity.ActivityState
import io.aravind9643.teledrive.feature.activity.moving
import io.aravind9643.teledrive.feature.auth.AuthActions
import io.aravind9643.teledrive.feature.auth.AuthScreen
import io.aravind9643.teledrive.feature.backup.BackupLinks
import io.aravind9643.teledrive.feature.backup.BackupQueueScreen
import io.aravind9643.teledrive.feature.backup.BackupScreen
import io.aravind9643.teledrive.feature.backup.ImportActions
import io.aravind9643.teledrive.feature.backup.ImportScreen
import io.aravind9643.teledrive.feature.chat.SaveFromChatScreen
import io.aravind9643.teledrive.feature.collections.CollectionLinks
import io.aravind9643.teledrive.feature.collections.CollectionsScreen
import io.aravind9643.teledrive.feature.connection.ConnectionScreen
import io.aravind9643.teledrive.feature.connection.ProxyActions
import io.aravind9643.teledrive.feature.health.HealthActions
import io.aravind9643.teledrive.feature.health.HealthScreen
import io.aravind9643.teledrive.feature.library.FolderScreen
import io.aravind9643.teledrive.feature.library.LibraryLinks
import io.aravind9643.teledrive.feature.library.LibraryScreen
import io.aravind9643.teledrive.feature.library.LibrarySection
import io.aravind9643.teledrive.feature.library.LibraryState
import io.aravind9643.teledrive.feature.offline.OfflineScreen
import io.aravind9643.teledrive.feature.search.SearchResults
import io.aravind9643.teledrive.feature.settings.SettingsActions
import io.aravind9643.teledrive.feature.settings.SettingsPage
import io.aravind9643.teledrive.feature.settings.SettingsPageScreen
import io.aravind9643.teledrive.feature.settings.SettingsScreen
import io.aravind9643.teledrive.feature.space.SpaceScreen
import io.aravind9643.teledrive.feature.timeline.BackupState
import io.aravind9643.teledrive.feature.timeline.TimelineScreen
import io.aravind9643.teledrive.feature.trash.TrashScreen
import io.aravind9643.teledrive.feature.viewer.ViewerScreen
import io.aravind9643.teledrive.feature.viewer.ViewerSource
import io.aravind9643.teledrive.feature.watched.WatchedScreen
import io.aravind9643.teledrive.app.ActivityRoute
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.teledrive.app.FolderRoute
import io.aravind9643.teledrive.app.HomeRoute
import io.aravind9643.teledrive.app.ViewerRoute
import io.aravind9643.teledrive.ui.components.FolderPicker
import io.aravind9643.teledrive.ui.components.LocalChatSearch
import io.aravind9643.teledrive.ui.components.LocalNewFolder
import io.aravind9643.teledrive.ui.components.Overlay
import io.aravind9643.teledrive.ui.components.OverlayHost
import io.aravind9643.teledrive.ui.components.QuestionDialog
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.Icons
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.navigation.compose.composable
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performScrollTo
import io.aravind9643.core.update.AppUpdater
import io.aravind9643.core.update.AvailableUpdate
import io.aravind9643.core.update.UpdateDialog
import io.aravind9643.core.update.UpdateState
import io.aravind9643.core.ui.theme.CoreTheme
import io.aravind9643.core.ui.theme.ThemeSettings
import androidx.compose.runtime.CompositionLocalProvider
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.imageDecoderEnabled
import com.github.takahirom.roborazzi.captureRoboImage
import io.aravind9643.core.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private const val STORE = "w411dp-h822dp-420dpi"

/** Draws the main screens with made-up files. Pictures land in build/outputs/roborazzi. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val prefs = UserPreferences(backupEnabled = true, lastBackupAt = System.currentTimeMillis() - 3_600_000)
    private val user = TelegramUser(1, "Mira Okafor", "miraok", "15550100")

    @Before fun images() {
        val now = Dispatchers.Main.immediate
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(RuntimeEnvironment.getApplication()).imageDecoderEnabled(false)
                .interceptorCoroutineContext(now).fetcherCoroutineContext(now).decoderCoroutineContext(now).build(),
        )
    }

    private val drive by lazy { sampleDrive() }
    private val library get() = LibraryState(drive, prefs = prefs, recent = drive.visibleFiles.take(6), initials = user.initials)

    private fun shot(name: String, dark: Boolean = false, act: () -> Unit = {}, content: @Composable () -> Unit) {
        compose.setContent { CoreTheme(ThemeSettings(mode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT), content = content) }
        act()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Composable private fun InHome(tab: HomeTab, content: @Composable () -> Unit) =
        Home(tab, {}, { if (tab != HomeTab.PHOTOS && tab != HomeTab.COLLECTIONS) AddMenu({}, {}, {}) }) { content() }

    @Composable private fun Library(state: LibraryState = library, section: LibrarySection = LibrarySection.HOME) =
        InHome(HomeTab.entries.first { it.name == section.name }) { LibraryScreen(section, state, DriveActions.None, { _, _ -> }, {}, LibraryLinks(), {}) }
    @Composable private fun Timeline() = InHome(HomeTab.PHOTOS) { TimelineScreen(drive, DriveActions.None, { _, _ -> }, {}, {}, prefs = prefs, backup = BackupState(1248)) }
    @Composable private fun Activity(state: ActivityState) = ActivityScreen(state, DriveActions.None, {})

    @Test fun library_light() = shot("library_light") { Library() }
    @Test fun library_dark() = shot("library_dark", dark = true) { Library() }
    @Test fun library_grid() = shot("library_grid") { Library(library.copy(recent = emptyList(), prefs = prefs.copy(viewMode = ViewMode.GRID))) }
    @Test fun library_empty() = shot("library_empty") { Library(LibraryState(DriveSnapshot(loaded = true), initials = "MO")) }
    @Test fun library_error() = shot("library_error") { Library(library.copy(recent = emptyList(), status = DriveStatus(error = "No reply from Telegram."))) }
    @Test fun library_add_menu() {
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { Library() } }
        compose.onNodeWithContentDescription("Add to your drive").performClick()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/library_add_menu.png")
    }
    @Test fun files() = shot("files") { Library(section = LibrarySection.FILES) }
    @Test fun files_grid_dark() = shot("files_grid_dark", dark = true) { Library(library.copy(prefs = prefs.copy(viewMode = ViewMode.GRID)), LibrarySection.FILES) }
    @Test fun `folders and files are picked and trashed together`() {
        val gone = ArrayList<String>()
        val actions = object : DriveActions { override fun trashAll(files: List<DriveFile>, folders: List<DriveFolder>) { gone += folders.map { it.id } + files.map { it.id } } }
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { Home(HomeTab.FILES, {}, {}) { LibraryScreen(LibrarySection.FILES, library, actions, { _, _ -> }, {}, LibraryLinks(), {}) } } }
        compose.onNodeWithText("Taxes").performTouchInput { longClick() }
        compose.onNodeWithText("Harbour walk.mp4").performClick()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/files_selected.png")
        compose.onNodeWithContentDescription("Share").assertDoesNotExist()
        compose.onNodeWithContentDescription("Move to trash").performClick()
        compose.waitForIdle()
        org.junit.Assert.assertEquals(listOf("f2", "d2"), gone)
    }
    @Test fun backup_options() {
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { androidx.compose.material3.Surface { BackupScreen(prefs, Load.Ready(listOf(LocalMediaFolder("a", "Camera", 812, picture(1)))), true, 1248, {}, {}, {}, {}) } } }
        compose.onNodeWithText("Back up videos").assertDoesNotExist()
        compose.onNodeWithText("Backup options").performScrollTo().performClick()
        compose.onNodeWithText("Back up videos").performScrollTo().assertExists()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/backup_options.png")
    }
    @Test fun `things picked in the trash can be put back`() {
        val back = ArrayList<String>()
        val actions = object : DriveActions { override fun restoreAll(files: List<DriveFile>, folders: List<DriveFolder>) { back += files.map { it.id } } }
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { TrashScreen(drive, emptySet(), prefs, actions, {}, {}) } }
        compose.onNodeWithText("Old notes.txt").performTouchInput { longClick() }
        compose.onNodeWithText("Restore").performClick()
        compose.waitForIdle()
        org.junit.Assert.assertEquals(listOf("t1"), back)
        compose.onNodeWithText("Restore").assertDoesNotExist()
    }
    /** The pictures in store-assets, sharper and without the file that is there twice to try duplicates. */
    private val tidy by lazy {
        val hour = 3_600_000L
        val files = drive.files.filter { it.id != "in" && it.id != "d6" }.map {
            // Busy days and quiet ones, as on a real phone.
            val photo = it.id.removePrefix("p").toIntOrNull()
            if (photo == null) it.copy(pendingEdit = false) else it.copy(takenAt = 1_798_000_000_000L - (photo / 6) * 48 * hour - photo * hour / 4)
        }
        DriveSnapshot(drive.folders + listOf(DriveFolder("f4", "Recipes"), DriveFolder("f5", "Work")), files, drive.albums, loaded = true)
    }
    private val tidyLibrary get() = LibraryState(tidy, prefs = prefs, recent = tidy.visibleFiles.take(9), initials = user.initials)
    private val phoneFolders = listOf("Camera" to 812, "Screenshots" to 96, "Downloads" to 41).mapIndexed { i, (name, count) -> LocalMediaFolder("$i", name, count, picture(i + 1)) }

    @Config(qualifiers = STORE) @Test fun store_1_home() = shot("store/1-home") { Library(tidyLibrary) }
    @Config(qualifiers = STORE) @Test fun store_2_photos() = shot("store/2-photos") { InHome(HomeTab.PHOTOS) { TimelineScreen(tidy, DriveActions.None, { _, _ -> }, {}, {}, prefs = prefs, backup = BackupState(1248)) } }
    @Config(qualifiers = STORE) @Test fun store_3_files() = shot("store/3-files") { Library(tidyLibrary, LibrarySection.FILES) }
    @Config(qualifiers = STORE) @Test fun store_4_backup() = shot("store/4-backup") {
        BackupScreen(prefs, Load.Ready(phoneFolders), true, 1248, {}, {}, {}, {}, places = mapOf("0" to "Family trips"))
    }
    @Config(qualifiers = STORE) @Test fun store_5_dark() = shot("store/5-dark", dark = true) { Library(tidyLibrary.copy(prefs = prefs.copy(viewMode = ViewMode.GRID)), LibrarySection.FILES) }

    /** The logo as Android draws it: launcher, themed, notification and opening screen. */
    @Test fun logo() = shot("logo") {
        val icon = @Composable { id: Int, back: androidx.compose.ui.graphics.Color, size: Int -> androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(id), null, androidx.compose.ui.Modifier.size(size.dp).background(back)) }
        val blue = androidx.compose.ui.graphics.Color(0xFF2AABEE)
        androidx.compose.foundation.layout.Column {
            androidx.compose.foundation.layout.Box { icon(R.drawable.ic_launcher_background, blue, 200); icon(R.drawable.ic_launcher_foreground, androidx.compose.ui.graphics.Color.Transparent, 200) }
            icon(R.drawable.ic_launcher_monochrome, androidx.compose.ui.graphics.Color.White, 200)
            icon(R.drawable.ic_splash_icon, blue, 200)
            icon(R.drawable.ic_notification, androidx.compose.ui.graphics.Color.DarkGray, 48)
        }
    }

    @Test fun `screens move over each other and settle quickly`() {
        lateinit var nav: androidx.navigation.NavHostController
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) {
            nav = androidx.navigation.compose.rememberNavController()
            DriveNavHost(nav, HomeRoute) {
                composable<HomeRoute> { Library() }
                composable<ActivityRoute> { Activity(ActivityState(drive)) }
                composable<io.aravind9643.teledrive.app.FolderRoute> { FolderScreen(drive.folders[0], library, DriveActions.None, {}, { _, _ -> }, {}, {}) {} }
                composable<ViewerRoute> {
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.size(400.dp, 800.dp).background(androidx.compose.ui.graphics.Color.Black)) { androidx.compose.material3.Text("A picture") }
                }
            }
        } }
        compose.waitForIdle()
        fun step(name: String, stays: String, comes: String, move: () -> Unit) {
            compose.mainClock.autoAdvance = false
            compose.runOnUiThread(move)
            compose.mainClock.advanceTimeBy(96)
            // Half way both are there, so there is never an empty page between them.
            compose.onNodeWithText(stays).assertExists()
            compose.onNodeWithText(comes).assertExists()
            compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
            compose.mainClock.advanceTimeBy(700)
            compose.onNodeWithText(stays).assertDoesNotExist()
            compose.mainClock.autoAdvance = true
            compose.waitForIdle()
        }
        step("move_forward", "Recent", "Activity") { nav.navigate(ActivityRoute) }
        step("move_back", "Activity", "Recent") { nav.popBackStack() }
        step("move_folder", "Recent", "1 file · 793 KB") { nav.navigate(io.aravind9643.teledrive.app.FolderRoute("x")) }
        step("move_folder_back", "1 file · 793 KB", "Recent") { nav.popBackStack() }
        step("move_picture", "Recent", "A picture") { nav.navigate(ViewerRoute("p1")) }
        step("move_picture_back", "A picture", "Recent") { nav.popBackStack() }
    }
    @Test fun `searching a folder fades in and back`() {
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { FolderScreen(drive.folders[0], library, DriveActions.None, {}, { _, _ -> }, {}, {}) {} } }
        compose.onNodeWithText("1 file · 793 KB").assertExists()
        compose.mainClock.autoAdvance = false
        compose.onAllNodesWithContentDescription("Search", substring = true).onFirst().performClick()
        compose.mainClock.advanceTimeBy(96)
        compose.onNodeWithText("1 file · 793 KB").assertExists()
        compose.onNodeWithText("Search in House").assertExists()
        compose.mainClock.advanceTimeBy(1000)
        compose.onNodeWithText("1 file · 793 KB").assertDoesNotExist()
        compose.onNodeWithContentDescription("Close search").performClick()
        compose.mainClock.advanceTimeBy(1000)
        compose.onNodeWithText("1 file · 793 KB").assertExists()
    }
    @Test fun `small things move and settle where they should`() {
        var on by androidx.compose.runtime.mutableStateOf(false)
        var part by androidx.compose.runtime.mutableStateOf(0.2f)
        var read = { 0f }
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { androidx.compose.foundation.layout.Column {
            io.aravind9643.core.ui.motion.IconSwap(if (on) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (on) "Pause" else "Play")
            io.aravind9643.teledrive.ui.components.Count(if (on) 2 else 1)
            io.aravind9643.core.ui.motion.Appear("words".takeIf { !on }) { androidx.compose.material3.Text(it) }
            read = io.aravind9643.core.ui.motion.glide(part)::value
        } } }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { on = true; part = 0.8f; androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications() }
        compose.mainClock.advanceTimeBy(96)
        // Midway there is one answer for a screen reader, and what leaves can still be read.
        compose.onNodeWithContentDescription("Pause").assertExists()
        compose.onNodeWithContentDescription("Play").assertDoesNotExist()
        compose.onNodeWithText("words").assertExists()
        org.junit.Assert.assertTrue("${read()}", read() > 0.2f && read() < 0.8f)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithText("words").assertDoesNotExist()
        compose.onNodeWithText("2").assertExists()
        org.junit.Assert.assertEquals(0.8f, read(), 0.01f)
        compose.runOnUiThread { part = 0.1f }
        compose.waitForIdle()
        org.junit.Assert.assertEquals(0.1f, read(), 0.01f)
    }
    @Test fun `tabs give way to each other and keep their place`() {
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) {
            var tab by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(HomeTab.HOME) }
            Home(tab, { tab = it }, {}) { shown -> var count by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
                androidx.compose.material3.TextButton({ count++ }) { androidx.compose.material3.Text("${shown.name} $count") } }
        } }
        compose.onNodeWithText("HOME 0").performClick()
        compose.onNodeWithText("Files").performClick()
        compose.onNodeWithText("FILES 0").assertExists()
        compose.onNodeWithText("HOME 1").assertDoesNotExist()
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText("HOME 1").assertExists()
    }
    @Test fun collections() {
        val asked = ArrayList<String>()
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { InHome(HomeTab.COLLECTIONS) { CollectionsScreen(drive, CollectionLinks(trash = { asked += "trash" }), { asked += it.name }, {}) } } }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/collections.png")
        listOf("Trash", "Recently added", "Lisbon").forEach { compose.onNodeWithText(it).performClick() }
        org.junit.Assert.assertEquals(listOf("trash", "Recently added", "Lisbon"), asked)
        compose.onNodeWithContentDescription("Menu for Family").performClick()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/collections_menu.png")
        compose.onNodeWithText("Delete album").performClick()
        compose.onNodeWithText("Cancel").performClick()
    }
    @Test fun `photos are picked with labelled actions below`() {
        val gone = ArrayList<String>()
        val actions = object : DriveActions { override fun trash(files: List<DriveFile>, folder: DriveFolder?) { gone += files.map { it.id } } }
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { Home(HomeTab.PHOTOS, {}, {}) { TimelineScreen(drive, actions, { _, _ -> }, {}, {}, prefs = prefs, backup = BackupState(1248)) } } }
        compose.onAllNodesWithContentDescription("Select", substring = true).onFirst().performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/photos_selected.png")
        compose.onNodeWithText("Trash").performClick()
        compose.waitForIdle()
        org.junit.Assert.assertTrue(gone.isNotEmpty())
        compose.onNodeWithText("Trash").assertDoesNotExist()
    }
    @Test fun search_filters() {
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { androidx.compose.material3.Surface { SearchResults("", drive, { _, _ -> }, {}, {}) } } }
        compose.onNodeWithText("Starred").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("2 files").assertExists()
        compose.onNodeWithText("Type").performClick()
        compose.onNodeWithText("Videos").performClick()
        compose.onNodeWithText("No matches").assertExists()
        compose.onNodeWithText("Starred").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Harbour walk.mp4").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/search_filters.png")
    }
    @Test fun editor() {
        val source = object : ViewerSource {
            override suspend fun fetch(file: DriveFile, onProgress: (Long) -> Unit) = File(file.thumbnailPath!!)
            override fun player(file: DriveFile) = error("not used")
        }
        var saved: Bitmap? = null
        var closed = false
        compose.setContent { io.aravind9643.teledrive.feature.editor.EditorScreen(drive.file("p1")!!, source, { closed = true }) { saved = it } }
        compose.waitUntil(10_000) { compose.onAllNodesWithContentDescription("The photo being edited").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Save copy").assertIsNotEnabled()
        compose.onNodeWithText("16:9").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/editor.png")
        compose.onNodeWithText("Adjust").performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/editor_adjust.png")
        compose.onNodeWithText("Filters").performClick()
        compose.onNodeWithText("Mono").performClick()
        compose.onNodeWithText("Save copy").performClick()
        compose.waitUntil(10_000) { closed }
        org.junit.Assert.assertEquals(320 to 180, saved!!.width to saved!!.height)
        val pixel = saved!!.getPixel(4, 4)
        org.junit.Assert.assertTrue(kotlin.math.abs(android.graphics.Color.red(pixel) - android.graphics.Color.blue(pixel)) <= 2)
    }
    @Test fun starred() = shot("starred") { Library(section = LibrarySection.STARRED) }
    @Test fun starred_empty() = shot("starred_empty") { Library(LibraryState(DriveSnapshot(loaded = true)), LibrarySection.STARRED) }
    @Test fun home_busy() = shot("home_busy") { moving().let { Library(library.copy(offerBackup = true, moving = moving(it.transfers, it.progress))) } }
    @Test fun menu() {
        var opened = 0
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { DriveMenu(androidx.compose.material3.rememberDrawerState(androidx.compose.material3.DrawerValue.Open), MenuNotes(2, "On", "6.3 GB", 31, 1, 1, user), MenuLinks(trash = { opened++ })) { Library() } } }
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/menu.png")
        compose.onNodeWithText("Trash").performClick()
        compose.waitForIdle()
        org.junit.Assert.assertEquals(1, opened)
    }
    @Test fun `the date handle runs through the photos`() {
        val many = (0 until 400).map { DriveFile("m$it", "m$it.jpg", mimeType = "image/jpeg", thumbnailPath = picture(it % 9), takenAt = 1_798_000_000_000L - it * 43_200_000L) }
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { InHome(HomeTab.PHOTOS) { TimelineScreen(DriveSnapshot(files = many, loaded = true), DriveActions.None, { _, _ -> }, {}, {}, {}, prefs = prefs) } } }
        compose.onNodeWithText("December 2026").assertExists()
        compose.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performTouchInput { swipeUp() }
        compose.onNodeWithContentDescription("Scroll by date").performTouchInput { down(center); moveBy(androidx.compose.ui.geometry.Offset(0f, 700f)) }
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/photos_scrolling.png")
        compose.onNodeWithText("December 2026").assertDoesNotExist()
        compose.onNodeWithContentDescription("Scroll by date").performTouchInput { up() }
    }
    @Test @Config(qualifiers = "w1100dp-h800dp-mdpi") fun library_tablet() = shot("library_tablet") { Library() }
    @Test @Config(fontScale = 1.6f) fun library_large_text() = shot("library_large_text") { Library() }

    @Test fun timeline_light() = shot("timeline_light") { Timeline() }
    @Test fun timeline_albums_dark() = shot("timeline_albums_dark", dark = true) { InHome(HomeTab.COLLECTIONS) { CollectionsScreen(drive, CollectionLinks(), {}, {}) } }

    @Test fun activity_moving() = shot("activity_moving") { Activity(moving()) }
    @Test fun activity_moving_dark() = shot("activity_moving_dark", dark = true) { Activity(moving()) }
    @Test fun activity_safe() = shot("activity_safe") { Activity(ActivityState(drive, backedUp = 1248, prefs = prefs)) }
    @Test fun activity_failed() = shot("activity_failed") {
        Activity(ActivityState(drive, listOf(transfer("3", "Thesis draft.pdf", TransferStatus.FAILED).copy(errorMessage = "This file is no longer on the phone.")), prefs = prefs))
    }

    @Test fun folder() = shot("folder") { FolderScreen(drive.folders[0], library, DriveActions.None, {}, { _, _ -> }, {}, {}) { AddMenu({}, {}, {}) } }
    @Test fun settings_app() {
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { androidx.compose.material3.Surface { SettingsScreen(user, drive, DriveStatus(), prefs, 0, SettingsActions(), UpdateState.Available(newRelease)) } } }
        compose.onNodeWithText("Sign out").performScrollTo()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/settings_app.png")
    }
    @Test fun update_available() {
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { UpdateDialog(updater, UpdateState.Available(newRelease)) } }
        compose.waitForIdle(); com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/update_available.png")
    }
    @Test fun update_downloading() {
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.DARK)) { UpdateDialog(updater, UpdateState.Downloading(newRelease, 0.4f)) } }
        compose.waitForIdle(); com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/update_downloading.png")
    }
    private val newRelease = AvailableUpdate("2.2.0", "New\n• Faster uploads on Wi-Fi\n• Albums can be sorted\n\nFixed\n• Videos keep their place", "", 41_800_000, null)
    private val updater by lazy { AppUpdater(androidx.test.core.app.ApplicationProvider.getApplicationContext(), "aravind9643/teledrive-android", "TeleDrive", "1.0.0") }

    @Test fun settings() = shot("settings") { SettingsScreen(user, drive, DriveStatus(), prefs, 0, SettingsActions(), lockOn = true) }
    @Test fun settings_channel_link() {
        var opened = 0
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { androidx.compose.material3.Surface { SettingsPageScreen(SettingsPage.DRIVE, DriveStatus(), prefs, SettingsActions(channel = { opened++ })) } } }
        compose.onNodeWithText("Open channel in Telegram").performClick()
        compose.waitForIdle()
        org.junit.Assert.assertEquals(1, opened)
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/settings_channel_link.png")
    }

    @Test fun `settings open their pages`() {
        val asked = ArrayList<SettingsPage>()
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { SettingsScreen(user, drive, DriveStatus(), prefs, 0, SettingsActions(page = { asked += it })) } }
        SettingsPage.entries.forEach { compose.onNodeWithText(it.title).performScrollTo().performClick() }
        org.junit.Assert.assertEquals(SettingsPage.entries.toList(), asked)
    }
    @Test fun settings_look() = shot("settings_look") { SettingsPageScreen(SettingsPage.LOOK, DriveStatus(), prefs, SettingsActions()) }
    @Test fun settings_privacy() = shot("settings_privacy") { SettingsPageScreen(SettingsPage.PRIVACY, DriveStatus(), prefs, SettingsActions()) }
    @Test fun settings_about_dark() = shot("settings_about_dark", dark = true) { SettingsPageScreen(SettingsPage.ABOUT, DriveStatus(), prefs, SettingsActions()) }
    @Test fun album() = shot("album") { io.aravind9643.teledrive.feature.album.AlbumScreen(drive.albums[0], drive, DriveActions.None, {}, { _, _ -> }, {}) }
    @Test fun settings_dark() = shot("settings_dark", dark = true) { SettingsScreen(user, drive, DriveStatus(), prefs, 0, SettingsActions(), UpdateState.UpToDate) }
    @Test fun backup() = shot("backup") {
        BackupScreen(prefs, Load.Ready(listOf(LocalMediaFolder("a", "Camera", 812, picture(1)), LocalMediaFolder("b", "Screenshots", 96, picture(2)))), true, 1248, {}, {}, {}, {})
    }
    @Test fun backup_places() {
        val asked = ArrayList<String>()
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { androidx.compose.material3.Surface {
            BackupScreen(prefs, Load.Ready(listOf(LocalMediaFolder("a", "Camera", 812, picture(1)), LocalMediaFolder("b", "Screenshots", 96, picture(2)))), true, 1248, {}, {}, {}, {}, links = BackupLinks(place = { asked += it.bucketId }), places = mapOf("a" to "Family trips"))
        } } }
        compose.onNodeWithContentDescription("Choose where Screenshots goes, now Backup").performScrollTo().performClick()
        compose.waitForIdle()
        org.junit.Assert.assertEquals(listOf("b"), asked)
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/backup_places.png")
    }
    /** Typing the name isn't covered: a dialog with a text field never settles under Robolectric. */
    @Test fun folder_picker() {
        val picked = ArrayList<String?>()
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) {
            CompositionLocalProvider(LocalNewFolder provides { _, _, _ -> }) { FolderPicker("Upload 3 files to", drive, {}) { picked += it } }
        } }
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/folder_picker.png")
        compose.onNodeWithContentDescription("New folder").assertExists()
        compose.onNodeWithText("House").performClick()
        compose.onNodeWithText("2025").performClick()
        compose.onNodeWithText("My drive / House").assertExists()
        compose.onNodeWithContentDescription("New folder in 2025").assertExists()
        compose.onNodeWithContentDescription("Up one folder").performClick()
        compose.onNodeWithContentDescription("Up one folder").performClick()
        compose.onNodeWithText("Taxes").performClick()
        compose.onNodeWithText("Choose").performClick()
        compose.waitForIdle()
        org.junit.Assert.assertEquals(listOf<String?>("f2"), picked)
    }
    @Test fun health() = shot("health") { HealthScreen(Load.Ready(DriveHealth("TeleDrive", true, 604_800, false, System.currentTimeMillis(), null, withoutPreview = drive.timeline.take(3), lostBackups = 4, leavingTrashSoon = 2, accountTtlDays = 365)), null, {}, HealthActions()) }
    @Test fun import_running() = shot("import_running") { ImportScreen(
            ImportStatus(true, 42, 7),
            listOf(ImportPartEntity("1", "takeout-001.zip", 2_100_000_000, "DONE"), ImportPartEntity("2", "takeout-002.zip", 2_000_000_000), ImportPartEntity("3", "takeout-003.zip", 9, "FAILED", "This isn't a zip file, or it didn't download fully.")),
            {}, ImportActions(),
        ) }
    @Test fun space() = shot("space") {
        SpaceScreen(sampleDrive(listOf(drive.files[1].copy(id = "copy", name = "Lease agreement 2026 (2).pdf"))), Load.Ready(PhoneUsage(410_000_000, 2_800_000_000, 64_000_000, 4_000_000, 31_000_000)), DriveActions.None, {}, {}, {}, {})
    }
    @Test fun connection() = shot("connection") {
        val proxy = org.drinkless.tdlib.TdApi.Proxy()
        ConnectionScreen(Load.Ready(listOf(SavedProxy(1, "proxy.example.org:443", "MTProto", true, proxy), SavedProxy(2, "10.0.0.8:1080", "SOCKS5", false, proxy))), {}, ProxyActions(ping = { if (it.id == 1) 84 else null }))
    }
    @Test fun watched_empty() = shot("watched_empty") { WatchedScreen(emptyList(), drive, {}, {}, { _, _ -> }, onRemove = {}) }
    @Test fun watched() = shot("watched") {
        WatchedScreen(listOf(WatchedFolderEntity("a", "Scans", "f2", "DOCUMENTS", System.currentTimeMillis(), "Everything is in your drive or on its way"), WatchedFolderEntity("b", "Recordings", null, "ALL")), drive, {}, {}, { _, _ -> }, onRemove = {})
    }
    @Test fun backup_queue_dark() = shot("backup_queue_dark", dark = true) {
        BackupQueueScreen(listOf(transfer("1", "IMG_1.jpg", TransferStatus.QUEUED), transfer("2", "VID_2.mp4", TransferStatus.FAILED).copy(errorMessage = "This file is no longer on the phone."), transfer("3", "IMG_3.jpg", TransferStatus.CANCELLED)).map { it.copy(isBackup = true) }, DriveActions.None, {})
    }
    @Test fun backup_mobile() = shot("backup_mobile") {
        BackupScreen(prefs.copy(backupMobile = MobileBackup.PHOTOS, backupPausedUntil = Long.MAX_VALUE, dataLimit = 1L shl 30), Load.Busy, true, 12, {}, {}, {}, {}, 14, 210_000_000)
    }
    @Test fun save_from_chat() = shot("save_from_chat") {
        CompositionLocalProvider(LocalChatSearch provides { listOf(TelegramChat(1, "Saved Messages", "Only you", true, true), TelegramChat(2, "Family", "Group", true, true), TelegramChat(3, "Field notes", "Channel", false, true)) }) {
            SaveFromChatScreen(drive, {}, { _, _, _, _ -> TelegramChats.Page(emptyList(), 0) }) { _, _, _ -> }
        }
    }
    @Test fun library_forwarded() = shot("library_forwarded") {
        Library(library.copy(drive = sampleDrive(listOf(DriveFile("fw", "Tickets.pdf", mimeType = "application/pdf", sizeBytes = 90_000, adopted = true))), recent = emptyList(), unfinished = listOf(drive.file("d2")!! to 0.4f)))
    }
    @Test fun question_names() {
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { QuestionDialog(Question.SameNames(listOf("Lease.pdf", "Plan.pdf")) {}) } }
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/question_names.png")
    }
    @Test fun folder_backup() = shot("folder_backup") {
        val home = DriveFolder("b", "Backup", extra = mapOf("role" to "backup"))
        val made = DriveSnapshot(listOf(home, DriveFolder("bp", "Photos", "b"), DriveFolder("bv", "Videos", "b"), DriveFolder("ba", "Audio", "b"), DriveFolder("bd", "Documents", "b"), DriveFolder("bo", "Other files", "b")), loaded = true)
        FolderScreen(home, LibraryState(made, prefs = prefs), DriveActions.None, {}, { _, _ -> }, {}, {})
    }
    @Test fun offline() = shot("offline") { OfflineScreen(drive, setOf("f1"), true, DriveActions.None, {}, {}) }
    @Test fun offline_empty() = shot("offline_empty") { OfflineScreen(DriveSnapshot(loaded = true), emptySet(), false, DriveActions.None, {}, {}) }
    @Test fun timeline_all() = shot("timeline_all") { Timeline() }
    @Test fun code_resend() = shot("code_resend") { AuthScreen(AuthState(AuthStep.Code("+1 555 0100", "It's on its way as a text message.", System.currentTimeMillis() - 1)), AuthActions()) }
    @Test fun sign_in_elsewhere() = shot("sign_in_elsewhere") { AuthScreen(AuthState(AuthStep.Elsewhere("No Telegram account yet", "This number isn't on Telegram. Make an account in the Telegram app, then come back and sign in.")), AuthActions()) }
    /** Answers Android's folder picker with [tree]. */
    @Composable private fun WithPicker(tree: android.net.Uri, content: @Composable () -> Unit) {
        val registry = object : androidx.activity.result.ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: androidx.activity.result.contract.ActivityResultContract<I, O>, input: I, options: androidx.core.app.ActivityOptionsCompat?) {
                dispatchResult(requestCode, android.app.Activity.RESULT_OK, android.content.Intent().setData(tree))
            }
        }
        val owner = object : androidx.activity.result.ActivityResultRegistryOwner { override val activityResultRegistry = registry }
        CompositionLocalProvider(androidx.activity.compose.LocalActivityResultRegistryOwner provides owner, content = content)
    }

    @Test fun `a picked folder is watched`() {
        val tree = android.net.Uri.parse("content://tree/scans")
        val added = ArrayList<Pair<android.net.Uri, String?>>()
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { WithPicker(tree) { WatchedScreen(emptyList(), drive, {}, {}, { uri, options -> added += uri to options.folderId }, onRemove = {}) } } }
        compose.onNodeWithText("Pick a folder").performClick()
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Taxes").performClick()
        compose.onNodeWithText("Choose").performClick()
        compose.waitForIdle()
        org.junit.Assert.assertEquals(listOf<Pair<android.net.Uri, String?>>(tree to "f2"), added)
    }

    @Test fun trash() = shot("trash") { TrashScreen(drive, emptySet(), prefs, DriveActions.None, {}, {}) }

    @Test fun sign_in() = shot("sign_in") { AuthScreen(AuthState(AuthStep.Phone), AuthActions()) }
    @Test fun sign_in_code_error_dark() = shot("sign_in_code_error_dark", dark = true) {
        AuthScreen(AuthState(AuthStep.Code("+15550100"), error = "That code doesn't match. Check the latest message from Telegram."), AuthActions())
    }
    @Test fun sign_in_qr() = shot("sign_in_qr") { AuthScreen(AuthState(AuthStep.Qr("tg://login?token=example")), AuthActions()) }

    @Test fun viewer_photo() {
        val source = object : ViewerSource {
            override suspend fun fetch(file: DriveFile, onProgress: (Long) -> Unit) = File(file.thumbnailPath!!)
            override fun player(file: DriveFile) = error("not used")
        }
        shot("viewer_photo") { ViewerScreen(drive.timeline.filter { it.name.endsWith("jpg") }, drive.timeline.first().id, source, DriveActions.None, {}, {}, {}) }
    }

    @Test fun file_menu() {
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { OverlayHost(Overlay.FileMenu(drive.files[0]), drive, DriveActions.None) {} } }
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/file_menu.png")
        compose.onNodeWithText("Move to trash").assertExists()
    }

    private fun transfer(id: String, name: String, status: TransferStatus, type: TransferType = TransferType.UPLOAD) =
        TransferItem(id, type, name, id, totalBytes = 480_000_000, transferredBytes = 120_000_000, status = status)

    private fun moving() = ActivityState(
        drive,
        listOf(
            transfer("1", "Wedding film.mp4", TransferStatus.RUNNING), transfer("2", "IMG_2041.jpg", TransferStatus.QUEUED),
            transfer("3", "Contracts.zip", TransferStatus.PAUSED), transfer("4", "Podcast 12.mp3", TransferStatus.COMPLETED, TransferType.DOWNLOAD),
        ),
        mapOf("1" to LiveProgress(300_000_000, 4_200_000)), 2, 1248, prefs = prefs,
    )

    private fun sampleDrive(more: List<DriveFile> = emptyList()): DriveSnapshot {
        val day = 86_400_000L
        val now = 1_798_000_000_000L
        val photos = (1..24).map {
            DriveFile("p$it", "IMG_20$it.jpg", mimeType = "image/jpeg", sizeBytes = 3_400_000L + it, thumbnailPath = picture(it), takenAt = now - it * 3 * day, albumIds = if (it % 3 == 0) listOf("a1") else listOf("a2"))
        }
        val others = listOf(
            DriveFile("d1", "Lease agreement 2026.pdf", mimeType = "application/pdf", sizeBytes = 812_000, starred = true, addedAt = now),
            DriveFile("d2", "Harbour walk.mp4", mimeType = "video/mp4", sizeBytes = 214_000_000, durationSec = 94, thumbnailPath = picture(30), addedAt = now - day),
            DriveFile("d3", "Interview with grandma.m4a", mimeType = "audio/mp4", sizeBytes = 28_000_000, durationSec = 2710, isOffline = true, addedAt = now - 2 * day),
            DriveFile("d4", "Backup of old laptop.zip", mimeType = "application/zip", sizeBytes = 6_400_000_000, partCount = 12, addedAt = now - 3 * day),
            DriveFile("d5", "garden-planner.apk", mimeType = "application/vnd.android.package-archive", sizeBytes = 41_000_000, addedAt = now - 4 * day, pendingEdit = true),
            DriveFile("d6", "font.woff2", mimeType = "font/woff2", sizeBytes = 88_000, addedAt = now - 5 * day),
            DriveFile("t1", "Old notes.txt", mimeType = "text/plain", sizeBytes = 2_000, trashedAt = System.currentTimeMillis() - 4 * day),
        )
        return DriveSnapshot(
            listOf(DriveFolder("f1", "House", starred = true), DriveFolder("f2", "Taxes"), DriveFolder("f3", "2025", parentId = "f1")),
            more + listOf(others[0].copy(id = "in", folderId = "f1")) + others + photos.map { it.copy(folderId = "f2") },
            listOf(DriveAlbum("a1", "Lisbon"), DriveAlbum("a2", "Family"), DriveAlbum("a3", "Empty one")), loaded = true,
        )
    }

    private fun picture(seed: Int): String {
        val file = File(RuntimeEnvironment.getApplication().cacheDir, "picture$seed.png")
        if (!file.exists()) {
            val bitmap = Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888)
            fun tint(shift: Float, light: Float) = android.graphics.Color.HSVToColor(floatArrayOf((seed * 47f + shift) % 360, 0.45f, light))
            Canvas(bitmap).apply {
                drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 0f, 320f, tint(0f, 0.95f), tint(50f, 0.6f), Shader.TileMode.CLAMP) })
                drawCircle(80f + seed * 37 % 160, 110f, 42f, Paint().apply { color = tint(180f, 1f) })
                drawOval(-80f, 220f, 260f, 460f, Paint().apply { color = tint(20f, 0.4f) })
            }
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return file.path
    }
}
