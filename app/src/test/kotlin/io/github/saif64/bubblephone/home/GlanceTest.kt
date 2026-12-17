package io.github.saif64.bubblephone.home

import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.Contact
import io.github.saif64.bubblephone.data.PastCall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class GlanceTest {
    private val zone = ZoneId.of("Asia/Dhaka")
    private val now =
        LocalDate
            .of(2026, 12, 15)
            .atTime(12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
    private val day = 86_400_000L

    private fun call(
        number: String,
        daysAgo: Int,
        minutes: Int = 5,
        kind: CallKind = CallKind.Outgoing,
    ) = PastCall(0, number, kind, now - daysAgo * day, minutes * 60L, "1")

    @Test
    fun birthdaysReadEveryShapeContactsStore() {
        assertEquals(Triple(1996, 12, 15), parseBirthday("1996-12-15"))
        assertEquals(Triple(null, 12, 15), parseBirthday("--12-15"))
        assertEquals(Triple(1996, 12, 15), parseBirthday("19961215"))
        assertEquals(Triple(null, 12, 15), parseBirthday("1604-12-15"))
        assertNull(parseBirthday("next week"))
        assertNull(parseBirthday("1996-13-01"))
    }

    @Test
    fun aBirthdayTodayShowsHowOldTheyTurn() {
        val sadia = Contact(1, "", "Sadia", listOf("01711000001"), birthday = "1996-12-15")
        val rafi = Contact(2, "", "Rafi", listOf("01711000002"), birthday = "--12-16")
        val found = birthdaysOn(listOf(sadia, rafi), LocalDate.of(2026, 12, 15))
        assertEquals(listOf("Sadia"), found.map { it.name })
        assertEquals(30, found.single().turns)
    }

    @Test
    fun aLeapDayBirthdayCountsOnThe28th() {
        val leap = Contact(1, "", "Nabil", listOf("01711000001"), birthday = "2000-02-29")
        assertEquals(1, birthdaysOn(listOf(leap), LocalDate.of(2027, 2, 28)).size)
        assertEquals(0, birthdaysOn(listOf(leap), LocalDate.of(2028, 2, 28)).size)
    }

    @Test
    fun driftNeedsAHabitAndALongSilence() {
        val weekly = listOf(25, 32, 39, 46).map { call("01711000001", it) }
        val recent = listOf(1, 8, 15, 22).map { call("01711000002", it) }
        val twice = listOf(30, 60).map { call("01711000003", it) }
        val drift = drifting(weekly + recent + twice, now, zone)
        assertEquals(weekly.first().key, drift?.key)
        assertEquals(25, drift?.days)
        assertEquals(7, drift?.usually)
    }

    @Test
    fun theWeekCountsTalkStrangersAndBlockedApart() {
        val calls =
            listOf(
                call("01711000001", 0, 10),
                call("01711000001", 2, 20),
                call("01711000002", 6, 5),
                call("01999000000", 1, 0, CallKind.Missed),
                call("01888000000", 1, 0, CallKind.Blocked),
                call("01711000001", 9, 50),
            )
        val week = weekInCalls(calls, now, zone) { it != calls[3].key && it != calls[4].key }
        assertEquals(listOf(5, 0, 0, 0, 20, 0, 10), week.minutes)
        assertEquals(35, week.total)
        assertEquals(2, week.people)
        assertEquals(calls[0].key to 30, week.top)
        assertEquals(1, week.strangers)
        assertEquals(1, week.blocked)
    }
}
