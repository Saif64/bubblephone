package io.github.saif64.bubblephone.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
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
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.minutes.packUse
import java.time.format.TextStyle

/** One widget on Home: half the width, or the whole of it. */
private class Tile(
    val wide: Boolean,
    val content: @Composable (Modifier) -> Unit,
)

/**
 * Home's widgets, readable at a glance: whose birthday it is, who you have drifted from, the minutes left on your
 * pack, a week number about to go, and your week in calls. Each is worked out once a day or when the calls change.
 * Small ones sit two to a row; a small one left alone, and the week, take the whole row.
 */
@Composable
fun GlanceWidgets(
    state: PhoneState,
    phrases: Phrases,
    onCall: (String) -> Unit,
    onPerson: (String) -> Unit,
    onMinutes: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!state.loaded) return
    val today = phrases.dateOf(state.now)
    val birthdays = remember(state.contacts, today) { birthdaysOn(state.contacts, today) }
    val drift = remember(state.calls, today) { drifting(state.calls, state.now, state.zone) }
    val week =
        remember(state.calls, state.contacts, today) {
            weekInCalls(state.calls, state.now, state.zone) { state.savedName(it) != null }
        }
    val pack = state.kept.packs.firstOrNull { pack -> state.sims.any { it.handle.id == pack.simId } }
    val use = remember(pack, state.everyCall, today) { pack?.let { packUse(it, state.everyCall, state.now, state.zone) } }
    val going =
        state.kept.weeks
            .filter { it.until > state.now && it.until - state.now < GOING_SOON_MS }
            .minByOrNull { it.until }
    val callKey = { key: String -> onCall(state.callsWith(key).firstOrNull()?.number ?: numberOf(state, key)) }

    val small = mutableListOf<Tile>()
    val wide = mutableListOf<Tile>()
    for (birthday in birthdays.take(2)) {
        small += Tile(false) { BirthdayTile(birthday, it) { callKey(birthday.key) } }
    }
    if (use != null && pack != null && use.daysLeft >= 0) {
        small += Tile(false) { MinutesTile(use.left, pack.minutes, use.daysLeft, simName(state, pack.simId), phrases, it, onMinutes) }
    }
    if (drift != null && state.savedName(drift.key) != null) {
        small += Tile(false) { DriftTile(state, drift, it) { callKey(drift.key) } }
    }
    if (going != null) {
        val name = going.name.ifBlank { going.number }
        small += Tile(false) { GoingTile(name, going.until, state.now, phrases, it) { onPerson(going.person) } }
    }
    if (week.total > 0) wide += Tile(true) { WeekTile(state, week, phrases, it) }
    val tiles = small + wide
    if (tiles.isEmpty()) return

    Column(modifier.fillMaxWidth().padding(top = 18.dp), Arrangement.spacedBy(10.dp)) {
        var i = 0
        while (i < tiles.size) {
            val tile = tiles[i]
            val next = tiles.getOrNull(i + 1)
            if (tile.wide || next == null || next.wide) {
                tile.content(Modifier.fillMaxWidth())
                i++
            } else {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(10.dp)) {
                    tile.content(Modifier.weight(1f).fillMaxHeight())
                    next.content(Modifier.weight(1f).fillMaxHeight())
                }
                i += 2
            }
        }
    }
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

/** The white card every small widget sits on, or [ground] with [ink] for the lime and dark ones. */
@Composable
private fun TileSurface(
    modifier: Modifier,
    label: String,
    ground: Color = BubbleColors.Surface,
    edge: Boolean = true,
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(TILE_CORNER)
    Column(
        modifier
            .heightIn(min = TILE_MIN)
            .squashClickable(
                Modifier
                    .clip(shape)
                    .background(ground)
                    .then(if (edge) Modifier.border(1.dp, BubbleColors.Border, shape) else Modifier),
                label,
                onClick = onClick,
            ).padding(14.dp),
        Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
private fun Small(
    text: String,
    color: Color,
) = Text(
    text,
    color = color,
    fontSize = 12.sp,
    fontWeight = FontWeight.SemiBold,
    lineHeight = 1.3.em,
    maxLines = 2,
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

@Composable
private fun BirthdayTile(
    birthday: Birthday,
    modifier: Modifier,
    onCall: () -> Unit,
) {
    TileSurface(modifier, stringResource(R.string.call_person, birthday.name), onClick = onCall) {
        Avatar(birthday.name, birthday.photo, 40.dp, shape = peopleShape(birthday.key))
        Spacer(Modifier.weight(1f))
        Small(stringResource(R.string.widget_birthday), BubbleColors.TextSecondary)
        Big(
            birthday.turns?.let { stringResource(R.string.widget_turns, birthday.name.substringBefore(' '), it) }
                ?: birthday.name,
            BubbleColors.TextPrimary,
        )
    }
}

@Composable
private fun DriftTile(
    state: PhoneState,
    drift: Drift,
    modifier: Modifier,
    onCall: () -> Unit,
) {
    val name = state.savedName(drift.key).orEmpty()
    val photo = state.contact(drift.key)?.let { it.photoUri ?: it.thumbnailUri }
    val gone =
        if (drift.days < 14) {
            pluralStringResource(R.plurals.widget_days, drift.days, drift.days)
        } else {
            pluralStringResource(R.plurals.widget_weeks, drift.days / 7, drift.days / 7)
        }
    TileSurface(modifier, stringResource(R.string.call_person, name), onClick = onCall) {
        Avatar(name, photo, 40.dp, shape = peopleShape(drift.key))
        Spacer(Modifier.weight(1f))
        Big(stringResource(R.string.widget_drift, gone, name.substringBefore(' ')), BubbleColors.TextPrimary)
        Small(pluralStringResource(R.plurals.widget_usually, drift.usually, drift.usually), BubbleColors.TextSecondary)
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
    val ink = BubbleColors.OnLime
    TileSurface(modifier, stringResource(R.string.widget_minutes_open), ground = BubbleColors.Lime, edge = false, onClick = onOpen) {
        Small(
            if (daysLeft == 0) {
                stringResource(R.string.widget_pack_tonight, sim)
            } else {
                pluralStringResource(R.plurals.widget_pack_days, daysLeft, sim, daysLeft)
            },
            ink.copy(alpha = 0.75f),
        )
        Spacer(Modifier.weight(1f))
        Big(stringResource(R.string.widget_left, phrases.minutes(left)), ink, 24f)
        val share = if (total > 0) (left.toFloat() / total).coerceIn(0f, 1f) else 0f
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(ink.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                .clearAndSetSemantics {},
        ) {
            Box(Modifier.fillMaxWidth(share).height(8.dp).background(ink, RoundedCornerShape(4.dp)))
        }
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
    val tonight = phrases.dateOf(until) == phrases.dateOf(now)
    TileSurface(modifier, stringResource(R.string.widget_keep_open, name), onClick = onOpen) {
        Small(stringResource(R.string.widget_week_number), BubbleColors.TextSecondary)
        Spacer(Modifier.weight(1f))
        Big(name, BubbleColors.TextPrimary)
        Small(
            stringResource(if (tonight) R.string.widget_goes_tonight else R.string.widget_goes_tomorrow),
            BubbleColors.MissedText,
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
    val ground = BubbleColors.Ink
    val ink = BubbleColors.OnInk
    val most = week.minutes.max().coerceAtLeast(1)
    val busiest = week.days[week.minutes.indexOf(most)]
    val locale = LocalConfiguration.current.locales[0]
    val summary = stringResource(R.string.widget_week_busiest, busiest.dayOfWeek.getDisplayName(TextStyle.FULL, locale))
    Column(
        modifier
            .background(ground, RoundedCornerShape(TILE_CORNER))
            .padding(16.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        Small(stringResource(R.string.widget_week_title), ink.copy(alpha = 0.7f))
        Big(
            stringResource(
                R.string.widget_week_total,
                phrases.minutes(week.total),
                pluralStringResource(R.plurals.widget_people, week.people, week.people),
            ),
            ink,
            22f,
        )
        Row(
            Modifier.fillMaxWidth().height(BARS).semantics { contentDescription = summary },
            Arrangement.spacedBy(8.dp),
            Alignment.Bottom,
        ) {
            for (minutes in week.minutes) {
                val share = minutes.toFloat() / most
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(share.coerceAtLeast(0.06f))
                        .background(ink.copy(alpha = if (minutes == most) 1f else 0.45f), RoundedCornerShape(6.dp)),
                )
            }
        }
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, Arrangement.spacedBy(8.dp)) {
            for (day in week.days) {
                Text(
                    day.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                    Modifier.weight(1f),
                    color = ink.copy(alpha = 0.7f),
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
        if (parts.isNotEmpty()) Small(parts.joinToString("  ·  "), ink)
    }
}

private val TILE_CORNER = 26.dp
private val TILE_MIN = 136.dp
private val BARS = 52.dp

/** A week number that goes within this long gets a widget. */
private const val GOING_SOON_MS = 36 * 3_600_000L
