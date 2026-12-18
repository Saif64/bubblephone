package io.github.saif64.bubblephone.call

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.ui.graphics.toArgb
import androidx.core.net.toUri
import io.github.saif64.bubblephone.PhoneApp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.design.BubbleIcons
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The call notification: in the call's own colour while it rings, and Android's own grey call card once you
 * talk, so Android 16 can show it as a Live Update with the green chip in the status bar.
 */
class CallNotifier(
    private val context: Context,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun createChannels() {
        // Silent: Ringer makes the sound.
        val incoming =
            NotificationChannel(INCOMING, context.getString(R.string.channel_incoming), NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        val ongoing = NotificationChannel(ONGOING, context.getString(R.string.channel_ongoing), NotificationManager.IMPORTANCE_LOW)
        manager.createNotificationChannels(listOf(incoming, ongoing))
    }

    /**
     * Whether Do Not Disturb lets a call from [number] through, as the phone's own dialer decides: starred contacts,
     * repeat callers and whatever else the user allowed. Call from a background thread.
     */
    fun allowsThroughDnd(number: String?): Boolean {
        if (manager.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) return true
        val caller = number?.let { Uri.fromParts("tel", it, null) } ?: Uri.EMPTY
        // If Android can't say, the call rings: a call must never be silent by mistake.
        return runCatching { manager.matchesCallFilter(caller) }.getOrDefault(true)
    }

    /** Whether the user let ringing calls show through Do Not Disturb, in Android's settings for the channel. */
    fun overridesDnd(): Boolean = manager.getNotificationChannel(INCOMING)?.canBypassDnd() == true

    /** Android's page for the ringing calls channel, where "Override Do Not Disturb" is. */
    fun incomingSettings(): Intent =
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, INCOMING)

    /** [quiet] when the call is already on screen, so Android's own banner stays away. */
    suspend fun build(
        call: LiveCall,
        quiet: Boolean,
        hidden: Boolean,
    ): Notification {
        val title = if (hidden) context.getString(call.hiddenTitle) else call.title(context)
        val person =
            Person
                .Builder()
                .setName(title)
                .setImportant(true)
                // Android matches a call to Do Not Disturb's starred contacts and repeat callers by this.
                .setUri(call.number?.takeIf { !call.conference }?.let { Uri.fromParts("tel", it, null).toString() })
                .setIcon(
                    call.contact.thumbnailUri
                        ?.takeIf { !hidden }
                        ?.let { photo(it) },
                ).build()
        val open = activity(call.id, CallActivity.intent(context))
        val ringing = call.phase == Phase.Ringing
        val builder =
            Notification
                .Builder(context, if (ringing && !quiet) INCOMING else ONGOING)
                .setSmallIcon(BubbleIcons.Call)
                .setContentIntent(open)
                .setCategory(Notification.CATEGORY_CALL)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setColor(call.colors.ground.toArgb())
        call.sim?.let { builder.setSubText(it.label) }
        if (ringing) {
            builder.setContentText(context.getString(call.phase.label)).setColorized(true)
            if (!quiet) builder.setFullScreenIntent(open, true)
            builder
                .setStyle(
                    Notification.CallStyle.forIncomingCall(
                        person,
                        action(call.id, ACTION_DECLINE),
                        // An activity, because a notification's broadcast may not open one.
                        activity(-call.id, CallActivity.answerIntent(context, call.id)),
                    ),
                )
        } else {
            builder
                .setContentText(context.getString(if (call.phase == Phase.Active) R.string.call_ongoing else call.phase.label))
                .setStyle(Notification.CallStyle.forOngoingCall(person, action(call.id, ACTION_END)))
                .addAction(
                    Notification.Action
                        .Builder(
                            Icon.createWithResource(context, BubbleIcons.Speaker),
                            context.getString(R.string.call_speaker),
                            action(call.id, ACTION_SPEAKER),
                        ).build(),
                )
            // An ongoing call may stay in the status bar as a Live Update; colourised notifications may not.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) builder.setRequestPromotedOngoing(true)
            call.activeSince?.let {
                builder
                    .setUsesChronometer(true)
                    .setShowWhen(true)
                    .setWhen(System.currentTimeMillis() - (SystemClock.elapsedRealtime() - it))
            }
        }
        return builder.build()
    }

    private suspend fun photo(uri: String): Icon? =
        withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.openInputStream(uri.toUri())?.use(BitmapFactory::decodeStream) }
                .getOrNull()
                ?.let(Icon::createWithBitmap)
        }

    private fun activity(
        requestCode: Int,
        intent: Intent,
    ) = PendingIntent.getActivity(context, requestCode, intent, FLAGS)

    private fun action(
        callId: Int,
        action: String,
    ): PendingIntent {
        val intent = Intent(context, CallActionReceiver::class.java).setAction(action).putExtra(EXTRA_CALL, callId)
        return PendingIntent.getBroadcast(context, callId, intent, FLAGS)
    }

    companion object {
        const val ACTION_DECLINE = "decline"
        const val ACTION_END = "end"
        const val ACTION_CALL = "call"
        const val ACTION_SPEAKER = "speaker"
        const val EXTRA_CALL = "call"
        const val ACTION_MISSED_SEEN = "missed_seen"
        const val EXTRA_IDS = "ids"
        private const val INCOMING = "incoming"
        private const val ONGOING = "ongoing"
        private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    }
}

/** Decline, Speaker and Hang up on the call's notification, and Call on a missed call or a reminder. */
class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val graph = (context.applicationContext as PhoneApp).graph
        val calls = graph.calls
        val id = intent.getIntExtra(CallNotifier.EXTRA_CALL, 0)
        when (intent.action) {
            CallNotifier.ACTION_DECLINE -> {
                calls.decline(id)
            }

            CallNotifier.ACTION_END -> {
                calls.end(id)
            }

            CallNotifier.ACTION_SPEAKER -> {
                calls.speaker(calls.state.value.route != AudioRoute.Speaker)
            }

            CallNotifier.ACTION_CALL -> {
                intent.data?.schemeSpecificPart?.let { graph.dialer.call(it) }
            }

            CallNotifier.ACTION_MISSED_SEEN -> {
                // Swiped away: those missed calls stay away when someone else's are shown.
                val ids = intent.getLongArrayExtra(CallNotifier.EXTRA_IDS) ?: return
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        graph.missed.seen(ids)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }
}

/** Who is calling, in words: never empty. */
fun LiveCall.title(context: Context): String =
    when {
        conference -> context.getString(R.string.call_conference)
        else -> contact.name ?: number ?: context.getString(R.string.call_private_number)
    }

/** For a locked screen that must not say who it is. */
val LiveCall.hiddenTitle: Int get() = if (contact.name != null) R.string.call_someone_known else R.string.call_not_in_contacts

val Phase.label: Int
    get() =
        when (this) {
            Phase.ChooseSim -> R.string.call_choose_sim
            Phase.Ringing -> R.string.call_incoming
            Phase.Dialing -> R.string.call_calling
            Phase.Active -> R.string.call_active
            Phase.Held -> R.string.call_held
            Phase.Ended -> R.string.call_ended
        }
