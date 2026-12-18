package io.github.saif64.bubblephone.calls

import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.PastCall
import io.github.saif64.bubblephone.home.oftenNow
import io.github.saif64.bubblephone.home.today
import io.github.saif64.bubblephone.home.waiting
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class CallRowsTest {
    private val zone = ZoneId.of("Asia/Dhaka")
    private var nextId = 0L

    private fun at(
        day: Int,
        hour: Int,
        minute: Int = 0,
    ) = ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    private fun call(
        number: String?,
        kind: CallKind,
        at: Long,
        seconds: Long = 0,
    ) = PastCall(nextId++, number, kind, at, seconds, null)

    @Test
    fun `misses in a row are one, and a new day starts again`() {
        val days =
            callDays(
                listOf(
                    call("01711000001", CallKind.Missed, at(15, 9, 31)),
                    call("+8801711000001", CallKind.Missed, at(15, 9, 12)),
                    call("01711000001", CallKind.Missed, at(14, 23)),
                    call("01711000001", CallKind.Incoming, at(14, 18), 1440),
                    call("01711000001", CallKind.Incoming, at(14, 17), 60),
                ),
                zone,
            )
        assertEquals(listOf(listOf(2), listOf(1, 1, 1)), days.map { day -> day.rows.map { it.times } })
    }

    @Test
    fun `private numbers are never taken for one person`() {
        val days = callDays(listOf(call(null, CallKind.Missed, at(15, 9)), call(null, CallKind.Missed, at(15, 8))), zone)
        assertEquals(listOf(1, 1), days.single().rows.map { it.times })
    }

    @Test
    fun `someone waits until you talk or call back`() {
        val calls =
            listOf(
                call("01711000001", CallKind.Missed, at(15, 9, 31)),
                call("01711000002", CallKind.Outgoing, at(15, 9, 20)),
                call("01711000001", CallKind.Missed, at(15, 9, 12)),
                call("01711000002", CallKind.Missed, at(15, 9)),
                call("01711000003", CallKind.Declined, at(15, 8)),
                call("01711000001", CallKind.Incoming, at(14, 9), 60),
                call("01711000004", CallKind.Missed, at(10, 9)),
            )
        val waiting = waiting(calls, at(15, 10))
        assertEquals(listOf("1711000001"), waiting.map { it.key })
        assertEquals(2, waiting.single().missed.size)
    }

    @Test
    fun `often now counts calls near this hour, across midnight`() {
        val late = (10..12).map { call("01711000001", CallKind.Outgoing, at(it, 23, 30), 60) }
        val noon = (10..14).map { call("01711000002", CallKind.Outgoing, at(it, 12), 60) }
        val once = listOf(call("01711000003", CallKind.Outgoing, at(14, 0, 10), 60))
        assertEquals(listOf("1711000001"), oftenNow(late + noon + once, at(15, 0, 20), zone))
    }

    @Test
    fun `today adds up talk, rounded up to the minute`() {
        val calls =
            listOf(
                call("01711000001", CallKind.Outgoing, at(15, 9), 61),
                call("01711000001", CallKind.Incoming, at(15, 8), 60),
                call("01711000002", CallKind.Outgoing, at(15, 7), 0),
                call("01711000003", CallKind.Incoming, at(14, 7), 600),
            )
        val today = today(calls, at(15, 10), zone)
        assertEquals(3, today.minutes)
        assertEquals(1, today.people)
    }

    @Test
    fun `the week strip counts each of the last seven days, today last`() {
        val calls =
            listOf(
                call("01711000001", CallKind.Missed, at(18, 9)),
                call("01711000002", CallKind.Outgoing, at(18, 8), 600),
                call("01711000001", CallKind.Incoming, at(16, 20), 61),
                call("01711000003", CallKind.Incoming, at(11, 12), 60),
            )
        val week = weekHeat(calls, java.time.LocalDate.of(2026, 12, 18), zone)
        assertEquals(7, week.size)
        assertEquals(java.time.LocalDate.of(2026, 12, 12), week.first().date)
        assertEquals(listOf(0, 0, 0, 0, 1, 0, 2), week.map { it.calls })
        assertEquals(10, week.last().minutes)
        assertEquals(1, week.last().missed)
    }

    @Test
    fun `a missed call wins the day, then your own call`() {
        val calls =
            listOf(
                call("01711000001", CallKind.Outgoing, at(18, 10), 60),
                call("01711000001", CallKind.Missed, at(18, 9)),
                call("01711000001", CallKind.Outgoing, at(17, 9), 60),
                call("01711000001", CallKind.Incoming, at(17, 8), 60),
                call("01711000001", CallKind.Incoming, at(15, 8), 60),
            )
        val dots = historyDots(calls, java.time.LocalDate.of(2026, 12, 18), zone)
        assertEquals(listOf(Dot.None, Dot.None, Dot.None, Dot.Incoming, Dot.None, Dot.Outgoing, Dot.Missed), dots)
    }

    @Test
    fun `one row per person, newest first, private numbers apart`() {
        val rows =
            byPerson(
                listOf(
                    call("01711000001", CallKind.Missed, at(18, 9)),
                    call("01711000002", CallKind.Outgoing, at(18, 8), 60),
                    call("+8801711000001", CallKind.Incoming, at(17, 8), 60),
                    call(null, CallKind.Missed, at(17, 7)),
                    call(null, CallKind.Missed, at(17, 6)),
                ),
            )
        assertEquals(listOf(2, 1, 1, 1), rows.map { it.times })
        assertEquals(CallKind.Missed, rows.first().call.kind)
    }
}
