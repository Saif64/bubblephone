package io.github.saif64.bubblephone.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.provider.CallLog.Calls
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

enum class CallKind { Incoming, Outgoing, Missed, Declined, Blocked }

/** One line of the phone's own call log, which stays the truth (ADR-002). */
data class PastCall(
    val id: Long,
    /** Null for a private number. */
    val number: String?,
    val kind: CallKind,
    val at: Long,
    val seconds: Long,
    /** The SIM's phone account, as Telecom names it. */
    val simId: String?,
) {
    /** Worked out once: the call screens, the home tab and the keypad all group by it. */
    val key: String = number?.let(::numberKey).orEmpty()

    /** Someone rang and nobody here answered. */
    val unanswered: Boolean get() = kind == CallKind.Missed || kind == CallKind.Declined

    val talked: Boolean get() = seconds > 0 && (kind == CallKind.Incoming || kind == CallKind.Outgoing)

    /** At least one, as a pill and an operator count them. */
    val minutes: Int get() = ((seconds + 59) / 60).toInt()
}

/** The newest calls in the phone's call log. Reads again whenever it changes. */
class CallHistory(
    internal val context: Context,
    scope: CoroutineScope,
) {
    val calls: StateFlow<List<PastCall>> =
        callbackFlow {
            val observer =
                object : ContentObserver(null) {
                    override fun onChange(selfChange: Boolean) {
                        trySend(Unit)
                    }
                }
            val watching = hasPermission()
            if (watching) context.contentResolver.registerContentObserver(Calls.CONTENT_URI, true, observer)
            awaitClose { if (watching) context.contentResolver.unregisterContentObserver(observer) }
        }.onStart { emit(Unit) }
            .conflate()
            .map { read() }
            .flowOn(Dispatchers.IO)
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), emptyList())

    /** The newest [limit] calls, or only those with [number]. */
    fun read(
        number: String? = null,
        limit: Int = NEWEST,
    ): List<PastCall> {
        if (!hasPermission()) return emptyList()
        val uri =
            if (number == null) {
                Calls.CONTENT_URI
            } else {
                Calls.CONTENT_FILTER_URI
                    .buildUpon()
                    .appendPath(number)
                    .build()
            }
        val projection =
            arrayOf(Calls._ID, Calls.NUMBER, Calls.NUMBER_PRESENTATION, Calls.TYPE, Calls.DATE, Calls.DURATION, Calls.PHONE_ACCOUNT_ID)
        val result = mutableListOf<PastCall>()
        context.contentResolver.query(uri, projection, null, null, "${Calls.DATE} DESC")?.use { c ->
            while (result.size < limit && c.moveToNext()) {
                val kind = kindOf(c.getInt(3)) ?: continue
                val shown = c.getInt(2) == Calls.PRESENTATION_ALLOWED
                result +=
                    PastCall(
                        id = c.getLong(0),
                        number = c.getString(1)?.takeIf { shown && it.isNotBlank() },
                        kind = kind,
                        at = c.getLong(4),
                        seconds = c.getLong(5),
                        simId = c.getString(6),
                    )
            }
        }
        return result
    }

    /** Takes one call out of the phone's call log. The log is watched, so every screen follows. */
    fun delete(id: Long) {
        context.contentResolver.delete(Calls.CONTENT_URI, "${Calls._ID} = ?", arrayOf(id.toString()))
    }

    private fun hasPermission() = context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED

    /** Null for voicemail, which is out of scope. */
    private fun kindOf(type: Int): CallKind? =
        when (type) {
            Calls.INCOMING_TYPE, Calls.ANSWERED_EXTERNALLY_TYPE -> CallKind.Incoming
            Calls.OUTGOING_TYPE -> CallKind.Outgoing
            Calls.MISSED_TYPE -> CallKind.Missed
            Calls.REJECTED_TYPE -> CallKind.Declined
            Calls.BLOCKED_TYPE -> CallKind.Blocked
            else -> null
        }

    private companion object {
        const val NEWEST = 1000
        const val STOP_AFTER_MS = 5_000L
    }
}
