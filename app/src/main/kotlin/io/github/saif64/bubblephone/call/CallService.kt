package io.github.saif64.bubblephone.call

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.OutcomeReceiver
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.CallEndpointException
import android.telecom.InCallService
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
import io.github.saif64.bubblephone.PhoneApp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.data.numberKey
import io.github.saif64.bubblephone.ring.Ringer
import io.github.saif64.bubblephone.ring.buzzPattern
import io.github.saif64.bubblephone.ring.isExpected
import io.github.saif64.bubblephone.ring.rangJustNow
import io.github.saif64.bubblephone.ring.ringPlan
import io.github.saif64.bubblephone.settings.StrangerMode
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Telecom binds this while there is a call. It hands the calls to [CallHub] and keeps the call notification up. */
class CallService :
    InCallService(),
    CallAudio {
    private val graph by lazy { (application as PhoneApp).graph }
    private val scope = MainScope()
    private val overlay by lazy {
        CallOverlay(this, graph.calls, graph.side, { graph.settings.settings.value.theme }) { startActivity(CallActivity.intent(this)) }
    }

    /** On and unlocked: someone is using the phone, so a call must not take the whole screen. */
    private val inUse = MutableStateFlow(false)
    private val screen =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) = checkInUse()
        }
    private var endpoints = emptyList<CallEndpoint>()
    private val ringer by lazy { Ringer(this, scope) }
    private val ear by lazy {
        val power = getSystemService(PowerManager::class.java)
        if (power.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
            power.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "bubblephone:ear").apply { setReferenceCounted(false) }
        } else {
            null
        }
    }

    override fun onCreate() {
        super.onCreate()
        graph.calls.audio = this
        checkInUse()
        val changes = IntentFilter(Intent.ACTION_USER_PRESENT)
        changes.addAction(Intent.ACTION_SCREEN_OFF)
        changes.addAction(Intent.ACTION_SCREEN_ON)
        registerReceiver(screen, changes, RECEIVER_NOT_EXPORTED)
        scope.launch { graph.calls.state.collect(::screenAtEar) }
        scope.launch {
            // Rings again in full when the call on the line ends while another one waits.
            graph.calls.state
                .map { it.ringing?.id to it.onTheLine }
                .distinctUntilChanged()
                .collectLatest { (id, busy) -> ring(id, busy) }
        }
        scope.launch {
            graph.calls.state
                .map { state -> state.current?.takeIf { it.resolved && it.phase != Phase.Ended } }
                .distinctUntilChangedBy { it?.id }
                .collectLatest(::lookAfter)
        }
        scope.launch {
            combine(graph.calls.state, graph.calls.onScreen, inUse, ::show).distinctUntilChanged().collectLatest { show ->
                overlay.show(show.overlay)
                showNotification(show)
            }
        }
    }

    override fun onDestroy() {
        ringer.stop()
        scope.cancel()
        unregisterReceiver(screen)
        overlay.show(null)
        ear?.release()
        graph.calls.unbound()
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        // A ringing call opens through its notification: full screen when locked, a heads-up when the phone is in use.
        if (graph.calls.added(call) != Phase.Ringing) startActivity(CallActivity.intent(this))
    }

    override fun onCallRemoved(call: Call) {
        val last = graph.calls.removed(call) ?: return
        val info = graph.side.info.value[last.id]
        val since = last.activeSince
        if (since != null && last.number != null && last.contact.name == null && !last.conference) {
            graph.calls.ended.value = EndedCall(last, (SystemClock.elapsedRealtime() - since) / 1000, info?.clue?.name)
        }
        // Outlives this service, which Telecom lets go of at once.
        graph.scope.launch { graph.side.ended(last, talked = since != null) }
    }

    /** A volume key was pressed. */
    override fun onSilenceRinger() = ringer.hush()

    /** Rings for [id] until it is answered, declined or gone. Anything that takes too long rings as usual. */
    private suspend fun ring(
        id: Int?,
        busy: Boolean,
    ) {
        ringer.stop()
        if (id == null) return
        if (busy) {
            ringer.waiting()
            return
        }
        val settings = graph.settings.settings.value
        val call =
            withTimeoutOrNull(NAME_WITHIN_MS) {
                graph.calls.state
                    .mapNotNull { state -> state.ringing?.takeIf { it.id == id && it.resolved } }
                    .first()
            }
        val info = call?.let { withTimeoutOrNull(CLUE_WITHIN_MS) { graph.side.load(it) } }
        val now = System.currentTimeMillis()
        val plan =
            if (call == null || info == null) {
                val quiet = call?.quietByAndroid ?: false
                ringPlan(ringer.mode, quiet, known = true, expected = true, again = false, look = null, settings)
            } else {
                val known = call.contact.name != null
                val expected =
                    isExpected(info.past, numberKey(call.number.orEmpty()), now, info.clue != null, savedForWeek = false, settings)
                val again = rangJustNow(info.past, numberKey(call.number.orEmpty()), now)
                if (!known) {
                    graph.strangers.add(
                        now,
                        rider = info.clue != null,
                        rang =
                            settings.strangers == StrangerMode.Ring || (settings.strangers == StrangerMode.Expected && expected),
                    )
                }
                ringPlan(ringer.mode, call.quietByAndroid, known, expected, again, info.look, settings)
            }
        ringer.ring(
            plan,
            (info?.look?.ringtone ?: call?.contact?.ringtone)?.toUri(),
            buzzPattern(info?.look?.buzz),
            settings.flipToHush,
            call
                ?.contact
                ?.name
                ?.takeIf { settings.sayName }
                ?.let { getString(R.string.ring_say, it) },
        )
    }

    /** Calls going out have things to show too, and a stranger on the line is watched for codes. */
    private suspend fun lookAfter(call: LiveCall?) {
        if (call == null) return
        if (call.id !in graph.side.info.value) graph.side.load(call)
        if (call.contact.name == null && !call.conference) graph.side.watchCodes(call)
    }

    /** What to show for a call, beside the call screen itself. */
    private data class Show(
        val call: LiveCall?,
        val overlay: OverlayKind?,
        val quiet: Boolean,
        val inUse: Boolean,
    )

    private fun show(
        state: CallsState,
        onScreen: Boolean,
        inUse: Boolean,
    ): Show {
        val call = state.ringing ?: state.current
        val overlay =
            when {
                onScreen || !inUse || !Settings.canDrawOverlays(this) -> null

                // Do Not Disturb keeps a call it holds back off the screen, as the phone's own dialer does.
                state.ringing != null && state.ringing?.quietByAndroid != true -> OverlayKind.Banner

                call?.phase == Phase.Dialing || call?.phase == Phase.Active || call?.phase == Phase.Held -> OverlayKind.Pill

                else -> null
            }
        val heldBack = state.ringing?.quietByAndroid == true
        return Show(call, overlay, quiet = onScreen || overlay == OverlayKind.Banner || heldBack, inUse)
    }

    private fun checkInUse() {
        inUse.value =
            getSystemService(PowerManager::class.java).isInteractive && !getSystemService(KeyguardManager::class.java).isKeyguardLocked
    }

    private suspend fun showNotification(show: Show) {
        val call = show.call
        if (call == null || call.phase == Phase.Ended) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            return
        }
        val id = if (call.phase == Phase.Ringing) INCOMING_ID else ONGOING_ID
        startForeground(
            id,
            graph.notifier.build(call, show.quiet, hidden = !show.inUse && graph.settings.settings.value.hideNames),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL,
        )
    }

    /** The screen goes off at the ear only while talking through the earpiece. */
    private fun screenAtEar(state: CallsState) {
        val talking = state.ringing == null && state.calls.any { it.phase == Phase.Active || it.phase == Phase.Dialing }
        if (talking && state.route == AudioRoute.Earpiece) {
            ear?.acquire(LONGEST_CALL_MS)
        } else {
            ear?.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
        }
    }

    override fun mute(on: Boolean) = setMuted(on)

    override fun route(to: AudioRoute) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            requestEndpoint(to)
        } else {
            setAudioRoute(
                when (to) {
                    AudioRoute.Speaker -> CallAudioState.ROUTE_SPEAKER
                    AudioRoute.Bluetooth -> CallAudioState.ROUTE_BLUETOOTH
                    else -> CallAudioState.ROUTE_WIRED_OR_EARPIECE
                },
            )
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun requestEndpoint(to: AudioRoute) {
        val wanted =
            when (to) {
                AudioRoute.Speaker -> listOf(CallEndpoint.TYPE_SPEAKER)
                AudioRoute.Bluetooth -> listOf(CallEndpoint.TYPE_BLUETOOTH)
                else -> listOf(CallEndpoint.TYPE_WIRED_HEADSET, CallEndpoint.TYPE_EARPIECE)
            }
        val endpoint = wanted.firstNotNullOfOrNull { type -> endpoints.find { it.endpointType == type } } ?: return
        // The buttons show the route Android reports, so a refusal needs nothing more.
        requestCallEndpointChange(
            endpoint,
            mainExecutor,
            object : OutcomeReceiver<Void, CallEndpointException> {
                override fun onResult(result: Void?) = Unit
            },
        )
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun onAvailableCallEndpointsChanged(availableEndpoints: List<CallEndpoint>) {
        endpoints = availableEndpoints
        graph.calls.routesChanged(
            routeOptions(availableEndpoints.map { endpoint -> routeOf(endpoint.endpointType) to endpoint.endpointName.toString() }),
        )
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun onCallEndpointChanged(callEndpoint: CallEndpoint) = graph.calls.routeChanged(routeOf(callEndpoint.endpointType))

    private fun routeOf(endpointType: Int): AudioRoute =
        when (endpointType) {
            CallEndpoint.TYPE_SPEAKER -> AudioRoute.Speaker
            CallEndpoint.TYPE_BLUETOOTH -> AudioRoute.Bluetooth
            CallEndpoint.TYPE_WIRED_HEADSET -> AudioRoute.Wired
            else -> AudioRoute.Earpiece
        }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun onMuteStateChanged(isMuted: Boolean) = graph.calls.muteChanged(isMuted)

    @Deprecated("Android 13 only: call endpoints replace it from API 34.")
    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        graph.calls.muteChanged(audioState.isMuted)
        val mask = audioState.supportedRouteMask
        graph.calls.routesChanged(
            routeOptions(
                listOfNotNull(
                    (AudioRoute.Wired to null).takeIf { mask and CallAudioState.ROUTE_WIRED_HEADSET != 0 },
                    (AudioRoute.Earpiece to null).takeIf { mask and CallAudioState.ROUTE_EARPIECE != 0 },
                    (AudioRoute.Speaker to null).takeIf { mask and CallAudioState.ROUTE_SPEAKER != 0 },
                    (AudioRoute.Bluetooth to null).takeIf { mask and CallAudioState.ROUTE_BLUETOOTH != 0 },
                ),
            ),
        )
        graph.calls.routeChanged(
            when (audioState.route) {
                CallAudioState.ROUTE_SPEAKER -> AudioRoute.Speaker
                CallAudioState.ROUTE_BLUETOOTH -> AudioRoute.Bluetooth
                CallAudioState.ROUTE_WIRED_HEADSET -> AudioRoute.Wired
                else -> AudioRoute.Earpiece
            },
        )
    }

    private companion object {
        const val INCOMING_ID = 1
        const val ONGOING_ID = 2
        const val NAME_WITHIN_MS = 1_500L
        const val CLUE_WITHIN_MS = 2_000L
        const val LONGEST_CALL_MS = 12 * 60 * 60 * 1000L
    }
}
