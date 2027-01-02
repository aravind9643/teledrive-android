package io.aravind9643.teledrive.data.remote.telegram

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import org.drinkless.tdlib.TdApi

/** The one door to Telegram. Everything above it can run against a fake channel in tests. */
interface TelegramGateway {
    val updates: SharedFlow<TdApi.Update>
    val connection: StateFlow<ConnectionStatus>

    /** Sends a request and suspends for its answer. Throws [TelegramException] when Telegram refuses. */
    suspend fun <T : TdApi.Object> call(function: TdApi.Function<T>): T
}

enum class ConnectionStatus { CONNECTING, READY, UPDATING, OFFLINE }

class TelegramException(val code: Int, override val message: String) : Exception(message) {
    /** Seconds Telegram asked us to wait, or null when this isn't a rate limit. */
    val retryAfterSeconds: Int?
        get() = RETRY_AFTER.find(message)?.groupValues?.get(1)?.toIntOrNull()

    val isNotFound: Boolean get() = code == 404 || message.contains("not found", ignoreCase = true)

    /** Asking again won't help: the request itself was turned down. */
    val isPermanent: Boolean get() = retryAfterSeconds == null && code in setOf(400, 403, 404, 406)

    private companion object {
        val RETRY_AFTER = Regex("(?:retry after |FLOOD_WAIT_)(\\d+)", RegexOption.IGNORE_CASE)
    }
}

/** For lookups where "there is none" is an answer. Other failures still throw. */
suspend fun <T : TdApi.Object> TelegramGateway.callOrNull(function: TdApi.Function<T>): T? = try {
    call(function)
} catch (e: TelegramException) {
    if (e.code == 400 || e.code == 404) null else throw e
}
