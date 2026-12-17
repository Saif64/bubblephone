package io.github.saif64.bubblephone.call

import android.content.SharedPreferences
import androidx.core.content.edit
import io.github.saif64.bubblephone.data.numberKey

/** A key pressed during a call, and how long after the one before it. */
data class KeyPress(
    val digit: Char,
    val waitMs: Long,
)

/**
 * The keys last pressed on a number's phone menu, for "Press them again".
 *
 * Only a call with one to [MOST] presses is kept, so a PIN, a card or an account number, which all take more, never is.
 */
class KeyMemory(
    private val prefs: SharedPreferences,
) {
    /** Keeps [presses] for [number], unless there were none or too many to be a menu choice. */
    fun keep(
        number: String,
        presses: List<KeyPress>,
    ) {
        if (!worthKeeping(presses)) return
        prefs.edit { putString(numberKey(number), presses.joinToString(",") { "${it.digit}:${it.waitMs}" }) }
    }

    /** Empty when nothing is kept. Reads storage: call it off the main thread. */
    fun of(number: String): List<KeyPress> = parse(prefs.getString(numberKey(number), null))

    fun forgetAll() = prefs.edit { clear() }

    companion object {
        /** The most presses kept; three is a menu choice, four can be a PIN. */
        const val MOST = 3

        /** A replay waits no longer than this between presses. */
        const val LONGEST_WAIT_MS = 4_000L

        private const val KEYS = "0123456789*#"

        fun worthKeeping(presses: List<KeyPress>): Boolean = presses.size in 1..MOST && presses.all { it.digit in KEYS }

        /** Anything that is not as [keep] wrote it reads as nothing. */
        fun parse(saved: String?): List<KeyPress> {
            if (saved.isNullOrEmpty()) return emptyList()
            val presses =
                saved.split(',').map { part ->
                    val digit = part.firstOrNull()
                    val wait = part.substringAfter(':', "").toLongOrNull()
                    if (digit == null || part.getOrNull(1) != ':' || wait == null || wait < 0) return emptyList()
                    KeyPress(digit, wait)
                }
            return if (worthKeeping(presses)) presses else emptyList()
        }
    }
}
