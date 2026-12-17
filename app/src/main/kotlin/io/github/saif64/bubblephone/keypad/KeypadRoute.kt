package io.github.saif64.bubblephone.keypad

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.saif64.bubblephone.AppGraph
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.app.Phrases
import io.github.saif64.bubblephone.app.newContact
import io.github.saif64.bubblephone.app.openIfAny
import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.Contact
import io.github.saif64.bubblephone.data.numberKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId

/** [dialed] is a number from another app's link. It is filled in, never called by itself. */
@Composable
fun KeypadRoute(
    graph: AppGraph,
    dialed: String?,
    onDialedShown: () -> Unit,
    onClose: () -> Unit,
) {
    var typed by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(dialed) {
        if (dialed != null) {
            typed = dialed
            onDialedShown()
        }
    }
    val version by graph.contacts.version.collectAsStateWithLifecycle()
    val contacts by produceState(emptyList<Contact>(), version) { value = withContext(Dispatchers.IO) { graph.people.all() } }
    val calls by graph.history.calls.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val phrases = remember(context) { Phrases(context, ZoneId.systemDefault()) }
    val sims = remember { graph.sims.all() }
    val now = remember(typed) { System.currentTimeMillis() }
    // Each match says when you last called each other, and the hint says which SIM you used with the closest one.
    val lastCalls =
        remember(typed, contacts, calls) {
            matches(contacts, typed).map { match ->
                val keys =
                    match.contact.numbers
                        .map(::numberKey)
                        .toSet()
                match to calls.firstOrNull { it.key in keys }
            }
        }
    val rows = lastCalls.map { (match, last) -> KeypadRow(match, last?.let { phrases.lastCall(it, now) } ?: match.number) }
    val hint =
        lastCalls.firstOrNull()?.let { (match, _) ->
            val keys =
                match.contact.numbers
                    .map(::numberKey)
                    .toSet()
            val out = calls.firstOrNull { it.key in keys && it.kind == CallKind.Outgoing }
            val sim = sims.find { it.handle.id == out?.simId }
            if (sims.size > 1 &&
                sim != null
            ) {
                context.getString(R.string.keypad_last_sim, match.contact.name.substringBefore(' '), sim.label)
            } else {
                null
            }
        }
    val tones = rememberKeyTones()
    KeypadScreen(
        typed = typed,
        rows = rows,
        sims = sims,
        onKey = {
            typed += it
            tones(it)
        },
        onErase = { typed = typed.dropLast(1) },
        onEraseAll = { typed = "" },
        onCall = { number, sim -> if (graph.dialer.call(number, sim)) typed = "" },
        onClose = onClose,
        hint = hint,
        onSave = { context.openIfAny(newContact(context, typed, null)) },
    )
}

/** Plays a key's tone, if the phone's own "Dial pad tones" setting is on. */
@Composable
private fun rememberKeyTones(): (Char) -> Unit {
    val context = LocalContext.current
    val on = remember { Settings.System.getInt(context.contentResolver, Settings.System.DTMF_TONE_WHEN_DIALING, 1) == 1 }
    val silent = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    // Android can run out of tone generators. Typing must still work.
    val generator = remember { if (on) runCatching { ToneGenerator(AudioManager.STREAM_DTMF, TONE_VOLUME) }.getOrNull() else null }
    DisposableEffect(Unit) { onDispose { generator?.release() } }
    return { key ->
        val tone = TONES.indexOf(key)
        if (tone >= 0 && silent.ringerMode == AudioManager.RINGER_MODE_NORMAL) generator?.startTone(tone, TONE_MS)
    }
}

/** In the order of `ToneGenerator.TONE_DTMF_0` and on. */
private const val TONES = "0123456789*#"
private const val TONE_VOLUME = 70
private const val TONE_MS = 120
