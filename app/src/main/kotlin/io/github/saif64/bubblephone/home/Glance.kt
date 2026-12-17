package io.github.saif64.bubblephone.home

import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.Contact
import io.github.saif64.bubblephone.data.PastCall
import io.github.saif64.bubblephone.data.numberKey
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Someone whose birthday is today, and how old they turn when the card has the year. */
data class Birthday(
    val key: String,
    val name: String,
    val photo: String?,
    val turns: Int?,
)

/** The people whose contact card says it is their birthday on [today]. 29 February counts on the 28th in other years. */
fun birthdaysOn(
    contacts: List<Contact>,
    today: LocalDate,
): List<Birthday> =
    contacts.mapNotNull { contact ->
        val raw = contact.birthday ?: return@mapNotNull null
        val (year, month, day) = parseBirthday(raw) ?: return@mapNotNull null
        val leapDay = month == 2 && day == 29 && !today.isLeapYear
        val matches = today.monthValue == month && (today.dayOfMonth == day || (leapDay && today.dayOfMonth == 28))
        if (!matches) return@mapNotNull null
        Birthday(
            key = numberKey(contact.numbers.first()),
            name = contact.name,
            photo = contact.photoUri ?: contact.thumbnailUri,
            turns = year?.let { today.year - it }?.takeIf { it in 1..120 },
        )
    }

/** "1997-12-18", "--12-18" or "19971218" as year (or null), month and day. */
internal fun parseBirthday(raw: String): Triple<Int?, Int, Int>? {
    val text = raw.trim().substringBefore('T')
    val parts =
        when {
            text.startsWith("--") -> listOf(null) + text.removePrefix("--").split('-')
            text.length == 8 && text.all(Char::isDigit) -> listOf(text.take(4), text.substring(4, 6), text.substring(6))
            else -> text.split('-')
        }.map { it?.toIntOrNull() }
    if (parts.size != 3) return null
    val month = parts[1] ?: return null
    val day = parts[2] ?: return null
    if (month !in 1..12 || day !in 1..31) return null
    // Some phones store a missing year as 1604 or 0000.
    val year = parts[0]?.takeIf { it > 1900 }
    return Triple(year, month, day)
}

/** It's been [days] days since you talked with [key], when you usually talk every [usually] days. */
data class Drift(
    val key: String,
    val days: Int,
    val usually: Int,
)

/**
 * The person you have drifted from most: someone you talked with on at least [MIN_TALK_DAYS] days in the last
 * [WINDOW_DAYS], and not for three times your usual gap, at least a week. One pass to group, then a sort of each
 * person's days, so it stays cheap on a long history.
 */
fun drifting(
    calls: List<PastCall>,
    now: Long,
    zone: ZoneId,
): Drift? {
    val today = dayOf(now, zone)
    val since = now - WINDOW_DAYS * DAY_MS
    val days = HashMap<String, MutableSet<Long>>()
    for (call in calls) {
        if (call.at < since || !call.talked || call.key.isEmpty()) continue
        days.getOrPut(call.key) { HashSet() } += dayOf(call.at, zone)
    }
    var best: Drift? = null
    var bestRatio = 0f
    for ((key, talked) in days) {
        if (talked.size < MIN_TALK_DAYS) continue
        val sorted = talked.sorted()
        val gaps = sorted.zipWithNext { a, b -> b - a }.sorted()
        val usual = gaps[gaps.size / 2].coerceAtLeast(1)
        val gone = today - sorted.last()
        if (gone < maxOf(MIN_GONE_DAYS, usual * 3)) continue
        val ratio = gone.toFloat() / usual
        if (ratio > bestRatio) {
            bestRatio = ratio
            best = Drift(key, gone.toInt(), usual.toInt())
        }
    }
    return best
}

/** The last seven days, oldest first: minutes talked each day, who you talked with most, and who rang unknown. */
data class Week(
    val days: List<LocalDate>,
    val minutes: List<Int>,
    val people: Int,
    val top: Pair<String, Int>?,
    val strangers: Int,
    val blocked: Int,
) {
    val total: Int get() = minutes.sum()
}

fun weekInCalls(
    calls: List<PastCall>,
    now: Long,
    zone: ZoneId,
    known: (String) -> Boolean,
): Week {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val first = today.minusDays(6)
    val start = first.atStartOfDay(zone).toInstant().toEpochMilli()
    val minutes = IntArray(7)
    val byPerson = HashMap<String, Int>()
    val strangers = HashSet<String>()
    var blocked = 0
    for (call in calls) {
        if (call.at < start || call.at > now) continue
        if (call.kind == CallKind.Blocked) {
            blocked++
            continue
        }
        if (call.key.isNotEmpty() && !known(call.key)) strangers += call.key
        if (!call.talked) continue
        val day = ChronoUnit.DAYS.between(first, Instant.ofEpochMilli(call.at).atZone(zone).toLocalDate()).toInt()
        if (day !in 0..6) continue
        minutes[day] += call.minutes
        if (call.key.isNotEmpty()) byPerson.merge(call.key, call.minutes, Int::plus)
    }
    return Week(
        days = (0..6).map { first.plusDays(it.toLong()) },
        minutes = minutes.toList(),
        people = byPerson.size,
        top = byPerson.maxByOrNull { it.value }?.toPair(),
        strangers = strangers.size,
        blocked = blocked,
    )
}

private const val DAY_MS = 86_400_000L
private const val WINDOW_DAYS = 120L
private const val MIN_TALK_DAYS = 4
private const val MIN_GONE_DAYS = 7L

/** The local day [at] falls on, as an epoch day. */
private fun dayOf(
    at: Long,
    zone: ZoneId,
): Long =
    Instant
        .ofEpochMilli(at)
        .atZone(zone)
        .toLocalDate()
        .toEpochDay()
