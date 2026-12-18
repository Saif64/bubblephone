package io.github.saif64.bubblephone.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.app.PhoneState
import io.github.saif64.bubblephone.app.Phrases
import io.github.saif64.bubblephone.call.peopleShape
import io.github.saif64.bubblephone.data.NextTime
import io.github.saif64.bubblephone.data.numberKey
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.PillButton
import io.github.saif64.bubblephone.design.RoundButton
import io.github.saif64.bubblephone.design.glass
import io.github.saif64.bubblephone.design.glassColors
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.minutes.packUse
import java.time.format.TextStyle

/** One widget on Home: half the width, or the whole of it. */
private class Tile(
    val wide: Boolean,
    val content: @Composable (Modifier) -> Unit,
)

/**
 * Home's widgets, readable at a glance, on glass: favourites to call with one tap, whose birthday it is, the minutes
 * left on your pack and the pace that makes them last, what you meant to bring up next time, who you have drifted
 * from, a week number about to go, and your week in calls. Each is worked out once a day or when the calls change.
 * Small ones sit two to a row; a small one left alone, and the wide ones, take the whole row.
 */
@Composable
fun GlanceWidgets(
    state: PhoneState,
    phrases: Phrases,
    onCall: (String) -> Unit,
    onPerson: (String) -> Unit,
    onMinutes: () -> Unit,
    modifier: Modifier = Modifier,
    onText: (String) -> Unit = {},
) {
    if (!state.loaded) return
    val today = phrases.dateOf(state.now)
    val birthdays = remember(state.contacts, today) { birthdaysOn(state.contacts, today) }
    val drift = remember(state.calls, today) { drifting(state.calls, state.now, state.zone) }
    val week =
        remember(state.calls, state.contacts, today) {
            weekInCalls(state.calls, state.now, state.zone) { state.savedName(it) != null }
        }
    val favourites = remember(state.contacts, state.calls, today) { favourites(state) }
    val notes =
        remember(state.kept.nextTimes) {
            state.kept.nextTimes
                .filter { !it.done }
                .groupBy { it.person }
                .map { (person, items) -> person to items }
        }
    val pack = state.kept.packs.firstOrNull { pack -> state.sims.any { it.handle.id == pack.simId } }
    val use = remember(pack, state.everyCall, today) { pack?.let { packUse(it, state.everyCall, state.now, state.zone) } }
    val going =
        state.kept.weeks
            .filter { it.until > state.now && it.until - state.now < GOING_SOON_MS }
            .minByOrNull { it.until }
    val numberFor = { key: String -> state.callsWith(key).firstOrNull()?.number ?: numberOf(state, key) }
    val callKey = { key: String -> onCall(numberFor(key)) }

    val tiles = mutableListOf<Tile>()
    if (favourites.isNotEmpty()) tiles += Tile(true) { FavouritesTile(state, favourites, it, callKey) }
    for (birthday in birthdays.take(2)) {
        tiles += Tile(false) { BirthdayTile(birthday, it, { callKey(birthday.key) }) { onText(numberFor(birthday.key)) } }
    }
    if (use != null && pack != null && use.daysLeft >= 0) {
        tiles += Tile(false) { MinutesTile(use.left, pack.minutes, use.daysLeft, simName(state, pack.simId), phrases, it, onMinutes) }
    }
    if (going != null) {
        val name = going.name.ifBlank { going.number }
        tiles += Tile(false) { GoingTile(name, going.until, state.now, phrases, it) { onPerson(going.person) } }
    }
    if (notes.isNotEmpty()) tiles += Tile(true) { NotesTile(state, notes, it, onPerson) }
    if (drift != null && state.savedName(drift.key) != null) {
        tiles += Tile(true) { DriftTile(state, drift, it) { callKey(drift.key) } }
    }
    if (week.total > 0) tiles += Tile(true) { WeekTile(state, week, phrases, it) }
    if (tiles.isEmpty()) return

    // Wide ones keep their place; small ones pair up in the order they came.
    val order = tiles.filter { it.wide }.take(1) + tiles.filter { !it.wide } + tiles.filter { it.wide }.drop(1)
    Column(modifier.fillMaxWidth().padding(top = 18.dp), Arrangement.spacedBy(GAP)) {
        var i = 0
        while (i < order.size) {
            val tile = order[i]
            val next = order.getOrNull(i + 1)
            if (tile.wide || next == null || next.wide) {
                tile.content(Modifier.fillMaxWidth())
                i++
            } else {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(GAP)) {
                    tile.content(Modifier.weight(1f).fillMaxHeight())
                    next.content(Modifier.weight(1f).fillMaxHeight())
                }
                i += 2
            }
        }
    }
}

/** Starred contacts first, then who you call around this time, then who you call most: four at most. */
private fun favourites(state: PhoneState): List<String> {
    val keys = LinkedHashSet<String>()
    state.contacts.filter { it.starred && it.numbers.isNotEmpty() }.forEach { keys += numberKey(it.numbers.first()) }
    if (keys.size < FAVOURITES) {
        oftenNow(state.calls, state.now, state.zone).filter { state.savedName(it) != null }.forEach { keys += state.personKey(it) }
    }
    if (keys.size < FAVOURITES) {
        state.calls
            .filter { it.talked && it.key.isNotEmpty() && state.savedName(it.key) != null }
            .groupingBy { state.personKey(it.key) }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .forEach { keys += it.key }
    }
    return keys.take(FAVOURITES)
}

private fun numberOf(
    state: PhoneState,
    key: String,
): String = state.contact(key)?.numbers?.firstOrNull() ?: key

private fun simName(
    state: PhoneState,
    simId: String,
): String =
    state.sims
        .find { it.handle.id == simId }
        ?.label
        .orEmpty()

/** The glass card every widget sits on. Tappable as a whole when [onClick] is set. */
@Composable
private fun TileSurface(
    modifier: Modifier,
    label: String?,
    onClick: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val g = glassColors
    val shape = RoundedCornerShape(TILE_CORNER)
    val drawn = Modifier.clip(shape).glass(g, shape)
    Column(
        modifier
            .heightIn(min = TILE_MIN)
            .then(if (onClick == null) drawn else Modifier.squashClickable(drawn, label, onClick = onClick))
            .padding(16.dp),
        Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
private fun Small(
    text: String,
    color: Color,
    lines: Int = 2,
) = Text(
    text,
    color = color,
    fontSize = 12.sp,
    fontWeight = FontWeight.SemiBold,
    lineHeight = 1.3.em,
    maxLines = lines,
    overflow = TextOverflow.Ellipsis,
)

@Composable
private fun Big(
    text: String,
    color: Color,
    size: Float = 19f,
) {
    val style = remember(size) { BubbleType.headline(size, 1.08f) }
    Text(text, color = color, style = style, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

/** Up to four faces, one tap to call each. */
@Composable
private fun FavouritesTile(
    state: PhoneState,
    keys: List<String>,
    modifier: Modifier,
    onCall: (String) -> Unit,
) {
    val g = glassColors
    TileSurface(modifier.heightIn(max = FAVOURITES_MAX), null, null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Small(stringResource(R.string.widget_favourites), g.soft, 1)
            Spacer(Modifier.weight(1f))
            Small(stringResource(R.string.widget_tap_to_call), g.soft, 1)
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.SpaceBetween) {
            for (key in keys) {
                val name = state.savedName(key).orEmpty()
                val contact = state.contact(key)
                Column(
                    Modifier
                        .weight(1f)
                        .squashClickable(Modifier, stringResource(R.string.call_person, name)) { onCall(key) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Avatar(name, contact?.let { it.photoUri ?: it.thumbnailUri }, FACE, shape = peopleShape(key))
                    Text(
                        name.substringBefore(' '),
                        Modifier.padding(top = 6.dp),
                        color = g.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            repeat(FAVOURITES - keys.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun BirthdayTile(
    birthday: Birthday,
    modifier: Modifier,
    onCall: () -> Unit,
    onWish: () -> Unit,
) {
    val g = glassColors
    TileSurface(modifier, null, null) {
        Avatar(birthday.name, birthday.photo, 40.dp, shape = peopleShape(birthday.key))
        Spacer(Modifier.weight(1f))
        Small(stringResource(R.string.widget_birthday), g.soft)
        Big(
            birthday.turns?.let { stringResource(R.string.widget_turns, birthday.name.substringBefore(' '), it) }
                ?: birthday.name,
            g.text,
        )
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), Arrangement.spacedBy(6.dp)) {
            PillButton(
                stringResource(R.string.widget_call),
                onCall,
                g.accent,
                g.onAccent,
                Modifier.weight(1f),
                height = 38.dp,
                size = 13.sp,
                side = 10.dp,
            )
            PillButton(
                stringResource(R.string.widget_wish),
                onWish,
                g.button,
                g.text,
                Modifier.weight(1f),
                height = 38.dp,
                size = 13.sp,
                border = g.edge,
                side = 10.dp,
            )
        }
    }
}

/** What you meant to bring up next time, by person. Tap a row to open them. */
@Composable
private fun NotesTile(
    state: PhoneState,
    notes: List<Pair<String, List<NextTime>>>,
    modifier: Modifier,
    onPerson: (String) -> Unit,
) {
    val g = glassColors
    val open = notes.sumOf { it.second.size }
    TileSurface(modifier, null, null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Small(stringResource(R.string.widget_notes), g.soft, 1)
            Spacer(Modifier.weight(1f))
            Small(pluralStringResource(R.plurals.widget_notes_open, open, open), g.accent, 1)
        }
        for ((person, items) in notes.take(MOST_NOTES)) {
            val name = state.savedName(person) ?: numberOf(state, person)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .squashClickable(Modifier, stringResource(R.string.home_open_person, name)) { onPerson(person) },
                Arrangement.spacedBy(10.dp),
                Alignment.CenterVertically,
            ) {
                Icon(painterResource(BubbleIcons.Note), contentDescription = null, Modifier.size(18.dp), g.accent)
                Column(Modifier.weight(1f)) {
                    Text(
                        items.first().text,
                        color = g.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Small(
                        if (items.size > 1) stringResource(R.string.widget_notes_more, name, items.size - 1) else name,
                        g.soft,
                        1,
                    )
                }
                Icon(painterResource(BubbleIcons.Chevron), contentDescription = null, Modifier.size(16.dp), g.soft)
            }
        }
    }
}

@Composable
private fun DriftTile(
    state: PhoneState,
    drift: Drift,
    modifier: Modifier,
    onCall: () -> Unit,
) {
    val g = glassColors
    val name = state.savedName(drift.key).orEmpty()
    val photo = state.contact(drift.key)?.let { it.photoUri ?: it.thumbnailUri }
    val gone =
        if (drift.days < 14) {
            pluralStringResource(R.plurals.widget_days, drift.days, drift.days)
        } else {
            pluralStringResource(R.plurals.widget_weeks, drift.days / 7, drift.days / 7)
        }
    TileSurface(modifier.heightIn(max = DRIFT_MAX), null, null) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Avatar(name, photo, 48.dp, shape = peopleShape(drift.key))
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                Big(stringResource(R.string.widget_drift, gone, name.substringBefore(' ')), g.text, 17f)
                Small(pluralStringResource(R.plurals.widget_usually, drift.usually, drift.usually), g.soft)
            }
            RoundButton(BubbleIcons.Call, stringResource(R.string.call_person, name), onCall, g.accent, g.onAccent)
        }
    }
}

@Composable
private fun MinutesTile(
    left: Int,
    total: Int,
    daysLeft: Int,
    sim: String,
    phrases: Phrases,
    modifier: Modifier,
    onOpen: () -> Unit,
) {
    val g = glassColors
    TileSurface(modifier, stringResource(R.string.widget_minutes_open), onOpen) {
        Small(
            if (daysLeft == 0) {
                stringResource(R.string.widget_pack_tonight, sim)
            } else {
                pluralStringResource(R.plurals.widget_pack_days, daysLeft, sim, daysLeft)
            },
            g.soft,
        )
        Spacer(Modifier.weight(1f))
        Big(stringResource(R.string.widget_left, phrases.minutes(left)), g.text, 24f)
        val share = if (total > 0) (left.toFloat() / total).coerceIn(0f, 1f) else 0f
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(g.track, RoundedCornerShape(4.dp))
                .clearAndSetSemantics {},
        ) {
            Box(Modifier.fillMaxWidth(share).height(8.dp).background(g.accent, RoundedCornerShape(4.dp)))
        }
        // What you can use each day, today included, so that it lasts to its last day.
        Small(stringResource(R.string.widget_pace, phrases.minutes(left / (daysLeft + 1))), g.soft)
    }
}

@Composable
private fun GoingTile(
    name: String,
    until: Long,
    now: Long,
    phrases: Phrases,
    modifier: Modifier,
    onOpen: () -> Unit,
) {
    val g = glassColors
    val tonight = phrases.dateOf(until) == phrases.dateOf(now)
    TileSurface(modifier, stringResource(R.string.widget_keep_open, name), onOpen) {
        Small(stringResource(R.string.widget_week_number), g.soft)
        Spacer(Modifier.weight(1f))
        Big(name, g.text)
        Small(
            stringResource(if (tonight) R.string.widget_goes_tonight else R.string.widget_goes_tomorrow),
            g.missedText,
        )
    }
}

/** Seven bars, one a day, the biggest day full height, with who you talked with most. */
@Composable
private fun WeekTile(
    state: PhoneState,
    week: Week,
    phrases: Phrases,
    modifier: Modifier,
) {
    val g = glassColors
    val most = week.minutes.max().coerceAtLeast(1)
    val busiest = week.days[week.minutes.indexOf(most)]
    val locale = LocalConfiguration.current.locales[0]
    val summary = stringResource(R.string.widget_week_busiest, busiest.dayOfWeek.getDisplayName(TextStyle.FULL, locale))
    TileSurface(modifier, null, null) {
        Small(stringResource(R.string.widget_week_title), g.soft)
        Big(
            stringResource(
                R.string.widget_week_total,
                phrases.minutes(week.total),
                pluralStringResource(R.plurals.widget_people, week.people, week.people),
            ),
            g.text,
            22f,
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .height(BARS)
                .semantics { contentDescription = summary },
            Arrangement.spacedBy(8.dp),
            Alignment.Bottom,
        ) {
            for (minutes in week.minutes) {
                val share = minutes.toFloat() / most
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(share.coerceAtLeast(0.06f))
                        .background(if (minutes == most) g.accent else g.accent.copy(alpha = 0.3f), RoundedCornerShape(6.dp)),
                )
            }
        }
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, Arrangement.spacedBy(8.dp)) {
            for (day in week.days) {
                Text(
                    day.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                    Modifier.weight(1f),
                    color = g.soft,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
        }
        val parts =
            listOfNotNull(
                week.top?.let { (key, minutes) ->
                    val who = (state.savedName(key) ?: numberOf(state, key)).substringBefore(' ')
                    stringResource(R.string.widget_week_top, who, phrases.minutes(minutes))
                },
                week.strangers.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.widget_strangers, it, it) },
                week.blocked.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.widget_blocked, it, it) },
            )
        if (parts.isNotEmpty()) Small(parts.joinToString("  ·  "), g.text)
    }
}

private val TILE_CORNER = 26.dp
private val TILE_MIN = 136.dp
private val FAVOURITES_MAX = 160.dp
private val DRIFT_MAX = 100.dp
private val FACE = 56.dp
private val BARS = 52.dp
private val GAP = 10.dp
private const val FAVOURITES = 4
private const val MOST_NOTES = 3

/** A week number that goes within this long gets a widget. */
private const val GOING_SOON_MS = 36 * 3_600_000L
