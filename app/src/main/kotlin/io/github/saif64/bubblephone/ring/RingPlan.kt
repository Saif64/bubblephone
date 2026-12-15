package io.github.saif64.bubblephone.ring

import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.Look
import io.github.saif64.bubblephone.data.PastCall
import io.github.saif64.bubblephone.settings.Expect
import io.github.saif64.bubblephone.settings.Settings
import io.github.saif64.bubblephone.settings.StrangerMode

/** The phone's own ringer switch. */
enum class RingerMode { Normal, Vibrate, Silent }

/** How one call rings. [loud] plays on the alarm volume, which a silenced phone leaves on. */
data class RingPlan(
    val sound: Boolean,
    val vibrate: Boolean,
    val loud: Boolean = false,
    val soft: Boolean = false,
) {
    companion object {
        val Quiet = RingPlan(sound = false, vibrate = false)
    }
}

/**
 * [quietByAndroid] is Do Not Disturb, which always wins. [known] is someone with a name here, and [expected] a stranger
 * who may ring. [again] is a second call within three minutes.
 */
fun ringPlan(
    mode: RingerMode,
    quietByAndroid: Boolean,
    known: Boolean,
    expected: Boolean,
    again: Boolean,
    look: Look?,
    settings: Settings,
): RingPlan {
    if (quietByAndroid) return RingPlan.Quiet
    if (!known) {
        val quiet =
            when (settings.strangers) {
                StrangerMode.Ring -> false
                StrangerMode.Expected -> !expected
                StrangerMode.Quiet -> true
            }
        if (quiet) return RingPlan.Quiet
    }
    val evenOnSilent = known && (look?.evenOnSilent == true || (again && settings.twiceRingsLoud))
    return when {
        mode == RingerMode.Normal -> RingPlan(sound = true, vibrate = true, soft = settings.softStart && !again)
        evenOnSilent -> RingPlan(sound = true, vibrate = true, loud = true)
        else -> RingPlan(sound = false, vibrate = mode == RingerMode.Vibrate)
    }
}

private const val MINUTE = 60_000L
private const val WEEK = 7 * 24 * 60 * MINUTE

/** Whether [key] rang, and wasn't answered, in the three minutes before [now]. */
fun rangJustNow(
    calls: List<PastCall>,
    key: String,
    now: Long,
): Boolean = key.isNotEmpty() && calls.any { it.key == key && it.unanswered && it.at in now - 3 * MINUTE..now }

/** Whether a stranger is one the settings say to expect. [clue]: the number is in a recent delivery text. */
fun isExpected(
    calls: List<PastCall>,
    key: String,
    now: Long,
    clue: Boolean,
    savedForWeek: Boolean,
    settings: Settings,
): Boolean =
    settings.expect.any {
        when (it) {
            Expect.Texts -> clue
            Expect.CalledThisWeek -> key.isNotEmpty() && calls.any { c -> c.key == key && c.kind == CallKind.Outgoing && c.at > now - WEEK }
            Expect.SavedForWeek -> savedForWeek
            Expect.TriesTwice -> rangJustNow(calls, key, now)
        }
    }

/** A rhythm tapped out by hand, kept as "350,120,120": buzz and pause lengths in turn, starting with a buzz. */
fun buzzPattern(saved: String?): LongArray? {
    val parts = saved?.split(',')?.mapNotNull { it.toLongOrNull()?.coerceIn(30, 1500) }.orEmpty()
    if (parts.isEmpty()) return null
    // Starts at once, and rests for a second before it repeats.
    return longArrayOf(0) + (if (parts.size % 2 == 0) parts.dropLast(1) else parts) + 1000L
}
