package io.aravind9643.teledrive.data.repository.network

import io.aravind9643.teledrive.data.remote.telegram.TelegramGateway
import org.drinkless.tdlib.TdApi
import java.net.URLDecoder

data class ProxySpec(val server: String, val port: Int, val secret: String? = null, val user: String = "", val password: String = "") {
    val kind get() = if (secret != null) "MTProto" else "SOCKS5"

    fun toTelegram() = TdApi.Proxy(server, port, if (secret != null) TdApi.ProxyTypeMtproto(secret) else TdApi.ProxyTypeSocks5(user, password))

    companion object {
        /** Reads `tg://proxy?…`, `tg://socks?…` and the same links on t.me. Null when it isn't one. */
        fun parse(text: String): ProxySpec? {
            val link = Regex("^(?:tg://|(?:https?://)?(?:t|telegram)\\.me/)(proxy|socks)/?\\?(.+)$").find(text.trim()) ?: return null
            val fields = link.groupValues[2].substringBefore('#').split('&').mapNotNull {
                val at = it.indexOf('=')
                if (at < 0) null else it.substring(0, at) to runCatching { URLDecoder.decode(it.substring(at + 1).replace("+", "%2B"), "UTF-8") }.getOrDefault("")
            }.toMap()
            val secret = if (link.groupValues[1] == "proxy") fields["secret"]?.takeIf { it.isNotBlank() } ?: return null else null
            return ProxySpec(fields["server"].orEmpty(), fields["port"]?.toIntOrNull() ?: 0, secret, fields["user"].orEmpty(), fields["pass"].orEmpty()).takeIf { it.isValid }
        }
    }

    val isValid get() = server.isNotBlank() && ' ' !in server && port in 1..65535
}

data class SavedProxy(val id: Int, val title: String, val kind: String, val enabled: Boolean, private val proxy: TdApi.Proxy) {
    fun telegram() = proxy
}

/** Ways round a network that blocks Telegram. Telegram's own library keeps the list. */
class Proxies(private val gateway: TelegramGateway) {
    suspend fun list(): List<SavedProxy> = gateway.call(TdApi.GetProxies()).proxies.map {
        SavedProxy(it.id, "${it.proxy.server}:${it.proxy.port}", if (it.proxy.type is TdApi.ProxyTypeMtproto) "MTProto" else "SOCKS5", it.isEnabled, it.proxy)
    }

    suspend fun add(spec: ProxySpec) { gateway.call(TdApi.AddProxy(spec.toTelegram(), true, "")) }
    suspend fun use(proxy: SavedProxy?) { if (proxy == null) gateway.call(TdApi.DisableProxy()) else gateway.call(TdApi.EnableProxy(proxy.id)) }
    suspend fun remove(proxy: SavedProxy) { gateway.call(TdApi.RemoveProxy(proxy.id)) }

    /** Milliseconds to Telegram and back. */
    suspend fun ping(proxy: SavedProxy): Int = (gateway.call(TdApi.PingProxy(proxy.telegram())).seconds * 1000).toInt()
}
