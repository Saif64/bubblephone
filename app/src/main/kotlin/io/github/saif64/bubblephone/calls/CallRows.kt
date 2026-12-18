package io.github.saif64.bubblephone.calls

import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.PastCall
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Calls that show as one pill: a single call, or the same person missed several times in a row. */
data class CallRow(
    val calls: List<PastCall>,
) {
    /** The newest. */
    val call: PastCall get() = calls.first()
    val times: Int get() = calls.size
}

data class CallDay(
    val date: LocalDate,
    val rows: List<CallRow>,
)

fun PastCall.day(zone: ZoneId): LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

/** Newest first, by day. Unanswered repeats in a row become one: "Missed twice". */
fun callDays(
    calls: List<PastCall>,
    zone: ZoneId,
): List<CallDay> =
    calls.groupBy { it.day(zone) }.map { (date, ofDay) ->
        val rows = mutableListOf<CallRow>()
        for (call in ofDay) {
            val last = rows.lastOrNull()
            if (last != null && call.number != null && call.key == last.call.key && repeats(call, last.call)) {
                rows[rows.lastIndex] = CallRow(last.calls + call)
            } else {
                rows += CallRow(listOf(call))
            }
        }
        CallDay(date, rows)
    }

private fun repeats(
    call: PastCall,
    other: PastCall,
): Boolean = call.kind == other.kind && (call.unanswered || (call.kind == CallKind.Outgoing && !call.talked && !other.talked))

/** One day of the week strip: how many calls, and how many minutes of talk. */
data class DayHeat(
    val date: LocalDate,
    val calls: Int,
    val minutes: Int,
    val missed: Int,
)

/** The seven days that end on [today], oldest first. */
fun weekHeat(
    calls: List<PastCall>,
    today: LocalDate,
    zone: ZoneId,
): List<DayHeat> {
    val first = today.minusDays(6)
    val byDay = calls.filter { it.day(zone) >= first }.groupBy { it.day(zone) }
    return (0L..6L).map { offset ->
        val date = first.plusDays(offset)
        val ofDay = byDay[date].orEmpty()
        DayHeat(date, ofDay.size, ofDay.filter { it.talked }.sumOf { it.minutes }, ofDay.count { it.kind == CallKind.Missed })
    }
}

/** How a day went with one person, drawn as a dot. */
enum class Dot { None, Missed, Incoming, Outgoing }

/** A dot for each of the seven days that end on [today], oldest first. A missed call wins the day, then your own call. */
fun historyDots(
    calls: List<PastCall>,
    today: LocalDate,
    zone: ZoneId,
): List<Dot> {
    val first = today.minusDays(6)
    val byDay = calls.filter { it.day(zone) >= first }.groupBy { it.day(zone) }
    return (0L..6L).map { offset ->
        val ofDay = byDay[first.plusDays(offset)].orEmpty()
        when {
            ofDay.isEmpty() -> Dot.None
            ofDay.any { it.kind == CallKind.Missed } -> Dot.Missed
            ofDay.any { it.kind == CallKind.Outgoing } -> Dot.Outgoing
            else -> Dot.Incoming
        }
    }
}

/** Everyone you talked to or who rang in [calls], one row each, newest first. [calls] is newest first. */
fun byPerson(calls: List<PastCall>): List<CallRow> {
    val rows = LinkedHashMap<String, MutableList<PastCall>>()
    for (call in calls) {
        // A private number is never taken for anyone else, so it keeps a row of its own.
        val key = if (call.number == null) "private ${call.id}" else call.key
        rows.getOrPut(key) { mutableListOf() } += call
    }
    return rows.values.map { CallRow(it) }
}
