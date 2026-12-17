package io.github.saif64.bubblephone.design

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** A headline of any number of lines, each exactly [line] tall: Compose pads the first and the last, the mockups don't. */
@Composable
fun Headline(
    text: AnnotatedString,
    size: Float,
    modifier: Modifier = Modifier,
    color: Color = BubbleColors.Headline,
    line: Float = 1.05f,
    maxLines: Int = Int.MAX_VALUE,
    inlineContent: Map<String, InlineTextContent> = emptyMap(),
) = Text(
    text,
    modifier.layout { measurable, constraints ->
        val drawn = measurable.measure(constraints)
        val padding = (size.sp.toPx() * (BRICOLAGE_HEIGHT - line)).roundToInt().coerceAtLeast(0)
        layout(drawn.width, (drawn.height - padding).coerceAtLeast(0)) { drawn.place(0, -padding / 2) }
    },
    color = color,
    style = BubbleType.headline(size, line),
    maxLines = maxLines,
    overflow = if (maxLines == 1) TextOverflow.Ellipsis else TextOverflow.Visible,
    inlineContent = inlineContent,
)

/** Bricolage's own line height, in ems. */
private const val BRICOLAGE_HEIGHT = 1.2f

/** A rounded button with an icon, the mockups' most used part. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    ground: Color,
    ink: Color,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    height: Dp = 50.dp,
    size: TextUnit = 15.sp,
    border: Color? = null,
    side: Dp = 18.dp,
) {
    val shape = RoundedCornerShape(height / 2)
    val drawn = Modifier.clip(shape).background(ground).then(if (border == null) Modifier else Modifier.border(1.dp, border, shape))
    Row(
        modifier.squashClickable(drawn, onClick = onClick).heightIn(min = height).padding(horizontal = side),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        icon?.let { Icon(painterResource(it), contentDescription = null, Modifier.size(18.dp), ink) }
        Text(text, color = ink, fontSize = size, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A round button that is only an icon, so it says its name to TalkBack. */
@Composable
fun RoundButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    ground: Color,
    ink: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    iconSize: Dp = 20.dp,
) {
    Box(modifier.squashClickable(Modifier.size(size).clip(CircleShape).background(ground), onClick = onClick), Alignment.Center) {
        Icon(painterResource(icon), label, Modifier.size(iconSize), ink)
    }
}

/** A filter or a choice. The chosen one is solid, and TalkBack says it is selected. */
@Composable
fun Chip(
    text: String,
    chosen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: Int? = null,
    spoken: String? = null,
) {
    val ground = if (chosen) BubbleColors.TextPrimary else BubbleColors.Surface
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier
            .semantics {
                selected = chosen
                if (spoken != null) contentDescription = spoken
            }.squashClickable(
                Modifier.clip(shape).background(ground).border(1.dp, if (chosen) ground else BubbleColors.Border, shape),
                onClick = onClick,
            ).heightIn(min = 40.dp)
            .padding(horizontal = 12.dp),
        Arrangement.spacedBy(4.dp),
        Alignment.CenterVertically,
    ) {
        Text(
            text,
            color = if (chosen) BubbleColors.Background else BubbleColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        if (badge != null) {
            // A count on coral, as on the Missed chip in the mockup.
            Box(
                Modifier
                    .heightIn(min = 20.dp)
                    .widthIn(min = 20.dp)
                    .background(ChipBadge, RoundedCornerShape(10.dp))
                    .padding(horizontal = 5.dp)
                    .clearAndSetSemantics {},
                Alignment.Center,
            ) {
                Text("$badge", color = BubbleColors.OnLime, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 1.em)
            }
        }
    }
}

private val ChipBadge = Color(0xFFFF6242)

/** A dashed pill outline: a call nobody answered, or the last call's length. */
fun Modifier.dashedPill(color: Color): Modifier =
    drawBehind {
        val line = 2.dp.toPx()
        drawRoundRect(
            color,
            Offset(line / 2, line / 2),
            Size(size.width - line, size.height - line),
            CornerRadius(size.height / 2),
            Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(line * 3, line * 1.5f))),
        )
    }
