package io.aravind9643.teledrive.ui.components

import io.aravind9643.teledrive.app.Load
import io.aravind9643.teledrive.data.model.LocalMediaFolder
import io.aravind9643.core.ui.components.ActionRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

@Composable
fun PhoneAlbumPicker(albums: Load<List<LocalMediaFolder>>, onClose: () -> Unit, onPick: (LocalMediaFolder) -> Unit) =
    ModalBottomSheet(onClose, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        LazyColumn(Modifier.padding(horizontal = Gutter), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            item {
                Text("Pick an album", style = MaterialTheme.typography.titleLargeEmphasized)
                Text("It becomes an album in Photos too. Photos already in your drive aren't sent again.", Modifier.padding(top = 4.dp, bottom = 12.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            when (albums) {
                Load.Busy -> item { LoadingIndicator(Modifier.padding(48.dp).size(56.dp)) }
                is Load.Failed -> item { Text(albums.reason, color = MaterialTheme.colorScheme.error) }
                is Load.Ready -> itemsIndexed(albums.value, key = { _, it -> it.bucketId }) { index, album ->
                    ActionRow(null, album.name, index, albums.value.size, subtitle = "${album.itemCount} items", leading = { AsyncImage(album.coverUri, null, Modifier.size(48.dp).clip(MaterialTheme.shapes.medium), contentScale = ContentScale.Crop) }) { onClose(); onPick(album) }
                }
            }
            item { Text("", Modifier.padding(bottom = 24.dp)) }
        }
    }
