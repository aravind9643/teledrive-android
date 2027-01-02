package io.aravind9643.teledrive.feature.editor

import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.feature.viewer.ViewerSource
import io.aravind9643.teledrive.ui.theme.DarkTheme
import io.aravind9643.core.ui.motion.Appear
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedContent
import coil3.size.Precision
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import io.aravind9643.core.ui.motion.PageSwitch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How light and colours are changed. All run from -1 to 1, and 0 leaves the picture as it is. */
data class Look(val light: Float = 0f, val contrast: Float = 0f, val colour: Float = 0f, val warmth: Float = 0f) {
    fun matrix(): ColorMatrix {
        val matrix = ColorMatrix().apply { setSaturation(1f + colour) }
        val gain = 1f + contrast * 0.6f
        val shift = 127.5f * (1 - gain) + light * 90f
        matrix.postConcat(ColorMatrix(floatArrayOf(gain, 0f, 0f, 0f, shift + warmth * 28f, 0f, gain, 0f, 0f, shift, 0f, 0f, gain, 0f, shift - warmth * 28f, 0f, 0f, 0f, 1f, 0f)))
        return matrix
    }
}

val LOOKS = listOf(
    "None" to Look(), "Vivid" to Look(contrast = 0.25f, colour = 0.4f), "Warm" to Look(0.05f, 0.1f, 0.1f, 0.7f), "Cool" to Look(0.05f, 0.1f, 0f, -0.7f),
    "Soft" to Look(0.15f, -0.35f, -0.15f, 0.1f), "Mono" to Look(contrast = 0.15f, colour = -1f),
)

private val WHOLE = Rect(0f, 0f, 1f, 1f)
private const val SMALLEST = 0.1f

/** The largest piece of a picture [width] by [height] with sides in this [ratio], from its middle. All in parts of the whole. */
fun cropTo(ratio: Float?, width: Int, height: Int): Rect {
    if (ratio == null) return WHOLE
    val own = width.toFloat() / height
    val wide = if (ratio >= own) 1f else ratio / own
    val high = if (ratio >= own) own / ratio else 1f
    return Rect(Offset((1 - wide) / 2, (1 - high) / 2), Size(wide, high))
}

/** Moves the corner at [x] and [y], each -1 or 1, or the whole frame when both are 0. It never leaves the picture. */
fun dragCrop(crop: Rect, x: Int, y: Int, by: Offset): Rect {
    if (x == 0) return crop.translate(by.x.coerceIn(-crop.left, 1 - crop.right), by.y.coerceIn(-crop.top, 1 - crop.bottom))
    return Rect(
        if (x < 0) (crop.left + by.x).coerceIn(0f, crop.right - SMALLEST) else crop.left,
        if (y < 0) (crop.top + by.y).coerceIn(0f, crop.bottom - SMALLEST) else crop.top,
        if (x > 0) (crop.right + by.x).coerceIn(crop.left + SMALLEST, 1f) else crop.right,
        if (y > 0) (crop.bottom + by.y).coerceIn(crop.top + SMALLEST, 1f) else crop.bottom,
    )
}

fun finished(picture: Bitmap, crop: Rect, look: Look): Bitmap {
    val left = (crop.left * picture.width).toInt().coerceIn(0, picture.width - 1)
    val top = (crop.top * picture.height).toInt().coerceIn(0, picture.height - 1)
    val out = Bitmap.createBitmap((crop.width * picture.width).toInt().coerceIn(1, picture.width - left), (crop.height * picture.height).toInt().coerceIn(1, picture.height - top), Bitmap.Config.ARGB_8888)
    Canvas(out).apply {
        drawColor(android.graphics.Color.WHITE) // A JPEG has no see-through parts.
        drawBitmap(picture, -left.toFloat(), -top.toFloat(), Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(look.matrix()) })
    }
    return out
}

private enum class EditTab(val label: String) { CROP("Crop"), ADJUST("Adjust"), FILTERS("Filters") }

/** Crops, turns and recolours a photo. The result is a new file, and the original stays as it was. */
@Composable
fun EditorScreen(file: DriveFile, source: ViewerSource, onClose: () -> Unit, onSave: suspend (Bitmap) -> Unit) = DarkTheme {
    BackHandler { onClose() }
    val context = LocalContext.current
    val loaded by produceState<Result<Bitmap>?>(null, file.id) {
        value = try {
            val request = ImageRequest.Builder(context).data(source.fetch(file) {}).size(4096, 4096).precision(Precision.INEXACT).allowHardware(false).build()
            when (val answer = SingletonImageLoader.get(context).execute(request)) {
                is SuccessResult -> Result.success(answer.image.toBitmap())
                else -> Result.failure(IllegalStateException())
            }
        } catch (e: CancellationException) { throw e } catch (e: Throwable) { Result.failure(e) }
    }
    var turned by remember { mutableStateOf<Bitmap?>(null) }
    val picture = turned ?: loaded?.getOrNull()
    var tab by remember { mutableStateOf(EditTab.CROP) }
    var crop by remember { mutableStateOf(WHOLE) }
    var ratio by remember { mutableStateOf<String?>(null) }
    var look by remember { mutableStateOf(Look()) }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun turn(matrix: Matrix) {
        val from = picture ?: return
        busy = true
        scope.launch {
            runCatching { withContext(Dispatchers.Default) { Bitmap.createBitmap(from, 0, 0, from.width, from.height, matrix, true) } }
                .onSuccess { turned = it; crop = WHOLE; ratio = null }.onFailure { problem = "This photo is too large to turn on this phone." }
            busy = false
        }
    }
    Surface(Modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClose) { Icon(Icons.Rounded.Close, "Close without saving") }
                Spacer(Modifier.weight(1f))
                TextButton({ turned = null; crop = WHOLE; ratio = null; look = Look() }, enabled = turned != null || crop != WHOLE || look != Look()) { Text("Reset") }
                Button({
                    val from = picture ?: return@Button
                    busy = true
                    scope.launch {
                        try {
                            onSave(withContext(Dispatchers.Default) { finished(from, crop, look) })
                            onClose()
                        } catch (e: CancellationException) { throw e } catch (e: Throwable) { problem = "The copy couldn't be saved. Try again." }
                        busy = false
                    }
                }, enabled = picture != null && !busy && (turned != null || crop != WHOLE || look != Look())) { Text("Save copy") }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(20.dp), Alignment.Center) {
                when {
                    picture != null -> Picture(picture, look, crop, tab == EditTab.CROP) { next, moved -> crop = next; if (!moved) ratio = null }
                    loaded?.isFailure == true -> Text("TeleDrive can't edit this kind of picture.")
                }
                if (busy || loaded == null) LoadingIndicator(Modifier.size(72.dp))
            }
            Appear(problem) { Text(it, Modifier.padding(horizontal = 24.dp), color = MaterialTheme.colorScheme.error) }
            Box(Modifier.fillMaxWidth().heightIn(min = 208.dp).padding(horizontal = 16.dp), Alignment.Center) {
                PageSwitch(tab, { it.ordinal }) { shown -> when (shown) {
                    EditTab.CROP -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row {
                            TextButton({ turn(Matrix().apply { postRotate(90f) }) }, enabled = !busy) { Icon(Icons.Rounded.RotateRight, null); Text("Turn", Modifier.padding(start = 8.dp)) }
                            TextButton({ turn(Matrix().apply { postScale(-1f, 1f) }) }, enabled = !busy) { Icon(Icons.Rounded.Flip, null); Text("Mirror", Modifier.padding(start = 8.dp)) }
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                            listOf("Whole" to null, "Square" to 1f, "4:3" to 4f / 3, "3:4" to 3f / 4, "16:9" to 16f / 9, "9:16" to 9f / 16).forEach { (label, sides) ->
                                FilterChip(ratio == label, { picture?.let { crop = cropTo(sides, it.width, it.height); ratio = label } }, { Text(label) })
                            }
                        }
                    }
                    EditTab.ADJUST -> Column {
                        Adjust("Light", look.light) { look = look.copy(light = it) }
                        Adjust("Contrast", look.contrast) { look = look.copy(contrast = it) }
                        Adjust("Colour", look.colour) { look = look.copy(colour = it) }
                        Adjust("Warmth", look.warmth) { look = look.copy(warmth = it) }
                    }
                    EditTab.FILTERS -> Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                        LOOKS.forEach { (label, preset) -> FilterChip(look == preset, { look = preset }, { Text(label) }) }
                    }
                } }
            }
            Row(Modifier.fillMaxWidth().padding(8.dp), Arrangement.Center) {
                EditTab.entries.forEach { item -> TextButton({ tab = item }) { Text(item.label, color = animateColorAsState(if (tab == item) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.7f), label = "tab").value) } }
            }
        }
    }
}

@Composable
private fun Adjust(label: String, value: Float, onChange: (Float) -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.width(88.dp), style = MaterialTheme.typography.labelLarge)
    Slider(value, onChange, Modifier.weight(1f).semantics { contentDescription = label }, valueRange = -1f..1f)
}

@Composable
private fun Picture(bitmap: Bitmap, look: Look, crop: Rect, framing: Boolean, onCrop: (Rect, moved: Boolean) -> Unit) = BoxWithConstraints(contentAlignment = Alignment.Center) {
    val sides = bitmap.width.toFloat() / bitmap.height
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val frame by rememberUpdatedState(crop)
    val report by rememberUpdatedState(onCrop)
    Box(Modifier.aspectRatio(sides, matchHeightConstraintsFirst = maxWidth / maxHeight > sides)) {
        Image(image, "The photo being edited", Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, colorFilter = ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(look.matrix().array)))
        Canvas(Modifier.fillMaxSize().pointerInput(framing) {
            if (!framing) return@pointerInput
            var x = 0
            var y = 0
            detectDragGestures(onDragStart = { at ->
                val reach = 36.dp.toPx()
                val corner = listOf(-1 to -1, 1 to -1, -1 to 1, 1 to 1).minBy { (cx, cy) -> (corner(frame, cx, cy, size.width, size.height) - at).getDistance() }
                val near = (corner(frame, corner.first, corner.second, size.width, size.height) - at).getDistance() <= reach
                x = if (near) corner.first else 0
                y = if (near) corner.second else 0
            }) { change, by ->
                change.consume()
                report(dragCrop(frame, x, y, Offset(by.x / size.width, by.y / size.height)), x == 0)
            }
        }) {
            val area = Rect(crop.left * size.width, crop.top * size.height, crop.right * size.width, crop.bottom * size.height)
            val shade = Color.Black.copy(alpha = 0.6f)
            drawRect(shade, Offset.Zero, Size(size.width, area.top))
            drawRect(shade, Offset(0f, area.bottom), Size(size.width, size.height - area.bottom))
            drawRect(shade, Offset(0f, area.top), Size(area.left, area.height))
            drawRect(shade, Offset(area.right, area.top), Size(size.width - area.right, area.height))
            if (framing) {
                drawRect(Color.White, area.topLeft, area.size, style = Stroke(2.dp.toPx()))
                for (third in 1..2) {
                    val line = Color.White.copy(alpha = 0.4f)
                    drawLine(line, Offset(area.left + area.width * third / 3, area.top), Offset(area.left + area.width * third / 3, area.bottom))
                    drawLine(line, Offset(area.left, area.top + area.height * third / 3), Offset(area.right, area.top + area.height * third / 3))
                }
                listOf(area.topLeft, area.topRight, area.bottomLeft, area.bottomRight).forEach { drawCircle(Color.White, 7.dp.toPx(), it) }
            }
        }
    }
}

private fun corner(crop: Rect, x: Int, y: Int, width: Int, height: Int) = Offset((if (x < 0) crop.left else crop.right) * width, (if (y < 0) crop.top else crop.bottom) * height)
