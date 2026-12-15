package io.github.saif64.bubblephone.home

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.app.PhoneState
import io.github.saif64.bubblephone.app.Phrases
import io.github.saif64.bubblephone.app.cityOf
import io.github.saif64.bubblephone.call.HeroText
import io.github.saif64.bubblephone.call.PaperInk
import io.github.saif64.bubblephone.call.PaperSoft
import io.github.saif64.bubblephone.call.SimLabel
import io.github.saif64.bubblephone.call.paper
import io.github.saif64.bubblephone.call.pillWidth
import io.github.saif64.bubblephone.call.rememberFitted
import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.PastCall
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.Headline
import io.github.saif64.bubblephone.design.NightPalette
import io.github.saif64.bubblephone.design.PillButton
import io.github.saif64.bubblephone.design.avatarColor
import io.github.saif64.bubblephone.design.readableOn
import io.github.saif64.bubblephone.design.squashClickable
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

/** Screens 1 and 2: who is waiting on you, or the day drawn as pills when nobody is. */
@Composable
fun HomeScreen(
    state: PhoneState,
    onCall: (String) -> Unit,
    onText: (String) -> Unit,
    onPerson: (String) -> Unit,
) {
    val context = LocalContext.current
    val phrases = remember(context, state.zone) { Phrases(context, state.zone) }
    val waiting = remember(state) { waiting(state.calls, state.now) }
    val reminder = state.kept.reminders.firstOrNull()
    if (waiting.isEmpty() && reminder == null) {
        AllClear(state, phrases, onCall, onPerson)
        return
    }
    Text(
        phrases.fullDay(phrases.dateOf(state.now)),
        Modifier.padding(top = 18.dp),
        color = BubbleColors.TextSecondary,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
    )
    val names = waiting.map { state.savedName(it.key) ?: it.number }
    val rang =
        when (waiting.size) {
            0 -> null
            1 -> phrases.rang(names[0], waiting[0])
            2 -> stringResource(R.string.home_two, phrases.rang(names[0], waiting[0]), phrases.rang(names[1], waiting[1]))
            else -> pluralStringResource(R.plurals.home_many, waiting.size - 1, phrases.rang(names[0], waiting[0]), waiting.size - 1)
        }
    Headline(
        buildAnnotatedString {
            if (rang != null) append(rang)
            if (reminder != null) {
                val name = state.savedName(reminder.person) ?: reminder.number
                append(stringResource(if (rang == null) R.string.home_owe_only else R.string.home_owe, name))
                append(' ')
                withStyle(SpanStyle(color = BubbleColors.Link)) { append(phrases.spoken(reminder.at) + ".") }
            } else {
                append('.')
            }
        },
        35f,
        Modifier.padding(top = 4.dp, bottom = 16.dp).semantics { heading() },
    )
    if (waiting.isNotEmpty()) MissedStack(state, waiting, phrases, onCall, onText, onPerson)
    OftenNow(state, onCall)
}

/** Missed calls as a stack of cards. Swipe the front one to see the next. */
@Composable
private fun MissedStack(
    state: PhoneState,
    waiting: List<Waiting>,
    phrases: Phrases,
    onCall: (String) -> Unit,
    onText: (String) -> Unit,
    onPerson: (String) -> Unit,
) {
    var front by rememberSaveable { mutableIntStateOf(0) }
    val person = waiting[front % waiting.size]
    val name = state.savedName(person.key) ?: person.number
    val ground = avatarColor(name)
    val ink = readableOn(ground)
    val next = stringResource(R.string.home_next)
    val shape = RoundedCornerShape(28.dp)
    Box(Modifier.padding(bottom = 30.dp)) {
        val page = BubbleColors.Background
        Peek(lerp(ground, page, 0.68f), inset = 24, drop = 15)
        Peek(lerp(ground, page, 0.35f), inset = 12, drop = 8)
        Column(
            Modifier
                .fillMaxWidth()
                .pointerInput(waiting.size) {
                    var pulled = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { pulled = 0f },
                        onDragEnd = {
                            if (abs(pulled) >
                                48.dp.toPx()
                            ) {
                                front = Math.floorMod(front + if (pulled < 0) 1 else -1, waiting.size)
                            }
                        },
                    ) { change, by ->
                        change.consume()
                        pulled += by
                    }
                }.semantics {
                    if (waiting.size > 1) {
                        customActions =
                            listOf(
                                CustomAccessibilityAction(next) {
                                    front = (front + 1) % waiting.size
                                    true
                                },
                            )
                    }
                }.squashClickable(Modifier.clip(shape).background(ground)) { onPerson(person.key) }
                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 18.dp),
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(phrases.missedAt(person), color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                state.simOf(person.missed.first())?.let { if (state.sims.size > 1) SimLabel(it, ink) }
            }
            BoxWithConstraints(Modifier.padding(top = 6.dp, bottom = 14.dp)) {
                val fitted = rememberFitted(name, maxWidth, 66.dp)
                Column { for (line in fitted.lines) HeroText(line, fitted, ink) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val dark = BubbleColors.OnLime
                PillButton(
                    stringResource(R.string.call_back),
                    { onCall(person.number) },
                    dark,
                    Color.White,
                    Modifier.weight(1f),
                    BubbleIcons.Call,
                )
                PillButton(
                    stringResource(R.string.call_text),
                    { onText(person.number) },
                    Color.White,
                    dark,
                    icon = BubbleIcons.Text,
                )
            }
        }
    }
}

@Composable
private fun BoxScope.Peek(
    color: Color,
    inset: Int,
    drop: Int,
) = Box(
    Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .padding(horizontal = inset.dp)
        .height(40.dp)
        .offset(y = drop.dp)
        .background(color, RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp)),
)

@Composable
private fun OftenNow(
    state: PhoneState,
    onCall: (String) -> Unit,
) {
    val often = remember(state) { oftenNow(state.calls, state.now, state.zone).filter { state.savedName(it) != null } }
    if (often.isEmpty()) return
    Text(
        stringResource(R.string.home_often),
        Modifier.padding(top = 20.dp, bottom = 9.dp).semantics { heading() },
        color = BubbleColors.TextPrimary,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(4) { i ->
            val key = often.getOrNull(i)
            if (key == null) {
                Box(Modifier.weight(1f))
            } else {
                val name = state.savedName(key).orEmpty()
                val ground = avatarColor(name)
                Column(
                    Modifier
                        .weight(1f)
                        .squashClickable(
                            Modifier.clip(RoundedCornerShape(20.dp)).background(ground),
                            stringResource(R.string.call_person, name),
                        ) {
                            state
                                .callsWith(key)
                                .firstOrNull()
                                ?.number
                                ?.let(onCall)
                        }.heightIn(min = 74.dp)
                        .padding(horizontal = 11.dp, vertical = 10.dp),
                    Arrangement.SpaceBetween,
                ) {
                    Icon(painterResource(BubbleIcons.Call), contentDescription = null, Modifier.size(16.dp), readableOn(ground))
                    Text(
                        name.substringBefore(' '),
                        Modifier.padding(top = 12.dp),
                        color = readableOn(ground),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Nobody is waiting, so it says so and draws the day. */
@Composable
private fun AllClear(
    state: PhoneState,
    phrases: Phrases,
    onCall: (String) -> Unit,
    onPerson: (String) -> Unit,
) {
    Headline(
        AnnotatedString(stringResource(R.string.home_clear)),
        52f,
        Modifier.padding(top = 40.dp).semantics { heading() },
        line = 0.98f,
    )
    val today = remember(state) { today(state.calls, state.now, state.zone) }
    if (!state.loaded) return
    Text(
        if (today.calls.isEmpty()) {
            stringResource(R.string.home_no_talk)
        } else {
            val people = pluralStringResource(R.plurals.home_people, today.people, phrases.count(today.people))
            pluralStringResource(R.plurals.home_talked, today.minutes, today.minutes, people)
        },
        Modifier.padding(top = 16.dp, bottom = 18.dp),
        color = BubbleColors.TextSecondary,
        fontSize = 16.sp,
        lineHeight = 1.45.em,
    )
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        for (call in today.calls.take(8).reversed()) DayPill(state, call, phrases, onPerson)
    }
    Awake(state, phrases, onCall)
    OftenNow(state, onCall)
}

@Composable
private fun DayPill(
    state: PhoneState,
    call: PastCall,
    phrases: Phrases,
    onPerson: (String) -> Unit,
) {
    val mine = call.kind == CallKind.Outgoing
    val ink = if (mine) BubbleColors.OnAccent else BubbleColors.TextPrimary
    Row(Modifier.fillMaxWidth(), if (mine) Arrangement.End else Arrangement.Start) {
        Row(
            Modifier
                .squashClickable(
                    Modifier.clip(RoundedCornerShape(20.dp)).background(if (mine) BubbleColors.Accent else BubbleColors.Surface),
                ) { if (call.number != null) onPerson(call.key) }
                .heightIn(min = 40.dp)
                .widthIn(min = pillWidth(call.minutes.toFloat()))
                .padding(horizontal = 15.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically,
        ) {
            Text(
                state.savedName(call.key) ?: call.number ?: stringResource(R.string.call_private_number),
                color = ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                phrases.minutes(call.minutes),
                Modifier.padding(start = 12.dp),
                color = ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

/** Someone abroad for whom it is a good time to call. */
@Composable
private fun Awake(
    state: PhoneState,
    phrases: Phrases,
    onCall: (String) -> Unit,
) {
    val look =
        state.kept.looks.firstOrNull { look ->
            look.zone != null &&
                runCatching { Instant.ofEpochMilli(state.now).atZone(ZoneId.of(look.zone)).hour in 8..21 }.getOrDefault(false)
        } ?: return
    val contact = state.contact(look.person) ?: return
    val zone = look.zone ?: return
    Row(
        Modifier
            .padding(top = 30.dp)
            .fillMaxWidth()
            .rotate(-1f)
            .paper()
            .padding(horizontal = 16.dp, vertical = 15.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.its_time_in, phrases.timeThere(ZoneId.of(zone), state.now), cityOf(zone)),
                color = PaperSoft,
                fontSize = 13.sp,
            )
            Text(
                stringResource(R.string.home_up, contact.name),
                Modifier.padding(top = 2.dp),
                color = PaperInk,
                style = BubbleType.headline(23f, 1.2f),
            )
        }
        PillButton(
            stringResource(R.string.keypad_call),
            { onCall(contact.numbers.first()) },
            NightPalette.background,
            Color.White,
            Modifier.width(98.dp),
            BubbleIcons.Call,
            height = 48.dp,
        )
    }
}
