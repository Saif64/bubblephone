package io.github.saif64.bubblephone.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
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
import io.github.saif64.bubblephone.call.SimLabel
import io.github.saif64.bubblephone.call.peopleShape
import io.github.saif64.bubblephone.call.pillWidth
import io.github.saif64.bubblephone.call.rememberFitted
import io.github.saif64.bubblephone.calls.kindIcon
import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.PastCall
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.Headline
import io.github.saif64.bubblephone.design.PillButton
import io.github.saif64.bubblephone.design.RoundButton
import io.github.saif64.bubblephone.design.avatarColor
import io.github.saif64.bubblephone.design.dashedPill
import io.github.saif64.bubblephone.design.heroFrom
import io.github.saif64.bubblephone.design.heroPick
import io.github.saif64.bubblephone.design.personHeroKey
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
    widgets: Boolean = true,
    onMinutes: () -> Unit = {},
) {
    val context = LocalContext.current
    val phrases = remember(context, state.zone) { Phrases(context, state.zone) }
    val waiting = remember(state) { waiting(state.calls, state.now) }
    val reminder = state.kept.reminders.firstOrNull()
    val owedPhoto = reminder?.let { state.contact(it.person) }?.let { it.photoUri ?: it.thumbnailUri }
    if (waiting.isEmpty() && reminder == null) {
        AllClear(state, phrases, onCall, onPerson)
        if (widgets) GlanceWidgets(state, phrases, onCall, onPerson, onMinutes)
        OftenNow(state, onCall)
        return
    }
    Text(
        phrases.fullDay(phrases.dateOf(state.now)),
        Modifier.padding(top = 18.dp),
        color = BubbleColors.TextSecondary,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
    )
    // Strangers get a lime card of their own under the stack, and the headline names only the people you know.
    val known = waiting.filter { state.savedName(it.key) != null }
    val strangers = waiting.filter { state.savedName(it.key) == null }
    val told = known.ifEmpty { waiting }
    val names = told.map { state.savedName(it.key) ?: it.number }
    val rang =
        when (told.size) {
            0 -> null
            1 -> phrases.rang(names[0], told[0])
            2 -> stringResource(R.string.home_two, phrases.rang(names[0], told[0]), phrases.rang(names[1], told[1]))
            else -> pluralStringResource(R.plurals.home_many, told.size - 1, phrases.rang(names[0], told[0]), told.size - 1)
        }
    Headline(
        buildAnnotatedString {
            if (rang != null) append(rang)
            if (reminder != null) {
                val name = state.savedName(reminder.person) ?: reminder.number
                val said = stringResource(if (rang == null) R.string.home_owe_only else R.string.home_owe, name)
                // Their face sits just before their name, as in the mockup.
                val at = said.indexOf(name)
                if (owedPhoto != null && at >= 0) {
                    append(said.substring(0, at))
                    appendInlineContent(OWED_FACE, name)
                    append(said.substring(at))
                } else {
                    append(said)
                }
                append(' ')
                withStyle(SpanStyle(color = BubbleColors.Link)) { append(phrases.spoken(reminder.at) + ".") }
            } else {
                append('.')
            }
        },
        38f,
        Modifier.padding(top = 6.dp).semantics { heading() },
        line = 1.02f,
        inlineContent =
            if (owedPhoto == null) {
                emptyMap()
            } else {
                mapOf(
                    OWED_FACE to
                        InlineTextContent(Placeholder(38.sp, 34.sp, PlaceholderVerticalAlign.TextCenter)) {
                            Avatar(it, owedPhoto, 34.dp, Modifier.padding(end = 4.dp))
                        },
                )
            },
    )
    if (known.isNotEmpty()) MissedStack(state, known, phrases, onCall, onText, onPerson)
    for ((index, stranger) in strangers.take(MOST_STRANGERS).withIndex()) {
        val top =
            when {
                index > 0 -> 8.dp
                known.isEmpty() -> 18.dp
                else -> 10.dp
            }
        StrangerCard(stranger, phrases, onCall, onPerson, Modifier.padding(top = top))
    }
    if (widgets) GlanceWidgets(state, phrases, onCall, onPerson, onMinutes)
    OftenNow(state, onCall)
}

private const val OWED_FACE = "owed"

/** More strangers than this wait in Calls, under Strangers. */
private const val MOST_STRANGERS = 2

/**
 * A number that isn't in your contacts and rang: lime, with the time and the number (as in the mockup). The mockup names
 * the rider from a delivery text, but texts are read only while a stranger rings (ADR-005), so here it is the number.
 */
@Composable
private fun StrangerCard(
    person: Waiting,
    phrases: Phrases,
    onCall: (String) -> Unit,
    onPerson: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(24.dp)
    val ink = BubbleColors.OnLime
    Row(
        modifier
            .fillMaxWidth()
            .squashClickable(Modifier.clip(shape).background(BubbleColors.Lime)) { onPerson(person.key) }
            .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(BubbleIcons.Missed), contentDescription = null, Modifier.size(14.dp), ink)
                Text(
                    stringResource(R.string.home_stranger_rang, phrases.time(person.missed.first().at)),
                    color = ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                person.number,
                Modifier.padding(top = 2.dp),
                color = ink,
                style = BubbleType.headline(22f, 1.2f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier.size(2.dp, 44.dp).drawBehind {
                drawLine(
                    StrangerDash,
                    Offset(size.width / 2, 0f),
                    Offset(size.width / 2, size.height),
                    size.width,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                )
            },
        )
        val call = stringResource(R.string.call_person, person.number)
        Box(
            Modifier
                .squashClickable(Modifier.size(52.dp).clip(CircleShape).background(ink)) { onCall(person.number) }
                .semantics { contentDescription = call },
            Alignment.Center,
        ) {
            Icon(painterResource(BubbleIcons.Call), contentDescription = null, Modifier.size(22.dp), Color.White)
        }
    }
}

private val StrangerDash = Color(0xFF8AA61F)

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
    val shape = RoundedCornerShape(32.dp)
    Box(Modifier.padding(top = 18.dp, bottom = 16.dp)) {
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
                }.heroPick("missed/${person.key}")
                .squashClickable(Modifier.clip(shape).background(ground)) { onPerson(person.key) }
                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 18.dp),
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(BubbleIcons.Missed), contentDescription = null, Modifier.size(15.dp), ink)
                    Text(phrases.missedAt(person), color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                state.simOf(person.missed.first())?.let { if (state.sims.size > 1) SimLabel(it, ink) }
            }
            Row(
                Modifier.padding(top = 8.dp, bottom = 14.dp),
                Arrangement.spacedBy(14.dp),
                Alignment.CenterVertically,
            ) {
                Avatar(
                    name,
                    state.contact(person.key)?.let { it.photoUri ?: it.thumbnailUri },
                    64.dp,
                    Modifier.heroFrom(personHeroKey(person.key), "missed/${person.key}").rotate(-6f),
                    initialSize = 36.sp,
                    shape = RoundedCornerShape(24.dp),
                    ground = lerp(ground, Color.White, 0.6f),
                )
                BoxWithConstraints(Modifier.weight(1f)) {
                    val fitted = rememberFitted(name, maxWidth, 68.dp)
                    Column { for (line in fitted.lines) HeroText(line, fitted, ink) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val dark = BubbleColors.OnLime
                PillButton(
                    stringResource(R.string.call_back),
                    { onCall(person.number) },
                    dark,
                    Color.White,
                    Modifier.weight(1f),
                    BubbleIcons.Call,
                    height = 52.dp,
                    size = 16.sp,
                )
                PillButton(
                    stringResource(R.string.call_text),
                    { onText(person.number) },
                    Color.White,
                    dark,
                    Modifier.width(100.dp),
                    icon = BubbleIcons.Text,
                    height = 52.dp,
                    size = 16.sp,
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

/** Up to four people you often call at this hour, as Material 3 Expressive pills: a shaped face, the name, a call button. */
@Composable
private fun OftenNow(
    state: PhoneState,
    onCall: (String) -> Unit,
) {
    val often = remember(state) { oftenNow(state.calls, state.now, state.zone).filter { state.savedName(it) != null } }
    if (often.isEmpty()) return
    Text(
        stringResource(R.string.home_often),
        Modifier.padding(top = 18.dp, bottom = 10.dp).semantics { heading() },
        color = BubbleColors.TextPrimary,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (pair in often.take(4).chunked(2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 0 until 2) {
                    val key = pair.getOrNull(i)
                    if (key == null) {
                        Box(Modifier.weight(1f))
                    } else {
                        OftenPill(state, key, onCall, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun OftenPill(
    state: PhoneState,
    key: String,
    onCall: (String) -> Unit,
    modifier: Modifier,
) {
    val name = state.savedName(key).orEmpty()
    val ground = avatarColor(name)
    val ink = readableOn(ground)
    val face = lerp(ground, Color.White, 0.62f)
    val photo = state.contact(key)?.let { it.photoUri ?: it.thumbnailUri }
    // The button's corners differ from one pill to the next, as in the expressive mockups.
    val corner = if (Math.floorMod(key.hashCode(), 2) == 0) 11.dp else 16.dp
    Row(
        modifier
            .squashClickable(Modifier.clip(RoundedCornerShape(28.dp)).background(ground), stringResource(R.string.call_person, name)) {
                state
                    .callsWith(key)
                    .firstOrNull()
                    ?.number
                    ?.let(onCall)
            }.height(56.dp)
            .padding(start = 6.dp, end = 8.dp),
        Arrangement.spacedBy(6.dp),
        Alignment.CenterVertically,
    ) {
        Avatar(name, photo, 44.dp, initialSize = 20.sp, shape = peopleShape(key), ground = face)
        Text(
            name.substringBefore(' '),
            Modifier.weight(1f),
            color = ink,
            style = BubbleType.headline(17f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(corner)).background(ink), Alignment.Center) {
            // A dark button takes a white phone; a white one takes the pill's own colour.
            val phone = if (ink == Color.White) ground else Color.White
            Icon(painterResource(BubbleIcons.Call), contentDescription = null, Modifier.size(16.dp), phone)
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
    Text(
        phrases.fullDay(phrases.dateOf(state.now)),
        Modifier.padding(top = 18.dp),
        color = BubbleColors.TextSecondary,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
    )
    Headline(
        AnnotatedString(stringResource(R.string.home_clear)),
        46f,
        Modifier.padding(top = 6.dp).semantics { heading() },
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
        Modifier.padding(top = 10.dp),
        color = BubbleColors.TextSecondary,
        fontSize = 16.sp,
        lineHeight = 1.45.em,
    )
    if (today.calls.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp), Arrangement.SpaceBetween) {
            Text(
                "← " + stringResource(R.string.calls_they).uppercase(),
                color = BubbleColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
            )
            Text(
                stringResource(R.string.calls_you).uppercase() + " →",
                color = BubbleColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for (call in today.calls.take(8).reversed()) DayPill(state, call, phrases, onPerson)
        }
    }
    Awake(state, phrases, onCall)
}

/** One of today's calls: theirs on the left in white, yours on the right in blue, as wide as it was long. */
@Composable
private fun DayPill(
    state: PhoneState,
    call: PastCall,
    phrases: Phrases,
    onPerson: (String) -> Unit,
) {
    val mine = call.kind == CallKind.Outgoing
    val missed = call.kind == CallKind.Missed
    val ink = if (mine) BubbleColors.OnAccent else BubbleColors.TextPrimary
    val detail =
        when {
            missed -> BubbleColors.MissedText
            mine -> BubbleColors.OnAccentSoft
            else -> BubbleColors.TextSecondary
        }
    val name = state.savedName(call.key) ?: call.number ?: stringResource(R.string.call_private_number)
    val photo = state.contact(call.key)?.let { it.photoUri ?: it.thumbnailUri }
    val shape = RoundedCornerShape(22.dp)
    val drawn =
        when {
            missed -> Modifier.clip(shape).dashedPill(BubbleColors.Missed)
            mine -> Modifier.clip(shape).background(BubbleColors.Accent)
            else -> Modifier.clip(shape).background(BubbleColors.Surface).border(1.dp, BubbleColors.Border, shape)
        }
    Row(
        Modifier.fillMaxWidth(),
        if (mine) Arrangement.spacedBy(8.dp, Alignment.End) else Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        val time = @Composable { Text(phrases.time(call.at), color = BubbleColors.TextSecondary, fontSize = 12.sp) }
        if (mine) time()
        Row(
            Modifier
                .weight(1f, fill = false)
                .heroPick("day/${call.at}")
                .squashClickable(drawn) { if (call.number != null) onPerson(call.key) }
                .height(44.dp)
                .widthIn(min = maxOf(168.dp, pillWidth(call.minutes.toFloat())))
                .padding(start = 6.dp, end = 14.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(
                    name,
                    photo,
                    32.dp,
                    Modifier.heroFrom(personHeroKey(call.key), "day/${call.at}"),
                    initialSize = 14.sp,
                    shape = peopleShape(call.key),
                )
                Icon(painterResource(kindIcon(call.kind)), contentDescription = null, Modifier.size(14.dp), detail)
                Text(name, color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                phrases.minutes(call.minutes),
                Modifier.padding(start = 10.dp),
                color = detail,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
        if (!mine) time()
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
    val ground = avatarColor(contact.name)
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier
            .padding(top = 16.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(BubbleColors.Surface)
            .border(1.dp, BubbleColors.Border, shape)
            .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Avatar(contact.name, contact.photoUri ?: contact.thumbnailUri, 48.dp, initialSize = 20.sp, shape = RoundedCornerShape(18.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.home_up, contact.name),
                color = BubbleColors.TextPrimary,
                style = BubbleType.headline(19f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.its_time_in, phrases.timeThere(ZoneId.of(zone), state.now), cityOf(zone)),
                color = BubbleColors.TextSecondary,
                fontSize = 13.sp,
            )
        }
        RoundButton(
            BubbleIcons.Call,
            stringResource(R.string.call_person, contact.name),
            { onCall(contact.numbers.first()) },
            ground,
            readableOn(ground),
            iconSize = 20.dp,
        )
    }
}
