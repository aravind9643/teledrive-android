package io.aravind9643.teledrive.data.repository

import io.aravind9643.teledrive.data.local.DriveDao
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveIds
import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.data.remote.protocol.CaptionProtocol
import io.aravind9643.teledrive.data.remote.telegram.MessageCodec
import io.aravind9643.teledrive.data.remote.telegram.MessageSender
import io.aravind9643.teledrive.data.remote.telegram.TelegramGateway
import io.aravind9643.teledrive.data.remote.telegram.callOrNull
import org.drinkless.tdlib.TdApi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TelegramChat(val id: Long, val title: String, val kind: String, val canSend: Boolean, val canCopy: Boolean)

/** A file in someone's chat, as it could come into the drive. */
data class ChatMedia(val messageId: Long, val name: String, val sizeBytes: Long, val mimeType: String, val sentAt: Long, val durationSec: Int?) {
    val kind get() = FileKind.from(name, mimeType)
}

enum class ChatMediaKind(val label: String) { MEDIA("Photos and videos"), FILES("Files"), MUSIC("Music") }

/** Sends drive files to chats and saves files from chats. Telegram copies them itself, so nothing is uploaded. */
class TelegramChats(
    private val gateway: TelegramGateway,
    private val sender: MessageSender,
    private val dao: DriveDao,
    private val driveChat: suspend () -> Long,
) {
    suspend fun search(query: String): List<TelegramChat> {
        val ids = if (query.isBlank()) {
            // Telegram loads its chat list bit by bit and answers 404 at the end of it.
            gateway.callOrNull(TdApi.LoadChats(TdApi.ChatListMain(), 60))
            gateway.call(TdApi.GetChats(TdApi.ChatListMain(), 60)).chatIds.toList()
        } else {
            val near = gateway.call(TdApi.SearchChats(query, null, 40)).chatIds.toList()
            near + gateway.callOrNull(TdApi.SearchChatsOnServer(query, null, 20))?.chatIds?.toList().orEmpty()
        }
        val drive = driveChat()
        return ids.distinct().filter { it != drive }.mapNotNull { id -> gateway.callOrNull(TdApi.GetChat(id))?.let { describe(it) } }
    }

    private suspend fun describe(chat: TdApi.Chat): TelegramChat {
        val type = chat.type
        val channel = type is TdApi.ChatTypeSupergroup && type.isChannel
        val kind = when {
            channel -> "Channel"
            type is TdApi.ChatTypePrivate -> if (type.userId == gateway.callOrNull(TdApi.GetMe())?.id) "Saved Messages" else "Private chat"
            type is TdApi.ChatTypeSecret -> "Secret chat"
            else -> "Group"
        }
        // In a channel the general permissions don't speak for its admins.
        val status = if (channel) gateway.callOrNull(TdApi.GetSupergroup((type as TdApi.ChatTypeSupergroup).supergroupId))?.status else null
        val canSend = if (channel) status is TdApi.ChatMemberStatusCreator || status is TdApi.ChatMemberStatusAdministrator && status.rights.canPostMessages
        else chat.permissions.canSendDocuments
        val title = if (kind == "Saved Messages") kind else chat.title.ifBlank { "Deleted account" }
        return TelegramChat(chat.id, title, if (kind == "Saved Messages") "Only you" else kind, canSend, canCopy = !chat.hasProtectedContent && type !is TdApi.ChatTypeSecret)
    }

    /** Sends copies in the order given. Returns how many messages Telegram didn't take. */
    suspend fun send(files: List<DriveFile>, target: Long): Int {
        val messages = files.flatMap { file -> if (file.partCount > 1) dao.parts(file.id).map { it.messageId } else listOf(file.messageId) }.filter { it != 0L }
        val from = driveChat()
        return rising(messages).sumOf { run ->
            gateway.call(TdApi.ForwardMessages(target, null, from, run.toLongArray(), null, true, true)).messages.count { it == null }
        }
    }

    class Page(val items: List<ChatMedia>, val next: Long)

    suspend fun media(chatId: Long, kind: ChatMediaKind, query: String, from: Long): Page {
        val filter = when (kind) {
            ChatMediaKind.MEDIA -> TdApi.SearchMessagesFilterPhotoAndVideo()
            ChatMediaKind.FILES -> TdApi.SearchMessagesFilterDocument()
            ChatMediaKind.MUSIC -> TdApi.SearchMessagesFilterAudio()
        }
        val found = gateway.call(TdApi.SearchChatMessages(chatId, null, query, null, from, 0, 60, filter))
        return Page(found.messages.mapNotNull(::describe), found.nextFromMessageId)
    }

    private fun describe(message: TdApi.Message): ChatMedia? {
        val media = MessageCodec.media(message) ?: return null
        val at = message.date * 1000L
        val stamp = SimpleDateFormat("yyyy-MM-dd HH.mm.ss", Locale.US).format(Date(at))
        // Telegram's own names for these are only message numbers.
        val name = if (message.id.toString() in media.name) "${media.name.substringBefore(' ')} $stamp.${media.name.substringAfterLast('.', "bin")}" else media.name
        return ChatMedia(message.id, name, media.file.size.takeIf { it > 0 } ?: media.file.expectedSize, media.mimeType, at, media.durationSec)
    }

    suspend fun save(chatId: Long, items: List<ChatMedia>, folderId: String?, onEach: (Int) -> Unit): Int {
        val drive = driveChat()
        val folder = folderId?.let { dao.folder(it)?.name }
        var saved = 0
        for (item in items.sortedBy { it.messageId }) {
            val file = DriveFile(
                id = DriveIds.newId(), name = item.name, folderId = folderId, mimeType = item.mimeType, sizeBytes = item.sizeBytes,
                durationSec = item.durationSec, takenAt = item.sentAt.takeIf { item.kind == FileKind.IMAGE || item.kind == FileKind.VIDEO },
            )
            val copy = TdApi.MessageCopyOptions(true, true, MessageCodec.format(CaptionProtocol.encodeFile(file, folder)), false)
            sender.send(drive, TdApi.InputMessageForwarded(chatId, item.messageId, false, false, 0, copy))
            onEach(++saved)
        }
        return saved
    }

    companion object {
        /** Telegram forwards only in rising order, so a sequence is cut wherever it falls. */
        fun rising(ids: List<Long>, limit: Int = 100): List<List<Long>> {
            val runs = ArrayList<ArrayList<Long>>()
            for (id in ids) {
                val run = runs.lastOrNull()
                if (run == null || id <= run.last() || run.size == limit) runs += arrayListOf(id) else run += id
            }
            return runs
        }
    }
}
