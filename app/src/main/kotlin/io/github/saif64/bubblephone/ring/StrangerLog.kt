package io.github.saif64.bubblephone.ring

import android.content.SharedPreferences
import androidx.core.content.edit

/** How many strangers rang and didn't, for the last seven days. Times only: no numbers. */
class StrangerLog(
    private val prefs: SharedPreferences,
) {
    data class Week(
        val riders: Int,
        val quiet: Int,
    )

    fun add(
        now: Long,
        rider: Boolean,
        rang: Boolean,
    ) {
        val kind =
            if (!rang) {
                QUIET
            } else if (rider) {
                RIDER
            } else {
                return
            }
        prefs.edit { putString(KEY, (recent(now) + "$now$kind").joinToString(",")) }
    }

    fun week(now: Long): Week {
        val all = recent(now)
        return Week(all.count { it.endsWith(RIDER) }, all.count { it.endsWith(QUIET) })
    }

    private fun recent(now: Long): List<String> =
        prefs
            .getString(KEY, null)
            .orEmpty()
            .split(',')
            .filter { (it.dropLast(1).toLongOrNull() ?: 0) > now - WEEK_MS }

    private companion object {
        const val KEY = "strangers"
        const val RIDER = 'r'
        const val QUIET = 'q'
        const val WEEK_MS = 7 * 24 * 60 * 60 * 1000L
    }
}
