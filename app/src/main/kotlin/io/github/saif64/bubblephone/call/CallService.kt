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
import android.provider.Settings
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.CallEndpointException
import android.telecom.InCallService
import androidx.annotation.RequiresApi
import io.github.saif64.bubblephone.PhoneApp
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Telecom binds this while there is a call. It hands the calls to [CallHub] and keeps the call notification up. */
class CallService :
    InCallService(),
    CallAudio {
    private val graph by lazy { (application as PhoneApp).graph }
    private val scope = MainScope()
    private val overlay by lazy { CallOverlay(this, graph.calls) { startActivity(CallActivity.intent(this)) } }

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
            combine(graph.calls.state, graph.calls.onScreen, inUse, ::show).distinctUntilChanged().collectLatest { show ->
                overlay.show(show.overlay)
                showNotification(show)
            }
        }
    }

    override fun onDestroy() {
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

    override fun onCallRemoved(call: Call) = graph.calls.removed(call)

    /** What to show for a call, beside the call screen itself. */
    private data class Show(
        val call: LiveCall?,
        val overlay: OverlayKind?,
        val quiet: Boolean,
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
                state.ringing != null -> OverlayKind.Banner
                call?.phase == Phase.Dialing || call?.phase == Phase.Active || call?.phase == Phase.Held -> OverlayKind.Pill
                else -> null
            }
        return Show(call, overlay, quiet = onScreen || overlay == OverlayKind.Banner)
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
        startForeground(id, graph.notifier.build(call, show.quiet), ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL)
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

    override fun speaker(on: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            requestEndpoint(on)
        } else {
            val bluetooth = callAudioState.supportedRouteMask and CallAudioState.ROUTE_BLUETOOTH
            setAudioRoute(
                when {
                    on -> CallAudioState.ROUTE_SPEAKER
                    bluetooth != 0 -> CallAudioState.ROUTE_BLUETOOTH
                    else -> CallAudioState.ROUTE_WIRED_OR_EARPIECE
                },
            )
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun requestEndpoint(speaker: Boolean) {
        val wanted =
            if (speaker) {
                listOf(CallEndpoint.TYPE_SPEAKER)
            } else {
                listOf(CallEndpoint.TYPE_BLUETOOTH, CallEndpoint.TYPE_WIRED_HEADSET, CallEndpoint.TYPE_EARPIECE)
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
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun onCallEndpointChanged(callEndpoint: CallEndpoint) =
        graph.calls.routeChanged(
            when (callEndpoint.endpointType) {
                CallEndpoint.TYPE_SPEAKER -> AudioRoute.Speaker
                CallEndpoint.TYPE_BLUETOOTH -> AudioRoute.Bluetooth
                CallEndpoint.TYPE_WIRED_HEADSET -> AudioRoute.Wired
                else -> AudioRoute.Earpiece
            },
        )

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun onMuteStateChanged(isMuted: Boolean) = graph.calls.muteChanged(isMuted)

    @Deprecated("Android 13 only: call endpoints replace it from API 34.")
    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        graph.calls.muteChanged(audioState.isMuted)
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
        const val LONGEST_CALL_MS = 12 * 60 * 60 * 1000L
    }
}
