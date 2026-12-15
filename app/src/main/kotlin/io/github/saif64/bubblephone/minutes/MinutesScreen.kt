package io.github.saif64.bubblephone.minutes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.app.PhoneState
import io.github.saif64.bubblephone.app.Phrases
import io.github.saif64.bubblephone.call.Ask
import io.github.saif64.bubblephone.call.SimLabel
import io.github.saif64.bubblephone.data.Pack
import io.github.saif64.bubblephone.design.BackButton
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.Chip
import io.github.saif64.bubblephone.design.GroupTitle
import io.github.saif64.bubblephone.design.Headline
import io.github.saif64.bubblephone.design.PillButton
import io.github.saif64.bubblephone.design.avatarColor
import io.github.saif64.bubblephone.design.dashedPill
import io.github.saif64.bubblephone.design.readableOn
import io.github.saif64.bubblephone.phone.Sim
import java.time.LocalDate

/** Screen 17: what is left in each pack, and where it went. */
@Composable
fun MinutesScreen(
    state: PhoneState,
    top: Dp,
    bottom: Dp,
    onBack: () -> Unit,
    onSave: (Pack) -> Unit,
    onDelete: (Pack) -> Unit,
) {
    val context = LocalContext.current
    val phrases = remember(context, state.zone) { Phrases(context, state.zone) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val packs = state.kept.packs.associateBy { it.simId }
    val (with, without) = state.sims.partition { it.handle.id in packs }
    Column(
        Modifier
            .fillMaxSize()
            .background(BubbleColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = top, bottom = bottom),
    ) {
        BackButton(stringResource(R.string.back), onBack)
        if (with.isEmpty()) {
            Headline(
                AnnotatedString(stringResource(R.string.minutes_none)),
                52f,
                Modifier.padding(top = 12.dp).semantics { heading() },
                line = 0.98f,
            )
            Text(
                stringResource(R.string.minutes_none_body),
                Modifier.padding(top = 14.dp, bottom = 4.dp),
                color = BubbleColors.TextSecondary,
            )
        }
        for (sim in with) PackPart(state, sim, packs.getValue(sim.handle.id), phrases) { editing = sim.handle.id }
        for (sim in without) {
            val used = remember(state) { monthUse(sim.handle.id, state.calls, state.now, state.zone) }
            NoPack(sim, stringResource(R.string.minutes_no_pack, pluralStringResource(R.plurals.minutes_long, used, used))) {
                editing =
                    sim.handle.id
            }
        }
        Text(
            stringResource(R.string.minutes_footnote),
            Modifier.padding(horizontal = 2.dp, vertical = 12.dp),
            color = BubbleColors.TextSecondary,
            fontSize = 13.sp,
            lineHeight = 1.45.em,
        )
    }
    editing?.let { simId ->
        PackDialog(
            packs[simId],
            onDismiss = { editing = null },
            onDelete = {
                packs[simId]?.let(onDelete)
                editing = null
            },
        ) { minutes, days ->
            onSave(Pack(simId, minutes, state.now, phrases.dateOf(state.now).plusDays(days.toLong()).toEpochDay()))
            editing = null
        }
    }
}

@Composable
private fun PackPart(
    state: PhoneState,
    sim: Sim,
    pack: Pack,
    phrases: Phrases,
    onEdit: () -> Unit,
) {
    val use = remember(state, pack) { packUse(pack, state.calls, state.now, state.zone) }
    val left = pluralStringResource(R.plurals.minutes_long, use.left, use.left)
    Headline(
        AnnotatedString(
            when {
                use.daysLeft < 0 -> stringResource(R.string.minutes_ended)
                use.left == 0 -> stringResource(R.string.minutes_used_up)
                use.daysLeft == 0 -> stringResource(R.string.minutes_left_today, left)
                else -> stringResource(R.string.minutes_left, left, span(use.daysLeft))
            },
        ),
        52f,
        Modifier.padding(top = 12.dp, bottom = 18.dp).semantics { heading() },
        line = 0.98f,
    )
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        SimLabel(sim, BubbleColors.TextPrimary)
        Text(
            stringResource(R.string.minutes_pack, pack.minutes, phrases.dayAndMonth(LocalDate.ofEpochDay(pack.endsOn))),
            color = BubbleColors.TextSecondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
    val described = stringResource(R.string.minutes_described, use.used, pack.minutes)
    val change = stringResource(R.string.minutes_change)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(84.dp)
            .background(BubbleColors.Surface, RoundedCornerShape(42.dp))
            .clip(RoundedCornerShape(42.dp))
            .clickable(onClick = onEdit)
            .dashedPill(BubbleColors.NoAnswer)
            .clearAndSetSemantics {
                contentDescription = described
                onClick(change) {
                    onEdit()
                    true
                }
            },
    ) {
        if (use.used > 0) {
            val share = (use.used.toFloat() / pack.minutes).coerceAtMost(1f)
            Box(
                Modifier
                    .width(maxOf(maxWidth * share, 84.dp))
                    .height(84.dp)
                    .background(BubbleColors.Accent, RoundedCornerShape(42.dp))
                    .padding(start = 26.dp, end = 12.dp),
                Alignment.CenterStart,
            ) {
                Text(
                    if (share > 0.45f) stringResource(R.string.minutes_used, use.used) else "${use.used}",
                    color = BubbleColors.OnAccent,
                    style = BubbleType.headline(34f, 1f).copy(letterSpacing = 0.em),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                )
            }
        }
    }
    if (use.daysLeft > 0 && use.left > 0 && use.used > 0) {
        // Rounded: it is a guess from the days so far.
        val spare = use.spare / 10 * 10
        Text(
            if (spare >= 10) stringResource(R.string.minutes_spare, spare) else stringResource(R.string.minutes_short_of),
            Modifier.padding(start = 2.dp, end = 2.dp, top = 10.dp),
            color = BubbleColors.TextSecondary,
            fontSize = 14.sp,
            lineHeight = 1.45.em,
        )
    }
    if (use.people.isNotEmpty()) {
        Spacer(Modifier.height(7.dp))
        GroupTitle(stringResource(R.string.minutes_where))
        val shown = use.people.take(3)
        val others = use.people.drop(3)
        val most = shown.first().second
        Column(Modifier.padding(top = 2.dp), Arrangement.spacedBy(8.dp)) {
            for ((key, minutes) in shown) {
                val name = state.savedName(key) ?: state.callsWith(key).firstOrNull()?.number ?: key
                Went(name, minutes, most, avatarColor(name), readableOn(avatarColor(name)))
            }
            if (others.isNotEmpty()) {
                val count = others.size
                val minutes = others.sumOf { it.second }
                Went(
                    pluralStringResource(R.plurals.minutes_others, count, count),
                    minutes,
                    most,
                    BubbleColors.Border,
                    BubbleColors.TextPrimary,
                )
            }
        }
    }
    // The bar opens the same thing, but an ended pack should say what to do next.
    if (use.daysLeft < 0) {
        PillButton(
            stringResource(R.string.minutes_add),
            onEdit,
            BubbleColors.Accent,
            BubbleColors.OnAccent,
            Modifier.padding(top = 16.dp),
        )
    }
}

@Composable
private fun Went(
    name: String,
    minutes: Int,
    most: Int,
    ground: Color,
    ink: Color,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .weight(1f, fill = false)
                .width(92.dp + 161.dp * (minutes.toFloat() / most).coerceAtMost(1f))
                .heightIn(min = 42.dp)
                .background(ground, RoundedCornerShape(21.dp))
                .padding(horizontal = 16.dp),
            Alignment.CenterStart,
        ) {
            Text(name, color = ink, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(stringResource(R.string.minutes_short, minutes), color = BubbleColors.TextSecondary, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
private fun NoPack(
    sim: Sim,
    body: String,
    onAdd: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .padding(top = 24.dp)
            .fillMaxWidth()
            .background(BubbleColors.Surface, shape)
            .border(1.dp, BubbleColors.Border, shape)
            .heightIn(min = 62.dp)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            SimLabel(sim, BubbleColors.TextPrimary)
            Text(body, Modifier.padding(top = 2.dp), color = BubbleColors.TextSecondary, fontSize = 13.sp)
        }
        PillButton(stringResource(R.string.minutes_add), onAdd, Color.Transparent, BubbleColors.Link, height = 48.dp, side = 8.dp)
    }
}

/** "a week", "3 days". */
@Composable
private fun span(days: Int): String =
    when (days) {
        1 -> stringResource(R.string.span_day)
        7 -> stringResource(R.string.span_week)
        14 -> stringResource(R.string.span_two_weeks)
        else -> pluralStringResource(R.plurals.span_days, days, days)
    }

@Composable
private fun PackDialog(
    pack: Pack?,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (minutes: Int, days: Int) -> Unit,
) {
    var minutes by rememberSaveable { mutableStateOf(pack?.minutes?.toString().orEmpty()) }
    var days by rememberSaveable { mutableIntStateOf(7) }
    val count = minutes.toIntOrNull()?.takeIf { it > 0 }
    Ask(stringResource(R.string.pack_title), onDismiss) {
        val field = RoundedCornerShape(16.dp)
        Box(Modifier.fillMaxWidth().background(BubbleColors.Background, field).padding(horizontal = 14.dp, vertical = 12.dp)) {
            if (minutes.isEmpty()) Text(stringResource(R.string.pack_hint), color = BubbleColors.TextSecondary, fontSize = 16.sp)
            BasicTextField(
                minutes,
                { typed -> minutes = typed.filter(Char::isDigit).take(5) },
                Modifier.fillMaxWidth(),
                textStyle = BubbleType.Default.copy(color = BubbleColors.TextPrimary, fontSize = 16.sp),
                cursorBrush = SolidColor(BubbleColors.Link),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        Text(stringResource(R.string.pack_lasts), color = BubbleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (choice in listOf(1, 3, 7, 15, 30)) {
                Chip(pluralStringResource(R.plurals.span_days, choice, choice), choice == days, { days = choice })
            }
        }
        Text(stringResource(R.string.pack_note), color = BubbleColors.TextSecondary, fontSize = 13.sp)
        PillButton(
            stringResource(R.string.save),
            { if (count != null) onSave(count, days) },
            BubbleColors.Accent,
            BubbleColors.OnAccent,
            Modifier.fillMaxWidth(),
        )
        if (pack != null) {
            PillButton(stringResource(R.string.pack_remove), onDelete, Color.Transparent, BubbleColors.MissedText, Modifier.fillMaxWidth())
        }
    }
}
