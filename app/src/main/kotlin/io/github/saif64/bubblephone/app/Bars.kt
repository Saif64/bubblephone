package io.github.saif64.bubblephone.app

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.LocalPalette
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.phone.Sim
import kotlin.math.abs
import kotlin.math.roundToInt

enum class Tab(
    val label: Int,
    @param:DrawableRes val icon: Int,
) {
    Home(R.string.tab_home, BubbleIcons.Home),
    Calls(R.string.tab_calls, BubbleIcons.Calls),
    People(R.string.tab_people, BubbleIcons.People),
}

/** Search, then the SIM icon. Swiping or tapping the icon goes Both, then each SIM, and narrows every tab. */
@Composable
fun TopBar(
    sims: List<Sim>,
    sim: Sim?,
    onSearch: () -> Unit,
    onNextSim: (Int) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        val shape = RoundedCornerShape(25.dp)
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 50.dp)
                .clip(shape)
                .background(BubbleColors.Surface)
                .border(1.dp, BubbleColors.Border, shape)
                .clickable(role = Role.Button, onClick = onSearch)
                .padding(horizontal = 17.dp),
            Arrangement.spacedBy(10.dp),
            Alignment.CenterVertically,
        ) {
            Icon(painterResource(BubbleIcons.Search), contentDescription = null, Modifier.size(19.dp), BubbleColors.TextSecondary)
            Text(stringResource(R.string.search_hint), color = BubbleColors.TextSecondary, maxLines = 1)
        }
        if (sims.size > 1) {
            SimIcon(sims, sim, onNextSim)
            Dots(count = sims.size + 1, at = if (sim == null) 0 else sims.indexOf(sim) + 1)
        }
    }
}

@Composable
private fun SimIcon(
    sims: List<Sim>,
    sim: Sim?,
    onNextSim: (Int) -> Unit,
) {
    val first = BubbleColors.FirstSim
    val second = BubbleColors.SecondSim
    val label = sim?.label ?: stringResource(R.string.sim_both)
    val described = stringResource(R.string.sim_showing, label)
    Box(
        Modifier
            .size(50.dp)
            .pointerInput(sims) {
                var pulled = 0f
                detectVerticalDragGestures(
                    onDragStart = { pulled = 0f },
                    onDragEnd = { if (abs(pulled) > 12.dp.toPx()) onNextSim(if (pulled < 0) 1 else -1) },
                ) { change, by ->
                    change.consume()
                    pulled += by
                }
            }.clip(CircleShape)
            .clickable { onNextSim(1) }
            .clearAndSetSemantics {
                contentDescription = described
                role = Role.Button
                onClick {
                    onNextSim(1)
                    true
                }
            }.drawBehind {
                // The right half is the first SIM and the left the second, or the whole ring is the one shown.
                val right = if (sim == null || sim.index == 0) first else second
                val left = if (sim == null || sim.index != 0) second else first
                drawArc(right, -90f, 180f, useCenter = true)
                drawArc(left, 90f, 180f, useCenter = true)
            },
        Alignment.Center,
    ) {
        Box(Modifier.size(41.dp).background(BubbleColors.Surface, CircleShape), Alignment.Center) {
            Text(
                if (sim == null) label else label.take(1).uppercase(),
                color = BubbleColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun Dots(
    count: Int,
    at: Int,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) { i ->
            val here = i == at
            Box(
                Modifier
                    .size(4.dp, if (here) 9.dp else 4.dp)
                    .background(
                        if (here) BubbleColors.TextPrimary else BubbleColors.TextSecondary.copy(alpha = 0.55f),
                        RoundedCornerShape(2.dp),
                    ),
            )
        }
    }
}

/**
 * Home, Calls and People as words, with the one shown big. They grow and shrink with the swipe, so [position] is
 * the pager's page plus how far it has moved towards the next.
 */
@Composable
fun TabWords(
    position: Float,
    waiting: Int,
    onTab: (Tab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = remember { BubbleType.headline(WORD_BIG) }
    val ink = BubbleColors.TextPrimary
    val faded = BubbleColors.TextSecondary.copy(alpha = 0.78f).compositeOver(BubbleColors.Background)
    val bar = BubbleColors.TextSecondary.copy(alpha = 0.35f).compositeOver(BubbleColors.Background)
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp).selectableGroup(),
            Arrangement.spacedBy(18.dp),
        ) {
            for (tab in Tab.entries) {
                val far = abs(position - tab.ordinal).coerceIn(0f, 1f)
                Box(
                    Modifier
                        .alignByBaseline()
                        .selectable(far < 0.5f, role = Role.Tab) { onTab(tab) },
                ) {
                    Text(
                        stringResource(tab.label),
                        style =
                            style.copy(
                                fontSize = mix(WORD_BIG, WORD_SMALL, far).sp,
                                letterSpacing = mix(-1.2f, 0f, far).sp,
                                lineHeight = 1.1.em,
                                color = lerp(ink, faded, far),
                            ),
                        maxLines = 1,
                    )
                    if (tab == Tab.Calls && waiting > 0) {
                        val spoken = pluralStringResource(R.plurals.tab_waiting, waiting, waiting)
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 12.dp, y = 2.dp)
                                .size(20.dp)
                                .background(BubbleColors.SecondSim, CircleShape)
                                .clearAndSetSemantics { contentDescription = spoken },
                            Alignment.Center,
                        ) {
                            Text(
                                if (waiting > MOST_SHOWN) "$MOST_SHOWN+" else "$waiting",
                                color = BubbleColors.OnLime,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 1.em,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
        Row(Modifier.padding(start = 20.dp, bottom = 6.dp).clearAndSetSemantics {}, Arrangement.spacedBy(4.dp)) {
            for (tab in Tab.entries) {
                val far = abs(position - tab.ordinal).coerceIn(0f, 1f)
                Box(Modifier.size(mix(28f, 10f, far).dp, 4.dp).background(lerp(ink, bar, far), RoundedCornerShape(2.dp)))
            }
        }
    }
}

/** "Swipe sideways for Home or People", until the first swipe. */
@Composable
fun SwipeHint(
    tab: Tab,
    modifier: Modifier = Modifier,
) {
    val (first, second) = Tab.entries.filter { it != tab }
    Text(
        stringResource(R.string.tabs_swipe, stringResource(first.label), stringResource(second.label)),
        modifier,
        color = BubbleColors.TextSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
    )
}

/** The big rounded square that opens the keypad, at the bottom right. */
@Composable
fun KeypadButton(
    onKeypad: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(28.dp)
    // Lime on ink by day. By night the ink is lime, so the icon is dark.
    val icon = if (LocalPalette.current.light) BubbleColors.Lime else BubbleColors.OnInk
    Box(
        modifier.squashClickable(
            Modifier
                .size(76.dp)
                .dropShadow(shape, Shadow(radius = 12.dp, color = Color.Black, offset = DpOffset(0.dp, 6.dp), alpha = 0.24f))
                .clip(shape)
                .background(BubbleColors.Ink),
            onClick = onKeypad,
        ),
        Alignment.Center,
    ) {
        Icon(painterResource(BubbleIcons.Keypad), stringResource(R.string.call_keypad), Modifier.size(28.dp), icon)
    }
}

/**
 * The three tabs: the words at the top, [content] under them with room to scroll the last row above the keypad
 * button, and the button floating on its own at the bottom right.
 */
@Composable
fun TabsFrame(
    position: Float,
    waiting: Int,
    top: Dp,
    bottom: Dp,
    hint: Boolean,
    onTab: (Tab) -> Unit,
    onKeypad: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Box(Modifier.fillMaxSize().background(BubbleColors.Background)) {
        Column(Modifier.fillMaxSize()) {
            TabWords(position, waiting, onTab, Modifier.padding(top = top + 4.dp))
            Box(Modifier.weight(1f)) {
                content(PaddingValues(top = 8.dp, bottom = bottom + 6.dp + 76.dp + 16.dp))
            }
        }
        // No band or fade at the bottom: the rows stay sharp and tappable right up to the button, which floats alone.
        if (hint) {
            SwipeHint(
                Tab.entries[position.roundToInt().coerceIn(0, Tab.entries.lastIndex)],
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, end = 110.dp, bottom = bottom + 24.dp)
                    .background(BubbleColors.Surface, RoundedCornerShape(16.dp))
                    .border(1.dp, BubbleColors.Border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
        KeypadButton(onKeypad, Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = bottom + 6.dp))
    }
}

private const val WORD_BIG = 40f
private const val WORD_SMALL = 24f
private const val MOST_SHOWN = 9

private fun mix(
    from: Float,
    to: Float,
    by: Float,
) = from + (to - from) * by
