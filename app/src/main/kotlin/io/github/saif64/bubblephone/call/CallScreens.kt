package io.github.saif64.bubblephone.call

import android.content.Context
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.saif64.bubblephone.AppGraph
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.app.Phrases
import io.github.saif64.bubblephone.app.cityOf
import io.github.saif64.bubblephone.app.newContact
import io.github.saif64.bubblephone.app.openIfAny
import io.github.saif64.bubblephone.data.CallNote
import io.github.saif64.bubblephone.data.Reminder
import io.github.saif64.bubblephone.data.WeekNumber
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.PrimaryButton
import io.github.saif64.bubblephone.notify.textIntent
import io.github.saif64.bubblephone.phone.Sim
import io.github.saif64.bubblephone.ring.spamTries
import io.github.saif64.bubblephone.settings.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** The screen for what is happening now: ringing first, then the call on the line, then "Who was that?". */
@Composable
fun CallScreen(
    graph: AppGraph,
    state: CallsState,
    locked: Boolean,
    onUnlock: (then: () -> Unit) -> Unit,
    onAdd: () -> Unit,
) {
    val context = LocalContext.current
    val calls = graph.calls
    val side by graph.side.info.collectAsStateWithLifecycle()
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val phrases = remember(context) { Phrases(context, ZoneId.systemDefault()) }
    val ringingNow = state.ringing
    val currentNow = state.current
    val stage =
        when {
            ringingNow != null -> Stage.Ringing
            currentNow == null -> Stage.Nothing
            currentNow.phase == Phase.ChooseSim -> Stage.ChooseSim
            else -> Stage.Line
        }
    val shown = Showing(stage, ringingNow, currentNow)
    // Answering opens the call out of the ringing screen; a second call coming in settles over the first.
    AnimatedContent(
        shown,
        Modifier.fillMaxSize(),
        transitionSpec = {
            // Springs, as iOS moves from ringing to the call and back: a soft settle with no bounce you can see.
            // Their stiffness is an estimate from Apple's published motion (about a 0.45 s response), not measured.
            val grow = spring<Float>(dampingRatio = STAGE_DAMPING, stiffness = STAGE_STIFFNESS)
            val fade = spring<Float>(dampingRatio = 1f, stiffness = STAGE_FADE_STIFFNESS)
            (fadeIn(fade) + scaleIn(grow, STAGE_SCALE)) togetherWith (fadeOut(fade) + scaleOut(grow, 2f - STAGE_SCALE))
        },
        contentKey = { it.stage },
        label = "call stage",
    ) { at ->
        val ringing = at.ringing
        val current = at.current
        when {
            ringing != null -> {
                val hidden = locked && settings.hideNames
                val ringPhoto = (ringing.contact.posterUri ?: ringing.contact.photoUri).takeIf { !hidden }
                // Once the ringing stops, the person is cut out of the photo for the next call, never while it rings.
                DisposableEffect(ringPhoto) { onDispose { ringPhoto?.let { CutoutWork.after(context, it) } } }
                RingingScreen(
                    title = if (hidden) stringResource(ringing.hiddenTitle) else ringing.title(context),
                    call = if (hidden) ringing.copy(number = null) else ringing,
                    photo = rememberPosterPhoto(ringPhoto),
                    words = wordsFor(ringing, side[ringing.id] ?: SideInfo(), current, settings, locked, hidden, phrases),
                    onAnswer = { calls.answer(ringing.id) },
                    onDecline = { calls.decline(ringing.id) },
                    onReply = { calls.decline(ringing.id, it) },
                    onEndAndAnswer =
                        current?.takeIf { it.phase != Phase.Ended }?.let { line ->
                            {
                                calls.end(line.id)
                                calls.answer(ringing.id)
                            }
                        },
                    locked = locked,
                    // Declines now and reminds you in an hour, as Later does on a call.
                    onRemind =
                        ringing.number?.takeIf { !hidden }?.let {
                            {
                                val at = remindAt(RemindIn.Hour, System.currentTimeMillis(), ZoneId.systemDefault())
                                graph.scope.launch { graph.side.remindLater(ringing, at) }
                                calls.decline(ringing.id)
                            }
                        },
                )
            }

            current == null -> {}

            current.phase == Phase.ChooseSim -> {
                ChooseSim(current, remember { graph.sims.all() }) { calls.chooseSim(current.id, it) }
            }

            else -> {
                OnTheLine(graph, state, current, side[current.id] ?: SideInfo(), locked, onUnlock, onAdd)
            }
        }
    }
}

private enum class Stage { Ringing, Nothing, ChooseSim, Line }

/** What the call screen shows, kept with the calls it was for, so a screen on its way out still has its call. */
private data class Showing(
    val stage: Stage,
    val ringing: LiveCall?,
    val current: LiveCall?,
)

/** The call screen's own motion is over by then. */
private const val CUTOUT_AFTER_MS = 1500L

private const val STAGE_DAMPING = 0.86f
private const val STAGE_STIFFNESS = 320f
private const val STAGE_FADE_STIFFNESS = 900f
private const val STAGE_SCALE = 0.94f

/** The header, the note, the one line and the replies around a ringing name. */
@Composable
private fun wordsFor(
    call: LiveCall,
    info: SideInfo,
    current: LiveCall?,
    settings: Settings,
    locked: Boolean,
    hidden: Boolean,
    phrases: Phrases,
): RingingWords {
    val context = LocalContext.current
    val known = call.contact.name != null
    val now = System.currentTimeMillis()
    // What you meant to bring up comes first; without it, the note you saved with your last call.
    val saved = info.nextTimes.firstOrNull()?.text ?: info.lastNote?.text?.takeIf { it.isNotBlank() }
    val note =
        when {
            saved == null || hidden -> null
            locked -> stringResource(R.string.call_note_locked)
            else -> saved
        }
    val zone = info.look?.zone
    val lastTalk = info.lastTalk
    val line =
        when {
            current != null -> {
                stringResource(R.string.call_goes_on_hold, current.title(context))
            }

            hidden -> {
                stringResource(R.string.ring_locked_line)
            }

            !known -> {
                strangerLine(call, info, locked, now)
            }

            note != null && info.nextTimes.isEmpty() && info.lastNote != null -> {
                phrases.noteFrom(info.lastNote.callAt, now)
            }

            note == null && info.reminder != null -> {
                stringResource(R.string.call_owed, phrases.spoken(info.reminder.at))
            }

            note == null && zone != null -> {
                stringResource(R.string.its_time_in, phrases.timeThere(ZoneId.of(zone), now), cityOf(zone)) +
                    "."
            }

            lastTalk != null -> {
                phrases.lastTalk(lastTalk, now)
            }

            else -> {
                null
            }
        }
    val own = settings.replies ?: stringArrayResource(R.array.replies).toList()
    return RingingWords(
        header = stringResource(R.string.call_incoming),
        kind = kindOf(call, info, known, locked, hidden, now),
        onLine = current?.takeIf { it.phase != Phase.Ended }?.title(context),
        // "Mobile · you talk most weekends", as on the Incoming board.
        line = if (known && !hidden && current == null) withKind(call.contact.kind, line) else line,
        note = note,
        replies =
            when {
                !call.canReply -> emptyList()
                known -> own
                else -> stringArrayResource(R.array.stranger_replies).toList()
            },
        clue = info.clue.takeIf { !locked && !hidden },
        clueTime =
            info.clue
                ?.text
                ?.at
                ?.let(phrases::time)
                .orEmpty(),
    )
}

/** Which kind of caller this is, so the ringing screen can tag it. */
internal fun kindOf(
    call: LiveCall,
    info: SideInfo,
    known: Boolean,
    locked: Boolean,
    hidden: Boolean,
    now: Long,
): CallerKind =
    when {
        hidden -> CallerKind.Locked
        known -> CallerKind.Known
        call.number == null -> CallerKind.Private
        call.number.count { it.isDigit() } in 1..SHORT_NUMBER -> CallerKind.Short
        info.clue != null && !locked -> CallerKind.Delivery
        spamTries(info.past, now) != null -> CallerKind.Spam
        info.past.isNotEmpty() -> CallerKind.Seen
        else -> CallerKind.New
    }

/** The one line under a stranger's number: what this app knows about them. */
@Composable
private fun strangerLine(
    call: LiveCall,
    info: SideInfo,
    locked: Boolean,
    now: Long,
): String? {
    val tries = spamTries(info.past, now)
    return when {
        call.number == null -> stringResource(R.string.ring_private_line)
        call.number.count { it.isDigit() } in 1..SHORT_NUMBER -> stringResource(R.string.ring_short_line)
        info.clue != null && !locked -> null
        info.past.isEmpty() -> stringResource(R.string.call_first_time)
        tries != null -> pluralStringResource(R.plurals.ring_spam_tries, tries, tries)
        else -> pluralStringResource(R.plurals.ring_seen_times, info.past.size, info.past.size)
    }
}

private const val SHORT_NUMBER = 6

@Composable
private fun OnTheLine(
    graph: AppGraph,
    state: CallsState,
    call: LiveCall,
    info: SideInfo,
    locked: Boolean,
    onUnlock: (then: () -> Unit) -> Unit,
    onAdd: () -> Unit,
) {
    val context = LocalContext.current
    val phrases = remember(context) { Phrases(context, ZoneId.systemDefault()) }
    val scope = graph.scope
    val calls = graph.calls
    val elapsed by elapsedSince(call.activeSince)
    var keypad by rememberSaveable(call.id) { mutableStateOf(false) }
    val code = info.code
    if (code != null) {
        // Covered again whenever the screen is left, because it is never saved.
        var shown by remember(code) { mutableStateOf(false) }
        CodeAlertScreen(
            number = call.title(context),
            timer = clock(elapsed / 1000).removePrefix("0"),
            code = code,
            shown = shown,
            onShow = { if (locked) onUnlock { shown = true } else shown = true },
            onEnd = { calls.end(call.id) },
            onEndAndBlock = {
                call.number?.let { number -> scope.launch(Dispatchers.IO) { graph.blocked.add(number) } }
                calls.end(call.id)
            },
            onKnown = { graph.side.dismissCode(call.id) },
        )
        return
    }
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val other = state.calls.find { it.id != call.id && it.phase == Phase.Held }
    val heldFor by elapsedSince(other?.heldSince)
    var replayed by rememberSaveable(call.id) { mutableStateOf(false) }
    val minutesSoFar = ((elapsed + 59_999) / 60_000).toInt()
    val packLeft = info.packLeft?.let { (it - minutesSoFar).coerceAtLeast(0) }
    val linePhoto = (call.contact.posterUri ?: call.contact.photoUri).takeIf { !(locked && settings.hideNames) }
    // A call you make never rings here, so its cut-out is made once the call screen has settled, a single time per photo
    // (about 60 ms on a recent phone), and shows as soon as it is ready.
    LaunchedEffect(linePhoto) {
        if (linePhoto != null) {
            delay(CUTOUT_AFTER_MS)
            CutoutWork.after(context, linePhoto)
        }
    }
    OnCallScreen(
        title = call.title(context),
        call = call,
        timer = if (call.activeSince == null) stringResource(call.phase.label) else clock(elapsed / 1000),
        chip =
            when {
                packLeft == null || packLeft > PACK_WARNING -> null
                packLeft == 0 -> stringResource(R.string.call_pack_out)
                else -> pluralStringResource(R.plurals.call_pack_left, packLeft, packLeft)
            },
        on =
            setOfNotNull(
                CallControl.Mute.takeIf { state.muted },
                CallControl.Hold.takeIf { call.phase == Phase.Held },
                CallControl.Keypad.takeIf { keypad },
            ),
        off =
            setOfNotNull(
                CallControl.Hold.takeIf { !call.canHold || call.activeSince == null },
                CallControl.Keypad.takeIf { call.activeSince == null },
                CallControl.Add.takeIf { other != null || call.activeSince == null },
                CallControl.Later.takeIf { call.person.isEmpty() || call.conference },
                CallControl.Text.takeIf { call.number == null },
            ),
        held = other?.let { HeldCall(it.title(context), clock(heldFor / 1000).removePrefix("0"), call.canMerge || it.canMerge) },
        keys = if (replayed || locked) emptyList() else info.keys,
        photo = rememberPosterPhoto(linePhoto),
        ring = info.lastTalk?.takeIf { call.activeSince != null && it.seconds > 0 }?.let { elapsed / (it.seconds * 1000f) },
        routes = state.routes,
        route = if (state.route == AudioRoute.Wired) AudioRoute.Wired else state.route,
        onControl = { control ->
            when (control) {
                CallControl.Mute -> calls.mute(!state.muted)
                CallControl.Hold -> calls.hold(call.id, call.phase != Phase.Held)
                CallControl.Text -> call.number?.let { context.text(it) }
                CallControl.Keypad -> keypad = !keypad
                CallControl.Add -> onAdd()
                CallControl.Later -> Unit
            }
        },
        onRoute = calls::route,
        onSwap = { other?.let { calls.hold(it.id, false) } },
        onMerge = { calls.merge(call.id) },
        onPressAgain = {
            replayed = true
            calls.replay(call.id, info.keys)
        },
        onLater = { choice ->
            val at = remindAt(choice, System.currentTimeMillis(), ZoneId.systemDefault())
            scope.launch {
                graph.side.remindLater(call, at)
                calls.end(call.id)
            }
        },
        onEnd = { calls.end(call.id) },
        onKey = if (keypad) ({ calls.tone(call.id, it) }) else null,
        // What the phone already knows about them, on the iOS 27 card; nothing on a conference.
        facts =
            if (call.conference) {
                emptyList()
            } else {
                val now = System.currentTimeMillis()
                factCards(callFacts(info, call.contact.birthday, locked, locked && settings.hideNames, phrases.dateOf(now)), phrases, now)
            },
        // There is no one to note a conference or a private number under. On a locked phone the card stays,
        // but asks to be unlocked before it shows or takes any words.
        notes =
            if (keypad || call.person.isEmpty() || call.conference) {
                null
            } else {
                {
                    NotesCard(
                        info.nextTimes,
                        info.note,
                        last =
                            info.lastNote
                                ?.takeIf { it.text.isNotBlank() }
                                ?.let { it.text to phrases.noteFrom(it.callAt, System.currentTimeMillis()) },
                        onTick = { scope.launch { graph.side.tick(call, it) } },
                        onNote = { text -> scope.launch { graph.side.saveNote(call, text) } },
                        key = call.id,
                        locked = locked,
                        onUnlock = { onUnlock {} },
                    )
                }
            },
    )
}

/** The chip shows from this many minutes left. */
private const val PACK_WARNING = 15

/** "Who was that?", wired to the stores. */
@Composable
fun AfterCall(
    graph: AppGraph,
    ended: EndedCall,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val phrases = remember(context) { Phrases(context, ZoneId.systemDefault()) }
    val number = ended.call.number.orEmpty()
    val person = ended.call.person
    val until = System.currentTimeMillis() + WEEK_MS
    AfterCallScreen(
        number = number,
        length = phrases.minutes(((ended.seconds + 59) / 60).toInt().coerceAtLeast(1)),
        until = phrases.date(until),
        suggestedName = ended.suggestedName,
        onSkip = onDone,
        onSaveForWeek = { name ->
            graph.scope.launch { graph.store.save(WeekNumber(person, number, name, until)) }
            onDone()
        },
        onSaveToContacts = {
            context.openIfAny(newContact(context, number, ended.suggestedName))
            onDone()
        },
        onBlock = {
            graph.scope.launch(Dispatchers.IO) { graph.blocked.add(number) }
            onDone()
        },
        onRemind = { choice ->
            val at = remindAt(choice, System.currentTimeMillis(), ZoneId.systemDefault())
            graph.scope.launch { graph.reminders.set(Reminder(person, number, at)) }
        },
        onNote = { text ->
            graph.scope.launch {
                val at = ended.call.startedAt
                if (text.isBlank()) graph.store.deleteNote(at) else graph.store.save(CallNote(at, person, text))
            }
        },
    )
}

/** In an hour; tonight at eight, or in an hour once that is near; tomorrow at ten. */
fun remindAt(
    choice: RemindIn,
    now: Long,
    zone: ZoneId,
): Long {
    val here = Instant.ofEpochMilli(now).atZone(zone)
    val inAnHour = here.plusHours(1)
    val tonight = here.toLocalDate().atTime(20, 0).atZone(zone)
    return when (choice) {
        RemindIn.Hour -> {
            inAnHour
        }

        RemindIn.Tonight -> {
            if (tonight.isAfter(here.plusMinutes(30))) tonight else inAnHour
        }

        RemindIn.Tomorrow -> {
            here
                .toLocalDate()
                .plusDays(1)
                .atTime(10, 0)
                .atZone(zone)
        }
    }.toInstant().toEpochMilli()
}

private const val WEEK_MS = 7 * 24 * 60 * 60 * 1000L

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

private fun Context.text(number: String) = openIfAny(textIntent(number))

/** "Mobile · you talk most weekends": the kind of number first, then the line, as one phrase. */
internal fun withKind(
    kind: String?,
    line: String?,
): String? =
    when {
        kind.isNullOrBlank() -> line
        line == null -> kind
        else -> kind + " \u00B7 " + line.removeSuffix(".").replaceFirstChar { it.lowercaseChar() }
    }
