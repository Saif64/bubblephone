package io.github.saif64.bubblephone.call

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class CallWordsTest {
    @Test
    fun `a number breaks the way people read it`() {
        assertEquals(listOf("01000", "482", "019"), numberLines("01000482019"))
        assertEquals(listOf("01000", "482", "019"), numberLines("+880 1000-482019"))
        assertEquals(listOf("16247"), numberLines("16247"))
        assertEquals(listOf("+141", "6555", "0199"), numberLines("+14165550199"))
    }

    @Test
    fun `a long name can break at any space`() {
        assertEquals(listOf(listOf("Abdur", "Rahman Khan"), listOf("Abdur Rahman", "Khan")), splits("Abdur Rahman Khan"))
        assertEquals(emptyList<List<String>>(), splits("Ammu"))
    }

    @Test
    fun `the clock gains hours only when it needs them`() {
        assertEquals("06:20", clock(380))
        assertEquals("59:59", clock(3599))
        assertEquals("1:06:20", clock(3980))
    }

    @Test
    fun `a pill is as long as the call`() {
        assertEquals(112.dp, pillWidth(0f))
        assertEquals(162.4f, pillWidth(12f).value, 0.01f)
    }

    @Test
    fun `a reminder is never in the past`() {
        val zone = ZoneId.of("Asia/Dhaka")

        fun at(
            day: Int,
            hour: Int,
            minute: Int = 0,
        ) = ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(at(15, 11), remindAt(RemindIn.Hour, at(15, 10), zone))
        assertEquals(at(15, 20), remindAt(RemindIn.Tonight, at(15, 10), zone))
        assertEquals(at(15, 22, 15), remindAt(RemindIn.Tonight, at(15, 21, 15), zone))
        assertEquals(at(16, 10), remindAt(RemindIn.Tomorrow, at(15, 23, 50), zone))
    }
}
