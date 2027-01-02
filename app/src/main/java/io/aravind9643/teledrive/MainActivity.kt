package io.aravind9643.teledrive

import io.aravind9643.teledrive.app.DriveRoot
import io.aravind9643.teledrive.app.DriveViewModel
import io.aravind9643.teledrive.app.MoreViewModel
import io.aravind9643.teledrive.app.Request
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.remote.telegram.AuthStep
import io.aravind9643.teledrive.data.remote.telegram.TelegramDataSource
import io.aravind9643.teledrive.data.repository.network.ProxySpec
import io.aravind9643.teledrive.feature.auth.AuthActions
import io.aravind9643.teledrive.feature.auth.AuthScreen
import io.aravind9643.teledrive.feature.connection.ProxyOffer
import io.aravind9643.teledrive.feature.connection.ProxyPage
import io.aravind9643.teledrive.feature.intro.IntroScreen
import io.aravind9643.teledrive.feature.viewer.ViewerSource
import io.aravind9643.teledrive.service.ShareTargets
import io.aravind9643.teledrive.ui.theme.LocalThemeSettings
import io.aravind9643.core.lock.AppLock
import io.aravind9643.core.lock.LockScreen
import io.aravind9643.core.ui.theme.CoreTheme
import io.aravind9643.core.ui.theme.isDark
import io.aravind9643.core.update.UpdateDialog
import io.aravind9643.core.update.UpdateState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.compose.runtime.Composable
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.launch
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import java.io.File

class MainActivity : FragmentActivity() {
    private val drive: DriveViewModel by viewModels()
    private val more: MoreViewModel by viewModels()
    private var request by mutableStateOf<Request?>(null)
    private var offered by mutableStateOf<ProxySpec?>(null)

    /** Offers a new version over whatever is on screen, signed in or not. */
    @Composable
    private fun Updates() {
        val graph = (application as TeleDriveApplication).graph
        val state by graph.updater.state.collectAsStateWithLifecycle()
        var version by remember { mutableStateOf<String?>(null) }
        LifecycleStartEffect(Unit) { graph.scope.launch { graph.checkForUpdate() }; onStopOrDispose {} }
        LaunchedEffect(state) {
            // Put off with Later, so the daily check doesn't bring this version up again.
            if (state is UpdateState.Available) version = (state as UpdateState.Available).update.version
            else if (state == UpdateState.Idle) version?.let { version = null; graph.preferences.setUpdateSkipped(it) }
        }
        UpdateDialog(graph.updater, state)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        splash.setKeepOnScreenCondition { drive.preferences.value == null }
        val graph = (application as TeleDriveApplication).graph
        graph.telegram.start()
        if (savedInstanceState == null) handle(intent)

        val source = PhoneViewerSource(this)
        val telegram = graph.telegram
        var choosingProxy by mutableStateOf(false)
        val authActions = AuthActions(telegram::saveApiKeys, telegram::submitPhone, telegram::submitCode, telegram::submitPassword, telegram::requestQr, telegram::startOver, { choosingProxy = true }, telegram::resendCode)

        setContent {
            val prefs = drive.preferences.collectAsStateWithLifecycle().value ?: return@setContent
            val auth by drive.auth.collectAsStateWithLifecycle()
            val locked by graph.lock.isLocked.collectAsStateWithLifecycle()
            val touring by graph.tour.showing.collectAsStateWithLifecycle()
            val lockOn by graph.lock.enabled.collectAsStateWithLifecycle()
            val privateOpen by drive.privateOpen.collectAsStateWithLifecycle()
            val look by graph.themes.settings.collectAsStateWithLifecycle()
            val dark = isDark(look.mode)
            LaunchedEffect(dark) {
                val bars = androidx.activity.SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark }
                enableEdgeToEdge(bars, bars)
            }
            // Keeps contents out of screenshots and the recent apps list.
            val secure = lockOn || privateOpen
            LaunchedEffect(secure) {
                if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            val screens = rememberSaveableStateHolder()
            CoreTheme(look) { CompositionLocalProvider(LocalThemeSettings provides look, io.aravind9643.teledrive.ui.components.LocalUpdater provides graph.updater) {
                when {
                    locked -> LockScreen(graph.lock::unlock, title = "TeleDrive is locked")
                    touring -> IntroScreen(graph.tour::finish)
                    auth.step is AuthStep.SignedIn -> screens.SaveableStateProvider("drive") {
                        DriveRoot(drive, more, source, request, { request = null }, ::confirmOwner)
                    }
                    else -> {
                        LaunchedEffect(Unit) { screens.removeState("drive") }
                        BackHandler(choosingProxy) { choosingProxy = false }
                        if (choosingProxy) ProxyPage(more) { choosingProxy = false } else AuthScreen(auth, authActions)
                    }
                }
                if (!locked) Updates()
                if (!locked) offered?.let { ProxyOffer(it, { offered = null }, more::addProxy) }
            } }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onStart() {
        super.onStart()
        (application as TeleDriveApplication).graph.lock.onStart()
    }

    override fun onStop() {
        if (!isChangingConfigurations) {
            (application as TeleDriveApplication).graph.lock.onStop()
            drive.onLeave()
        }
        super.onStop()
    }

    private fun handle(intent: Intent) {
        when (intent.action) {
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { drive.receive(foreign(listOf(it)), ShareTargets.folderIn(intent)) }
            Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { drive.receive(foreign(it), ShareTargets.folderIn(intent)) }
            Intent.ACTION_VIEW -> offered = intent.dataString?.let(ProxySpec::parse)
            ACTION_FOLDER -> request = intent.getStringExtra(EXTRA_FOLDER)?.let(Request::Folder)
            ACTION_UPLOAD -> request = Request.Upload
            ACTION_PHOTOS -> request = Request.Timeline
            ACTION_SEARCH -> request = Request.Search
            ACTION_ACTIVITY -> request = Request.Activity
        }
    }

    /** Another app could point at this app's own files, so only content from elsewhere is taken. */
    private fun foreign(uris: List<Uri>) = uris.filter { it.scheme == "content" && it.authority !in setOf(null, "$packageName.fileprovider", "$packageName.documents") }

    private fun confirmOwner(reason: String, then: () -> Unit) =
        AppLock.authenticate(this, "TeleDrive", reason, then) { it?.let(drive::say) }

    companion object {
        const val ACTION_FOLDER = "io.aravind9643.teledrive.action.FOLDER"
        const val EXTRA_FOLDER = "folder"
        const val ACTION_UPLOAD = "io.aravind9643.teledrive.ACTION_UPLOAD"
        const val ACTION_PHOTOS = "io.aravind9643.teledrive.ACTION_PHOTOS"
        const val ACTION_SEARCH = "io.aravind9643.teledrive.ACTION_SEARCH"
        const val ACTION_ACTIVITY = "io.aravind9643.teledrive.action.ACTIVITY"
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
private class PhoneViewerSource(private val activity: MainActivity) : ViewerSource {
    private val graph = (activity.application as TeleDriveApplication).graph

    override suspend fun fetch(file: DriveFile, onProgress: (Long) -> Unit) = graph.fetcher.fetch(file, onProgress)

    override suspend fun descriptor(file: DriveFile) = graph.fetcher.descriptor(file)
    override suspend fun position(file: DriveFile) = graph.position(file.id)
    override fun savePosition(file: DriveFile, position: Long, length: Long) { graph.scope.launch { graph.savePosition(file.id, position, length) } }

    override fun player(file: DriveFile): Player {
        val local = file.localPath?.let(::File)?.takeIf { it.exists() }
        val data = if (local != null) DefaultDataSource.Factory(activity) else TelegramDataSource.Factory(file, graph.fetcher, graph.telegram)
        return ExoPlayer.Builder(activity.applicationContext)
            .setMediaSourceFactory(DefaultMediaSourceFactory(data))
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10_000).setSeekForwardIncrementMs(10_000)
            .build().apply {
                setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, true)
                setMediaItem(MediaItem.fromUri(local?.let(Uri::fromFile) ?: Uri.parse("teledrive://${file.id}")))
                prepare()
            }
    }
}
