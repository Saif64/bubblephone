package io.github.saif64.bubblephone.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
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
import io.github.saif64.bubblephone.design.squashClickable

/** Screen 3: they sit left, you sit right, and a longer pill is a longer talk. */
@Composable
fun CallsScreen(
    state: PhoneState,
    padding: PaddingValues,
    top: @Composable () -> Unit,
    onPerson: (String) -> Unit,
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
                Arrangement.spacedBy(7.dp),
            ) {
                for (item in CallFilter.entries) {
                    Chip(
                        when (item) {
                            CallFilter.All -> {
                                stringResource(R.string.filter_all)
                            }

                            CallFilter.Missed -> {
                                if (missedToday > 0 && filter == CallFilter.All) {
                                    stringResource(R.string.filter_missed_count, missedToday)
                                } else {
                                    stringResource(R.string.filter_missed)
                                }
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
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.SpaceBetween) {
                Text(stringResource(R.string.calls_they), color = BubbleColors.TextSecondary, fontSize = 13.sp)
                Text(stringResource(R.string.calls_you), color = BubbleColors.TextSecondary, fontSize = 13.sp)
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
                Text(
                    phrases.day(day.date, state.now),
                    Modifier.padding(top = if (i == 0) 0.dp else 7.dp, bottom = 1.dp).semantics { heading() },
                    color = BubbleColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            items(day.rows, key = { it.call.id }) { row ->
                CallPillRow(state, row, phrases, notes[row.call.at]?.text.takeIf { filter == CallFilter.Notes }, onPerson)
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
) {
    val call = row.call
    val mine = call.kind == CallKind.Outgoing
    val name = state.savedName(call.key) ?: call.number ?: stringResource(R.string.call_private_number)
    val what = whatHappened(row, phrases)
    val time = phrases.time(call.at)
    val described = stringResource(if (mine) R.string.calls_you_described else R.string.calls_they_described, name, what, time)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        Row(
            Modifier.clearAndSetSemantics {
                contentDescription = described
                if (call.number != null) {
                    onClick {
                        onPerson(call.key)
                        true
                    }
                }
            },
            Arrangement.spacedBy(10.dp),
            Alignment.CenterVertically,
        ) {
            if (mine) Text(time, color = BubbleColors.TextSecondary, fontSize = 13.sp)
            val shape = RoundedCornerShape(27.dp)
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
                    .squashClickable(drawn) { if (call.number != null) onPerson(call.key) }
                    .heightIn(min = 54.dp)
                    .widthIn(min = if (call.talked) pillWidth(call.minutes.toFloat()) else 0.dp)
                    .padding(start = 8.dp, end = 20.dp),
                Arrangement.spacedBy(9.dp),
                Alignment.CenterVertically,
            ) {
                Avatar(name, state.contact(call.key)?.let { it.photoUri ?: it.thumbnailUri }, 38.dp, initialSize = 16.sp)
                Column {
                    Text(
                        name,
                        color = if (call.talked && mine) BubbleColors.OnAccent else BubbleColors.TextPrimary,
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
                        Icon(painterResource(kindIcon(call.kind)), contentDescription = null, Modifier.size(13.dp), detail)
                        Text(
                            what,
                            color = detail,
                            fontSize = 13.sp,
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
