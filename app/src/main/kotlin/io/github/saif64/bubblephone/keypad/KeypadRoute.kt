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
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.saif64.bubblephone.AppGraph
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.app.Phrases
import io.github.saif64.bubblephone.app.newContact
import io.github.saif64.bubblephone.app.openIfAny
import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.Contact
import io.github.saif64.bubblephone.data.PastCall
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
    // Names are turned into keys once per change to the contacts, off the main thread.
    val index by produceState(KeypadIndex(emptyList()), version) { value = withContext(Dispatchers.IO) { KeypadIndex(graph.people.all()) } }
    val calls by graph.history.calls.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val phrases = remember(context) { Phrases(context, ZoneId.systemDefault()) }
    val sims = remember { graph.sims.all() }
    // The newest call with each number, and the newest you made, in one pass over the log, not one per match.
    val latest = remember(calls) { Latest(calls) }
    val now = remember(typed) { System.currentTimeMillis() }
    val found = remember(typed, index) { index.find(typed).take(MAX_ROWS) }
    // Each match says when you last called each other, and the hint says which SIM you used with the closest one.
    val rows =
        remember(found, latest, now) {
            found.map { match -> KeypadRow(match, latest.any(match.contact)?.let { phrases.lastCall(it, now) } ?: match.number) }
        }
    val hint =
        found.firstOrNull()?.let { match ->
            val sim = latest.outgoing(match.contact)?.let { out -> sims.find { it.handle.id == out.simId } }
            if (sims.size > 1 && sim != null) {
                resources.getString(R.string.keypad_last_sim, match.contact.name.substringBefore(' '), sim.label)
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
            // A secret code goes to the system on its last key, as on the phone's own dialer.
            if (it == '*' && graph.dialer.secretCode(typed)) typed = ""
        },
        onErase = { typed = typed.dropLast(1) },
        onEraseAll = { typed = "" },
        onCall = { number, sim -> if (graph.dialer.call(number, sim)) typed = "" },
        onClose = onClose,
        hint = hint,
        onSave = { context.openIfAny(newContact(context, typed, null)) },
    )
}

/** The newest call, and the newest you made, under each number key. The log comes newest first. */
private class Latest(
    calls: List<PastCall>,
) {
    private val any = HashMap<String, PastCall>()
    private val out = HashMap<String, PastCall>()

    init {
        for (call in calls) {
            any.putIfAbsent(call.key, call)
            if (call.kind == CallKind.Outgoing) out.putIfAbsent(call.key, call)
        }
    }

    fun any(contact: Contact): PastCall? = newest(contact, any)

    fun outgoing(contact: Contact): PastCall? = newest(contact, out)

    private fun newest(
        contact: Contact,
        from: Map<String, PastCall>,
    ): PastCall? = contact.numbers.mapNotNull { from[numberKey(it)] }.maxByOrNull { it.at }
}

/** More than a screenful of rows only costs time: a few more digits narrow it. */
private const val MAX_ROWS = 60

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
