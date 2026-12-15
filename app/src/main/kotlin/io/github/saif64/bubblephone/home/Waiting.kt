package io.github.saif64.bubblephone.home

import io.github.saif64.bubblephone.calls.day
import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.PastCall
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

/** Someone who rang and hasn't been talked to since. [missed] is newest first. */
data class Waiting(
    val missed: List<PastCall>,
) {
    val key: String get() = missed.first().key
    val number: String get() = missed.first().number.orEmpty()
}

/** Who is waiting on you: missed in the last [days] days, with no call either way since. Newest first. */
fun waiting(
    calls: List<PastCall>,
    now: Long,
    days: Long = 3,
): List<Waiting> {
    val since = now - Duration.ofDays(days).toMillis()
    return calls
        .filter { it.number != null && it.at >= since && it.kind != CallKind.Blocked }
        .groupBy { it.key }
        .values
        // Calling back counts even when they didn't pick up: they can see that you tried.
        .map { ofPerson -> ofPerson.takeWhile { it.kind == CallKind.Missed } }
        .filter { it.isNotEmpty() }
        .map(::Waiting)
        .sortedByDescending { it.missed.first().at }
}

/** The people you called most around this time of day in the last month, at most [most]. */
fun oftenNow(
    calls: List<PastCall>,
    now: Long,
    zone: ZoneId,
    most: Int = 4,
): List<String> {
    val time = Instant.ofEpochMilli(now).atZone(zone).toLocalTime()
    return calls
        .filter { it.number != null && it.kind == CallKind.Outgoing && it.at > now - Duration.ofDays(30).toMillis() }
        .filter { near(Instant.ofEpochMilli(it.at).atZone(zone).toLocalTime(), time) }
        .groupBy { it.key }
        .filterValues { it.size >= 2 }
        .entries
        .sortedByDescending { it.value.size }
        .take(most)
        .map { it.key }
}

/** Within an hour and a half, around midnight too. */
private fun near(
    a: LocalTime,
    b: LocalTime,
): Boolean {
    val apart = abs(a.toSecondOfDay() - b.toSecondOfDay())
    return minOf(apart, 24 * 3600 - apart) <= 90 * 60
}

/** Today's talk: how many minutes, and with how many people. */
data class Today(
    val calls: List<PastCall>,
) {
    val minutes: Int get() = calls.sumOf { it.minutes }
    val people: Int get() = calls.distinctBy { it.key }.size
}

fun today(
    calls: List<PastCall>,
    now: Long,
    zone: ZoneId,
): Today {
    val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return Today(calls.filter { it.talked && it.day(zone) == date })
}
