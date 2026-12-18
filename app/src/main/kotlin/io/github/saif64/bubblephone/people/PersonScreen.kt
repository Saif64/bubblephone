package io.github.saif64.bubblephone.people

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.app.PhoneState
import io.github.saif64.bubblephone.app.Phrases
import io.github.saif64.bubblephone.call.PhotoShape
import io.github.saif64.bubblephone.call.TickBox
import io.github.saif64.bubblephone.calls.callDays
import io.github.saif64.bubblephone.calls.kindIcon
import io.github.saif64.bubblephone.calls.whatHappened
import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.NextTime
import io.github.saif64.bubblephone.data.PastCall
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.GlassColors
import io.github.saif64.bubblephone.design.Group
import io.github.saif64.bubblephone.design.OpenRow
import io.github.saif64.bubblephone.design.PillButton
import io.github.saif64.bubblephone.design.RoundButton
import io.github.saif64.bubblephone.design.aurora
import io.github.saif64.bubblephone.design.glass
import io.github.saif64.bubblephone.design.glassColors
import io.github.saif64.bubblephone.design.heroBounds
import io.github.saif64.bubblephone.design.personHeroKey
import io.github.saif64.bubblephone.home.waiting
import io.github.saif64.bubblephone.phone.Sim
import java.time.Duration
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** Screen 5, "At a glance" (approved 2026-12-18): who they are, how you talk, what to bring up, and every call. */
@Composable
fun PersonScreen(
    state: PhoneState,
    key: String,
    top: Dp,
    bottom: Dp,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onCall: (String) -> Unit,
    onText: (String) -> Unit,
    onAdd: (String) -> Unit,
    onTick: (NextTime) -> Unit,
    onLook: () -> Unit,
    onCallOn: (String, Sim) -> Unit = { number, _ -> onCall(number) },
    scroll: ScrollState = rememberScrollState(),
) {
    val context = LocalContext.current
    val phrases = remember(context, state.zone) { Phrases(context, state.zone) }
    val g = glassColors
    val contact = state.contact(key)
    val calls = remember(state, key) { state.callsWith(key) }
    val number = contact?.numbers?.first() ?: state.week(key)?.number ?: calls.firstOrNull()?.number ?: key
    val name = state.savedName(key) ?: number
    val person = state.personKey(key)
    val today = phrases.dateOf(state.now)
    val photo = contact?.photoUri ?: contact?.thumbnailUri
    val sim = state.simFor(key).takeIf { state.sims.size > 1 }
    val subtitle = listOfNotNull(number.takeIf { it != name }, sim?.label).joinToString(" · ").ifEmpty { habit(calls, state.now, phrases) }
    // Where the name and the call buttons sit in the scrolled column, so the bar knows when each has gone under it.
    var heroTop by remember { mutableFloatStateOf(0f) }
    var nameBottom by remember { mutableFloatStateOf(0f) }
    var buttonsBottom by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val barRow = with(density) { BAR_ROW.toPx() }
    val barButtons = with(density) { (BAR_ROW + BAR_BUTTONS).toPx() }
    val titled by remember { derivedStateOf { nameBottom > 0f && scroll.value > heroTop + nameBottom - barRow } }
    val pinned by remember { derivedStateOf { buttonsBottom > 0f && scroll.value > heroTop + buttonsBottom - barButtons } }
    val call: (Sim?) -> Unit = { picked -> if (picked == null) onCall(number) else onCallOn(number, picked) }
    Box(Modifier.fillMaxSize().aurora(g)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(start = 16.dp, end = 16.dp, top = top, bottom = bottom),
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                RoundButton(BubbleIcons.Back, stringResource(R.string.back), onBack, g.button, g.text, size = 44.dp, iconSize = 22.dp)
                RoundButton(
                    if (contact == null) BubbleIcons.AddPerson else BubbleIcons.Edit,
                    stringResource(if (contact == null) R.string.person_add else R.string.person_edit),
                    onEdit,
                    g.button,
                    g.text,
                    size = 44.dp,
                )
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .onPlaced { heroTop = it.boundsInParent().top },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // As you scroll, the photo and name drift up slower than the page, shrink and fade into the bar.
                Column(
                    Modifier
                        .fillMaxWidth()
                        .onPlaced { nameBottom = it.boundsInParent().bottom }
                        .graphicsLayer {
                            val gone = if (nameBottom > 0f) (scroll.value / (heroTop + nameBottom)).coerceIn(0f, 1f) else 0f
                            alpha = 1f - gone
                            scaleX = 1f - SHRINK * gone
                            scaleY = 1f - SHRINK * gone
                            translationY = scroll.value * DRIFT
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // The photo grows out of the one you tapped (design/Hero.kt).
                    Avatar(name, photo, 112.dp, Modifier.heroBounds(personHeroKey(key)), shape = PhotoShape.Cookie.shape)
                    Text(
                        name,
                        Modifier.padding(top = 14.dp).semantics { heading() },
                        color = g.text,
                        style = BubbleType.headline(if (name.length > 16) 32f else 40f),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(subtitle, Modifier.padding(top = 4.dp), color = g.soft, fontSize = 15.sp, textAlign = TextAlign.Center)
                }
                val missed = remember(state.calls, state.now, key) { waiting(state.calls, state.now).firstOrNull { it.key == key } }
                if (missed != null) {
                    val times = missed.missed.size
                    Text(
                        when (times) {
                            1 -> stringResource(R.string.person_missed_once)
                            2 -> stringResource(R.string.person_missed_twice)
                            else -> stringResource(R.string.person_missed_times, times)
                        },
                        Modifier
                            .padding(top = 12.dp)
                            .clip(RoundedCornerShape(50))
                            .background(g.missed.copy(alpha = if (g.light) 0.12f else 0.2f))
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        color = g.missedText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(Modifier.fillMaxWidth().onPlaced { buttonsBottom = it.boundsInParent().bottom }) {
                    CallButtons(state.sims, sim, call, { onText(number) }, g)
                }
            }
            Stats(calls, state.now, phrases, g)
            Weeks(calls, today, phrases, g)
            Spacer(Modifier.height(14.dp))
            NextTimeCard(state.kept.nextTimes.filter { it.person == person }, onAdd, onTick, g)
            val mine =
                remember(state.kept.notes, person) {
                    state.kept.notes
                        .filter { it.person == person }
                        .maxByOrNull { it.callAt }
                }
            if (mine != null && mine.text.isNotBlank()) LatestNote(mine.text, phrases.noteFrom(mine.callAt, state.now), g)
            History(state, calls, phrases, g)
            if (contact != null) {
                Spacer(Modifier.height(20.dp))
                Group { OpenRow(stringResource(R.string.look_title, name), onLook, icon = BubbleIcons.Ringtone, height = 54.dp) }
            }
        }
        PinnedBar(name, photo, subtitle, top, titled, pinned, onBack, g) {
            CallButtons(state.sims, sim, call, { onText(number) }, g, BAR_BUTTON, 10.dp)
        }
    }
}

/**
 * The bar the page collapses into (approved 2026-12-18): back, a small photo and the name once the big ones scroll
 * away, then the call buttons once theirs do, so calling them is one tap from anywhere on the page.
 */
@Composable
private fun PinnedBar(
    name: String,
    photo: String?,
    subtitle: String,
    top: Dp,
    titled: Boolean,
    pinned: Boolean,
    onBack: () -> Unit,
    g: GlassColors,
    buttons: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
    AnimatedVisibility(
        titled,
        enter = fadeIn(tween(FADE_MS)) + slideInVertically(tween(MOVE_MS, easing = Emphasized)) { -it / 3 },
        exit = fadeOut(tween(FADE_MS)) + slideOutVertically(tween(MOVE_MS, easing = Emphasized)) { -it / 3 },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(g.ground.copy(alpha = BAR_ALPHA))
                .border(1.dp, g.edge, shape)
                .padding(start = 16.dp, end = 16.dp, top = top, bottom = 12.dp),
        ) {
            Row(Modifier.fillMaxWidth().height(BAR_ROW - 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                RoundButton(BubbleIcons.Back, stringResource(R.string.back), onBack, g.button, g.text, size = 40.dp, iconSize = 20.dp)
                Avatar(name, photo, 36.dp, shape = PhotoShape.Cookie.shape)
                Column(Modifier.weight(1f)) {
                    Text(
                        name,
                        color = g.text,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(subtitle, color = g.soft, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            AnimatedVisibility(
                pinned,
                enter = expandVertically(tween(MOVE_MS, easing = Emphasized)) + fadeIn(tween(FADE_MS)),
                exit = shrinkVertically(tween(MOVE_MS, easing = Emphasized)) + fadeOut(tween(FADE_MS)),
            ) { buttons() }
        }
    }
}

/** Call buttons: one for each SIM on a phone with two, else Call and Text. */
@Composable
private fun CallButtons(
    sims: List<Sim>,
    usual: Sim?,
    onCall: (Sim?) -> Unit,
    onText: () -> Unit,
    g: GlassColors,
    height: Dp = 54.dp,
    gap: Dp = 18.dp,
) {
    if (sims.size > 1) {
        SimButtons(sims, usual ?: sims.first(), onCall, onText, g, height, gap)
    } else {
        CallAndText(usual, { onCall(null) }, onText, g, height, gap)
    }
}

private val BAR_ROW = 56.dp
private val BAR_BUTTONS = 58.dp
private val BAR_BUTTON = 48.dp
private const val BAR_ALPHA = 0.94f
private const val SHRINK = 0.18f
private const val DRIFT = 0.45f
private const val MOVE_MS = 320
private const val FADE_MS = 180
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Three numbers from the last four weeks: calls, minutes, and when you last talked. */
@Composable
private fun Stats(
    calls: List<PastCall>,
    now: Long,
    phrases: Phrases,
    g: GlassColors,
) {
    val since = now - Duration.ofDays(28).toMillis()
    val recent = calls.filter { it.at > since }
    val lastTalk = calls.firstOrNull { it.talked }
    Row(Modifier.fillMaxWidth().padding(top = 22.dp), Arrangement.spacedBy(8.dp)) {
        Tile("${recent.size}", stringResource(R.string.person_stat_calls), g, Modifier.weight(1f))
        Tile(
            phrases.minutes(
                recent
                    .filter {
                        it.talked
                    }.sumOf { it.minutes },
            ),
            stringResource(R.string.person_stat_minutes),
            g,
            Modifier.weight(1f),
        )
        Tile(
            lastTalk?.let { phrases.shortDay(phrases.dateOf(it.at), now) } ?: "–",
            stringResource(R.string.person_stat_last),
            g,
            Modifier.weight(1f),
        )
    }
    Text(habit(calls, now, phrases), Modifier.padding(top = 10.dp, start = 4.dp), color = g.soft, fontSize = 14.sp)
}

@Composable
private fun Tile(
    value: String,
    label: String,
    g: GlassColors,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .clip(shape)
            .glass(g, shape)
            .padding(horizontal = 12.dp, vertical = 14.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        BasicText(
            value,
            style = BubbleType.headline(22f).copy(color = g.text),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 22.sp, stepSize = 1.sp),
        )
        Text(label, color = g.soft, fontSize = 12.sp, maxLines = 2)
    }
}

/** Minutes a week for twelve weeks, this week last and solid. */
@Composable
private fun Weeks(
    calls: List<PastCall>,
    today: LocalDate,
    phrases: Phrases,
    g: GlassColors,
) {
    val minutes =
        remember(calls, today) {
            val weeks = IntArray(12)
            for (call in calls) {
                if (!call.talked) continue
                val ago = (ChronoUnit.DAYS.between(phrases.dateOf(call.at), today) / 7).toInt()
                if (ago in 0..11) weeks[11 - ago] += call.minutes
            }
            weeks.toList()
        }
    if (minutes.all { it == 0 }) return
    val most = minutes.max()
    val shape = RoundedCornerShape(24.dp)
    val spoken = stringResource(R.string.person_weeks_spoken, phrases.minutes(minutes.sum()), phrases.minutes(minutes.last()))
    Column(
        Modifier
            .padding(top = 14.dp)
            .fillMaxWidth()
            .clip(shape)
            .glass(g, shape)
            .padding(16.dp)
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
            Text(stringResource(R.string.person_weeks), color = g.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(phrases.minutes(minutes.sum()), color = g.soft, fontSize = 13.sp)
        }
        Row(Modifier.fillMaxWidth().height(72.dp).padding(top = 12.dp), Arrangement.spacedBy(5.dp), Alignment.Bottom) {
            minutes.forEachIndexed { i, value ->
                val fill = if (value == 0) 0.06f else (value.toFloat() / most).coerceAtLeast(0.12f)
                val colour = if (i == minutes.lastIndex) g.accent else g.accent.copy(alpha = 0.35f)
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(fill)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (value == 0) g.track else colour),
                )
            }
        }
    }
}

@Composable
private fun NextTimeCard(
    items: List<NextTime>,
    onAdd: (String) -> Unit,
    onTick: (NextTime) -> Unit,
    g: GlassColors,
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .glass(g, shape)
            .padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
    ) {
        Text(
            stringResource(R.string.person_next_time),
            Modifier.padding(bottom = 6.dp).semantics { heading() },
            color = g.text,
            style = BubbleType.headline(20f, 1.2f),
        )
        for (item in items) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).toggleable(item.done, role = Role.Checkbox) { onTick(item) },
                Arrangement.spacedBy(11.dp),
                Alignment.CenterVertically,
            ) {
                TickBox(item.done, g.text)
                Text(item.text, Modifier.weight(1f), color = g.text, fontSize = 16.sp)
            }
        }
        if (adding) {
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            val save = {
                if (text.isNotBlank()) onAdd(text)
                text = ""
                adding = false
            }
            BasicTextField(
                text,
                { text = it },
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .padding(vertical = 10.dp)
                    .focusRequester(focus),
                textStyle = LocalTextStyle.current.copy(color = g.text, fontSize = 16.sp),
                cursorBrush = SolidColor(g.accent),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions { save() },
            )
        } else {
            Row(
                Modifier.heightIn(min = 44.dp).clickable(role = Role.Button) { adding = true },
                Arrangement.spacedBy(9.dp),
                Alignment.CenterVertically,
            ) {
                Icon(painterResource(BubbleIcons.Plus), contentDescription = null, Modifier.size(20.dp), g.accent)
                Text(stringResource(R.string.person_add_something), color = g.soft)
            }
        }
    }
}

@Composable
private fun LatestNote(
    text: String,
    from: String,
    g: GlassColors,
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .padding(top = 14.dp)
            .fillMaxWidth()
            .clip(shape)
            .glass(g, shape)
            .padding(horizontal = 15.dp, vertical = 13.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Icon(painterResource(BubbleIcons.Note), contentDescription = null, Modifier.padding(top = 1.dp).size(20.dp), g.accent)
        Column {
            Text(text, color = g.text, fontWeight = FontWeight.Bold, lineHeight = 1.4.em)
            Text(from, color = g.soft, fontSize = 13.sp, lineHeight = 1.4.em)
        }
    }
}

/** Every call with them, newest first. Misses in a row are one line. */
@Composable
private fun History(
    state: PhoneState,
    calls: List<PastCall>,
    phrases: Phrases,
    g: GlassColors,
) {
    val rows = remember(calls, state.zone) { callDays(calls, state.zone).flatMap { day -> day.rows.map { day.date to it } } }
    if (rows.isEmpty()) return
    var all by rememberSaveable { mutableStateOf(false) }
    Text(
        stringResource(R.string.person_history),
        Modifier.padding(top = 22.dp, bottom = 8.dp, start = 4.dp).semantics { heading() },
        color = g.text,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
    )
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .glass(g, shape)
            .padding(vertical = 4.dp),
    ) {
        val shown = if (all) rows else rows.take(HISTORY_SHOWN)
        shown.forEachIndexed { i, (date, row) ->
            if (i > 0) HorizontalDivider(Modifier.padding(start = 60.dp), 1.dp, g.track)
            val call = row.call
            val ink = if (call.kind == CallKind.Missed) g.missedText else g.soft
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 14.dp)
                    .semantics(mergeDescendants = true) {},
                Arrangement.spacedBy(12.dp),
                Alignment.CenterVertically,
            ) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(g.track), Alignment.Center) {
                    Icon(painterResource(kindIcon(call.kind)), contentDescription = null, Modifier.size(16.dp), ink)
                }
                Text(
                    stringResource(R.string.person_day, phrases.shortDay(date, state.now), phrases.time(call.at)),
                    Modifier.weight(1f),
                    color = g.text,
                    fontSize = 15.sp,
                    maxLines = 1,
                )
                Text(whatHappened(row, phrases), color = ink, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
        if (rows.size > HISTORY_SHOWN && !all) {
            Text(
                stringResource(R.string.person_history_all, rows.size),
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { all = true }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                color = g.accent,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private const val HISTORY_SHOWN = 8

/** "You talk about twice a week, for 20 minutes", from the last four weeks. */
@Composable
private fun habit(
    calls: List<PastCall>,
    now: Long,
    phrases: Phrases,
): String {
    val recent = calls.filter { it.talked && it.at > now - Duration.ofDays(28).toMillis() }
    if (recent.isEmpty()) {
        val last = calls.firstOrNull { it.talked } ?: return stringResource(R.string.person_never)
        return phrases.talked(last.at, now) + "."
    }
    val average = recent.sumOf { it.minutes } / recent.size
    // Since the oldest of them, so two weeks of calls aren't spread over four.
    val weeks = ((now - recent.last().at) / Duration.ofDays(7).toMillis().toFloat()).coerceAtLeast(1f)
    val weekly = recent.size / weeks >= 1f
    val times = if (weekly) (recent.size / weeks).roundToInt() else recent.size
    val often =
        when (times) {
            1 -> stringResource(R.string.rate_once)
            2 -> stringResource(R.string.rate_twice)
            else -> stringResource(R.string.rate_times, times)
        }
    return stringResource(
        if (weekly) R.string.person_weekly else R.string.person_monthly,
        often,
        pluralStringResource(R.plurals.minutes_long, average, average),
    )
}

/** Call, and Text beside it, for a phone with one SIM. */
@Composable
private fun CallAndText(
    sim: Sim?,
    onCall: () -> Unit,
    onText: () -> Unit,
    g: GlassColors,
    height: Dp,
    gap: Dp,
) {
    val callLabel = sim?.let { stringResource(R.string.person_call_from, it.label) } ?: stringResource(R.string.keypad_call)
    Row(Modifier.fillMaxWidth().padding(top = gap), Arrangement.spacedBy(10.dp)) {
        PillButton(callLabel, onCall, g.accent, g.onAccent, Modifier.weight(1f), BubbleIcons.Call, height, 16.sp)
        PillButton(
            stringResource(R.string.call_text),
            onText,
            g.button,
            g.text,
            Modifier.width(112.dp),
            BubbleIcons.Text,
            height,
            16.sp,
            g.edge,
        )
    }
}

/**
 * One button for each SIM, so either is one tap (design A, picked 2026-12-18). The SIM you use with them is filled.
 * Two share the row; more scroll sideways. Text shrinks to a round button.
 */
@Composable
private fun SimButtons(
    sims: List<Sim>,
    usual: Sim,
    onCall: (Sim) -> Unit,
    onText: () -> Unit,
    g: GlassColors,
    height: Dp,
    gap: Dp,
) {
    Row(Modifier.fillMaxWidth().padding(top = gap), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).then(if (sims.size > 2) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
            Arrangement.spacedBy(8.dp),
        ) {
            sims.forEach { sim ->
                val filled = sim.handle == usual.handle
                val name = stringResource(R.string.menu_call_on, sim.label)
                PillButton(
                    sim.label,
                    { onCall(sim) },
                    if (filled) g.accent else g.button,
                    if (filled) g.onAccent else g.text,
                    (if (sims.size > 2) Modifier.widthIn(min = 120.dp) else Modifier.weight(1f))
                        .semantics(mergeDescendants = true) { contentDescription = name },
                    BubbleIcons.Sim,
                    height,
                    16.sp,
                    if (filled) null else g.edge,
                    side = 14.dp,
                )
            }
        }
        RoundButton(BubbleIcons.Text, stringResource(R.string.call_text), onText, g.button, g.text, size = height, iconSize = 22.dp)
    }
}
