package io.github.saif64.bubblephone.call

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.PrimaryButton
import io.github.saif64.bubblephone.design.rememberPhoto
import io.github.saif64.bubblephone.phone.Sim
import kotlinx.coroutines.delay

/** The screen for what is happening now: ringing first, then the call on the line. */
@Composable
fun CallScreen(
    state: CallsState,
    calls: CallHub,
    sims: List<Sim>,
    onAdd: () -> Unit,
) {
    val context = LocalContext.current
    val ringing = state.ringing
    val current = state.current
    when {
        ringing != null -> {
            val known = ringing.contact.name != null
            RingingScreen(
                title = ringing.title(context),
                call = ringing,
                photo = rememberPhoto(ringing.contact.photoUri),
                words =
                    RingingWords(
                        header = stringResource(if (known) R.string.call_incoming else R.string.call_not_in_contacts),
                        line = current?.let { stringResource(R.string.call_goes_on_hold, it.title(context)) },
                        replies =
                            when {
                                !ringing.canReply -> emptyList()
                                known -> listOf(stringResource(R.string.call_reply_meeting), stringResource(R.string.call_reply_six))
                                else -> listOf(stringResource(R.string.call_reply_guard), stringResource(R.string.call_reply_who))
                            },
                    ),
                onAnswer = { calls.answer(ringing.id) },
                onDecline = { calls.decline(ringing.id) },
                onReply = { calls.decline(ringing.id, it) },
            )
        }

        current == null -> {}

        current.phase == Phase.ChooseSim -> {
            ChooseSim(current, sims) { calls.chooseSim(current.id, it) }
        }

        else -> {
            val elapsed by elapsedSince(current.activeSince)
            var keypad by rememberSaveable(current.id) { mutableStateOf(false) }
            val other = state.calls.find { it.id != current.id && it.phase == Phase.Held }
            OnCallScreen(
                title = current.title(context),
                call = current,
                timer = if (current.activeSince == null) stringResource(current.phase.label) else clock(elapsed / 1000),
                minutes = elapsed / 60_000f,
                lastCallMinutes = null,
                on =
                    setOfNotNull(
                        CallControl.Mute.takeIf { state.muted },
                        CallControl.Speaker.takeIf { state.route == AudioRoute.Speaker },
                        CallControl.Hold.takeIf { current.phase == Phase.Held },
                        CallControl.Keypad.takeIf { keypad },
                    ),
                off =
                    setOfNotNull(
                        CallControl.Hold.takeIf { !current.canHold || current.activeSince == null },
                        CallControl.Keypad.takeIf { current.activeSince == null },
                        CallControl.Add.takeIf { other != null || current.activeSince == null },
                        CallControl.Text.takeIf { current.number == null },
                    ),
                other = other?.title(context),
                onControl = { control ->
                    when (control) {
                        CallControl.Mute -> calls.mute(!state.muted)
                        CallControl.Speaker -> calls.speaker(state.route != AudioRoute.Speaker)
                        CallControl.Hold -> calls.hold(current.id, current.phase != Phase.Held)
                        CallControl.Text -> current.number?.let { context.text(it) }
                        CallControl.Keypad -> keypad = !keypad
                        CallControl.Add -> onAdd()
                    }
                },
                onSwitch = { other?.let { calls.hold(it.id, false) } },
                onEnd = { calls.end(current.id) },
                onKey = if (keypad) ({ calls.tone(current.id, it) }) else null,
            )
        }
    }
}

/** An app asked for a call without saying which SIM. */
@Composable
private fun ChooseSim(
    call: LiveCall,
    sims: List<Sim>,
    onChoose: (Sim) -> Unit,
) {
    val colors = call.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.ground)
            .padding(callPadding())
            .padding(horizontal = 16.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.call_choose_sim), color = colors.text)
        Text(call.title(LocalContext.current), style = BubbleType.headline(35f), color = colors.text)
        Spacer(Modifier.weight(1f))
        for (sim in sims) PrimaryButton(sim.label, { onChoose(sim) }, color = colors.bar, textColor = colors.knob)
    }
}

/** Milliseconds since [start] on our own clock, every second. */
@Composable
internal fun elapsedSince(start: Long?) =
    produceState(0L, start) {
        while (start != null) {
            value = SystemClock.elapsedRealtime() - start
            delay(1000 - value % 1000)
        }
    }

/** 06:20, or 1:06:20 after an hour. */
fun clock(seconds: Long): String {
    val short = "%02d:%02d".format(seconds / 60 % 60, seconds % 60)
    return if (seconds >= 3600) "${seconds / 3600}:$short" else short
}

private fun Context.text(number: String) {
    val intent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (intent.resolveActivity(packageManager) != null) startActivity(intent)
}
