package io.github.saif64.bubblephone.app

import android.content.Context
import android.text.format.DateFormat
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.PastCall
import io.github.saif64.bubblephone.home.Waiting
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Dates and times in the app's words. */
class Phrases(
    private val context: Context,
    private val zone: ZoneId,
) {
    private val locale: Locale = Locale.getDefault()
    private val clock = DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "H:mm" else "h:mm a", locale)

    /** 14:05, or 2:05 PM if the phone is set that way. */
    fun time(at: Long): String = clock.format(Instant.ofEpochMilli(at).atZone(zone))

    /** "six" on the hour, else the time. */
    fun spoken(at: Long): String {
        val time = Instant.ofEpochMilli(at).atZone(zone).toLocalTime()
        if (time.minute != 0) return time(at)
        return context.resources.getStringArray(R.array.hours)[(time.hour + 11) % 12]
    }

    /** Today, Yesterday, or Thursday 10 December. */
    fun day(
        date: LocalDate,
        now: Long,
    ): String =
        when (daysAgo(date, now)) {
            0L -> context.getString(R.string.today)
            1L -> context.getString(R.string.yesterday)
            else -> fullDay(date)
        }

    /** Thursday 10 December. */
    fun fullDay(date: LocalDate): String = DateTimeFormatter.ofPattern("EEEE d MMMM", locale).format(date)

    /** Today, Yesterday, or Thu 10. */
    fun shortDay(
        date: LocalDate,
        now: Long,
    ): String = if (daysAgo(date, now) < 2) day(date, now) else DateTimeFormatter.ofPattern("EEE d", locale).format(date)

    /** "Talked yesterday", "Talked in November". */
    fun talked(
        at: Long,
        now: Long,
    ): String {
        val date = dateOf(at)
        val days = daysAgo(date, now)
        return when (days) {
            0L -> context.getString(R.string.talked_today)

            1L -> context.getString(R.string.talked_yesterday)

            in 2L..6L -> context.getString(R.string.talked_on, date.dayOfWeek.getDisplayName(TextStyle.FULL, locale))

            // After most of a year the month alone would be misread.
            else -> context.getString(R.string.talked_in, if (days < 330) month(date) else "${date.year}")
        }
    }

    /** "You called yesterday, 4 min" or "Called you in October": the last call with someone, as the dial pad shows it. */
    fun lastCall(
        call: PastCall,
        now: Long,
    ): String {
        val date = dateOf(call.at)
        val days = daysAgo(date, now)
        val whenSaid =
            when (days) {
                0L -> context.getString(R.string.when_today)
                1L -> context.getString(R.string.when_yesterday)
                in 2L..6L -> context.getString(R.string.when_on, date.dayOfWeek.getDisplayName(TextStyle.FULL, locale))
                else -> context.getString(R.string.when_in, if (days < 330) month(date) else "${date.year}")
            }
        val length = context.resources.getQuantityString(R.plurals.minutes_short, call.minutes, call.minutes)
        return when {
            call.kind == CallKind.Outgoing && call.talked -> context.getString(R.string.last_you_called_for, whenSaid, length)
            call.kind == CallKind.Outgoing -> context.getString(R.string.last_you_called, whenSaid)
            call.kind == CallKind.Incoming && call.talked -> context.getString(R.string.last_they_called_for, whenSaid, length)
            else -> context.getString(R.string.last_they_called, whenSaid)
        }
    }

    /** "3:41 at night": the hour where someone lives. */
    fun timeThere(
        there: ZoneId,
        now: Long,
    ): String {
        val time = Instant.ofEpochMilli(now).atZone(there).toLocalTime()
        return context.getString(partOfDay(time), DateTimeFormatter.ofPattern("h:mm", locale).format(time))
    }

    /** "four", or 14: small numbers read better as words. */
    fun count(number: Int): String = context.resources.getStringArray(R.array.hours).getOrNull(number - 1) ?: "$number"

    /** "Your note from yesterday's call". */
    fun noteFrom(
        at: Long,
        now: Long,
    ): String {
        val date = dateOf(at)
        return when (daysAgo(date, now)) {
            0L -> context.getString(R.string.note_today)
            1L -> context.getString(R.string.note_yesterday)
            else -> context.getString(R.string.note_on, fullDay(date))
        }
    }

    fun callAt(at: Long): String = context.getString(R.string.call_at, spoken(at))

    /** "Toronto, 3:41 at night". */
    fun placeAndTime(
        city: String,
        there: ZoneId,
        now: Long,
    ): String = context.getString(R.string.place_time, city, timeThere(there, now))

    /** 22 December. */
    fun date(at: Long): String = dayAndMonth(dateOf(at))

    fun dayAndMonth(date: LocalDate): String = DateTimeFormatter.ofPattern("d MMMM", locale).format(date)

    /** "You last talked yesterday, for 8 minutes." */
    fun lastTalk(
        call: PastCall,
        now: Long,
    ): String {
        val length = context.resources.getQuantityString(R.plurals.minutes_long, call.minutes, call.minutes)
        val date = dateOf(call.at)
        return when (daysAgo(date, now)) {
            0L -> context.getString(R.string.call_talked_today, length)
            1L -> context.getString(R.string.call_talked_yesterday, length)
            else -> context.getString(R.string.call_talked_on, fullDay(date), length)
        }
    }

    fun weekday(at: Long): String = dateOf(at).dayOfWeek.getDisplayName(TextStyle.FULL, locale)

    fun minutes(count: Int): String =
        if (count < 60) {
            context.getString(R.string.minutes_short, count)
        } else {
            context.getString(R.string.hours_short, count / 60, count % 60)
        }

    /** "Ammu rang twice". */
    fun rang(
        name: String,
        waiting: Waiting,
    ): String =
        when (val times = waiting.missed.size) {
            1 -> context.getString(R.string.rang_once, name)
            2 -> context.getString(R.string.rang_twice, name)
            else -> context.getString(R.string.rang_times, name, times)
        }

    /** "Missed at 9:12 and 9:31", oldest first, and only the last two. */
    fun missedAt(waiting: Waiting): String {
        val times =
            waiting.missed
                .take(2)
                .reversed()
                .map { time(it.at) }
        return if (times.size == 1) {
            context.getString(R.string.missed_at, times[0])
        } else {
            context.getString(R.string.missed_at_both, times[0], times[1])
        }
    }

    fun month(date: LocalDate): String = date.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)

    fun dateOf(at: Long): LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

    private fun daysAgo(
        date: LocalDate,
        now: Long,
    ) = ChronoUnit.DAYS.between(date, dateOf(now))
}

private fun partOfDay(time: LocalTime): Int =
    when (time.hour) {
        in 5..11 -> R.string.time_morning
        in 12..16 -> R.string.time_afternoon
        in 17..20 -> R.string.time_evening
        else -> R.string.time_night
    }

/** The city in a time zone's name: "America/New_York" is New York. */
fun cityOf(zone: String): String = zone.substringAfterLast('/').replace('_', ' ')
