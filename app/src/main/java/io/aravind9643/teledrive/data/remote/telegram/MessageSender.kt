package io.aravind9643.teledrive.data.remote.telegram

import io.aravind9643.teledrive.data.remote.protocol.CaptionProtocol
import io.aravind9643.teledrive.data.remote.protocol.CaptionProtocol.ParsedRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.drinkless.tdlib.TdApi
import java.util.concurrent.ConcurrentHashMap

/**
 * Sends messages and waits until Telegram has them.
 *
 * `SendMessage` answers at once with a temporary message while the upload has barely begun. The
 * real message, with the id that lasts, comes later in `UpdateMessageSendSucceeded`.
 */
class MessageSender(private val gateway: TelegramGateway, scope: CoroutineScope) {
    private val outcomes = ConcurrentHashMap<Long, CompletableDeferred<TdApi.Message>>()
    private val inFlight: MutableSet<String> = ConcurrentHashMap.newKeySet()

    init {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            gateway.updates.collect { update ->
                when (update) {
                    is TdApi.UpdateMessageSendSucceeded -> outcome(update.oldMessageId).complete(update.message)
                    is TdApi.UpdateMessageSendFailed -> outcome(update.oldMessageId)
                        .completeExceptionally(TelegramException(update.error.code, update.error.message))
                    is TdApi.UpdateNewMessage -> dropStray(update.message, scope)
                }
            }
        }
    }

    /** [onStarted] gets the temporary message, whose file reports the upload's progress. */
    suspend fun send(
        chatId: Long,
        content: TdApi.InputMessageContent,
        key: String? = null,
        onStarted: (TdApi.Message) -> Unit = {},
    ): TdApi.Message {
        key?.let(inFlight::add)
        try {
            val options = TdApi.MessageSendOptions().apply { disableNotification = true }
            val draft = gateway.call(TdApi.SendMessage(chatId, null, null, options, null, content))
            if (draft.sendingState == null) return draft
            onStarted(draft)
            try {
                return outcome(draft.id).await()
            } catch (e: CancellationException) {
                // Deleting a message that is still going out is how TDLib calls off its upload.
                withContext(NonCancellable) {
                    runCatching { gateway.call(TdApi.DeleteMessages(chatId, longArrayOf(draft.id), true)) }
                }
                throw e
            } finally {
                outcomes.remove(draft.id)
            }
        } finally {
            key?.let(inFlight::remove)
        }
    }

    private fun outcome(id: Long) = outcomes.getOrPut(id) { CompletableDeferred() }

    /**
     * After the app is killed mid-upload TDLib picks the send up again by itself. The transfer
     * queue resumes it too, so the one nobody here started is called off to avoid a second copy.
     */
    private fun dropStray(message: TdApi.Message, scope: CoroutineScope) {
        if (message.sendingState !is TdApi.MessageSendingStatePending) return
        val caption = (message.content as? TdApi.MessageDocument)?.caption?.text ?: return
        val key = when (val record = CaptionProtocol.parse(caption)) {
            is ParsedRecord.File -> partKey(record.id, 0)
            is ParsedRecord.Part -> partKey(record.fileId, record.partNumber - 1)
            else -> return
        }
        if (key in inFlight) return
        scope.launch {
            runCatching { gateway.call(TdApi.DeleteMessages(message.chatId, longArrayOf(message.id), true)) }
        }
    }

    companion object {
        fun partKey(fileId: String, partIndex: Int) = "$fileId/$partIndex"
    }
}
