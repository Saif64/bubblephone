package io.github.saif64.bubblephone

import android.app.Application
import io.github.saif64.bubblephone.call.CallHub
import io.github.saif64.bubblephone.call.CallNotifier
import io.github.saif64.bubblephone.call.CallSide
import io.github.saif64.bubblephone.call.KeyMemory
import io.github.saif64.bubblephone.data.CallHistory
import io.github.saif64.bubblephone.data.ContactLookup
import io.github.saif64.bubblephone.data.Contacts
import io.github.saif64.bubblephone.data.PhoneDatabase
import io.github.saif64.bubblephone.notify.MissedCalls
import io.github.saif64.bubblephone.notify.Reminders
import io.github.saif64.bubblephone.phone.Blocked
import io.github.saif64.bubblephone.phone.Dialer
import io.github.saif64.bubblephone.phone.Sims
import io.github.saif64.bubblephone.ring.StrangerLog
import io.github.saif64.bubblephone.settings.SettingsStore
import io.github.saif64.bubblephone.text.TextClues
import kotlinx.coroutines.MainScope

class PhoneApp : Application() {
    val graph: AppGraph by lazy { AppGraph(this) }

    override fun onCreate() {
        super.onCreate()
        graph.notifier.createChannels()
        graph.missed.createChannel()
        graph.reminders.createChannel()
    }
}

/** Hand-wired dependencies (ADR-001). Created once per process. */
class AppGraph(
    app: Application,
) {
    val scope = MainScope()
    val contacts = ContactLookup(app)
    val people = Contacts(app)
    val history = CallHistory(app, scope)
    val store = PhoneDatabase.open(app).dao()
    val sims = Sims(app)
    val dialer = Dialer(app)
    val blocked = Blocked(app)
    val settings = SettingsStore(app.getSharedPreferences("settings", 0))
    val texts = TextClues(app)
    val strangers = StrangerLog(app.getSharedPreferences("strangers", 0))
    val missed = MissedCalls(app, history, contacts)
    val reminders = Reminders(app, store, contacts)
    val notifier = CallNotifier(app)
    val keys = KeyMemory(app.getSharedPreferences("keys", 0))
    val calls = CallHub(contacts, sims, store, settings, app.getSharedPreferences("calls", 0), scope, keys, notifier::allowsThroughDnd)
    val side = CallSide(store, history, texts, reminders, keys)
}
