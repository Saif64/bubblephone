package io.github.saif64.bubblephone.call

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.saif64.bubblephone.MainActivity
import io.github.saif64.bubblephone.PhoneApp
import io.github.saif64.bubblephone.design.BubbleTheme
import io.github.saif64.bubblephone.design.paletteOf

/** The call, over the lock screen too. It closes when the last call ends. */
class CallActivity : ComponentActivity() {
    private val graph by lazy { (application as PhoneApp).graph }
    private val calls by lazy { graph.calls }
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    private var locked by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) answerFrom(intent)
        setContent {
            val state by calls.state.collectAsStateWithLifecycle()
            val ended by calls.ended.collectAsStateWithLifecycle()
            val settings by graph.settings.settings.collectAsStateWithLifecycle()
            val shown = state.ringing ?: state.current?.takeIf { it.phase != Phase.Ended || ended == null }
            // Nobody sorts out a stranger on a locked phone: the call is in Calls.
            val asking = ended.takeIf { shown == null && !locked }
            LaunchedEffect(shown == null, asking == null) { if (shown == null && asking == null) close() }
            if (shown != null) {
                // Call screens follow the phone's light or dark theme, as the rest of the app does (approved 2026-12-18).
                val light = paletteOf(settings.theme, isSystemInDarkTheme()).light
                LaunchedEffect(light) {
                    val bars =
                        if (light) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT) else SystemBarStyle.dark(Color.TRANSPARENT)
                    enableEdgeToEdge(bars, bars)
                }
                BubbleTheme(settings.theme) { CallScreen(graph, state, locked, ::unlock, ::addSomeone) }
            } else if (asking != null) {
                LaunchedEffect(Unit) { enableEdgeToEdge() }
                BubbleTheme(settings.theme) { AfterCall(graph, asking, onDone = ::close) }
            }
        }
    }

    /** Unlocking with a face or a finger while the call is up doesn't always pause this screen. */
    private val present =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                locked = keyguard.isKeyguardLocked
            }
        }

    override fun onResume() {
        super.onResume()
        locked = keyguard.isKeyguardLocked
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) locked = keyguard.isKeyguardLocked
    }

    private fun close() {
        calls.ended.value = null
        finishAndRemoveTask()
    }

    private fun unlock(then: () -> Unit) =
        keyguard.requestDismissKeyguard(
            this,
            object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() {
                    locked = false
                    then()
                }
            },
        )

    override fun onStart() {
        super.onStart()
        calls.onScreen.value = true
        ContextCompat.registerReceiver(this, present, IntentFilter(Intent.ACTION_USER_PRESENT), ContextCompat.RECEIVER_NOT_EXPORTED)
        locked = keyguard.isKeyguardLocked
    }

    override fun onStop() {
        unregisterReceiver(present)
        calls.onScreen.value = false
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        answerFrom(intent)
    }

    /** The keypad, with this call still running behind its pill. */
    private fun addSomeone() = startActivity(Intent(Intent.ACTION_DIAL).setClass(this, MainActivity::class.java))

    private fun answerFrom(intent: Intent) {
        if (intent.action == ACTION_ANSWER) calls.answer(intent.getIntExtra(CallNotifier.EXTRA_CALL, 0))
    }

    companion object {
        private const val ACTION_ANSWER = "answer"

        fun intent(context: Context): Intent = Intent(context, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        fun answerIntent(
            context: Context,
            callId: Int,
        ): Intent = intent(context).setAction(ACTION_ANSWER).putExtra(CallNotifier.EXTRA_CALL, callId)
    }
}
