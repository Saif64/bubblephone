package io.github.saif64.bubblephone.call

import io.github.saif64.bubblephone.data.ContactInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnTheLineTest {
    private fun call(
        id: Int,
        phase: Phase,
    ) = LiveCall(id, "0170000000$id", ContactInfo(), null, phase, null, CallPalette.entries.first(), PhotoShape.Cookie)

    @Test
    fun aCallThatJustEndedDoesNotHoldUpTheNextOne() {
        assertFalse(CallsState(listOf(call(1, Phase.Ended), call(2, Phase.Ringing))).onTheLine)
    }

    @Test
    fun aCallInProgressMakesTheNextOneWait() {
        assertTrue(CallsState(listOf(call(1, Phase.Active), call(2, Phase.Ringing))).onTheLine)
        assertTrue(CallsState(listOf(call(1, Phase.Held), call(2, Phase.Ringing))).onTheLine)
    }

    @Test
    fun aRingingCallAloneIsNotOnTheLine() {
        assertFalse(CallsState(listOf(call(1, Phase.Ringing))).onTheLine)
    }
}
