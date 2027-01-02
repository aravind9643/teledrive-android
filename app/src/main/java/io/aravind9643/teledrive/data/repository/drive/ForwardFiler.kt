package io.aravind9643.teledrive.data.repository.drive

import io.aravind9643.teledrive.data.local.DriveDao
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.model.EditAction
import io.aravind9643.teledrive.data.prefs.PreferencesManager
import io.aravind9643.teledrive.data.remote.telegram.MessageCodec
import io.aravind9643.teledrive.data.remote.telegram.TelegramGateway
import io.aravind9643.teledrive.data.remote.telegram.callOrNull
import org.drinkless.tdlib.TdApi

/**
 * Files forwarded into the channel with a folder's name as their comment go into that folder.
 * `Wedding` and `Taxes/2026` name folders that exist, and a `#` in front makes what is missing.
 */
class ForwardFiler(
    private val gateway: TelegramGateway,
    private val dao: DriveDao,
    private val preferences: PreferencesManager,
    private val repository: () -> DriveRepository,
) {
    suspend fun run(chatId: Long) {
        val recent = gateway.call(TdApi.GetChatHistory(chatId, 0, 0, 60, false)).messages.filterNotNull().filter { it.sendingState == null }
        val since = preferences.forwardsSince()
        if (since == 0L) {
            // Nothing that was in the channel before the first look moves on its own.
            preferences.setForwardsSince(recent.maxOfOrNull { it.id } ?: 1L)
            return
        }
        for ((comment, files) in group(recent.filter { it.id > since })) {
            val text = (comment.content as TdApi.MessageText).text.text
            val target = resolve(text) ?: continue
            val rows = dao.files(files.map { "fwd_${it.id}" }).map { it.toModel() }
            if (rows.isEmpty()) continue
            repository().edit(rows, EditAction.MOVE, target)
            gateway.callOrNull(TdApi.DeleteMessages(chatId, longArrayOf(comment.id), true))
        }
    }

    private suspend fun resolve(text: String): String? {
        val (names, create) = address(text) ?: return null
        val folders = dao.folders().map { it.toModel() }.filter { it.trashedAt == null }
        find(names, folders)?.let { return it.id }
        return if (create) repository().ensurePath(names, null) else null
    }

    companion object {
        /** Each comment with the forwards sent right after it. */
        fun group(messages: List<TdApi.Message>): List<Pair<TdApi.Message, List<TdApi.Message>>> {
            val groups = ArrayList<Pair<TdApi.Message, ArrayList<TdApi.Message>>>()
            var open: Pair<TdApi.Message, ArrayList<TdApi.Message>>? = null
            for (message in messages.sortedBy { it.id }) {
                val record = MessageCodec.decode(message)
                val group = open
                open = when {
                    message.content is TdApi.MessageText && record == null -> (message to ArrayList<TdApi.Message>()).also { groups += it }
                    group != null && (record as? io.aravind9643.teledrive.data.remote.telegram.DriveRecord.File)?.file?.adopted == true && message.date - group.first.date <= 60 -> group.also { it.second += message }
                    else -> null
                }
            }
            return groups.filter { it.second.isNotEmpty() }
        }

        /** The folder names in a comment, and whether missing ones should be made. */
        fun address(text: String): Pair<List<String>, Boolean>? {
            val line = text.trim()
            if (line.isEmpty() || '\n' in line || line.length > 200) return null
            val names = line.removePrefix("#").split('/').map { it.trim() }.filter { it.isNotEmpty() }
            return if (names.isEmpty()) null else names to line.startsWith("#")
        }

        fun find(names: List<String>, folders: List<DriveFolder>): DriveFolder? {
            fun DriveFolder.named(name: String) = this.name.equals(name, ignoreCase = true)
            if (names.size == 1) return folders.filter { it.named(names[0]) }.minByOrNull { if (it.parentId == null) 0 else 1 }
            var at: DriveFolder? = null
            for (name in names) at = folders.firstOrNull { it.parentId == at?.id && it.named(name) } ?: return null
            return at
        }
    }
}
