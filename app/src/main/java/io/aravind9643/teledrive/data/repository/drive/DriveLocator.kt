package io.aravind9643.teledrive.data.repository.drive

import io.aravind9643.teledrive.data.model.DriveIds
import io.aravind9643.teledrive.data.prefs.CheckpointStore
import io.aravind9643.teledrive.data.remote.protocol.CaptionProtocol
import io.aravind9643.teledrive.data.remote.telegram.DriveRecord
import io.aravind9643.teledrive.data.remote.telegram.MessageCodec
import io.aravind9643.teledrive.data.remote.telegram.MessageSender
import io.aravind9643.teledrive.data.remote.telegram.TelegramException
import io.aravind9643.teledrive.data.remote.telegram.TelegramGateway
import io.aravind9643.teledrive.data.remote.telegram.callOrNull
import org.drinkless.tdlib.TdApi

data class DriveAnchor(
    val chatId: Long,
    val title: String,
    val driveId: String,
    val markerMessageId: Long,
    val indexMessageId: Long,
)

/** Finds the channel that holds the drive, or makes one for an account that has none. */
class DriveLocator(
    private val gateway: TelegramGateway,
    private val sender: MessageSender,
    private val checkpoints: CheckpointStore,
) {
    /**
     * A drive is created only after a complete search came back empty. Any error on the way is
     * thrown instead: a dropped connection must never be mistaken for "this account has no drive".
     */
    suspend fun locate(): DriveAnchor {
        val saved = checkpoints.read()
        val anchor = saved.chatId.takeIf { it != 0L }?.let { inspect(it, saved.driveMessageId) } ?: search() ?: create()
        checkpoints.update {
            val sameDrive = it.driveId == anchor.driveId
            it.copy(
                chatId = anchor.chatId,
                driveMessageId = anchor.markerMessageId,
                driveId = anchor.driveId,
                indexMessageId = anchor.indexMessageId,
                newestMessageId = if (sameDrive) it.newestMessageId else 0L,
                lastFullSyncAt = if (sameDrive) it.lastFullSyncAt else 0L,
            )
        }
        return anchor
    }

    private suspend fun search(): DriveAnchor? {
        for (list in listOf(TdApi.ChatListArchive(), TdApi.ChatListMain())) {
            loadAll(list)
            for (chatId in gateway.call(TdApi.GetChats(list, 10_000)).chatIds) inspect(chatId, 0L)?.let { return it }
        }
        return null
    }

    private suspend fun loadAll(list: TdApi.ChatList) {
        while (true) {
            try {
                gateway.call(TdApi.LoadChats(list, 100))
            } catch (e: TelegramException) {
                if (e.code == 404) return // Telegram's way of saying there are no more.
                throw e
            }
        }
    }

    private suspend fun inspect(chatId: Long, knownMarker: Long): DriveAnchor? {
        val chat = gateway.callOrNull(TdApi.GetChat(chatId)) ?: return null
        val type = chat.type as? TdApi.ChatTypeSupergroup ?: return null
        if (!type.isChannel) return null
        val channel = gateway.callOrNull(TdApi.GetSupergroup(type.supergroupId)) ?: return null
        if (channel.status !is TdApi.ChatMemberStatusCreator) return null

        fun anchor(message: TdApi.Message?): DriveAnchor? =
            (message?.let(MessageCodec::decode) as? DriveRecord.Marker)?.let {
                DriveAnchor(chatId, chat.title, it.driveId, message.id, it.indexMessageId)
            }

        if (knownMarker != 0L) anchor(gateway.callOrNull(TdApi.GetMessage(chatId, knownMarker)))?.let { return it }
        anchor(gateway.callOrNull(TdApi.GetChatPinnedMessage(chatId)))?.let { return it }
        val found = gateway.callOrNull(TdApi.SearchChatMessages(chatId, null, CaptionProtocol.KIND_DRIVE, null, 0L, 0, 10, null))
        return found?.messages?.firstNotNullOfOrNull(::anchor)?.also { pin(it) }
    }

    private suspend fun create(): DriveAnchor {
        val chat = gateway.call(
            TdApi.CreateNewSupergroupChat("TeleDrive", false, true, "Your files, kept by TeleDrive. Deleting a message here deletes that file.", null, 0, false),
        )
        gateway.callOrNull(TdApi.AddChatToList(chat.id, TdApi.ChatListArchive()))
        val driveId = DriveIds.newId()
        val marker = sender.send(chat.id, MessageCodec.text(CaptionProtocol.encodeDrive(driveId)))
        return DriveAnchor(chat.id, chat.title, driveId, marker.id, 0L).also { pin(it) }
    }

    suspend fun pin(anchor: DriveAnchor) {
        gateway.callOrNull(TdApi.PinChatMessage(anchor.chatId, anchor.markerMessageId, true, false))
    }
}
