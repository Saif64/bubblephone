package io.github.saif64.bubblephone

import android.app.Application
import io.github.saif64.bubblephone.call.CallHub
import io.github.saif64.bubblephone.call.CallNotifier
import io.github.saif64.bubblephone.data.CallHistory
import io.github.saif64.bubblephone.data.ContactLookup
import io.github.saif64.bubblephone.data.Contacts
import io.github.saif64.bubblephone.data.PhoneDatabase
import io.github.saif64.bubblephone.phone.Dialer
import io.github.saif64.bubblephone.phone.Sims
import kotlinx.coroutines.MainScope

class PhoneApp : Application() {
    val graph: AppGraph by lazy { AppGraph(this) }

    override fun onCreate() {
        super.onCreate()
        graph.notifier.createChannels()
    }
}

/** Hand-wired dependencies (ADR-001). Created once per process. */
class AppGraph(
    app: Application,
) {
    private val scope = MainScope()
    val contacts = ContactLookup(app)
    val people = Contacts(app)
    val history = CallHistory(app, scope)
    val store = PhoneDatabase.open(app).dao()
    val sims = Sims(app)
    val dialer = Dialer(app)
    val notifier = CallNotifier(app)
    val calls = CallHub(contacts, sims, app.getSharedPreferences("calls", 0), scope)
}
