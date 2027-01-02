package io.aravind9643.teledrive.ui.components

import io.aravind9643.core.ui.components.ActionRow
import io.aravind9643.core.ui.components.CoreTopBar
import io.aravind9643.core.ui.components.rowColors
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import java.io.File
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import coil3.compose.AsyncImage
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.ui.theme.FolderStyle
import io.aravind9643.teledrive.ui.theme.style

/** Looks up a file's preview picture. Screens stay free of the data layer this way. */
val LocalThumbnails = staticCompositionLocalOf<suspend (DriveFile) -> String?> { { null } }

val LocalOfflineFolders = staticCompositionLocalOf<Set<String>> { emptySet() }

/** Files whose originals are on this phone too. */
val LocalOnPhone = staticCompositionLocalOf<Set<String>> { emptySet() }

/** Makes a folder by name inside another, and hands back its id. Null where folders can't be made. */
val LocalNewFolder = staticCompositionLocalOf<((name: String, parentId: String?, onMade: (String) -> Unit) -> Unit)?> { null }

val LocalRecentFolders = staticCompositionLocalOf<List<String>> { emptyList() }

val Gutter = 16.dp

@Composable
fun KindBadge(kind: FileKind, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    val style = kind.style
    ShapeIcon(style.icon, style.polygon, style.container, style.content, modifier, size)
}

@Composable
fun ShapeIcon(icon: ImageVector, polygon: RoundedPolygon, container: Color, content: Color, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    Box(modifier.size(size).clip(polygon.toShape()).background(container), Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.46f), tint = content)
    }
}

@Composable
fun FolderBadge(modifier: Modifier = Modifier, size: Dp = 48.dp) =
    ShapeIcon(FolderStyle.icon, MaterialShapes.Cookie4Sided, FolderStyle.container, FolderStyle.content, modifier, size)

/** The picture itself when there is one, otherwise the shape of its kind on a quiet ground. */
@Composable
fun Thumbnail(file: DriveFile, modifier: Modifier = Modifier, shape: Shape = RectangleShape, badge: Dp = 48.dp, bare: Boolean = false) {
    val load = LocalThumbnails.current
    var path by remember(file.id) { mutableStateOf(file.thumbnailPath) }
    LaunchedEffect(file.id, file.messageId) { load(file)?.let { path = it } }
    val source = path ?: file.localPath.takeIf { file.kind == FileKind.IMAGE }
    if (source != null) {
        AsyncImage(File(source), null, modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentScale = ContentScale.Crop)
    } else {
        Box(if (bare) modifier else modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh), Alignment.Center) {
            KindBadge(file.kind, size = badge)
        }
    }
}

@Composable
fun FileLead(file: DriveFile) {
    if (file.isMedia) Thumbnail(file, Modifier.size(48.dp), MaterialTheme.shapes.medium, bare = true) else KindBadge(file.kind)
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMediumEmphasized, color = MaterialTheme.colorScheme.onSurface)
        action()
    }
}

/**
 * A note in place of a list that has nothing in it yet. The library's EmptyState fills the screen, so it can't sit
 * inside a scrolling list or page; this one takes only the room it needs and looks the same.
 */
@Composable
fun InlineEmpty(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        Box(Modifier.size(80.dp).arrive().background(MaterialTheme.colorScheme.secondaryContainer, CircleShape), Alignment.Center) {
            Icon(icon, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Text(title, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleLargeEmphasized, textAlign = TextAlign.Center)
        Text(body, Modifier.widthIn(max = 320.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) Button(onAction, Modifier.padding(top = 12.dp)) { Text(action) }
    }
}

@Composable
fun DetailScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (androidx.compose.foundation.layout.PaddingValues) -> Unit,
) {
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection),
        topBar = { CoreTopBar(title, scroll, subtitle, onBack, actions) },
        floatingActionButton = floatingActionButton,
        content = content,
    )
}

/** A row of a joined group that only tells something. Rows that do something are the library's ActionRow. */
@Composable
fun InfoRow(
    title: String,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    lead: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) = SegmentedListItem(
    ListItemDefaults.segmentedShapes(index, count), modifier, leadingContent = lead, trailingContent = trailing,
    supportingContent = subtitle?.let { { Text(it) } }, colors = rowColors(),
) { Text(title) }

@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(ListItemDefaults.SegmentedGap), content = content)

@Composable
fun RowIcon(icon: ImageVector) = Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
