package io.github.saif64.bubblephone.notify

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.toArgb
import io.github.saif64.bubblephone.MainActivity
import io.github.saif64.bubblephone.PhoneApp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.data.ContactLookup
import io.github.saif64.bubblephone.data.PhoneDao
import io.github.saif64.bubblephone.data.Reminder
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.avatarColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Promises to call back. Android may bring one a few minutes late to save battery. */
class Reminders(
    private val context: Context,
    private val store: PhoneDao,
    private val contacts: ContactLookup,
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun createChannel() =
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_HIGH),
        )

    suspend fun set(reminder: Reminder) {
        store.save(reminder)
        arm(reminder)
    }

    /** Kept, or no longer wanted. */
    suspend fun forget(person: String) {
        alarms.cancel(alarm(person))
        manager.cancel(TAG, person.hashCode())
        store.deleteReminder(person)
    }

    /** Alarms don't survive a restart. One that came due meanwhile rings now. */
    suspend fun rearm() = store.reminders().first().forEach(::arm)

    /** Call from a background thread. */
    suspend fun show(person: String) {
        val reminder = store.reminders().first().find { it.person == person } ?: return
        val name = contacts.find(reminder.number).name ?: store.weekName(person) ?: reminder.number
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), FLAGS)
        manager.notify(
            TAG,
            person.hashCode(),
            Notification
                .Builder(context, CHANNEL)
                .setSmallIcon(BubbleIcons.Call)
                .setContentTitle(context.getString(R.string.reminder_title, name))
                .setContentText(context.getString(R.string.reminder_body))
                .setCategory(Notification.CATEGORY_REMINDER)
                .setColor(avatarColor(name).toArgb())
                .setAutoCancel(true)
                .setContentIntent(open)
                .addAction(
                    Notification.Action.Builder(null, context.getString(R.string.keypad_call), callBack(context, reminder.number)).build(),
                ).build(),
        )
    }

    private fun arm(reminder: Reminder) = alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.at, alarm(reminder.person))

    private fun alarm(person: String): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            person.hashCode(),
            Intent(context, ReminderReceiver::class.java).putExtra(ReminderReceiver.PERSON, person),
            FLAGS,
        )

    private companion object {
        const val CHANNEL = "reminders"
        const val TAG = "reminder"
        const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    }
}

/** A reminder is due, or the phone restarted. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val reminders = (context.applicationContext as PhoneApp).graph.reminders
        val person = intent.getStringExtra(PERSON)
        if (person == null && intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (person != null) reminders.show(person) else reminders.rearm()
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val PERSON = "person"
    }
}
