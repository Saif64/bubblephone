package io.github.saif64.bubblephone.text

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.provider.Telephony.Sms.Inbox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withContext

/**
 * Looks in Android's message store, only while a stranger rings or is on the line (ADR-005). Nothing here is stored or
 * logged, and nothing runs between calls.
 */
class TextClues(
    private val context: Context,
) {
    val allowed: Boolean get() = context.checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    /** One look at the last three days. */
    suspend fun clue(number: String): Clue? =
        withContext(Dispatchers.IO) { clueFor(number, received(System.currentTimeMillis() - THREE_DAYS_MS)) }

    /** Codes that arrive from [since] on, for as long as it is collected. */
    fun codes(since: Long): Flow<ArrivedCode> {
        if (!allowed) return emptyFlow()
        return callbackFlow {
            val observer =
                object : ContentObserver(null) {
                    override fun onChange(selfChange: Boolean) {
                        trySend(Unit)
                    }
                }
            context.contentResolver.registerContentObserver(android.provider.Telephony.Sms.CONTENT_URI, true, observer)
            awaitClose { context.contentResolver.unregisterContentObserver(observer) }
        }.conflate()
            .mapNotNull { received(since).firstNotNullOfOrNull { sms -> codeIn(sms.body)?.let { ArrivedCode(sms.sender, it) } } }
            .distinctUntilChanged()
            .flowOn(Dispatchers.IO)
    }

    /** Newest first. Empty if the permission is gone or the store fails: a call goes on without it. */
    private fun received(since: Long): List<Sms> {
        if (!allowed) return emptyList()
        val result = mutableListOf<Sms>()
        try {
            context.contentResolver
                .query(
                    Inbox.CONTENT_URI,
                    arrayOf(Inbox.ADDRESS, Inbox.BODY, Inbox.DATE),
                    "${Inbox.DATE} >= ?",
                    arrayOf("$since"),
                    "${Inbox.DATE} DESC",
                )?.use { c ->
                    while (result.size < MOST_TEXTS && c.moveToNext()) {
                        result += Sms(c.getString(0).orEmpty(), c.getString(1).orEmpty(), c.getLong(2))
                    }
                }
        } catch (e: RuntimeException) {
            return emptyList()
        }
        return result
    }

    private companion object {
        const val THREE_DAYS_MS = 3 * 24 * 60 * 60 * 1000L
        const val MOST_TEXTS = 500
    }
}
