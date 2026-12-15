package io.github.saif64.bubblephone.call

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.keypad.Keys

enum class CallControl(
    @param:DrawableRes val icon: Int,
    @param:StringRes val label: Int,
) {
    Mute(BubbleIcons.Mute, R.string.call_mute),
    Speaker(BubbleIcons.Speaker, R.string.call_speaker),
    Keypad(BubbleIcons.Keypad, R.string.call_keypad),
    Hold(BubbleIcons.Hold, R.string.call_hold),
    Add(BubbleIcons.AddPerson, R.string.call_add),
    Text(BubbleIcons.Text, R.string.call_text),
}

/** Screens 8 and 20. [timer] is the time so far, or what is happening before it starts. */
@Composable
fun OnCallScreen(
    title: String,
    call: LiveCall,
    timer: String,
    minutes: Float,
    lastCallMinutes: Int?,
    on: Set<CallControl>,
    off: Set<CallControl>,
    other: String?,
    onControl: (CallControl) -> Unit,
    onSwitch: () -> Unit,
    onEnd: () -> Unit,
    onKey: ((Char) -> Unit)? = null,
    notes: (@Composable () -> Unit)? = null,
) {
    val colors = call.colors
    Column(Modifier.fillMaxSize().background(colors.ground).padding(callPadding())) {
        CallHeader(title, call.sim, colors)
        // Scrolls only on a short screen or with large text, so End call is always in reach.
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp),
        ) {
            val fitted = rememberFitted(timer, TIMER_WIDTH, MAX_TIMER)
            val size = with(LocalDensity.current) { fitted.size.toSp() }
            Text(
                timer,
                Modifier.semantics { heading() }.lineBox(fitted.size),
                color = colors.text,
                style = HeroStyle.copy(fontSize = size, letterSpacing = (-0.01).em, fontFeatureSettings = "tnum"),
                softWrap = false,
                overflow = TextOverflow.Visible,
            )
            GrowingPill(title, call, minutes, lastCallMinutes, Modifier.padding(top = 16.dp))
            if (lastCallMinutes != null) {
                Text(
                    pluralStringResource(R.plurals.call_last_call, lastCallMinutes, lastCallMinutes),
                    Modifier.padding(start = 2.dp, end = 2.dp, top = 10.dp),
                    color = colors.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (other != null) {
                Box(
                    Modifier
                        .padding(top = 14.dp)
                        .squashClickable(Modifier.clip(RoundedCornerShape(23.dp)).background(colors.reply), onClick = onSwitch)
                        .heightIn(min = 46.dp)
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    Alignment.Center,
                ) {
                    Text(stringResource(R.string.call_switch, other), color = colors.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
            notes?.let {
                Spacer(Modifier.height(35.dp))
                it()
                Spacer(Modifier.height(20.dp))
            }
        }
        Column(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(14.dp)) {
            if (onKey != null) Keys(colors.reply, Color.Transparent, colors.text, colors.text, onKey)
            val shown = if (onKey != null) listOf(CallControl.Mute, CallControl.Speaker, CallControl.Keypad) else CallControl.entries
            for (row in shown.chunked(3)) {
                Row {
                    for (control in row) {
                        Control(control, colors, control in on, control !in off, Modifier.weight(1f)) { onControl(control) }
                    }
                }
            }
            EndCall(colors, onEnd, Modifier.padding(top = 8.dp))
        }
    }
}

/** As long as the call so far, on the same scale as Calls. The dashes are the last call with that person. */
@Composable
private fun GrowingPill(
    title: String,
    call: LiveCall,
    minutes: Float,
    lastCallMinutes: Int?,
    modifier: Modifier,
) {
    val colors = call.colors
    BoxWithConstraints(modifier.fillMaxWidth().height(60.dp)) {
        if (lastCallMinutes != null) {
            Box(
                Modifier.width(pillWidth(lastCallMinutes.toFloat()).coerceAtMost(maxWidth)).height(60.dp).drawBehind {
                    val line = 2.dp.toPx()
                    drawRoundRect(
                        colors.bar,
                        Offset(line / 2, line / 2),
                        Size(size.width - line, size.height - line),
                        CornerRadius(size.height / 2),
                        Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(line * 3, line * 1.5f))),
                    )
                },
            )
        }
        Row(
            Modifier
                .width(pillWidth(minutes).coerceAtMost(maxWidth))
                .height(60.dp)
                .background(colors.bar, RoundedCornerShape(30.dp))
                .padding(start = 7.dp, end = 12.dp)
                .clearAndSetSemantics {},
            Arrangement.spacedBy(9.dp),
            Alignment.CenterVertically,
        ) {
            Avatar(title, call.contact.thumbnailUri, 46.dp)
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A call's length as a pill: 112 dp, and 4.2 dp more for each minute (spec, "Calls"). */
fun pillWidth(minutes: Float): Dp = 112.dp + 4.2.dp * minutes

@Composable
private fun Control(
    control: CallControl,
    colors: CallColors,
    on: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(26.dp))
            .toggleable(on, enabled, Role.Switch) { onClick() },
        Arrangement.spacedBy(5.dp),
        Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(72.dp)
                .background(if (on) colors.bar else colors.reply, if (on) SwitchedOnShape else RoundedCornerShape(26.dp)),
            Alignment.Center,
        ) {
            Icon(
                painterResource(control.icon),
                contentDescription = null,
                Modifier.size(25.dp),
                tint = if (on) colors.knob else colors.text,
            )
        }
        Text(
            stringResource(control.label),
            color = colors.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun EndCall(
    colors: CallColors,
    onEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .squashClickable(Modifier.clip(RoundedCornerShape(36.dp)).background(colors.bar), onClick = onEnd)
            .heightIn(min = 72.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(BubbleIcons.EndCall), contentDescription = null, Modifier.size(18.dp), tint = Color.White)
        Text(stringResource(R.string.call_end), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

/** The cream paper that notes are written on. */
internal fun Modifier.paper(): Modifier {
    val shape = RoundedCornerShape(8.dp)
    return dropShadow(shape, Shadow(radius = 18.dp, spread = (-10).dp, color = Color.Black, offset = DpOffset(0.dp, 10.dp), alpha = 0.45f))
        .background(Color(0xFFFFFDF6), shape)
}

internal val PaperInk = Color(0xFF111113)
internal val PaperSoft = Color(0xFF55555C)

private val TIMER_WIDTH = 358.dp
private val MAX_TIMER = 118.dp
