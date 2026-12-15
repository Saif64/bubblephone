package io.github.saif64.bubblephone.app

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.phone.Sim
import kotlin.math.abs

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

/** Home, Calls, People, and a round Keypad button. */
@Composable
fun BottomBar(
    tab: Tab,
    onTab: (Tab) -> Unit,
    onKeypad: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp), Arrangement.spacedBy(10.dp)) {
        val shape = RoundedCornerShape(34.dp)
        Row(
            Modifier
                .weight(1f)
                .height(68.dp)
                .dropShadow(shape, floating(0.4f))
                .background(BubbleColors.Surface, shape)
                .border(1.dp, BubbleColors.Border, shape)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (item in Tab.entries) {
                val here = item == tab
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .selectable(here, role = Role.Tab) { onTab(item) }
                        .padding(vertical = 4.dp),
                    Arrangement.spacedBy(2.dp),
                    Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .size(
                                56.dp,
                                30.dp,
                            ).background(if (here) BubbleColors.Lime else Color.Transparent, RoundedCornerShape(15.dp)),
                        Alignment.Center,
                    ) {
                        Icon(
                            painterResource(item.icon),
                            contentDescription = null,
                            Modifier.size(20.dp),
                            if (here) BubbleColors.OnLime else BubbleColors.TextSecondary,
                        )
                    }
                    Text(
                        stringResource(item.label),
                        color = if (here) BubbleColors.TextPrimary else BubbleColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (here) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
        Box(
            Modifier
                .squashClickable(
                    Modifier
                        .width(66.dp)
                        .height(66.dp)
                        .dropShadow(CircleShape, floating(0.5f))
                        .clip(CircleShape)
                        .background(BubbleColors.Ink),
                    onClick = onKeypad,
                ),
            Alignment.Center,
        ) {
            Icon(painterResource(BubbleIcons.Keypad), stringResource(R.string.call_keypad), Modifier.size(24.dp), BubbleColors.OnInk)
        }
    }
}

private fun floating(alpha: Float) =
    Shadow(radius = 26.dp, spread = (-12).dp, color = Color.Black, offset = DpOffset(0.dp, 12.dp), alpha = alpha)
