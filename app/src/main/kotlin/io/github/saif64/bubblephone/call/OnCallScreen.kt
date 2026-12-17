package io.github.saif64.bubblephone.call

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.keypad.Keys

enum class CallControl(
    @param:DrawableRes val icon: Int,
    @param:StringRes val label: Int,
) {
    Mute(BubbleIcons.Mute, R.string.call_mute),
    Keypad(BubbleIcons.Keypad, R.string.call_keypad),
    Hold(BubbleIcons.Hold, R.string.call_hold),
    Add(BubbleIcons.AddPerson, R.string.call_add),
    Later(BubbleIcons.Later, R.string.call_later),
    Text(BubbleIcons.Text, R.string.call_text),
}

/** The other call, waiting on hold. */
data class HeldCall(
    val name: String,
    /** "1:05" so far. */
    val waiting: String,
    val canMerge: Boolean,
)

/**
 * The on-call screen as on the InCall board: the name and the minutes left, the time so far, the call on hold,
 * the keys pressed last time, where the sound goes, six controls and End call. [timer] is the time so far,
 * or what is happening before it starts.
 */
@Composable
fun OnCallScreen(
    title: String,
    call: LiveCall,
    timer: String,
    chip: String?,
    on: Set<CallControl>,
    off: Set<CallControl>,
    held: HeldCall?,
    keys: List<KeyPress>,
    routes: List<RouteOption>,
    route: AudioRoute,
    onControl: (CallControl) -> Unit,
    onRoute: (AudioRoute) -> Unit,
    onSwap: () -> Unit,
    onMerge: () -> Unit,
    onPressAgain: () -> Unit,
    onLater: (RemindIn) -> Unit,
    onEnd: () -> Unit,
    onKey: ((Char) -> Unit)? = null,
    photo: ImageBitmap? = null,
    ring: Float? = null,
    notes: (@Composable () -> Unit)? = null,
) {
    val colors = call.colors
    Column(Modifier.fillMaxSize().background(colors.ground).padding(callPadding())) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Text(
                title,
                Modifier.weight(1f),
                color = colors.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            when {
                chip != null -> Chip(chip, colors)
                call.sim != null -> SimLabel(call.sim, colors.text)
            }
        }
        // Scrolls only on a short screen or with large text, so End call is always in reach. The picture takes
        // whatever room the rest leaves, and steps aside when there is too little.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val room = constraints.maxHeight
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                PictureOverRest(
                    room = room,
                    picture = { Picture(title, call, photo, ring) },
                ) {
                    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
                        val fitted = rememberFitted(timer, TIMER_WIDTH, MAX_TIMER)
                        val size = with(LocalDensity.current) { fitted.size.toSp() }
                        Text(
                            timer,
                            Modifier.semantics { heading() }.lineBox(fitted.size),
                            color = colors.text,
                            style =
                                heroStyle(fitted.size).copy(
                                    fontSize = size,
                                    letterSpacing = (-0.035).em,
                                    fontFeatureSettings = "tnum",
                                    textAlign = TextAlign.Center,
                                ),
                            softWrap = false,
                            overflow = TextOverflow.Visible,
                        )
                        if (held != null) HeldBar(held, colors, onSwap, onMerge)
                        if (keys.isNotEmpty() && onKey == null) PressedLast(keys, onPressAgain)
                        notes?.invoke()
                    }
                }
            }
        }
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 12.dp), Arrangement.spacedBy(14.dp)) {
            if (onKey != null) Keys(colors.reply, Color.Transparent, colors.text, colors.text, onKey)
            if (routes.size > 1) Routes(routes, route, colors, onRoute)
            val shown = if (onKey != null) listOf(CallControl.Mute, CallControl.Keypad, CallControl.Hold) else CallControl.entries
            for (row in shown.chunked(3)) {
                Row {
                    for (control in row) {
                        val enabled = control !in off
                        if (control == CallControl.Later) {
                            Later(colors, enabled, Modifier.weight(1f), onLater)
                        } else {
                            Control(control, colors, control in on, enabled, Modifier.weight(1f)) { onControl(control) }
                        }
                    }
                }
            }
            EndCall(colors, onEnd, Modifier.padding(top = 2.dp))
        }
    }
}

/**
 * [picture] above [rest], centred. [rest] is measured first; the picture is as big as the room left over allows,
 * up to [MAX_PICTURE], and is left out below [MIN_PICTURE] so a short screen keeps the time and the controls.
 */
@Composable
private fun PictureOverRest(
    room: Int,
    picture: @Composable () -> Unit,
    rest: @Composable () -> Unit,
) {
    Layout(contents = listOf(picture, rest)) { (pictures, rests), constraints ->
        val gap = PICTURE_GAP.roundToPx()
        val top = PICTURE_TOP.roundToPx()
        val below = rests.first().measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val side =
            minOf(MAX_PICTURE.roundToPx(), room - below.height - gap - top - BOTTOM_AIR.roundToPx(), constraints.maxWidth)
        val shown = side >= MIN_PICTURE.roundToPx()
        val above = if (shown) pictures.first().measure(Constraints.fixed(side, side)) else null
        val pictureHeight = above?.let { it.height + gap + top } ?: top
        layout(constraints.maxWidth, pictureHeight + below.height) {
            above?.place((constraints.maxWidth - above.width) / 2, top)
            below.place((constraints.maxWidth - below.width) / 2, pictureHeight)
        }
    }
}

/**
 * The caller's photo in the call's expressive shape, or their first letter in it, inside a ring that fills
 * towards how long you talked last time.
 */
@Composable
private fun Picture(
    title: String,
    call: LiveCall,
    photo: ImageBitmap?,
    ring: Float?,
) {
    val colors = call.colors
    val shape = call.shape.shape
    Box(
        Modifier
            .fillMaxSize()
            .clearAndSetSemantics {}
            .drawBehind {
                if (ring == null) return@drawBehind
                val stroke = RING_WIDTH.toPx()
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(colors.reply, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                drawArc(
                    colors.bar,
                    -90f,
                    360f * ring.coerceIn(0f, 1f),
                    false,
                    Offset(inset, inset),
                    arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }.padding(RING_WIDTH + RING_GAP),
        Alignment.Center,
    ) {
        if (photo != null) {
            Image(
                photo,
                contentDescription = null,
                Modifier.fillMaxSize().clip(shape),
                contentScale = ContentScale.Crop,
                alignment = FaceAlignment,
            )
        } else {
            BoxWithConstraints(Modifier.fillMaxSize().background(colors.reply, shape), Alignment.Center) {
                val letter = title.firstOrNull { it.isLetter() }
                if (call.contact.name != null && letter != null) {
                    val size = with(LocalDensity.current) { (maxWidth * LETTER_SHARE).toSp() }
                    Text(
                        letter.uppercase(),
                        color = colors.text,
                        style = BubbleType.headline(LETTER_OPSZ, 1f).copy(fontSize = size),
                        maxLines = 1,
                    )
                } else {
                    Icon(painterResource(BubbleIcons.People), contentDescription = null, Modifier.size(maxWidth * 0.36f), colors.text)
                }
            }
        }
    }
}

/** "6 min left on your pack", ink with lime words. */
@Composable
private fun Chip(
    text: String,
    colors: CallColors,
) {
    Box(
        Modifier
            .heightIn(min = 28.dp)
            .background(colors.bar, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        Alignment.Center,
    ) {
        Text(text, color = colors.knob, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun HeldBar(
    held: HeldCall,
    colors: CallColors,
    onSwap: () -> Unit,
    onMerge: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(colors.reply, RoundedCornerShape(28.dp))
            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.call_on_hold_who, held.name),
                color = colors.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(stringResource(R.string.call_waiting, held.waiting), Modifier.alpha(0.8f), color = colors.text, fontSize = 12.sp)
        }
        SmallButton(stringResource(R.string.call_swap), Color.White, PaperInk, onSwap)
        if (held.canMerge) SmallButton(stringResource(R.string.call_merge), colors.bar, Color.White, onMerge)
    }
}

@Composable
private fun SmallButton(
    text: String,
    ground: Color,
    ink: Color,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .squashClickable(Modifier.clip(RoundedCornerShape(22.dp)).background(ground), onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp),
        Alignment.Center,
    ) {
        Text(text, color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

/** "Last time on this number you pressed", the keys as tiles, and Press them again. */
@Composable
private fun PressedLast(
    keys: List<KeyPress>,
    onPressAgain: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().notesPaper().padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(stringResource(R.string.call_pressed_last), color = PaperSoft, fontSize = 13.sp)
        val spoken = keys.joinToString(" ") { it.digit.toString() }
        Row(
            Modifier.padding(top = 6.dp).semantics(mergeDescendants = true) { contentDescription = spoken },
            Arrangement.spacedBy(6.dp),
        ) {
            for (key in keys) {
                Box(Modifier.size(40.dp).background(Tile, RoundedCornerShape(12.dp)).clearAndSetSemantics {}, Alignment.Center) {
                    Text(key.digit.toString(), color = PaperInk, style = BubbleType.headline(28f, 1f))
                }
            }
        }
        Box(Modifier.padding(top = 10.dp)) {
            Box(
                Modifier
                    .squashClickable(Modifier.clip(RoundedCornerShape(22.dp)).background(PaperInk), onClick = onPressAgain)
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 18.dp),
                Alignment.Center,
            ) {
                Text(stringResource(R.string.call_press_again), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Phone, Speaker and the Bluetooth device by its own name; the one in use is lime. */
@Composable
private fun Routes(
    routes: List<RouteOption>,
    route: AudioRoute,
    colors: CallColors,
    onRoute: (AudioRoute) -> Unit,
) {
    val label = stringResource(R.string.call_route)
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(colors.reply, RoundedCornerShape(26.dp))
            .padding(4.dp)
            .semantics { contentDescription = label }
            .selectableGroup(),
        Arrangement.spacedBy(4.dp),
    ) {
        for (option in routes) {
            val selected = option.route == route
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (selected) colors.knob else Color.Transparent)
                    .selectable(selected, role = Role.RadioButton) { if (!selected) onRoute(option.route) },
                Alignment.Center,
            ) {
                Text(
                    option.name ?: stringResource(option.route.label),
                    Modifier.padding(horizontal = 6.dp),
                    color = if (selected) PaperInk else colors.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private val AudioRoute.label: Int
    get() =
        when (this) {
            AudioRoute.Earpiece -> R.string.call_route_phone
            AudioRoute.Wired -> R.string.call_route_headset
            AudioRoute.Speaker -> R.string.call_speaker
            AudioRoute.Bluetooth -> R.string.call_route_bluetooth
        }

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
        Arrangement.spacedBy(6.dp),
        Alignment.CenterHorizontally,
    ) {
        ControlFace(control, colors, on)
    }
}

/** Ends the call and sets a reminder for the time picked. */
@Composable
private fun Later(
    colors: CallColors,
    enabled: Boolean,
    modifier: Modifier,
    onLater: (RemindIn) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.45f)
                .clip(RoundedCornerShape(26.dp))
                .squashClickable(Modifier, onClick = { if (enabled) open = true }),
            Arrangement.spacedBy(6.dp),
            Alignment.CenterHorizontally,
        ) {
            ControlFace(CallControl.Later, colors, on = false)
        }
        DropdownMenu(
            open,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = Color(0xFFFFFDF6),
        ) {
            Text(
                stringResource(R.string.call_later_title),
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = PaperSoft,
                fontSize = 13.sp,
            )
            for ((choice, label) in LATER) {
                DropdownMenuItem(
                    text = { Text(stringResource(label), color = PaperInk, fontWeight = FontWeight.SemiBold) },
                    onClick = {
                        open = false
                        onLater(choice)
                    },
                )
            }
        }
    }
}

private val LATER =
    listOf(
        RemindIn.Hour to R.string.call_later_hour,
        RemindIn.Tonight to R.string.call_later_tonight,
        RemindIn.Tomorrow to R.string.call_later_tomorrow,
    )

/** A round button that turns lime and squarer when it is on. */
@Composable
private fun ControlFace(
    control: CallControl,
    colors: CallColors,
    on: Boolean,
) {
    Box(
        Modifier
            .size(64.dp)
            .background(if (on) colors.knob else colors.reply, RoundedCornerShape(if (on) 20.dp else 32.dp)),
        Alignment.Center,
    ) {
        Icon(painterResource(control.icon), contentDescription = null, Modifier.size(24.dp), tint = if (on) PaperInk else colors.text)
    }
    Text(
        stringResource(control.label),
        color = colors.text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        maxLines = 2,
    )
}

/** A call's length as a pill: 112 dp, and 4.2 dp more for each minute (spec, "Calls"). */
fun pillWidth(minutes: Float): Dp = 112.dp + 4.2.dp * minutes

@Composable
internal fun EndCall(
    colors: CallColors,
    onEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .squashClickable(Modifier.clip(RoundedCornerShape(30.dp)).background(colors.bar), onClick = onEnd)
            .heightIn(min = 60.dp),
        Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(BubbleIcons.EndCall), contentDescription = null, Modifier.size(24.dp), tint = Color.White)
        Text(stringResource(R.string.call_end), color = Color.White, style = BubbleType.headline(20f, 1.2f))
    }
}

/** Words on the cream paper of notes and the keys card. */
/** The cream paper that notes are written on. */
internal fun Modifier.paper(corner: Dp = 8.dp): Modifier {
    val shape = RoundedCornerShape(corner)
    return dropShadow(shape, Shadow(radius = 18.dp, spread = (-10).dp, color = Color.Black, offset = DpOffset(0.dp, 10.dp), alpha = 0.45f))
        .background(Color(0xFFFFFDF6), shape)
}

internal val PaperInk = Color(0xFF111113)
internal val PaperSoft = Color(0xFF55555C)

/** The key tiles, the app's own background. */
private val Tile = Color(0xFFF1F0EA)

private val TIMER_WIDTH = 350.dp
private val MAX_TIMER = 72.dp
private val MAX_PICTURE = 220.dp
private val MIN_PICTURE = 96.dp
private val PICTURE_TOP = 12.dp
private val PICTURE_GAP = 14.dp
private val BOTTOM_AIR = 12.dp
private val RING_WIDTH = 6.dp
private val RING_GAP = 6.dp
private const val LETTER_SHARE = 0.42f
private const val LETTER_OPSZ = 72f
private val FaceAlignment = BiasAlignment(0f, -0.4f)
