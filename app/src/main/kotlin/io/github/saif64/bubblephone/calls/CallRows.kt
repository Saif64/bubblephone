package io.github.saif64.bubblephone.calls

import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.PastCall
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class CallFilter { All, Missed, Strangers, Notes }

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
