package io.github.saif64.bubblephone.call

import android.content.SharedPreferences
import android.os.SystemClock
import android.telecom.Call
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import androidx.core.content.edit
import io.github.saif64.bubblephone.data.ContactInfo
import io.github.saif64.bubblephone.data.ContactLookup
import io.github.saif64.bubblephone.data.PhoneDao
import io.github.saif64.bubblephone.data.numberKey
import io.github.saif64.bubblephone.phone.Sim
import io.github.saif64.bubblephone.phone.Sims
import io.github.saif64.bubblephone.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Mute and where the sound goes belong to the service Telecom binds, not to a call. */
interface CallAudio {
    fun mute(on: Boolean)

    fun route(to: AudioRoute)
}

/** Holds the live calls. The only class that touches Telecom's [Call] (ADR-002). Main thread only. */
class CallHub(
    private val contacts: ContactLookup,
    private val sims: Sims,
    private val store: PhoneDao,
    private val settings: SettingsStore,
    private val prefs: SharedPreferences,
    private val scope: CoroutineScope,
    private val keys: KeyMemory,
    /** Whether Do Not Disturb lets this number ring. Blocks, so it runs off the main thread. */
    private val allowsThroughDnd: (String?) -> Boolean = { true },
) {
    private class Entry(
        val id: Int,
        val call: Call,
        var palette: CallPalette,
        val shape: PhotoShape,
    ) {
        var contact = ContactInfo()
        var lookedUp: String? = null
        var resolved = false
        var activeSince: Long? = null
        var heldSince: Long? = null

        /** Do Not Disturb has been asked about this call, and lets it ring. */
        var dndChecked = false
        var dndAllows = true

        /** What was pressed on the keypad, with the wait before each press. */
        val presses = mutableListOf<KeyPress>()
        var lastPress = 0L
    }

    private val entries = mutableListOf<Entry>()
    private var lastId = 0
    private val live = MutableStateFlow(CallsState())
    val state: StateFlow<CallsState> = live

    /** Whether the call screen is in front. */
    val onScreen = MutableStateFlow(false)

    /** Set when a talk with a stranger ends, until "Who was that?" is closed. */
    val ended = MutableStateFlow<EndedCall?>(null)

    /** Set while Telecom is bound. */
    var audio: CallAudio? = null

    private val callback =
        object : Call.Callback() {
            override fun onStateChanged(
                call: Call,
                state: Int,
            ) = publish()

            override fun onDetailsChanged(
                call: Call,
                details: Call.Details,
            ) = publish()

            override fun onParentChanged(
                call: Call,
                parent: Call?,
            ) = publish()

            override fun onConferenceableCallsChanged(
                call: Call,
                conferenceableCalls: List<Call>,
            ) = publish()
        }

    /** Returns the new call's phase. */
    fun added(call: Call): Phase {
        val entry = Entry(++lastId, call, shuffle(), PhotoShape.entries.random())
        entries += entry
        call.registerCallback(callback)
        val phase = phaseOf(call)
        if (phase == Phase.Ringing) checkDnd(entry) else entry.dndChecked = true
        publish()
        return phase
    }

    /** Asks Android once, as a ringing call arrives, the way its own dialer does. */
    private fun checkDnd(entry: Entry) {
        val number = numberOf(entry.call)
        scope.launch {
            entry.dndAllows = withContext(Dispatchers.IO) { allowsThroughDnd(number) }
            entry.dndChecked = true
            publish()
        }
    }

    /** Returns the call as it was, if it was known here. */
    fun removed(call: Call): LiveCall? {
        call.unregisterCallback(callback)
        val entry = entries.find { it.call == call } ?: return null
        val last = toLive(entry)
        if (settings.settings.value.keepKeys) last.number?.let { keys.keep(it, entry.presses) }
        entries -= entry
        publish()
        return last
    }

    /** Telecom let go of the service: no call is left to show. */
    fun unbound() {
        audio = null
        entries.forEach { it.call.unregisterCallback(callback) }
        entries.clear()
        live.value = CallsState()
    }

    fun muteChanged(on: Boolean) = live.update { it.copy(muted = on) }

    fun routeChanged(route: AudioRoute) = live.update { it.copy(route = route) }

    fun routesChanged(routes: List<RouteOption>) = live.update { it.copy(routes = routes) }

    /** Android puts a call that is already active on hold. */
    fun answer(id: Int) = withCall(id) { answer(VideoProfile.STATE_AUDIO_ONLY) }

    fun decline(
        id: Int,
        text: String? = null,
    ) = withCall(id) { reject(text != null, text) }

    fun end(id: Int) = withCall(id) { disconnect() }

    fun hold(
        id: Int,
        on: Boolean,
    ) = withCall(id) { if (on) hold() else unhold() }

    fun mute(on: Boolean) {
        audio?.mute(on)
    }

    fun route(to: AudioRoute) {
        audio?.route(to)
    }

    /** Off goes back to Bluetooth when it is there, as a headset user expects. */
    fun speaker(on: Boolean) =
        route(
            when {
                on -> AudioRoute.Speaker
                live.value.routes.any { it.route == AudioRoute.Bluetooth } -> AudioRoute.Bluetooth
                else -> AudioRoute.Earpiece
            },
        )

    /** Joins [id] with the other call on the line, as the network allows. */
    fun merge(id: Int) {
        val entry = entries.find { it.id == id } ?: return
        val call = entry.call
        when {
            call.details.can(Call.Details.CAPABILITY_MERGE_CONFERENCE) -> call.mergeConference()
            else -> call.conferenceableCalls.firstOrNull()?.let(call::conference)
        }
    }

    /** A key pressed on the keypad: sounded, and kept for "Press them again". */
    fun tone(
        id: Int,
        digit: Char,
    ) {
        val entry = entries.find { it.id == id } ?: return
        val now = SystemClock.elapsedRealtime()
        if (entry.presses.size <= KeyMemory.MOST) {
            entry.presses += KeyPress(digit, if (entry.presses.isEmpty()) 0 else now - entry.lastPress)
        }
        entry.lastPress = now
        sound(entry.call, digit)
    }

    /** Plays [presses] again with the same waits between them, so a phone menu has time to speak. */
    fun replay(
        id: Int,
        presses: List<KeyPress>,
    ) {
        scope.launch {
            for (press in presses) {
                delay(press.waitMs.coerceIn(0, KeyMemory.LONGEST_WAIT_MS))
                val call = entries.find { it.id == id }?.call ?: return@launch
                sound(call, press.digit)
            }
        }
    }

    private fun sound(
        call: Call,
        digit: Char,
    ) {
        call.playDtmfTone(digit)
        scope.launch {
            delay(TONE_MS)
            call.stopDtmfTone()
        }
    }

    fun chooseSim(
        id: Int,
        sim: Sim,
    ) = withCall(id) { phoneAccountSelected(sim.handle, false) }

    /** A call that is already gone is nothing to act on. */
    private fun withCall(
        id: Int,
        action: Call.() -> Unit,
    ) {
        entries.find { it.id == id }?.call?.action()
    }

    private fun shuffle(): CallPalette {
        val last = CallPalette.entries.find { it.name == prefs.getString(LAST_PALETTE, null) }
        return nextPalette(last).also { prefs.edit { putString(LAST_PALETTE, it.name) } }
    }

    private fun publish() {
        entries.forEach(::lookUp)
        // The calls inside a conference show as the one conference.
        live.update { state -> state.copy(calls = entries.filter { it.call.parent == null }.map(::toLive)) }
    }

    private fun lookUp(entry: Entry) {
        val number = numberOf(entry.call) ?: return
        if (number == entry.lookedUp) return
        entry.lookedUp = number
        scope.launch {
            withContext(Dispatchers.IO) {
                val found = contacts.find(number)
                // A number saved for a week has a name too, though not in the phone's contacts.
                val contact = if (found.name == null) found.copy(name = store.weekName(numberKey(number))) else found
                val look = store.look(contact.person ?: numberKey(number))
                val photo = contact.photoUri.takeIf { settings.settings.value.photos && look?.nameOnly != true }
                entry.contact = contact.copy(photoUri = photo, posterUri = contact.posterUri.takeIf { photo != null })
                CallPalette.entries.find { it.name == look?.palette }?.let { entry.palette = it }
            }
            entry.resolved = true
            publish()
        }
    }

    private fun toLive(entry: Entry): LiveCall {
        val details = entry.call.details
        val phase = phaseOf(entry.call)
        if (phase == Phase.Active && entry.activeSince == null) entry.activeSince = startOf(details)
        entry.heldSince = if (phase == Phase.Held) entry.heldSince ?: SystemClock.elapsedRealtime() else null
        return LiveCall(
            id = entry.id,
            number = numberOf(entry.call),
            contact = entry.contact,
            sim = sims.of(details.accountHandle),
            phase = phase,
            activeSince = entry.activeSince,
            palette = entry.palette,
            shape = entry.shape,
            conference = details.hasProperty(Call.Details.PROPERTY_CONFERENCE),
            canHold = details.can(Call.Details.CAPABILITY_HOLD),
            canReply = details.can(Call.Details.CAPABILITY_RESPOND_VIA_TEXT),
            resolved = (entry.resolved || numberOf(entry.call) == null) && entry.dndChecked,
            startedAt = details.creationTimeMillis,
            quietByAndroid = details.extras?.getBoolean(Call.EXTRA_SILENT_RINGING_REQUESTED) == true || !entry.dndAllows,
            outgoing = details.callDirection == Call.Details.DIRECTION_OUTGOING,
            canMerge = details.can(Call.Details.CAPABILITY_MERGE_CONFERENCE) || entry.call.conferenceableCalls.isNotEmpty(),
            heldSince = entry.heldSince,
        )
    }

    /** Now, unless the app restarted during the call: then the time Telecom kept is the best there is. */
    private fun startOf(details: Call.Details): Long {
        val sinceConnect = System.currentTimeMillis() - details.connectTimeMillis
        return SystemClock.elapsedRealtime() - if (details.connectTimeMillis > 0) sinceConnect.coerceAtLeast(0) else 0
    }

    private fun numberOf(call: Call): String? =
        call.details
            .takeIf { it.handlePresentation == TelecomManager.PRESENTATION_ALLOWED }
            ?.handle
            ?.schemeSpecificPart
            ?.takeIf { it.isNotBlank() }

    private fun phaseOf(call: Call): Phase =
        when (call.details.state) {
            Call.STATE_SELECT_PHONE_ACCOUNT -> Phase.ChooseSim
            Call.STATE_RINGING, Call.STATE_SIMULATED_RINGING -> Phase.Ringing
            Call.STATE_ACTIVE, Call.STATE_AUDIO_PROCESSING -> Phase.Active
            Call.STATE_HOLDING -> Phase.Held
            Call.STATE_DISCONNECTING, Call.STATE_DISCONNECTED -> Phase.Ended
            else -> Phase.Dialing
        }

    private companion object {
        const val LAST_PALETTE = "last_palette"
        const val TONE_MS = 150L
    }
}
