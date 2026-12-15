package io.github.saif64.bubblephone.minutes

import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.Pack
import io.github.saif64.bubblephone.data.PastCall
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** A prepaid pack so far. [spare] is what would be left on its last day at this pace; below zero it runs out first. */
data class PackUse(
    val used: Int,
    val left: Int,
    /** Days after today that it still lasts. Below zero it has ended. */
    val daysLeft: Int,
    val spare: Int,
    /** Minutes by person, most first. */
    val people: List<Pair<String, Int>>,
)

/** Only calls you made on that SIM, each rounded up to the minute, as operators count. */
fun packUse(
    pack: Pack,
    calls: List<PastCall>,
    now: Long,
    zone: ZoneId,
): PackUse {
    val counted = calls.filter { it.simId == pack.simId && it.kind == CallKind.Outgoing && it.talked && it.at >= pack.startsAt }
    val used = counted.sumOf { it.minutes }
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val started = Instant.ofEpochMilli(pack.startsAt).atZone(zone).toLocalDate()
    val daysLeft = (pack.endsOn - today.toEpochDay()).toInt()
    val daysUsed = ChronoUnit.DAYS.between(started, today) + 1
    val left = (pack.minutes - used).coerceAtLeast(0)
    val more = (used.toFloat() / daysUsed * daysLeft.coerceAtLeast(0)).toInt()
    val people =
        counted
            .groupBy { it.key }
            .map { (key, ofPerson) -> key to ofPerson.sumOf { it.minutes } }
            .sortedByDescending { it.second }
    return PackUse(used, left, daysLeft, pack.minutes - used - more, people)
}

/** The minutes you talked on calls you made this calendar month on one SIM. */
fun monthUse(
    simId: String,
    calls: List<PastCall>,
    now: Long,
    zone: ZoneId,
): Int {
    val month =
        Instant
            .ofEpochMilli(now)
            .atZone(zone)
            .toLocalDate()
            .withDayOfMonth(1)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    return calls.filter { it.simId == simId && it.kind == CallKind.Outgoing && it.talked && it.at >= month }.sumOf { it.minutes }
}
