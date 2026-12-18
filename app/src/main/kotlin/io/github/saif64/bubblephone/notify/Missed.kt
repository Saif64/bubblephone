package io.github.saif64.bubblephone.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog.Calls
import android.telecom.TelecomManager
import androidx.compose.ui.graphics.toArgb
import io.github.saif64.bubblephone.MainActivity
import io.github.saif64.bubblephone.PhoneApp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.app.Phrases
import io.github.saif64.bubblephone.call.CallActionReceiver
import io.github.saif64.bubblephone.call.CallNotifier
import io.github.saif64.bubblephone.data.CallHistory
import io.github.saif64.bubblephone.data.ContactLookup
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.avatarColor
import io.github.saif64.bubblephone.home.waiting
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.ZoneId

/** "Ammu rang twice", with Call back and Text. One notification for each person. */
class MissedCalls(
    private val context: Context,
    private val history: CallHistory,
    private val contacts: ContactLookup,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun createChannel() =
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.channel_missed), NotificationManager.IMPORTANCE_DEFAULT),
        )

    /** Call from a background thread. */
    fun show() {
        val phrases = Phrases(context, ZoneId.systemDefault())
        val unseen = history.unseenMissed()
        for (person in waiting(history.read(limit = RECENT), System.currentTimeMillis())) {
            if (person.missed.none { it.id in unseen }) continue
            val name = contacts.find(person.number).name ?: person.number
            val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), FLAGS)
            val notification =
                Notification
                    .Builder(context, CHANNEL)
                    .setSmallIcon(BubbleIcons.Missed)
                    .setContentTitle(phrases.rang(name, person))
                    .setContentText(phrases.missedAt(person))
                    .setCategory(Notification.CATEGORY_MISSED_CALL)
                    .setColor(avatarColor(name).toArgb())
                    .setWhen(person.missed.first().at)
                    .setShowWhen(true)
                    .setAutoCancel(true)
                    .setContentIntent(open)
                    .setDeleteIntent(seenIntent(person.key, person.missed.map { it.id }.filter { it in unseen }))
                    .addAction(action(R.string.call_back, callBack(context, person.number)))
                    .addAction(
                        action(
                            R.string.call_text,
                            PendingIntent.getActivity(context, person.key.hashCode(), textIntent(person.number), FLAGS),
                        ),
                    )
                    // A locked screen says that someone rang, not who, unless Android is set to show it.
                    .setVisibility(Notification.VISIBILITY_PRIVATE)
                    .build()
            manager.notify(TAG, person.key.hashCode(), notification)
        }
    }

    /** One person's notification was swiped away. Call from a background thread. */
    fun seen(ids: LongArray) = history.markMissedSeen(ids)

    private fun seenIntent(
        key: String,
        ids: List<Long>,
    ): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            key.hashCode(),
            Intent(context, CallActionReceiver::class.java)
                .setAction(CallNotifier.ACTION_MISSED_SEEN)
                .putExtra(CallNotifier.EXTRA_IDS, ids.toLongArray()),
            FLAGS,
        )

    /** They have been seen, here or in the app. */
    fun clear() {
        manager.activeNotifications.filter { it.tag == TAG }.forEach { manager.cancel(TAG, it.id) }
        history.markMissedSeen()
    }

    private fun action(
        label: Int,
        intent: PendingIntent,
    ): Notification.Action = Notification.Action.Builder(null, context.getString(label), intent).build()

    private companion object {
        const val CHANNEL = "missed"
        const val TAG = "missed"
        const val RECENT = 200
        const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    }
}

/** Calls back at once. A broadcast to a private receiver, so no other app can make this one call. */
fun callBack(
    context: Context,
    number: String,
): PendingIntent =
    PendingIntent.getBroadcast(
        context,
        number.hashCode(),
        Intent(context, CallActionReceiver::class.java).setAction(CallNotifier.ACTION_CALL).setData(Uri.fromParts("tel", number, null)),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

fun textIntent(number: String): Intent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))

/** Telecom tells the phone app about missed calls, and then shows nothing itself. */
class MissedCallReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != TelecomManager.ACTION_SHOW_MISSED_CALLS_NOTIFICATION) return
        val missed = (context.applicationContext as PhoneApp).graph.missed
        val count = intent.getIntExtra(TelecomManager.EXTRA_NOTIFICATION_COUNT, 0)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (count > 0) missed.show() else missed.clear()
            } finally {
                pending.finish()
            }
        }
    }
}

/** Ids of missed calls Android still counts as new. */
internal fun CallHistory.unseenMissed(): Set<Long> {
    if (context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) return emptySet()
    val ids = mutableSetOf<Long>()
    context.contentResolver
        .query(Calls.CONTENT_URI, arrayOf(Calls._ID), "${Calls.TYPE} = ${Calls.MISSED_TYPE} AND ${Calls.NEW} = 1", null, null)
        ?.use { c -> while (c.moveToNext()) ids += c.getLong(0) }
    return ids
}

/** Without this, Android would announce the same missed calls again after a restart. [ids]: only these, else all. */
internal fun CallHistory.markMissedSeen(ids: LongArray? = null) {
    if (context.checkSelfPermission(Manifest.permission.WRITE_CALL_LOG) != PackageManager.PERMISSION_GRANTED) return
    val seen =
        ContentValues().apply {
            put(Calls.NEW, 0)
            put(Calls.IS_READ, 1)
        }
    val only = ids?.takeIf { it.isNotEmpty() }?.joinToString(prefix = " AND ${Calls._ID} IN (", postfix = ")").orEmpty()
    if (ids != null && only.isEmpty()) return
    context.contentResolver.update(Calls.CONTENT_URI, seen, "${Calls.TYPE} = ${Calls.MISSED_TYPE} AND ${Calls.NEW} = 1$only", null)
}
