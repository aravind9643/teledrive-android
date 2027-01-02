package io.aravind9643.teledrive.logic

import io.aravind9643.teledrive.data.prefs.CheckpointStore
import io.aravind9643.teledrive.data.prefs.DriveCheckpoint
import io.aravind9643.teledrive.data.remote.telegram.ConnectionStatus
import io.aravind9643.teledrive.data.remote.telegram.TelegramException
import io.aravind9643.teledrive.data.remote.telegram.TelegramGateway
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.drinkless.tdlib.TdApi
import java.io.File

class MemoryCheckpoints(private var value: DriveCheckpoint = DriveCheckpoint()) : CheckpointStore {
    override suspend fun read() = value
    override suspend fun update(change: (DriveCheckpoint) -> DriveCheckpoint) { value = change(value) }
}

/** A Telegram channel that behaves like the real one where it matters: sends finish later, under a new id. */
class FakeChannel(private val downloads: File) : TelegramGateway {
    override val updates = MutableSharedFlow<TdApi.Update>(extraBufferCapacity = 10_000)
    override val connection = MutableStateFlow(ConnectionStatus.READY)

    val messages = sortedMapOf<Long, TdApi.Message>()
    val bodies = HashMap<Int, ByteArray>()
    val calls = ArrayList<TdApi.Function<*>>()
    /** Drafts pile up here instead of completing while this is off. */
    var completeSends = true
    val drafts = ArrayList<TdApi.Message>()
    var pageSize = 100
    var photo: TdApi.ChatPhotoInfo? = null
    var failWith: (TdApi.Function<*>) -> TelegramException? = { null }
    private var nextId = 1000L
    private var nextFile = 1
    private var nextDraft = 1L

    @Suppress("UNCHECKED_CAST")
    override suspend fun <T : TdApi.Object> call(function: TdApi.Function<T>): T {
        synchronized(calls) { calls += function }
        failWith(function)?.let { throw it }
        return synchronized(this) { answer(function) } as T
    }

    private fun answer(f: TdApi.Function<*>): TdApi.Object = when (f) {
        is TdApi.SendMessage -> {
            val draft = message(nextDraft++, content(f.inputMessageContent)).apply { sendingState = TdApi.MessageSendingStatePending() }
            updates.tryEmit(TdApi.UpdateNewMessage(draft))
            if (completeSends) finish(draft) else drafts += draft
            draft
        }
        is TdApi.GetChatHistory -> {
            val page = messages.values.reversed().filter { f.fromMessageId == 0L || it.id < f.fromMessageId }.take(pageSize)
            TdApi.Messages(messages.size, page.toTypedArray())
        }
        is TdApi.GetMessages -> TdApi.Messages(0, f.messageIds.map { messages[it] }.toTypedArray())
        is TdApi.GetChat -> TdApi.Chat().also { it.id = f.chatId; it.photo = photo }
        is TdApi.SetChatPhoto -> TdApi.Ok().also { photo = TdApi.ChatPhotoInfo() }
        is TdApi.GetMessage -> messages[f.messageId] ?: throw TelegramException(404, "Not Found")
        is TdApi.EditMessageText -> messages.getValue(f.messageId).also { it.content = content(f.inputMessageContent) }
        is TdApi.EditMessageMedia -> messages.getValue(f.messageId).also { it.content = content(f.inputMessageContent) }
        is TdApi.EditMessageCaption -> messages.getValue(f.messageId).also { (it.content as TdApi.MessageDocument).caption = f.caption }
        is TdApi.DeleteMessages -> {
            f.messageIds.forEach { id -> messages.remove(id); drafts.removeAll { it.id == id } }
            TdApi.Ok()
        }
        is TdApi.DownloadFile -> TdApi.File().apply {
            val target = File(downloads, "${f.fileId}").apply { writeBytes(bodies.getValue(f.fileId)) }
            id = f.fileId
            local = TdApi.LocalFile().apply { path = target.path; isDownloadingCompleted = true }
            remote = TdApi.RemoteFile()
        }
        is TdApi.DeleteFile, is TdApi.CancelDownloadFile -> TdApi.Ok()
        else -> throw TelegramException(400, "The fake channel doesn't know ${f.javaClass.simpleName}")
    }

    fun finish(draft: TdApi.Message): TdApi.Message {
        val real = message(nextId++, draft.content)
        messages[real.id] = real
        updates.tryEmit(TdApi.UpdateMessageSendSucceeded(real, draft.id))
        return real
    }

    fun post(content: TdApi.InputMessageContent): TdApi.Message = message(nextId++, content(content)).also { messages[it.id] = it }

    private fun message(id: Long, content: TdApi.MessageContent) = TdApi.Message().also {
        it.id = id
        it.chatId = CHAT
        it.date = 1_700_000_000
        it.content = content
    }

    private fun content(input: TdApi.InputMessageContent): TdApi.MessageContent = when (input) {
        is TdApi.InputMessageText -> TdApi.MessageText(input.text, null, null)
        is TdApi.InputMessageDocument -> {
            val source = File((input.document.document as TdApi.InputFileLocal).path)
            val file = TdApi.File().apply {
                id = nextFile++
                bodies[id] = source.readBytes()
                size = source.length()
                local = TdApi.LocalFile()
                remote = TdApi.RemoteFile()
            }
            TdApi.MessageDocument(TdApi.Document(source.name, "application/octet-stream", null, null, file), input.caption)
        }
        else -> error("not used")
    }

    fun caption(id: Long): String = when (val c = messages.getValue(id).content) {
        is TdApi.MessageText -> c.text.text
        is TdApi.MessageDocument -> c.caption.text
        else -> ""
    }

    inline fun <reified F> count() = synchronized(calls) { calls.count { it is F } }

    companion object {
        const val CHAT = -100L
    }
}
