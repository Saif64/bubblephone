package io.github.saif64.bubblephone.ring

import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.Look
import io.github.saif64.bubblephone.data.PastCall
import io.github.saif64.bubblephone.settings.Expect
import io.github.saif64.bubblephone.settings.Settings
import io.github.saif64.bubblephone.settings.StrangerMode
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RingPlanTest {
    private val now = 1_800_000_000_000L
    private val minute = 60_000L

    private fun plan(
        mode: RingerMode = RingerMode.Normal,
        quietByAndroid: Boolean = false,
        known: Boolean = true,
        expected: Boolean = false,
        again: Boolean = false,
        look: Look? = null,
        settings: Settings = Settings(),
    ) = ringPlan(mode, quietByAndroid, known, expected, again, look, settings)

    @Test
    fun `someone you know always rings on a phone that rings`() {
        for (mode in StrangerMode.entries) assertTrue(plan(settings = Settings(strangers = mode)).sound)
    }

    @Test
    fun `a stranger rings only as the setting says`() {
        assertEquals(RingPlan.Quiet, plan(known = false))
        assertTrue(plan(known = false, expected = true).sound)
        assertTrue(plan(known = false, settings = Settings(strangers = StrangerMode.Ring)).sound)
        assertEquals(RingPlan.Quiet, plan(known = false, expected = true, settings = Settings(strangers = StrangerMode.Quiet)))
    }

    @Test
    fun `a silenced phone stays silent, except for who may break through`() {
        assertEquals(RingPlan(sound = false, vibrate = false), plan(RingerMode.Silent))
        assertEquals(RingPlan(sound = false, vibrate = true), plan(RingerMode.Vibrate))
        assertTrue(plan(RingerMode.Silent, look = Look("a", evenOnSilent = true)).loud)
        assertTrue(plan(RingerMode.Silent, again = true).loud)
        assertFalse(plan(RingerMode.Silent, again = true, settings = Settings(twiceRingsLoud = false)).sound)
        assertFalse(plan(RingerMode.Silent, known = false, expected = true, again = true).sound)
    }

    @Test
    fun `Do Not Disturb always wins`() {
        assertEquals(RingPlan.Quiet, plan(quietByAndroid = true, again = true, look = Look("a", evenOnSilent = true)))
    }

    private fun past(
        kind: CallKind,
        ago: Long,
    ) = PastCall(1, "01711000001", kind, now - ago, 0, null)

    private fun expected(
        calls: List<PastCall> = emptyList(),
        clue: Boolean = false,
        week: Boolean = false,
        settings: Settings = Settings(),
    ) = isExpected(calls, "1711000001", now, clue, week, settings)

    @Test
    fun `each reason to expect a stranger works alone, and can be turned off`() {
        assertFalse(expected())
        assertTrue(expected(clue = true))
        assertFalse(expected(clue = true, settings = Settings(expect = Expect.entries.toSet() - Expect.Texts)))
        assertTrue(expected(week = true))
        assertTrue(expected(listOf(past(CallKind.Outgoing, 6 * 24 * 60 * minute))))
        assertFalse(expected(listOf(past(CallKind.Outgoing, 8 * 24 * 60 * minute))))
        assertTrue(expected(listOf(past(CallKind.Missed, 2 * minute))))
        assertFalse(expected(listOf(past(CallKind.Missed, 4 * minute))))
        assertFalse(expected(listOf(past(CallKind.Incoming, 2 * minute))))
    }

    @Test
    fun `a private number never counts as trying again`() {
        assertFalse(rangJustNow(listOf(PastCall(1, null, CallKind.Missed, now - minute, 0, null)), "", now))
    }

    @Test
    fun `a tapped rhythm becomes a pattern that rests before it repeats`() {
        assertArrayEquals(longArrayOf(0, 350, 120, 120, 1000), buzzPattern("350,120,120"))
        assertArrayEquals(longArrayOf(0, 350, 1000), buzzPattern("350,120"))
        assertArrayEquals(longArrayOf(0, 1500, 1000), buzzPattern("99999"))
        assertNull(buzzPattern(null))
        assertNull(buzzPattern("x"))
    }
}
