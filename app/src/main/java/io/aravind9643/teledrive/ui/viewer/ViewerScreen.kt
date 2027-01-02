package io.aravind9643.teledrive.ui.viewer

import io.aravind9643.core.format.formatFileSize
import io.aravind9643.core.format.formatDuration
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import io.aravind9643.core.ui.motion.glide
import io.aravind9643.core.ui.motion.pop
import io.aravind9643.core.ui.motion.IconSwap
import io.aravind9643.teledrive.ui.library.LabelledAction
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Replay30
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.FilterChip
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.data.protocol.Formatters
import io.aravind9643.teledrive.ui.DriveActions
import io.aravind9643.teledrive.ui.components.KindBadge
import io.aravind9643.teledrive.ui.components.Overlay
import io.aravind9643.teledrive.ui.components.Thumbnail
import io.aravind9643.teledrive.ui.theme.DarkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** Where the viewer gets contents from. */
interface ViewerSource {
    suspend fun fetch(file: DriveFile, onProgress: (Long) -> Unit): File
    fun player(file: DriveFile): Player
    /** A way to read parts of the file without having all of it. */
    suspend fun descriptor(file: DriveFile): ParcelFileDescriptor = ParcelFileDescriptor.open(fetch(file) {}, ParcelFileDescriptor.MODE_READ_ONLY)
    suspend fun position(file: DriveFile): Long = 0L
    fun savePosition(file: DriveFile, position: Long, length: Long) = Unit
}

private val TEXT = setOf("txt", "md", "csv", "json", "xml", "log", "kt", "java", "py", "js", "ts", "html", "css", "yaml", "yml", "ini", "sh")

/** Always dark: pictures and film look right against black, whatever the app's theme. */
@Composable
fun ViewerScreen(
    files: List<DriveFile>, startId: String, source: ViewerSource, actions: DriveActions,
    onBack: () -> Unit, onOpened: (DriveFile) -> Unit, show: (Overlay) -> Unit, onEdit: (DriveFile) -> Unit = {},
) = DarkTheme {
    if (files.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        return@DarkTheme
    }
    val pager = rememberPagerState(files.indexOfFirst { it.id == startId }.coerceAtLeast(0)) { files.size }
    var chrome by remember { mutableStateOf(true) }
    val current = files[pager.settledPage.coerceIn(files.indices)]
    LaunchedEffect(current.id) { onOpened(current) }
    val scope = rememberCoroutineScope()
    var playNext by remember { mutableStateOf(false) }

    Surface(Modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
        Box {
            HorizontalPager(pager, Modifier.fillMaxSize(), key = { files[it].id }, pageSpacing = 16.dp) { index ->
                val file = files[index]
                Page(
                    file, index == pager.settledPage, source, actions, playNext, onClose = onBack, onDetails = { show(Overlay.Details(file)) },
                    tracks = { back ->
                        val next = (if (back) index - 1 downTo 0 else index + 1..files.lastIndex).firstOrNull { files[it].kind == FileKind.AUDIO }
                        next?.let { { playNext = true; scope.launch { pager.scrollToPage(it) }; Unit } }
                    },
                ) { chrome = !chrome }
            }
            AnimatedVisibility(chrome, enter = fadeIn() + slideInVertically { -it / 3 }, exit = fadeOut() + slideOutVertically { -it / 3 }) {
                TopAppBar(
                    title = {
                        Column {
                            Text(current.name, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                            Text(Formatters.formatFullDate(current.effectiveDate), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                        }
                    },
                    navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                    actions = {
                        val one = listOf(current)
                        IconButton({ actions.star(one, !current.starred) }) { IconSwap(if (current.starred) Icons.Rounded.Star else Icons.Rounded.StarOutline, if (current.starred) "Remove star" else "Add star", Modifier.pop(current.id to current.starred)) }
                        IconButton({ show(Overlay.FileMenu(current)) }) { Icon(Icons.Rounded.MoreVert, "More options") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(Color.Black.copy(alpha = 0.5f)),
                )
            }
            // Video has its own controls along the bottom, so these sit above them.
            AnimatedVisibility(chrome, Modifier.align(Alignment.BottomCenter).padding(bottom = if (current.kind == FileKind.VIDEO) 104.dp else 0.dp), enter = fadeIn() + slideInVertically { it / 3 }, exit = fadeOut() + slideOutVertically { it / 3 }) {
                Row(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = if (current.kind == FileKind.VIDEO) 0f else 0.5f)).navigationBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp)) {
                    val one = listOf(current)
                    LabelledAction("Share", Icons.Rounded.Share) { actions.share(one) }
                    // An edited copy of a private photo would land outside Private space.
                    if (current.kind == FileKind.IMAGE && !current.isPrivate) LabelledAction("Edit", Icons.Rounded.Tune) { onEdit(current) }
                    else LabelledAction("Open in", Icons.AutoMirrored.Rounded.OpenInNew) { actions.openWith(current) }
                    if (current.isMedia && !current.isPrivate) LabelledAction("Add to", Icons.Rounded.Add) { show(Overlay.PickAlbum(one)) }
                    else LabelledAction("Details", Icons.Rounded.Info) { show(Overlay.Details(current)) }
                    LabelledAction("Trash", Icons.Rounded.Delete) { actions.trash(one) }
                }
            }
        }
    }
}

@Composable
private fun Page(
    file: DriveFile, active: Boolean, source: ViewerSource, actions: DriveActions, autoplay: Boolean,
    onClose: () -> Unit, onDetails: () -> Unit, tracks: (back: Boolean) -> (() -> Unit)?, onTap: () -> Unit,
) {
    val extension = file.name.substringAfterLast('.', "").lowercase()
    when {
        file.kind == FileKind.IMAGE -> Fetched(file, source, waiting = { Thumbnail(file, Modifier.fillMaxSize(), bare = true, badge = 96.dp) }) { picture ->
            ZoomableImage(picture, file.name, onClose, onDetails, onTap) { Plain(file, "TeleDrive can't show this kind of picture.") { Button({ actions.openWith(file) }) { Text("Open in another app") } } }
        }
        file.kind == FileKind.VIDEO -> if (active) VideoPage(file, source) else Thumbnail(file, Modifier.fillMaxSize(), bare = true, badge = 96.dp)
        file.kind == FileKind.AUDIO -> AudioPage(file, active, source, autoplay, tracks)
        extension == "pdf" -> PdfPages(file, source)
        extension in TEXT && file.sizeBytes < 20_000_000 -> Fetched(file, source) { TextPage(it) }
        else -> Plain(file, "TeleDrive can't show this kind of file.") { Button({ actions.openWith(file) }) { Text("Open in another app") } }
    }
}

@Composable
private fun Plain(file: DriveFile, text: String, action: @Composable () -> Unit = {}) =
    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        KindBadge(file.kind, size = 128.dp)
        Text(file.name, style = MaterialTheme.typography.titleLargeEmphasized, textAlign = TextAlign.Center)
        Text("${formatFileSize(file.sizeBytes)}. $text", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = Color.White.copy(alpha = 0.8f))
        action()
    }

/** Shows [content] once the file is on the phone, with progress until then and a way back from failure. */
@Composable
private fun Fetched(file: DriveFile, source: ViewerSource, waiting: @Composable () -> Unit = {}, content: @Composable (File) -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    var bytes by remember(file.id) { mutableLongStateOf(0L) }
    val result by produceState<Result<File>?>(null, file.id, attempt) {
        value = null
        value = try {
            Result.success(source.fetch(file) { bytes = it })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    val done = result
    when {
        done == null -> Box(Modifier.fillMaxSize(), Alignment.Center) {
            waiting()
            if (bytes > 0) CircularWavyProgressIndicator(glide((bytes.toFloat() / file.sizeBytes).coerceIn(0f, 1f))::value, Modifier.size(72.dp)) else LoadingIndicator(Modifier.size(72.dp))
        }
        done.isSuccess -> content(done.getOrThrow())
        else -> Plain(file, done.exceptionOrNull()?.message ?: "It couldn't be opened.") { Button({ attempt++ }) { Text("Try again") } }
    }
}

@Composable
private fun ZoomableImage(file: File, name: String, onClose: () -> Unit, onDetails: () -> Unit, onTap: () -> Unit, unreadable: @Composable () -> Unit) {
    var failed by remember(file) { mutableStateOf(false) }
    // A camera's raw file carries a finished picture inside, which does when the raw one can't be drawn.
    val embedded by produceState<Result<Bitmap>?>(null, file, failed) {
        if (failed) value = withContext(Dispatchers.IO) { runCatching { android.media.ExifInterface(file.path).thumbnailBitmap!! } }
    }
    if (embedded?.isFailure == true) return unreadable()
    var pulled by remember { mutableFloatStateOf(0f) }
    val far = with(LocalDensity.current) { 96.dp.toPx() }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    fun clamp(value: Offset): Offset {
        val x = size.width * (scale - 1) / 2
        val y = size.height * (scale - 1) / 2
        return Offset(value.x.coerceIn(-x, x), value.y.coerceIn(-y, y))
    }
    val transform = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 6f)
        offset = clamp(offset + pan)
    }
    AsyncImage(
        // Decoded larger than the screen, so zooming in shows more rather than blur.
        ImageRequest.Builder(LocalContext.current).data(embedded?.getOrNull() ?: file).size(3072, 3072).build(), name,
        Modifier.fillMaxSize().clipToBounds().onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { point ->
                        if (scale > 1f) { scale = 1f; offset = Offset.Zero } else {
                            scale = 2.5f
                            offset = clamp((Offset(size.width / 2f, size.height / 2f) - point) * (scale - 1))
                        }
                    },
                )
            }
            // At normal size a sideways drag belongs to the pager, down closes and up brings the details.
            .draggable(
                rememberDraggableState { pulled += it }, Orientation.Vertical, enabled = scale == 1f,
                onDragStopped = { if (pulled > far) onClose() else if (pulled < -far) onDetails(); pulled = 0f },
            )
            .transformable(transform, canPan = { scale > 1f })
            .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y + pulled.coerceAtLeast(0f) },
        contentScale = ContentScale.Fit, onError = { failed = true },
    )
}

@Composable
private fun rememberPlayer(file: DriveFile, source: ViewerSource, onResumed: (Long) -> Unit): Player {
    val player = remember(file.id) { source.player(file) }
    fun remember() { if (player.duration > 0) source.savePosition(file, player.currentPosition, player.duration) }
    LaunchedEffect(player) {
        val at = source.position(file)
        if (at > 0) { player.seekTo(at); onResumed(at) }
        while (true) {
            delay(10_000)
            if (player.isPlaying) remember()
        }
    }
    DisposableEffect(player) {
        onDispose {
            remember()
            player.release()
        }
    }
    LifecycleStartEffect(player) { onStopOrDispose { player.pause() } }
    return player
}

@Composable
private fun playerError(player: Player): String? {
    var error by remember(player) { mutableStateOf(player.playerError) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerErrorChanged(e: PlaybackException?) { error = e }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    return error?.let { it.cause?.message ?: it.errorCodeName }
}

@Composable
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun VideoPage(file: DriveFile, source: ViewerSource) {
    var resumed by remember(file.id) { mutableLongStateOf(0L) }
    val player = rememberPlayer(file, source) { resumed = it }
    LaunchedEffect(player) { player.playWhenReady = true }
    val error = playerError(player)
    if (error != null) Plain(file, "It can't be played: $error") { Button({ player.prepare() }) { Text("Try again") } }
    else Box(Modifier.fillMaxSize()) {
    AndroidView(
        { PlayerView(it).apply { setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING); setShowNextButton(false); setShowPreviousButton(false); holdForDoubleSpeed() } },
        Modifier.fillMaxSize().navigationBarsPadding(), update = { it.player = player },
    )
        Resumed(resumed, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 80.dp), { resumed = 0 }) { player.seekTo(0); resumed = 0 }
    }
}

/** Says where playback picked up, and offers the beginning, for a few seconds. */
@Composable
private fun Resumed(at: Long, modifier: Modifier, onGone: () -> Unit, onStartOver: () -> Unit) {
    if (at <= 0) return
    LaunchedEffect(at) { delay(8_000); onGone() }
    Surface(modifier, MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Resumed from ${formatDuration(((at / 1000).toInt()) * 1000L)}")
            TextButton(onStartOver) { Text("Start over") }
        }
    }
}

/** Two taps on the left third go back ten seconds, on the right third ahead. The middle is left to the controls. */
fun skipFor(x: Float, width: Int): Long = when { width <= 0 -> 0L; x < width / 3f -> -10_000L; x > width * 2 / 3f -> 10_000L; else -> 0L }

/** Holding a finger on the film plays it at twice the speed until it's lifted. */
@android.annotation.SuppressLint("ClickableViewAccessibility")
private fun PlayerView.holdForDoubleSpeed() {
    var usual: Float? = null
    val holding = android.view.GestureDetector(
        context,
        object : android.view.GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: android.view.MotionEvent): Boolean {
                val film = player ?: return false
                val step = skipFor(e.x, width)
                if (step == 0L) return false
                film.seekTo((film.currentPosition + step).coerceIn(0L, film.duration.coerceAtLeast(0L)))
                return true
            }

            override fun onLongPress(e: android.view.MotionEvent) {
                val film = player?.takeIf { it.isPlaying } ?: return
                usual = film.playbackParameters.speed
                film.setPlaybackSpeed(2f)
            }
        },
    )
    setOnTouchListener { _, event ->
        holding.onTouchEvent(event)
        val before = usual
        val lifted = event.actionMasked == android.view.MotionEvent.ACTION_UP || event.actionMasked == android.view.MotionEvent.ACTION_CANCEL
        if (lifted && before != null) {
            player?.setPlaybackSpeed(before)
            usual = null
        }
        before != null // Its controls shouldn't answer to the same touch.
    }
}

@Composable
private fun AudioPage(file: DriveFile, active: Boolean, source: ViewerSource, autoplay: Boolean, tracks: (back: Boolean) -> (() -> Unit)?) {
    if (!active) return Plain(file, "")
    var resumed by remember(file.id) { mutableLongStateOf(0L) }
    val player = rememberPlayer(file, source) { resumed = it }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var length by remember { mutableLongStateOf((file.durationSec ?: 0) * 1000L) }
    var speed by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(player) {
        if (autoplay) player.playWhenReady = true
        var ended = false
        while (true) {
            if (player.playbackState == Player.STATE_ENDED && !ended) {
                ended = true
                tracks(false)?.invoke()
            } else if (player.playbackState != Player.STATE_ENDED) ended = false
            playing = player.isPlaying
            position = player.currentPosition
            if (player.duration > 0) length = player.duration
            delay(250)
        }
    }
    val error = playerError(player)
    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.spacedBy(24.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        KindBadge(file.kind, size = 220.dp)
        Text(file.name, style = MaterialTheme.typography.headlineSmallEmphasized, textAlign = TextAlign.Center)
        if (error != null) Text("It can't be played: $error", textAlign = TextAlign.Center)
        Column(Modifier.widthIn(max = 480.dp)) {
            Slider(position.toFloat().coerceIn(0f, length.toFloat().coerceAtLeast(1f)), { position = it.toLong(); player.seekTo(it.toLong()) }, Modifier.semantics { contentDescription = "Position" }, valueRange = 0f..length.toFloat().coerceAtLeast(1f))
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(formatDuration(((position / 1000).toInt()) * 1000L))
                Text(formatDuration(((length / 1000).toInt()) * 1000L))
            }
        }
        // A song wants small steps, a talk or a book bigger ones.
        val step = if (length > 20 * 60_000) 30_000L else 10_000L
        val seconds = step / 1000
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        val before = tracks(true)
        val after = tracks(false)
        IconButton({ before?.invoke() }, enabled = before != null) { Icon(Icons.Rounded.SkipPrevious, "Previous") }
        IconButton({ player.seekTo((player.currentPosition - step).coerceAtLeast(0)) }) { Icon(if (step == 10_000L) Icons.Rounded.Replay10 else Icons.Rounded.Replay30, "Back $seconds seconds") }
        FilledIconButton(
            {
                if (error != null) player.prepare()
                if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                if (player.isPlaying) player.pause() else player.play()
            },
            IconButtonDefaults.shapes(), Modifier.size(IconButtonDefaults.largeContainerSize()),
        ) { IconSwap(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", Modifier.size(IconButtonDefaults.largeIconSize)) }
        IconButton({ player.seekTo((player.currentPosition + step).coerceAtMost(length)) }) { Icon(if (step == 10_000L) Icons.Rounded.Forward10 else Icons.Rounded.Forward30, "Forward $seconds seconds") }
        IconButton({ after?.invoke() }, enabled = after != null) { Icon(Icons.Rounded.SkipNext, "Next") }
        }
        Resumed(resumed, Modifier, { resumed = 0 }) { player.seekTo(0); resumed = 0 }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(0.75f to "0.75×", 1f to "1×", 1.25f to "1.25×", 1.5f to "1.5×", 2f to "2×").forEach { (value, label) ->
                FilterChip(speed == value, { speed = value; player.setPlaybackSpeed(value) }, { Text(label) })
            }
        }
    }
}

@Composable
private fun PdfPages(file: DriveFile, source: ViewerSource) {
    // Pages are read out of Telegram as they come into view, so a long book opens as fast as a letter.
    var attempt by remember { mutableIntStateOf(0) }
    val opened by produceState<Result<PdfDocument>?>(null, file.id, attempt) {
        value = null
        value = try {
            withContext(Dispatchers.IO) { Result.success(PdfDocument(source.descriptor(file))) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            Result.failure(IllegalStateException("It has a password.", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    val document = opened?.getOrNull()
    DisposableEffect(document) { onDispose { document?.close() } }
    if (opened == null) return Box(Modifier.fillMaxSize(), Alignment.Center) { LoadingIndicator(Modifier.size(72.dp)) }
    if (document == null) return Plain(file, opened?.exceptionOrNull()?.message ?: "It couldn't be opened.") { Button({ attempt++ }) { Text("Try again") } }
    var width by remember { mutableIntStateOf(0) }
    LazyColumn(
        Modifier.fillMaxSize().onSizeChanged { width = it.width }, contentPadding = PaddingValues(12.dp, 112.dp, 12.dp, 112.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(document.pageCount) { index ->
            val page by produceState<Bitmap?>(null, index, width) { if (width > 0) value = document.render(index, width) }
            val bitmap = page
            if (bitmap != null) Image(bitmap.asImageBitmap(), "Page ${index + 1} of ${document.pageCount}", Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
            else Box(Modifier.fillMaxWidth().aspectRatio(0.7f).background(Color.White))
        }
    }
}

/** PdfRenderer allows one open page at a time and must not be closed under a page being drawn. */
private class PdfDocument(descriptor: ParcelFileDescriptor) {
    private val renderer = PdfRenderer(descriptor)
    private val lock = Mutex()
    @Volatile private var closed = false
    val pageCount = renderer.pageCount

    suspend fun render(index: Int, width: Int): Bitmap? = withContext(Dispatchers.IO) {
        lock.withLock {
            if (closed) return@withLock null
            renderer.openPage(index).use { page ->
                Bitmap.createBitmap(width, (width.toLong() * page.height / page.width).toInt().coerceIn(1, 8192), Bitmap.Config.ARGB_8888).also {
                    it.eraseColor(android.graphics.Color.WHITE)
                    page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                }
            }.also { if (closed) renderer.close() }
        }
    }

    fun close() {
        closed = true
        if (lock.tryLock()) renderer.close() // Otherwise the page being drawn closes it when done.
    }
}

@Composable
private fun TextPage(file: File) {
    val lines by produceState<List<String>?>(null, file) {
        value = withContext(Dispatchers.IO) {
            val room = CharArray(400_000)
            val read = file.bufferedReader().use { it.read(room) }.coerceAtLeast(0)
            String(room, 0, read).lines() + if (read == room.size) listOf("", "Only the beginning is shown. Open it in another app to read the rest.") else emptyList()
        }
    }
    SelectionContainer {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 112.dp, 20.dp, 112.dp)) {
            items(lines.orEmpty()) { Text(it, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace) }
        }
    }
}
