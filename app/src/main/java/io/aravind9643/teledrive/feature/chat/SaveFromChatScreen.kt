package io.aravind9643.teledrive.feature.chat

import io.aravind9643.teledrive.data.repository.ChatMedia
import io.aravind9643.teledrive.data.repository.ChatMediaKind
import io.aravind9643.teledrive.data.repository.TelegramChat
import io.aravind9643.teledrive.data.repository.TelegramChats
import io.aravind9643.teledrive.data.repository.drive.DriveSnapshot
import io.aravind9643.teledrive.ui.components.ChatList
import io.aravind9643.teledrive.ui.components.FolderPicker
import io.aravind9643.teledrive.ui.components.Gutter
import io.aravind9643.teledrive.ui.components.KindBadge
import io.aravind9643.teledrive.util.Formatters
import io.aravind9643.core.ui.components.CorePage
import io.aravind9643.core.format.formatFileSize
import io.aravind9643.core.format.formatRelativeTime
import io.aravind9643.core.ui.components.ActionRow
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.aravind9643.core.ui.components.EmptyState
import androidx.compose.foundation.layout.Box
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

@Composable
fun SaveFromChatScreen(
    drive: DriveSnapshot, onBack: () -> Unit,
    load: suspend (chat: Long, kind: ChatMediaKind, query: String, from: Long) -> TelegramChats.Page,
    onSave: (TelegramChat, List<ChatMedia>, String?) -> Unit,
) {
    var chat by remember { mutableStateOf<TelegramChat?>(null) }
    BackHandler(chat != null) { chat = null }
    val open = chat
    if (open == null) CorePage("Save from a chat", onBack, subtitle = "Copies go straight into your drive") { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = Gutter)) { ChatList({ true }) { chat = it } }
    } else ChatFiles(open, drive, { chat = null }, load) { items, folder -> onSave(open, items, folder) }
}

@Composable
private fun ChatFiles(
    chat: TelegramChat, drive: DriveSnapshot, onBack: () -> Unit,
    load: suspend (Long, ChatMediaKind, String, Long) -> TelegramChats.Page, onSave: (List<ChatMedia>, String?) -> Unit,
) {
    var kind by remember { mutableStateOf(ChatMediaKind.MEDIA) }
    var query by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<ChatMedia>?>(null) }
    var next by remember { mutableLongStateOf(0L) }
    var page by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf(emptyMap<Long, ChatMedia>()) }
    var problem by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf(false) }

    suspend fun read(from: Long) = try {
        problem = null
        val found = load(chat.id, kind, query.trim(), from)
        next = found.next
        items = (if (from == 0L) emptyList() else items.orEmpty()).plus(found.items).distinctBy { it.messageId }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        problem = e.message ?: "No reply from Telegram."
        items = items.orEmpty()
    }
    LaunchedEffect(kind, query) {
        items = null
        if (query.isNotEmpty()) delay(300)
        read(0L)
    }
    LaunchedEffect(page) { if (page > 0 && next != 0L) read(next) }

    CorePage(
        chat.title, onBack, subtitle = chat.kind,
        floatingActionButton = {
            if (chosen.isNotEmpty()) ExtendedFloatingActionButton({ picking = true }) { Icon(Icons.Rounded.CloudDownload, null, Modifier.padding(end = 12.dp)); Text("Save ${chosen.size}") }
        },
    ) { padding ->
        if (!chat.canCopy) return@CorePage Box(Modifier.padding(padding)) { EmptyState(Icons.Rounded.Block, "Saving is turned off", "The people who run this chat don't let its content be copied.") }
        LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(Gutter, padding.calculateTopPadding(), Gutter, padding.calculateBottomPadding() + 104.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            item("search") {
                Column {
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search in this chat") }, leadingIcon = { Icon(Icons.Rounded.Search, null) }, singleLine = true, shape = MaterialTheme.shapes.extraLarge)
                    Row(Modifier.padding(vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
                        ChatMediaKind.entries.forEach { FilterChip(kind == it, { kind = it }, { Text(it.label) }) }
                    }
                }
            }
            val shown = items
            if (shown != null && shown.size > 1) item("all") {
                val all = shown.all { it.messageId in chosen }
                TextButton({ chosen = if (all) chosen - shown.map { it.messageId }.toSet() else chosen + shown.associateBy { it.messageId } }) { Text(if (all) "Clear these" else "Select these ${shown.size}") }
            }
            if (shown == null) item("busy") { LoadingIndicator(Modifier.padding(48.dp).size(56.dp)) }
            else {
                itemsIndexed(shown, key = { _, it -> it.messageId }) { index, item ->
                    val on = item.messageId in chosen
                    ActionRow(null, item.name, index, shown.size, subtitle = "${formatFileSize(item.sizeBytes)} · ${formatRelativeTime(item.sentAt)}", leading = { KindBadge(item.kind, size = 44.dp) }, trailing = { Checkbox(on, null) }) { chosen = if (on) chosen - item.messageId else chosen + (item.messageId to item) }
                }
                val trouble = problem
                if (trouble != null) item("problem") { Text(trouble, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error) }
                else if (shown.isEmpty()) item("empty") { EmptyState(Icons.Rounded.SearchOff, "Nothing here", "This chat has no files of this kind.", fill = false) }
                if (next != 0L) item("more") { TextButton({ page++ }, Modifier.fillMaxWidth()) { Text("Show older") } }
            }
        }
    }
    if (picking) FolderPicker("Save to", drive, { picking = false }) { folder ->
        onSave(chosen.values.toList(), folder)
        chosen = emptyMap()
    }
}
