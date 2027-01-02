package io.aravind9643.teledrive.ui.components

import io.aravind9643.teledrive.data.repository.TelegramChat
import io.aravind9643.core.ui.components.ActionRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

val LocalChatSearch = staticCompositionLocalOf<suspend (String) -> List<TelegramChat>> { { emptyList() } }

@Composable
fun ChatPicker(title: String, accepts: (TelegramChat) -> Boolean, onClose: () -> Unit, onPick: (TelegramChat) -> Unit) =
    ModalBottomSheet(onClose, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        Column(Modifier.padding(horizontal = Gutter).heightIn(min = 420.dp)) {
            Text(title, Modifier.padding(bottom = 12.dp), style = MaterialTheme.typography.titleLargeEmphasized)
            ChatList(accepts) { onClose(); onPick(it) }
        }
    }

@Composable
fun ChatList(accepts: (TelegramChat) -> Boolean, onPick: (TelegramChat) -> Unit) {
    val find = LocalChatSearch.current
    var query by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    val chats by produceState<List<TelegramChat>?>(null, query) {
        delay(if (query.isEmpty()) 0 else 300)
        problem = null
        value = try {
            find(query.trim()).filter(accepts)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            problem = e.message ?: "No reply from Telegram."
            emptyList()
        }
    }
    OutlinedTextField(
        query, { query = it }, Modifier.fillMaxWidth().padding(bottom = 12.dp), placeholder = { Text("Find a chat") },
        leadingIcon = { Icon(Icons.Rounded.Search, null) }, singleLine = true, shape = MaterialTheme.shapes.extraLarge,
    )
    val found = chats
    when {
        found == null -> LoadingIndicator(Modifier.padding(48.dp).size(56.dp))
        found.isEmpty() -> Text(problem ?: "No chat fits.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap), horizontalAlignment = Alignment.CenterHorizontally) {
            itemsIndexed(found, key = { _, it -> it.id }) { index, chat ->
                val icon = when (chat.kind) {
                    "Only you" -> Icons.Rounded.Bookmark
                    "Channel" -> Icons.Rounded.Campaign
                    "Group" -> Icons.Rounded.Group
                    else -> Icons.AutoMirrored.Rounded.Chat
                }
                ActionRow(icon, chat.title, index, found.size, subtitle = chat.kind) { onPick(chat) }
            }
        }
    }
}
