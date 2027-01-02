package io.aravind9643.teledrive.ui.theme

import io.aravind9643.teledrive.data.model.FileKind
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.graphics.shapes.RoundedPolygon

/**
 * How a kind of file looks everywhere: a shape, a glyph and a colour. The outline alone tells
 * kinds apart, so nothing depends on seeing the colour. Colours are roles of the shared theme, so they
 * follow the accent, the wallpaper and dark mode like everything else.
 */
class KindStyle(
    val label: String,
    val icon: ImageVector,
    val polygon: RoundedPolygon,
    private val ground: ColorScheme.() -> Color,
    private val ink: ColorScheme.() -> Color,
) {
    val container: Color @Composable get() = MaterialTheme.colorScheme.ground()
    val content: Color @Composable get() = MaterialTheme.colorScheme.ink()
}

val FileKind.style: KindStyle
    get() = when (this) {
        FileKind.IMAGE -> ImageStyle
        FileKind.VIDEO -> VideoStyle
        FileKind.AUDIO -> AudioStyle
        FileKind.DOCUMENT -> DocumentStyle
        FileKind.ARCHIVE -> ArchiveStyle
        FileKind.APP -> AppStyle
        FileKind.OTHER -> OtherStyle
    }

private val ImageStyle = KindStyle("Photos", Icons.Rounded.Image, MaterialShapes.Cookie6Sided, { tertiaryContainer }, { onTertiaryContainer })
private val VideoStyle = KindStyle("Videos", Icons.Rounded.PlayArrow, MaterialShapes.Arch, { secondaryContainer }, { onSecondaryContainer })
private val AudioStyle = KindStyle("Audio", Icons.Rounded.MusicNote, MaterialShapes.Flower, { primaryFixedDim }, { onPrimaryFixed })
private val DocumentStyle = KindStyle("Documents", Icons.AutoMirrored.Rounded.Article, MaterialShapes.Slanted, { secondaryFixedDim }, { onSecondaryFixed })
private val ArchiveStyle = KindStyle("Archives", Icons.Rounded.Inventory2, MaterialShapes.Gem, { tertiaryFixedDim }, { onTertiaryFixed })
private val AppStyle = KindStyle("Apps", Icons.Rounded.Android, MaterialShapes.Clover4Leaf, { surfaceContainerHighest }, { primary })
private val OtherStyle = KindStyle("Other", Icons.Rounded.InsertDriveFile, MaterialShapes.Circle, { surfaceContainerHighest }, { onSurfaceVariant })

object FolderStyle {
    val icon = Icons.Rounded.Folder
    val container: Color @Composable get() = MaterialTheme.colorScheme.primaryContainer
    val content: Color @Composable get() = MaterialTheme.colorScheme.onPrimaryContainer
}
