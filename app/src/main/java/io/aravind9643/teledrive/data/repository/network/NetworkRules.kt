package io.aravind9643.teledrive.data.repository.network

import io.aravind9643.teledrive.data.model.TransferItem
import io.aravind9643.teledrive.data.model.TransferType
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

enum class MobileBackup(val label: String) { NEVER("Never"), PHOTOS("Photos only"), ALL("Photos and videos") }

/** What the person allows on mobile data. */
data class DataRules(
    val holdLarge: Boolean = true,
    val backup: MobileBackup = MobileBackup.NEVER,
    /** Bytes backup may send on mobile data each period. Zero means no limit. */
    val monthlyLimit: Long = 0L,
    val used: Long = 0L,
    /** Offline copies wait for Wi-Fi. */
    val offlineOnWifi: Boolean = false,
) {
    fun allowsBackup(isVideo: Boolean, bytes: Long, metered: Boolean): Boolean = when {
        !metered -> true
        backup == MobileBackup.NEVER || isVideo && backup == MobileBackup.PHOTOS -> false
        else -> monthlyLimit == 0L || used + bytes <= monthlyLimit
    }

    fun allows(item: TransferItem, metered: Boolean): Boolean = when {
        !metered || item.options.anyNetwork -> true
        item.options.wifiOnly -> false
        offlineOnWifi && item.type == TransferType.DOWNLOAD && item.options.saveTo == null -> false
        item.isBackup -> allowsBackup(item.mimeType.startsWith("video/"), item.totalBytes, metered = true)
        else -> !holdLarge || item.totalBytes < LARGE
    }

    companion object {
        const val LARGE = 200L * 1024 * 1024
        /** From here on, starting on mobile data asks first. */
        const val ASK = 50L * 1024 * 1024

        /** The first day of the plan's month that [today] falls in. */
        fun periodStart(today: LocalDate, renewalDay: Int): LocalDate {
            fun on(month: LocalDate) = month.withDayOfMonth(renewalDay.coerceIn(1, month.lengthOfMonth()))
            return on(today).takeIf { !it.isAfter(today) } ?: on(today.withDayOfMonth(1).minusMonths(1))
        }
    }
}

/** Whether the phone pays for its data right now. A hotspot counts as mobile data. */
class NetworkWatch(context: Context) {
    private val manager = context.getSystemService(ConnectivityManager::class.java)
    private val _metered = MutableStateFlow(manager?.isActiveNetworkMetered ?: false)
    val metered: StateFlow<Boolean> = _metered

    init {
        runCatching {
            manager?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    _metered.value = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                }
            })
        }
    }

    val online: Boolean get() = manager?.activeNetwork != null

}
