package app.atvremote

import java.net.ConnectException
import java.net.SocketTimeoutException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class ReconnectTest {
    private val tv = Device("Living Room", "old", 123, credentials = "paired", airplayCredentials = "music")
    private val live = Device("Living Room", "new", 456)

    @Test fun changedAddressKeepsBothPairings() {
        assertEquals(tv.copy(host = "new", port = 456), tv.withLatestAddress(listOf(live)))
    }

    @Test fun lateDiscoveryReplacesPendingOrFailedAttempt() {
        val portOnly = listOf(live.copy(host = tv.host))
        assertTrue(tv.shouldReconnect(Conn.Connecting, portOnly))
        assertTrue(tv.shouldReconnect(Conn.Failed("offline"), listOf(live.copy(port = tv.port))))
        assertFalse(tv.shouldReconnect(Conn.Connected, portOnly))
        assertFalse(tv.shouldReconnect(Conn.Connecting, listOf(live.copy(id = "Bedroom"))))
        assertFalse(tv.shouldReconnect(Conn.Connecting, listOf(tv)))
        assertFalse(live.shouldReconnect(Conn.Connecting, listOf(tv)))
    }

    @Test fun temporaryRefusalRecovers() = runTest {
        var calls = 0
        val result = retryNetworkFailure { if (++calls == 1) throw ConnectException() else "connected" }
        assertEquals("connected", result)
        assertEquals(2, calls)
    }

    @Test fun timeoutStopsAfterOneRetry() = runTest {
        var calls = 0
        try {
            retryNetworkFailure<Unit> { calls++; throw SocketTimeoutException() }
            fail()
        } catch (_: SocketTimeoutException) { assertEquals(2, calls) }
    }

    @Test fun pairingErrorIsNotRetried() = runTest {
        var calls = 0
        try {
            retryNetworkFailure<Unit> { calls++; throw IllegalArgumentException() }
            fail()
        } catch (_: IllegalArgumentException) { assertEquals(1, calls) }
    }

    @Test fun changingSelectionCancelsRetry() = runTest {
        var calls = 0
        val job = launch { retryNetworkFailure<Unit> { calls++; throw ConnectException() } }
        delay(100)
        job.cancel()
        job.join()
        assertEquals(1, calls)
    }
}
