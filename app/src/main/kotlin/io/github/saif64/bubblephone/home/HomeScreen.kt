package io.github.saif64.bubblephone.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.app.PhoneState
import io.github.saif64.bubblephone.app.Phrases
import io.github.saif64.bubblephone.app.cityOf
import io.github.saif64.bubblephone.calls.Panel
import io.github.saif64.bubblephone.calls.PersonRow
import io.github.saif64.bubblephone.calls.byPerson
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.Headline
import io.github.saif64.bubblephone.design.RoundButton
import io.github.saif64.bubblephone.design.avatarColor
import io.github.saif64.bubblephone.design.glassColors
import io.github.saif64.bubblephone.design.readableOn
import io.github.saif64.bubblephone.design.squashClickable
import java.time.Instant
import java.time.ZoneId

/** Screens 1 and 2: who is waiting on you, or who you talked to today when nobody is. */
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
        if (widgets) GlanceWidgets(state, phrases, onCall, onPerson, onMinutes, onText = onText)
        return
    }
    // Strangers get a lime card of their own under the stack; the stack is the people you know and who you owe.
    val known = waiting.filter { state.savedName(it.key) != null }
    val strangers = waiting.filter { state.savedName(it.key) == null }
    val cards =
        buildList {
            for (person in known) {
                val contact = state.contact(person.key)
                add(
                    StackCard(
                        key = person.key,
                        number = person.number,
                        name = state.savedName(person.key) ?: person.number,
                        photo = contact?.let { it.photoUri ?: it.thumbnailUri },
                        why = phrases.missedAt(person),
                        note = noteFor(state, person.key),
                    ),
                )
            }
            if (reminder != null && known.none { state.personKey(it.key) == reminder.person }) {
                val name = state.savedName(reminder.person) ?: reminder.number
                add(
                    StackCard(
                        key = reminder.person,
                        number = reminder.number,
                        name = name,
                        photo = owedPhoto,
                        why = stringResource(R.string.home_you_said, phrases.spoken(reminder.at)),
                        note = noteFor(state, reminder.person),
                    ),
                )
            }
        }
    val count = cards.size + strangers.size
    Text(
        phrases.fullDay(phrases.dateOf(state.now)) + " \u00B7 " + pluralStringResource(R.plurals.home_waiting, count, count),
        Modifier.padding(top = 18.dp).semantics { heading() },
        color = BubbleColors.TextSecondary,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
    )
    PhotoStack(cards, onCall, onText, onPerson, Modifier.padding(top = 12.dp))
    for ((index, stranger) in strangers.take(MOST_STRANGERS).withIndex()) {
        val top =
            when {
                index > 0 -> 8.dp
                cards.isEmpty() -> 14.dp
                else -> 12.dp
            }
        StrangerCard(stranger, phrases, onCall, onPerson, Modifier.padding(top = top))
    }
    if (widgets) GlanceWidgets(state, phrases, onCall, onPerson, onMinutes, onText = onText)
}

/** The first thing on someone's "next time you talk" list. */
private fun noteFor(
    state: PhoneState,
    key: String,
): String? {
    val person = state.personKey(key)
    return state.kept.nextTimes
        .firstOrNull { it.person == person }
        ?.text
}

/** More strangers than this wait in Calls, under Strangers. */
private const val MOST_STRANGERS = 2
private const val MOST_TODAY = 5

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

/** Nobody is waiting, so it says so and lists who you talked to today. */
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
        // The same people rows as the Calls tab: one line a person, newest first.
        val g = glassColors
        val rows = remember(today) { byPerson(today.calls).take(MOST_TODAY) }
        val date = phrases.dateOf(state.now)
        Panel(g, Modifier.padding(top = 14.dp)) {
            rows.forEachIndexed { i, row ->
                if (i > 0) HorizontalDivider(Modifier.padding(start = 70.dp), 1.dp, g.track)
                PersonRow(state, row, phrases, date, phrases.time(row.call.at), g, onPerson, onLong = {})
            }
        }
    }
    Awake(state, phrases, onCall)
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
