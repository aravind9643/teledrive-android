package io.aravind9643.teledrive.data.remote.telegram

import io.aravind9643.teledrive.BuildConfig
import io.aravind9643.teledrive.data.prefs.ApiCredentialsStore
import io.aravind9643.teledrive.data.prefs.TelegramApiCredentials
import android.content.Context
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class TelegramUser(val id: Long, val name: String, val handle: String, val phone: String) {
    val initials: String
        get() = name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "T" }
}

sealed interface AuthStep {
    data object Starting : AuthStep
    data object NeedsApiKeys : AuthStep
    data object Phone : AuthStep
    /** [resendAt] is when another code may be asked for. Zero means Telegram has no other way to send one. */
    data class Code(val phone: String, val sent: String = "", val resendAt: Long = 0L) : AuthStep
    /** Only the official app can take it from here. */
    data class Elsewhere(val title: String, val reason: String) : AuthStep
    data class Password(val hint: String) : AuthStep
    data class Qr(val link: String) : AuthStep
    data class SignedIn(val user: TelegramUser) : AuthStep
    data class Unsupported(val reason: String) : AuthStep
}

data class AuthState(
    val step: AuthStep = AuthStep.Starting,
    val busy: Boolean = false,
    val error: String? = null,
)

class TelegramClient(
    private val context: Context,
    private val credentials: ApiCredentialsStore,
    private val scope: CoroutineScope,
) : TelegramGateway {
    private val _auth = MutableStateFlow(AuthState())
    val auth: StateFlow<AuthState> = _auth.asStateFlow()

    private val _connection = MutableStateFlow(ConnectionStatus.CONNECTING)
    override val connection: StateFlow<ConnectionStatus> = _connection.asStateFlow()

    private val _updates = MutableSharedFlow<TdApi.Update>(extraBufferCapacity = Int.MAX_VALUE)
    override val updates: SharedFlow<TdApi.Update> = _updates.asSharedFlow()

    /** Keeps updates in the order TDLib sent them, whichever thread they arrive on. */
    private val inbox = Channel<TdApi.Update>(Channel.UNLIMITED)

    @Volatile private var client: Client? = null
    private var keys: TelegramApiCredentials? = null
    private var phone = ""

    init {
        scope.launch {
            for (update in inbox) {
                when (update) {
                    is TdApi.UpdateAuthorizationState -> onAuthorization(update.authorizationState)
                    is TdApi.UpdateConnectionState -> _connection.value = when (update.state) {
                        is TdApi.ConnectionStateReady -> ConnectionStatus.READY
                        is TdApi.ConnectionStateUpdating -> ConnectionStatus.UPDATING
                        is TdApi.ConnectionStateWaitingForNetwork -> ConnectionStatus.OFFLINE
                        else -> ConnectionStatus.CONNECTING
                    }
                }
                _updates.emit(update)
            }
        }
    }

    /** Starts TDLib once per process. Safe to call from the activity and from background work. */
    @Synchronized
    fun start() {
        if (client != null) return
        val saved = credentials.getCredentials()
        if (saved == null) {
            step(AuthStep.NeedsApiKeys)
            return
        }
        keys = saved
        step(AuthStep.Starting)
        try {
            Client.execute(TdApi.SetLogVerbosityLevel(1))
            client = Client.create({ if (it is TdApi.Update) inbox.trySend(it) }, null, null)
        } catch (e: LinkageError) {
            step(AuthStep.Unsupported("Telegram's library doesn't run on this phone (${Build.SUPPORTED_ABIS.first()})."))
        }
    }

    fun saveApiKeys(id: Int, hash: String) {
        val candidate = TelegramApiCredentials(id, hash.trim())
        if (!candidate.isValid) {
            fail("Check both values. The API ID is a number and the hash has 32 characters.")
            return
        }
        credentials.saveCredentials(candidate.apiId, candidate.apiHash)
        // A running client keeps the keys it began with, so it has to close and come back.
        client?.send(TdApi.Close(), null) ?: start()
    }

    override suspend fun <T : TdApi.Object> call(function: TdApi.Function<T>): T {
        var attempts = 0
        while (true) {
            try {
                return callOnce(function)
            } catch (e: TelegramException) {
                val wait = e.retryAfterSeconds ?: throw e
                if (++attempts > 3 || wait > 120) throw e
                delay(wait * 1000L + 500L)
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T : TdApi.Object> callOnce(function: TdApi.Function<T>): T =
        suspendCancellableCoroutine { continuation ->
            val target = client
            if (target == null) {
                continuation.resumeWithException(TelegramException(500, "Telegram isn't running."))
                return@suspendCancellableCoroutine
            }
            target.send(function) { result ->
                if (!continuation.isActive) return@send
                if (result is TdApi.Error) continuation.resumeWithException(TelegramException(result.code, result.message))
                else continuation.resume(result as T)
            }
        }

    private suspend fun onAuthorization(state: TdApi.AuthorizationState) {
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> sendParameters()
            is TdApi.AuthorizationStateWaitPhoneNumber -> step(AuthStep.Phone)
            is TdApi.AuthorizationStateWaitCode -> step(AuthStep.Code(phone, sentBy(state.codeInfo), if (state.codeInfo?.nextType == null) 0L else System.currentTimeMillis() + state.codeInfo.timeout * 1000L))
            is TdApi.AuthorizationStateWaitPassword -> step(AuthStep.Password(state.passwordHint.orEmpty()))
            is TdApi.AuthorizationStateWaitOtherDeviceConfirmation -> step(AuthStep.Qr(state.link))
            is TdApi.AuthorizationStateWaitRegistration ->
                step(AuthStep.Elsewhere("No Telegram account yet", "This number isn't on Telegram. Make an account in the Telegram app, then come back and sign in."))
            is TdApi.AuthorizationStateWaitEmailAddress, is TdApi.AuthorizationStateWaitEmailCode ->
                step(AuthStep.Elsewhere("Finish in Telegram", "Telegram wants an email address for signing in to this account. Set it up in the Telegram app, then come back."))
            is TdApi.AuthorizationStateWaitPremiumPurchase ->
                step(AuthStep.Elsewhere("Finish in Telegram", "Telegram asks for a purchase before it sends this number a code. Sign in with the Telegram app first, or use a QR code here."))
            // Answering needs the inbox free, since results and updates share TDLib's thread.
            is TdApi.AuthorizationStateReady -> scope.launch { onSignedIn() }
            is TdApi.AuthorizationStateLoggingOut -> step(AuthStep.Starting)
            is TdApi.AuthorizationStateClosed -> {
                // TDLib finished with its files, so a new client may open them.
                synchronized(this) { client = null }
                start()
            }
            else -> Unit
        }
    }

    private fun sendParameters() {
        val api = keys ?: return
        val root = File(context.filesDir, "tdlib")
        val parameters = TdApi.SetTdlibParameters(
            false,
            root.path,
            File(root, "files").path,
            credentials.databaseKey(isNew = !File(root, "td.binlog").exists()),
            true,
            true,
            true,
            false,
            api.apiId,
            api.apiHash,
            "en",
            "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            "Android ${Build.VERSION.RELEASE}",
            BuildConfig.VERSION_NAME,
        )
        client?.send(parameters) { result ->
            if (result is TdApi.Error) {
                if (result.message.contains("api_id", ignoreCase = true)) rejectKeys()
                else step(AuthStep.Unsupported("Telegram couldn't open its files: ${result.message}"))
            }
        }
    }

    /** Wrong keys must not lock anyone out of the screen that fixes them. */
    private fun rejectKeys() {
        credentials.clearCredentials()
        _auth.value = AuthState(AuthStep.NeedsApiKeys, error = "Telegram didn't accept these keys. Check them and try again.")
    }

    private suspend fun onSignedIn() {
        // Browsing a drive shouldn't show the person as online to their contacts.
        runCatching { call(TdApi.SetOption("online", TdApi.OptionValueBoolean(false))) }
        runCatching { call(TdApi.GetMe()) }
            .onSuccess { me ->
                step(
                    AuthStep.SignedIn(
                        TelegramUser(
                            id = me.id,
                            name = "${me.firstName} ${me.lastName}".trim().ifBlank { "Telegram user" },
                            handle = me.usernames?.activeUsernames?.firstOrNull().orEmpty(),
                            phone = me.phoneNumber.orEmpty(),
                        ),
                    ),
                )
            }
            .onFailure { fail(describe(it)) }
    }

    fun submitPhone(number: String) {
        val digits = number.filter { it.isDigit() }
        if (digits.length < 7) {
            fail("Enter the full number with its country code, like +1 415 555 0100.")
            return
        }
        phone = "+$digits"
        attempt(TdApi.SetAuthenticationPhoneNumber(phone, null))
    }

    fun submitCode(code: String) = attempt(TdApi.CheckAuthenticationCode(code.trim()))

    fun resendCode() = attempt(TdApi.ResendAuthenticationCode(TdApi.ResendCodeReasonUserRequest()))

    private fun sentBy(info: TdApi.AuthenticationCodeInfo?): String = when (info?.type) {
        is TdApi.AuthenticationCodeTypeTelegramMessage -> "It's in the chat called Telegram, in the Telegram app on your other devices."
        is TdApi.AuthenticationCodeTypeSms, is TdApi.AuthenticationCodeTypeSmsWord, is TdApi.AuthenticationCodeTypeSmsPhrase -> "It's on its way as a text message."
        is TdApi.AuthenticationCodeTypeCall, is TdApi.AuthenticationCodeTypeFlashCall -> "Telegram is calling you with it."
        is TdApi.AuthenticationCodeTypeMissedCall -> "Telegram calls and hangs up. The code is the last digits of the number that called."
        is TdApi.AuthenticationCodeTypeFragment -> "It's on fragment.com, where your anonymous number lives."
        else -> "Look in the Telegram app on your other devices first, then in your text messages."
    }

    fun submitPassword(password: String) = attempt(TdApi.CheckAuthenticationPassword(password))

    fun requestQr() = attempt(TdApi.RequestQrCodeAuthentication(LongArray(0)))

    /** Drops the half-finished sign-in. TDLib closes and comes back asking for a phone number. */
    fun startOver() = attempt(TdApi.LogOut())

    suspend fun signOut() {
        call(TdApi.LogOut())
    }

    private fun attempt(function: TdApi.Function<TdApi.Ok>) {
        _auth.update { it.copy(busy = true, error = null) }
        scope.launch {
            try {
                callOnce(function)
            } catch (e: TelegramException) {
                if ("API_ID" in e.message) rejectKeys() else fail(describe(e))
            }
        }
    }

    private fun step(next: AuthStep) {
        _auth.value = AuthState(next)
    }

    private fun fail(message: String) = _auth.update { it.copy(busy = false, error = message) }

    private fun describe(error: Throwable): String {
        val e = error as? TelegramException ?: return error.message ?: "Something went wrong. Try again."
        e.retryAfterSeconds?.let { seconds ->
            val wait = if (seconds < 120) "$seconds seconds" else "${(seconds + 59) / 60} minutes"
            return "Telegram asks you to wait $wait before trying again."
        }
        return when {
            "PHONE_NUMBER_INVALID" in e.message -> "Telegram doesn't recognise that number. Check the country code."
            "PHONE_NUMBER_BANNED" in e.message -> "Telegram has blocked this number."
            "PHONE_CODE_INVALID" in e.message -> "That code doesn't match. Check the latest message from Telegram."
            "PHONE_CODE_EXPIRED" in e.message -> "That code has expired. Go back and ask for a new one."
            "PASSWORD_HASH_INVALID" in e.message -> "That password isn't right."
            else -> e.message
        }
    }
}
