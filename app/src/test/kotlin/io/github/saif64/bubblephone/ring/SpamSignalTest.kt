package io.github.saif64.bubblephone.ring

import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.PastCall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpamSignalTest {
    private val now = 1_800_000_000_000L
    private val hour = 60 * 60_000L

    private fun call(
        hoursAgo: Long,
        kind: CallKind = CallKind.Missed,
    ) = PastCall(hoursAgo, "01977000431", kind, now - hoursAgo * hour, 0, null)

    @Test
    fun `three missed calls in a day look like spam`() {
        assertEquals(3, spamTries(listOf(call(1), call(3), call(5)), now))
    }

    @Test
    fun `two missed calls are not enough`() {
        assertNull(spamTries(listOf(call(1), call(3)), now))
    }

    @Test
    fun `calls older than a day do not count`() {
        assertNull(spamTries(listOf(call(1), call(30), call(40)), now))
    }

    @Test
    fun `a talk or a call from you means it is not spam`() {
        assertNull(spamTries(listOf(call(1), call(2), call(3), call(200, CallKind.Incoming)), now))
        assertNull(spamTries(listOf(call(1), call(2), call(3), call(200, CallKind.Outgoing)), now))
    }

    @Test
    fun `a call you declined is not a hang up`() {
        assertNull(spamTries(listOf(call(1), call(2, CallKind.Declined), call(3)), now))
    }
}
