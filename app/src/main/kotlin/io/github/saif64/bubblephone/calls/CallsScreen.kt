package io.github.saif64.bubblephone.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.app.PhoneState
import io.github.saif64.bubblephone.app.Phrases
import io.github.saif64.bubblephone.call.pillWidth
import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.PastCall
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.Chip
import io.github.saif64.bubblephone.design.dashedPill
import io.github.saif64.bubblephone.design.heroFrom
import io.github.saif64.bubblephone.design.heroPick
import io.github.saif64.bubblephone.design.personHeroKey
import io.github.saif64.bubblephone.design.squashClickable

/** Screen 3: they sit left, you sit right, and a longer pill is a longer talk. */
@Composable
fun CallsScreen(
    state: PhoneState,
    padding: PaddingValues,
    top: @Composable () -> Unit,
    onPerson: (String) -> Unit,
    onLong: (PastCall) -> Unit = {},
) {
    val context = LocalContext.current
    val phrases = remember(context, state.zone) { Phrases(context, state.zone) }
    var filter by rememberSaveable { mutableStateOf(CallFilter.All) }
    val notes = remember(state.kept.notes) { state.kept.notes.associateBy { it.callAt } }
    val days =
        remember(state.calls, state.contacts, notes, filter) {
            val shown =
                when (filter) {
                    CallFilter.All -> state.calls
                    CallFilter.Missed -> state.calls.filter { it.kind == CallKind.Missed }
                    CallFilter.Strangers -> state.calls.filter { state.savedName(it.key) == null }
                    CallFilter.Notes -> state.calls.filter { it.at in notes }
                }
            callDays(shown, state.zone)
        }
    LazyColumn(Modifier.padding(horizontal = 16.dp), contentPadding = padding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "top") {
            top()
            val missedToday =
                days.firstOrNull { it.date == phrases.dateOf(state.now) }?.rows.orEmpty().count {
                    it.call.kind ==
                        CallKind.Missed
                }
            Row(
                Modifier.padding(top = 14.dp).horizontalScroll(rememberScrollState()),
                Arrangement.spacedBy(8.dp),
            ) {
                for (item in CallFilter.entries) {
                    Chip(
                        when (item) {
                            CallFilter.All -> {
                                stringResource(R.string.filter_all)
                            }

                            CallFilter.Missed -> {
                                stringResource(R.string.filter_missed)
                            }

                            CallFilter.Strangers -> {
                                stringResource(R.string.filter_strangers)
                            }

                            CallFilter.Notes -> {
                                stringResource(R.string.filter_notes)
                            }
                        },
                        item == filter,
                        { filter = item },
                        badge = missedToday.takeIf { item == CallFilter.Missed && it > 0 && filter == CallFilter.All },
                        spoken =
                            if (item == CallFilter.Missed && missedToday > 0 && filter == CallFilter.All) {
                                stringResource(R.string.filter_missed_count, missedToday)
                            } else {
                                null
                            },
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.SpaceBetween) {
                val side = Modifier.semantics { heading() }
                val look = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp)
                Text("← " + stringResource(R.string.calls_they).uppercase(), side, BubbleColors.TextSecondary, style = look)
                Text(stringResource(R.string.calls_you).uppercase() + " →", side, BubbleColors.TextSecondary, style = look)
            }
        }
        if (days.isEmpty() && state.loaded) {
            item {
                Text(
                    stringResource(if (filter == CallFilter.All) R.string.calls_empty else R.string.calls_empty_filter),
                    Modifier.padding(top = 24.dp),
                    color = BubbleColors.TextSecondary,
                )
            }
        }
        days.forEachIndexed { i, day ->
            item(key = "day ${day.date}") {
                Row(
                    Modifier
                        .animateItem()
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .semantics(mergeDescendants = true) { heading() },
                    Arrangement.SpaceBetween,
                    Alignment.Bottom,
                ) {
                    Text(
                        phrases.day(day.date, state.now),
                        color = BubbleColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    val count = day.rows.sumOf { it.times }
                    val talked = day.rows.sumOf { row -> row.calls.filter { it.talked }.sumOf { it.minutes } }
                    Text(
                        if (talked > 0) {
                            pluralStringResource(R.plurals.calls_day_total, count, count, phrases.minutes(talked))
                        } else {
                            pluralStringResource(R.plurals.calls_day_count, count, count)
                        },
                        color = BubbleColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                }
            }
            items(day.rows, key = { it.call.id }) { row ->
                // New calls slide in, and a filter change moves the rest smoothly rather than jumping.
                Box(Modifier.animateItem()) {
                    CallPillRow(state, row, phrases, notes[row.call.at]?.text.takeIf { filter == CallFilter.Notes }, onPerson, onLong)
                }
            }
        }
    }
}

@Composable
private fun CallPillRow(
    state: PhoneState,
    row: CallRow,
    phrases: Phrases,
    note: String?,
    onPerson: (String) -> Unit,
    onLong: (PastCall) -> Unit,
) {
    val call = row.call
    val mine = call.kind == CallKind.Outgoing
    val name = state.savedName(call.key) ?: call.number ?: stringResource(R.string.call_private_number)
    val what = whatHappened(row, phrases)
    val time = phrases.time(call.at)
    val described = stringResource(if (mine) R.string.calls_you_described else R.string.calls_they_described, name, what, time)
    val more = stringResource(R.string.menu_more, name)
    // Its picture flies into the person's page when this row is the one tapped.
    val hero = "calls/${call.at}"
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        Row(
            Modifier.clearAndSetSemantics {
                contentDescription = described
                if (call.number != null) {
                    onClick {
                        onPerson(call.key)
                        true
                    }
                    onLongClick(more) {
                        onLong(call)
                        true
                    }
                }
            },
            Arrangement.spacedBy(10.dp),
            Alignment.CenterVertically,
        ) {
            if (mine) Text(time, color = BubbleColors.TextSecondary, fontSize = 13.sp)
            val shape = RoundedCornerShape(26.dp)
            val drawn =
                when {
                    call.talked && mine -> {
                        Modifier.clip(shape).background(BubbleColors.Accent)
                    }

                    call.talked -> {
                        Modifier.clip(shape).background(BubbleColors.Surface).border(1.dp, BubbleColors.Border, shape)
                    }

                    else -> {
                        Modifier.clip(shape).dashedPill(if (call.kind == CallKind.Missed) BubbleColors.Missed else BubbleColors.NoAnswer)
                    }
                }
            Row(
                Modifier
                    .weight(1f, fill = false)
                    .heroPick(hero)
                    .squashClickable(drawn, onLongClick = { if (call.number != null) onLong(call) }) {
                        if (call.number != null) onPerson(call.key)
                    }.heightIn(min = 52.dp)
                    .widthIn(min = if (call.talked) pillWidth(call.minutes.toFloat()) else 150.dp)
                    .padding(start = 6.dp, end = 14.dp),
                Arrangement.spacedBy(10.dp),
                Alignment.CenterVertically,
            ) {
                // A photo gets a thin white ring, so it stands off the blue of your own calls.
                Avatar(
                    name,
                    state.contact(call.key)?.let { it.photoUri ?: it.thumbnailUri },
                    40.dp,
                    Modifier.heroFrom(personHeroKey(call.key), hero),
                    initialSize = 16.sp,
                    ring = Color.White,
                )
                Column {
                    Text(
                        name,
                        color = if (call.talked && mine) BubbleColors.OnAccent else BubbleColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 1.22.em,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val detail =
                        when {
                            call.kind == CallKind.Missed -> BubbleColors.MissedText
                            call.talked && mine -> BubbleColors.OnAccentSoft
                            else -> BubbleColors.TextSecondary
                        }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        // Which way it went, as on every phone. The row's description already says it in words.
                        Icon(painterResource(kindIcon(call.kind)), contentDescription = null, Modifier.size(12.dp), detail)
                        Text(
                            what,
                            color = detail,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 1.22.em,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (!mine) Text(time, color = BubbleColors.TextSecondary, fontSize = 13.sp)
        }
        if (note != null) {
            Text(note, Modifier.padding(horizontal = 12.dp, vertical = 4.dp), color = BubbleColors.TextPrimary, fontSize = 14.sp)
        }
    }
}

/** Dialled, received, missed, declined or blocked, as an arrow on a phone. */
fun kindIcon(kind: CallKind): Int =
    when (kind) {
        CallKind.Outgoing -> BubbleIcons.Outgoing
        CallKind.Incoming -> BubbleIcons.Incoming
        CallKind.Missed -> BubbleIcons.Missed
        CallKind.Declined -> BubbleIcons.EndCall
        CallKind.Blocked -> BubbleIcons.Block
    }

@Composable
fun whatHappened(
    row: CallRow,
    phrases: Phrases,
): String {
    val call: PastCall = row.call
    return when {
        call.talked -> phrases.minutes(call.minutes)
        call.kind == CallKind.Missed && row.times == 1 -> stringResource(R.string.missed)
        call.kind == CallKind.Missed && row.times == 2 -> stringResource(R.string.missed_twice)
        call.kind == CallKind.Missed -> stringResource(R.string.missed_times, row.times)
        call.kind == CallKind.Outgoing -> stringResource(R.string.no_answer)
        call.kind == CallKind.Blocked -> stringResource(R.string.blocked)
        else -> stringResource(R.string.declined)
    }
}
