package app.atvremote

import kotlinx.coroutines.delay
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException

internal fun Device.withLatestAddress(found: List<Device>): Device {
    val live = found.firstOrNull { it.id == id } ?: return this
    return copy(host = live.host, port = live.port)
}

internal fun Device.shouldReconnect(state: Conn, found: List<Device>): Boolean =
    paired && (state == Conn.Connecting || state is Conn.Failed) && withLatestAddress(found) != this

/** Allow a brief Wi-Fi or TV wake-up delay. A new address cancels this job independently. */
internal suspend fun <T> retryNetworkFailure(open: suspend () -> T): T {
    try {
        return open()
    } catch (e: Exception) {
        if (e !is ConnectException && e !is NoRouteToHostException && e !is SocketTimeoutException) throw e
    }
    delay(800)
    return open()
}
