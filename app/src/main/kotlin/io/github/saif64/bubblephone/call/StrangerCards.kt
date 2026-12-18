package io.github.saif64.bubblephone.call

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.EndRed
import io.github.saif64.bubblephone.design.GlassColors
import io.github.saif64.bubblephone.design.Headline
import io.github.saif64.bubblephone.design.PillButton
import io.github.saif64.bubblephone.design.aurora
import io.github.saif64.bubblephone.design.glass
import io.github.saif64.bubblephone.design.glassColors
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.text.ArrivedCode
import io.github.saif64.bubblephone.text.Clue

/** Screen 9's card: what a delivery text says about the number. Never more than "Probably". */
@Composable
fun ClueCard(
    clue: Clue,
    time: String,
) {
    val g = glassColors
    Column(
        Modifier
            .fillMaxWidth()
            .glassCard(g)
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 17.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(BubbleIcons.Text), contentDescription = null, Modifier.size(18.dp), g.accent)
            Text(stringResource(R.string.clue_found, time), color = g.soft, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Headline(
            AnnotatedString(clue.name?.let { stringResource(R.string.clue_rider, it) } ?: stringResource(R.string.clue_delivery)),
            31f,
            Modifier.padding(top = 9.dp, bottom = 12.dp),
            g.text,
            line = 1.06f,
        )
        Text(
            "“${clue.text.body}”",
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    val dash = 2.dp.toPx()
                    drawLine(
                        g.edge,
                        Offset.Zero,
                        Offset(size.width, 0f),
                        dash,
                        pathEffect =
                            PathEffect.dashPathEffect(
                                floatArrayOf(dash * 3, dash * 1.5f),
                            ),
                    )
                }.padding(top = 12.dp),
            color = g.text,
            lineHeight = 1.42.em,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Screen 10. The code stays covered until Show, and on a locked phone Show asks to unlock first. */
@Composable
fun CodeAlertScreen(
    number: String,
    timer: String,
    code: ArrivedCode,
    shown: Boolean,
    onShow: () -> Unit,
    onEnd: () -> Unit,
    onEndAndBlock: () -> Unit,
    onKnown: () -> Unit,
) {
    val g = glassColors
    Column(Modifier.fillMaxSize().aurora(g).padding(callPadding())) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Text(stringResource(R.string.code_from_stranger, number), Modifier.weight(1f), g.soft, fontWeight = FontWeight.SemiBold)
            Text(timer, color = g.soft, fontWeight = FontWeight.SemiBold)
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 28.dp, bottom = 20.dp),
        ) {
            // A red warning mark, the one strong colour on the screen.
            Box(
                Modifier
                    .padding(bottom = 18.dp)
                    .size(56.dp)
                    .background(EndRed, CircleShape)
                    .clearAndSetSemantics {},
                Alignment.Center,
            ) {
                Icon(painterResource(BubbleIcons.Strangers), contentDescription = null, Modifier.size(26.dp), Color.White)
            }
            Headline(
                AnnotatedString(stringResource(R.string.code_title)),
                70f,
                Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Assertive
                },
                g.text,
                line = 0.96f,
            )
            Text(
                stringResource(R.string.code_body),
                Modifier.padding(top = 20.dp, bottom = 24.dp),
                color = g.soft,
                fontSize = 17.sp,
                lineHeight = 1.45.em,
            )
            Row(
                Modifier.fillMaxWidth().glassCard(g).padding(horizontal = 18.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.code_from, code.sender),
                        color = g.soft,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val hidden = stringResource(R.string.code_hidden)
                    val half = (code.code.length + 1) / 2
                    val text = if (shown) code.code else "•".repeat(code.code.length)
                    Text(
                        text.take(half) + " " + text.drop(half),
                        if (shown) Modifier else Modifier.semantics { contentDescription = hidden },
                        color = g.text,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.06.em,
                        lineHeight = 1.3.em,
                        maxLines = 1,
                    )
                }
                if (!shown) {
                    Box(
                        Modifier.height(60.dp).size(2.dp, 60.dp).drawBehind {
                            val dash = 2.dp.toPx()
                            drawLine(
                                g.edge,
                                Offset.Zero,
                                Offset(0f, size.height),
                                dash,
                                pathEffect =
                                    PathEffect.dashPathEffect(
                                        floatArrayOf(dash * 3, dash * 1.5f),
                                    ),
                            )
                        },
                    )
                    Column(
                        Modifier
                            .padding(start = 6.dp)
                            .squashClickable(Modifier.clip(RoundedCornerShape(16.dp)), onClick = onShow)
                            .heightIn(min = 60.dp)
                            .padding(horizontal = 8.dp),
                        Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                        Alignment.CenterHorizontally,
                    ) {
                        Icon(painterResource(BubbleIcons.Show), contentDescription = null, Modifier.size(22.dp), g.accent)
                        Text(stringResource(R.string.code_show), color = g.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Column(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(10.dp)) {
            val wide = Modifier.fillMaxWidth()
            PillButton(stringResource(R.string.code_hang_up), onEnd, EndRed, Color.White, wide, BubbleIcons.EndCall, 64.dp, 18.sp)
            PillButton(
                stringResource(R.string.code_hang_up_block),
                onEndAndBlock,
                g.button,
                g.text,
                wide,
                BubbleIcons.Block,
                56.dp,
                16.sp,
                border = g.edge,
            )
            PillButton(stringResource(R.string.code_known), onKnown, Color.Transparent, g.soft, wide, height = 48.dp)
        }
    }
}

/** A card on glass, light or dark with the theme. */
private fun Modifier.glassCard(g: GlassColors): Modifier {
    val shape = RoundedCornerShape(24.dp)
    return clip(shape).glass(g, shape)
}
