package io.github.saif64.bubblephone.calls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.app.PhoneState
import io.github.saif64.bubblephone.app.Phrases
import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.PastCall
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.GlassColors
import io.github.saif64.bubblephone.design.PillButton
import io.github.saif64.bubblephone.design.RoundButton
import io.github.saif64.bubblephone.design.glass
import io.github.saif64.bubblephone.design.glassColors
import io.github.saif64.bubblephone.design.heroFrom
import io.github.saif64.bubblephone.design.heroPick
import io.github.saif64.bubblephone.design.personHeroKey
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.home.Waiting
import io.github.saif64.bubblephone.home.waiting
import java.time.LocalDate
import java.time.format.TextStyle

/**
 * Screen 3, "People, not calls" (approved 2026-12-18): a week strip with a heat fill, then the people who need you,
 * then who you talked to, one row each. A tap on a day shows that day. Everyone older stays one scroll away.
 */
@Composable
fun CallsScreen(
    state: PhoneState,
    padding: PaddingValues,
    top: @Composable () -> Unit,
    onPerson: (String) -> Unit,
    onLong: (PastCall) -> Unit = {},
    onCall: (String) -> Unit = {},
    onText: (String) -> Unit = {},
    onSave: (String) -> Unit = {},
    onBlock: (String) -> Unit = {},
    onSearch: () -> Unit = {},
    list: LazyListState = rememberLazyListState(),
) {
    val context = LocalContext.current
    val phrases = remember(context, state.zone) { Phrases(context, state.zone) }
    val g = glassColors
    val today = phrases.dateOf(state.now)
    var picked by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    // After midnight an old pick can fall off the strip: show today then.
    val day = LocalDate.ofEpochDay(picked).takeIf { it in today.minusDays(6)..today } ?: today
    val onToday = day == today
    val heat = remember(state.calls, today, state.zone) { weekHeat(state.calls, today, state.zone) }
    val needs = remember(state.calls, state.now, onToday) { if (onToday) waiting(state.calls, state.now) else emptyList() }
    val needKeys = remember(needs) { needs.map { it.key }.toSet() }
    val dayRows =
        remember(state.calls, day, needKeys, state.zone) {
            byPerson(state.calls.filter { it.day(state.zone) == day }).filter { it.call.number == null || it.call.key !in needKeys }
        }
    val earlier =
        remember(state.calls, needKeys, dayRows, onToday, today, state.zone) {
            if (!onToday) {
                emptyList<CallRow>() to emptyList<CallRow>()
            } else {
                val shown = needKeys + dayRows.map { it.call.key }
                val weekStart = today.minusDays(6)
                byPerson(state.calls.filter { it.day(state.zone) < today })
                    .filter { it.call.number == null || it.call.key !in shown }
                    .partition { it.call.day(state.zone) >= weekStart }
            }
        }
    val dayCalls = heat.firstOrNull { it.date == day }
    val summary =
        if (dayCalls != null && dayCalls.calls > 0) {
            val count = pluralStringResource(R.plurals.calls_day_count, dayCalls.calls, dayCalls.calls)
            val missed = pluralStringResource(R.plurals.calls_missed_count, dayCalls.missed, dayCalls.missed)
            listOfNotNull(
                count,
                phrases.minutes(dayCalls.minutes).takeIf { dayCalls.minutes > 0 },
                missed.takeIf { dayCalls.missed > 0 },
            ).joinToString(" · ")
        } else {
            null
        }
    val title = phrases.day(day, state.now)
    // Once the week strip scrolls away, a slim bar keeps it, the day and search at the top (approved 2026-12-18).
    var stripBottom by remember { mutableFloatStateOf(0f) }
    val pinned by remember {
        derivedStateOf { list.firstVisibleItemIndex > 0 || (stripBottom > 0f && list.firstVisibleItemScrollOffset > stripBottom) }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.padding(horizontal = 16.dp), list, padding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item(key = "top") {
                Column {
                    top()
                    WeekStrip(
                        heat,
                        day,
                        g,
                        Modifier
                            .padding(top = 14.dp)
                            .onPlaced { stripBottom = it.boundsInParent().bottom },
                    ) { picked = it.toEpochDay() }
                    Text(title, Modifier.padding(top = 18.dp).semantics { heading() }, color = g.text, style = BubbleType.headline(28f))
                    if (summary != null) Text(summary, Modifier.padding(top = 4.dp), color = g.soft, fontSize = 14.sp)
                }
            }
            if (needs.isNotEmpty()) {
                item(key = "needs") {
                    Section(
                        stringResource(R.string.calls_needs_you),
                        pluralStringResource(R.plurals.calls_people, needs.size, needs.size),
                        g,
                    )
                }
                items(needs, key = { "need ${it.key}" }) { need ->
                    Box(Modifier.animateItem()) {
                        NeedsCard(state, need, phrases, today, g, onPerson, onLong, onCall, onText, onSave, onBlock)
                    }
                }
            }
            if (dayRows.isNotEmpty()) {
                item(key = "talked") {
                    val talked = dayRows.sumOf { row -> row.calls.filter { it.talked }.sumOf { it.minutes } }
                    Section(
                        if (onToday) {
                            stringResource(
                                R.string.calls_talked_today,
                            )
                        } else {
                            stringResource(R.string.calls_on, phrases.fullDay(day))
                        },
                        phrases.minutes(talked).takeIf { talked > 0 },
                        g,
                    )
                }
                item(key = "talked rows") {
                    Panel(g, Modifier.animateItem()) {
                        dayRows.forEachIndexed { i, row ->
                            if (i > 0) HorizontalDivider(Modifier.padding(start = 70.dp), 1.dp, g.track)
                            PersonRow(state, row, phrases, today, phrases.time(row.call.at), g, onPerson, onLong)
                        }
                    }
                }
            }
            if (needs.isEmpty() && dayRows.isEmpty() && state.loaded) {
                item(key = "empty") {
                    Text(
                        stringResource(if (onToday) R.string.calls_quiet_today else R.string.calls_quiet_day),
                        Modifier.padding(top = 8.dp),
                        color = g.soft,
                        fontSize = 15.sp,
                    )
                }
            }
            for ((title, rows) in listOf(R.string.calls_earlier to earlier.first, R.string.calls_before to earlier.second)) {
                if (rows.isEmpty()) continue
                item(key = "title $title") { Section(stringResource(title), null, g) }
                // One row per person, so a long history stays a short list. Their page has every call.
                items(rows, key = { "row $title ${it.call.id}" }) { row ->
                    Box(Modifier.animateItem()) {
                        Panel(g) {
                            PersonRow(
                                state,
                                row,
                                phrases,
                                today,
                                phrases.shortDay(row.call.day(state.zone), state.now),
                                g,
                                onPerson,
                                onLong,
                            )
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            pinned,
            Modifier.align(Alignment.TopCenter),
            enter = fadeIn(tween(FADE_MS)) + slideInVertically(tween(MOVE_MS, easing = Emphasized)) { -it / 2 },
            exit = fadeOut(tween(FADE_MS)) + slideOutVertically(tween(MOVE_MS, easing = Emphasized)) { -it / 2 },
        ) {
            PinnedDay(title, summary, heat, day, g, onSearch) { picked = it.toEpochDay() }
        }
    }
}

/** The bar the top of Calls collapses into: the day and its calls, search, and the week strip, smaller. */
@Composable
private fun PinnedDay(
    title: String,
    summary: String?,
    heat: List<DayHeat>,
    day: LocalDate,
    g: GlassColors,
    onSearch: () -> Unit,
    onPick: (LocalDate) -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier
            .padding(horizontal = 12.dp)
            .padding(top = 4.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(g.ground.copy(alpha = BAR_ALPHA))
            .border(1.dp, g.edge, shape)
            .padding(12.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = g.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (summary != null) Text(summary, color = g.soft, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            RoundButton(BubbleIcons.Search, stringResource(R.string.search_hint), onSearch, g.button, g.text, size = 44.dp)
        }
        WeekStrip(heat, day, g, Modifier.padding(top = 10.dp), compact = true, onPick = onPick)
    }
}

private const val BAR_ALPHA = 0.94f
private const val MOVE_MS = 320
private const val FADE_MS = 180
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Seven days, today last. Fuller days fill higher, and the chosen day is solid. */
@Composable
private fun WeekStrip(
    heat: List<DayHeat>,
    chosen: LocalDate,
    g: GlassColors,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onPick: (LocalDate) -> Unit,
) {
    val most = heat.maxOfOrNull { it.calls }?.coerceAtLeast(1) ?: 1
    val locale = LocalConfiguration.current.locales[0]
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        for (cell in heat) {
            val selected = cell.date == chosen
            val shape = RoundedCornerShape(if (compact) 16.dp else 20.dp)
            val weekday = cell.date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
            val spoken = pluralStringResource(R.plurals.calls_strip_day, cell.calls, weekday, cell.calls)
            Box(
                Modifier
                    .weight(1f)
                    .height(if (compact) 58.dp else 78.dp)
                    .clip(shape)
                    .then(if (selected) Modifier.background(g.accent) else Modifier.glass(g, shape))
                    .selectable(selected, role = Role.Tab) { onPick(cell.date) }
                    .semantics { contentDescription = spoken },
                Alignment.BottomCenter,
            ) {
                if (!selected && cell.calls > 0) {
                    val fill = (cell.calls.toFloat() / most).coerceIn(0.12f, 1f)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(
                                fill,
                            ).clearAndSetSemantics {}
                            .background(g.accent.copy(alpha = if (g.light) 0.16f else 0.24f)),
                    )
                }
                Column(
                    Modifier.fillMaxSize().clearAndSetSemantics {}.padding(vertical = if (compact) 6.dp else 10.dp),
                    Arrangement.SpaceBetween,
                    Alignment.CenterHorizontally,
                ) {
                    Text(
                        cell.date.dayOfWeek
                            .getDisplayName(TextStyle.SHORT, locale)
                            .take(3),
                        color = if (selected) g.onAccent else g.soft,
                        fontSize = if (compact) 11.sp else 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    Text(
                        "${cell.date.dayOfMonth}",
                        color = if (selected) g.onAccent else g.text,
                        style = BubbleType.headline(if (compact) 16f else 20f),
                    )
                    // A red dot for a day with a missed call.
                    Box(Modifier.size(6.dp).clip(CircleShape).background(if (cell.missed > 0) g.missed else Color.Transparent))
                }
            }
        }
    }
}

@Composable
private fun Section(
    title: String,
    side: String?,
    g: GlassColors,
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp).semantics(mergeDescendants = true) { heading() },
        Arrangement.SpaceBetween,
        Alignment.Bottom,
    ) {
        Text(title, color = g.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        if (side != null) Text(side, color = g.soft, fontSize = 13.sp)
    }
}

@Composable
internal fun Panel(
    g: GlassColors,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .glass(g, shape)
            .padding(vertical = 4.dp),
    ) { content() }
}

/** Someone who rang and hasn't heard back: what happened, their week, and the next step in one tap. */
@Composable
private fun NeedsCard(
    state: PhoneState,
    need: Waiting,
    phrases: Phrases,
    today: LocalDate,
    g: GlassColors,
    onPerson: (String) -> Unit,
    onLong: (PastCall) -> Unit,
    onCall: (String) -> Unit,
    onText: (String) -> Unit,
    onSave: (String) -> Unit,
    onBlock: (String) -> Unit,
) {
    val call = need.missed.first()
    val saved = state.savedName(need.key)
    val name = saved ?: need.number
    val shape = RoundedCornerShape(28.dp)
    val hero = "needs/${call.at}"
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .glass(g, shape)
            .padding(16.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().heroPick(hero).squashClickable(
                Modifier,
                onClickLabel = stringResource(R.string.home_open_person, name),
                onLongClick = { onLong(call) },
                onLongClickLabel = stringResource(R.string.menu_more, name),
            ) { onPerson(need.key) },
            Arrangement.spacedBy(14.dp),
            Alignment.CenterVertically,
        ) {
            Avatar(
                name,
                state.contact(need.key)?.let { it.photoUri ?: it.thumbnailUri },
                60.dp,
                Modifier.heroFrom(personHeroKey(need.key), hero),
            )
            Column(Modifier.weight(1f)) {
                Text(name, color = g.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val what =
                    if (saved == null) {
                        stringResource(R.string.calls_stranger_rang, phrases.time(call.at))
                    } else {
                        phrases.missedAt(need)
                    }
                Text(what, color = g.missedText, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 2)
            }
        }
        val dots = remember(state.calls, need.key, today) { historyDots(state.callsWith(need.key), today, state.zone) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Dots(dots, g)
            Text(stringResource(R.string.calls_last_days), color = g.soft, fontSize = 12.sp)
        }
        val note =
            remember(state.kept, need.key) {
                state.kept.nextTimes
                    .firstOrNull { it.person == need.key && !it.done }
                    ?.text
                    ?: state.kept.notes
                        .filter { it.person == need.key && it.text.isNotBlank() }
                        .maxByOrNull { it.callAt }
                        ?.text
            }
        if (note != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(g.track)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                Arrangement.spacedBy(8.dp),
                Alignment.CenterVertically,
            ) {
                Icon(painterResource(BubbleIcons.Note), contentDescription = null, Modifier.size(16.dp), g.accent)
                Text(note, color = g.text, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            val button = Modifier.weight(1f)
            val number = need.number
            if (saved == null) {
                PillButton(stringResource(R.string.menu_call), {
                    onCall(number)
                }, g.accent, g.onAccent, button, BubbleIcons.Call, 46.dp, 14.sp, side = 12.dp)
                PillButton(
                    stringResource(R.string.save),
                    { onSave(number) },
                    g.button,
                    g.text,
                    button,
                    BubbleIcons.AddPerson,
                    46.dp,
                    14.sp,
                    g.edge,
                    12.dp,
                )
                RoundButton(
                    BubbleIcons.Block,
                    stringResource(R.string.after_block),
                    { onBlock(number) },
                    g.button,
                    g.missedText,
                    size = 46.dp,
                )
            } else {
                PillButton(stringResource(R.string.menu_call), {
                    onCall(number)
                }, g.accent, g.onAccent, button, BubbleIcons.Call, 46.dp, 14.sp, side = 12.dp)
                PillButton(
                    stringResource(R.string.call_text),
                    { onText(number) },
                    g.button,
                    g.text,
                    button,
                    BubbleIcons.Text,
                    46.dp,
                    14.sp,
                    g.edge,
                    12.dp,
                )
                RoundButton(
                    BubbleIcons.Later,
                    stringResource(R.string.call_later_short),
                    { onLong(call) },
                    g.button,
                    g.text,
                    size = 46.dp,
                )
            }
        }
    }
}

/** A week with one person: red for missed, grey when they rang, a blue square when you did. */
@Composable
private fun Dots(
    dots: List<Dot>,
    g: GlassColors,
    size: Dp = 9.dp,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        for (dot in dots) {
            val shape = if (dot == Dot.Outgoing) RoundedCornerShape(2.dp) else CircleShape
            val colour =
                when (dot) {
                    Dot.Missed -> g.missed
                    Dot.Incoming -> g.soft
                    Dot.Outgoing -> g.accent
                    Dot.None -> g.track
                }
            Spacer(Modifier.size(size).clip(shape).background(colour))
        }
    }
}

/** One person on a day: who, what happened, and when. */
@Composable
internal fun PersonRow(
    state: PhoneState,
    row: CallRow,
    phrases: Phrases,
    today: LocalDate,
    side: String,
    g: GlassColors,
    onPerson: (String) -> Unit,
    onLong: (PastCall) -> Unit,
) {
    val call = row.call
    val name = state.savedName(call.key) ?: call.number ?: stringResource(R.string.call_private_number)
    // A row holds the whole day with that person: count only the latest run, so "Missed twice" means twice in a row.
    val what = whatHappened(if (call.talked) row else CallRow(row.calls.takeWhile { it.kind == call.kind && !it.talked }), phrases)
    val mine = call.kind == CallKind.Outgoing
    val line =
        when {
            call.talked && mine -> stringResource(R.string.calls_you_called, what)
            call.talked -> stringResource(R.string.calls_they_called, what)
            else -> what
        }
    val described = stringResource(if (mine) R.string.calls_you_described else R.string.calls_they_described, name, what, side)
    val more = stringResource(R.string.menu_more, name)
    val hero = "calls/${call.at}"
    Row(
        Modifier
            .fillMaxWidth()
            .heroPick(hero)
            .squashClickable(Modifier, onLongClick = { if (call.number != null) onLong(call) }) {
                if (call.number != null) onPerson(call.key)
            }.clearAndSetSemantics {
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
            }.heightIn(min = 64.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Avatar(
            name,
            state.contact(call.key)?.let { it.photoUri ?: it.thumbnailUri },
            44.dp,
            Modifier.heroFrom(personHeroKey(call.key), hero),
            initialSize = 17.sp,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, color = g.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                val ink = if (call.kind == CallKind.Missed) g.missedText else g.soft
                Icon(painterResource(kindIcon(call.kind)), contentDescription = null, Modifier.size(12.dp), ink)
                Text(line, color = ink, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(side, color = g.soft, fontSize = 13.sp, maxLines = 1)
            if (call.number != null) {
                val dots = remember(state.calls, call.key, today) { historyDots(state.callsWith(call.key), today, state.zone) }
                Dots(dots, g, 6.dp)
            }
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
