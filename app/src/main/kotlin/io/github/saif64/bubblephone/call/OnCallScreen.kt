package io.github.saif64.bubblephone.call

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.EndRed
import io.github.saif64.bubblephone.design.GlassColors
import io.github.saif64.bubblephone.design.glass
import io.github.saif64.bubblephone.design.glassColors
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
 * The on-call "Poster" (2026-12-22), the same ground as the ringing screen: a saved contact's photo fills the screen
 * behind a darker veil, their colour fills it when there is no photo, and a stranger keeps the glass sky. The name stands
 * large at the top with the SIM and the time; under it the call on hold, the keys pressed last time and the notes; at
 * the bottom glass round buttons and a red End. It is also what pulling the island down opens. [timer] is the time so
 * far, or what is happening before it starts.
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
    photo: PosterPhoto? = null,
    ring: Float? = null,
    notes: (@Composable () -> Unit)? = null,
) {
    val theme = glassColors
    val known = call.contact.name != null
    val look = posterLook(call, photo, known, theme)
    val g = look.glass
    val bars = WindowInsets.safeDrawing.asPaddingValues()
    val top = bars.calculateTopPadding()
    val bottom = maxOf(24.dp, bars.calculateBottomPadding() + 16.dp)
    val density = LocalDensity.current
    var origin by remember { mutableFloatStateOf(0f) }
    var headerBottom by remember { mutableFloatStateOf(Float.NaN) }
    var cardsTop by remember { mutableFloatStateOf(Float.NaN) }
    val room = cardsTop - headerBottom
    // The person is the main thing on the screen, large and sharp between the name and the cards, unless the keys are
    // open or the notes leave too little room; then the small face at the top left stands in for it.
    val large = photo != null && onKey == null && (room.isNaN() || room >= with(density) { MIN_PERSON.toPx() })
    val shown by animateFloatAsState(if (large) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "person")
    // The notes growing or the keyboard rising moves the person's foot up smoothly instead of covering the face.
    val foot by animateFloatAsState(
        if (cardsTop.isNaN()) 0f else cardsTop - origin,
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "foot",
    )
    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot().y }) {
        PosterGround(call, title, look, theme, dim = true)
        if (photo != null && shown > 0f && !headerBottom.isNaN() && !cardsTop.isNaN()) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = shown }) {
                val head = headerBottom - origin + with(density) { 10.dp.toPx() }
                val cutout = photo.cutout
                if (cutout != null) StandingPerson(cutout, top = head, bottom = foot) else LargePhoto(photo, top = head, bottom = foot)
            }
        }
        Column(Modifier.fillMaxSize().padding(top = top + 18.dp, bottom = bottom)) {
            // iOS 27: the time over the name at the top left, beside the face when the large photo isn't showing.
            Column(Modifier.onGloballyPositioned { headerBottom = it.positionInRoot().y + it.size.height }) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    Arrangement.spacedBy(14.dp),
                    Alignment.CenterVertically,
                ) {
                    if (!large) CallerFace(call, title, photo, if (onKey != null) FACE_SMALL else FACE)
                    Column(Modifier.weight(1f)) {
                        val sim = call.sim
                        Text(
                            if (sim != null) "$timer · ${sim.label}" else timer,
                            color = g.soft,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = BubbleType.Default.copy(fontFeatureSettings = "tnum"),
                        )
                        Text(
                            title,
                            Modifier.semantics { heading() },
                            color = g.text,
                            fontSize = if (onKey != null) KEYPAD_NAME_SIZE.sp else NAME_SIZE.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (chip != null || ring != null) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 14.dp),
                        Arrangement.spacedBy(8.dp),
                    ) {
                        if (chip != null) Chip(chip, g)
                        if (ring != null) RingLine(ring, g)
                    }
                }
            }
            // The glass cards sit just above the buttons, as iOS's info card does.
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 14.dp, bottom = 22.dp),
                Arrangement.Bottom,
                Alignment.CenterHorizontally,
            ) {
                Column(
                    Modifier.fillMaxWidth().onGloballyPositioned { cardsTop = it.positionInRoot().y },
                    Arrangement.spacedBy(12.dp),
                    Alignment.CenterHorizontally,
                ) {
                    if (held != null) HeldBar(held, g, onSwap, onMerge)
                    if (onKey != null) {
                        Keys(g.button, g.edge, g.text, g.soft, onKey)
                    } else {
                        if (keys.isNotEmpty()) PressedLast(keys, onPressAgain)
                        notes?.invoke()
                    }
                }
            }
            val end: @Composable () -> Unit = {
                RoundAction(
                    stringResource(R.string.call_end_short),
                    BubbleIcons.EndCall,
                    g,
                    onEnd,
                    size = ROUND,
                    fill = EndRed,
                    iconSize = ICON,
                )
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp), Arrangement.spacedBy(20.dp)) {
                if (onKey != null) {
                    // As on iOS the keys take the buttons' place; End stays in the middle and Hide closes the keys.
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Box(Modifier.width(ROUND_SLOT))
                        end()
                        HideKeys(g) { onControl(CallControl.Keypad) }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        SoundRound(routes, route, g, onRoute)
                        SmallRound(CallControl.Hold, g, CallControl.Hold in on, CallControl.Hold !in off) { onControl(CallControl.Hold) }
                        SmallRound(CallControl.Mute, g, CallControl.Mute in on, CallControl.Mute !in off) { onControl(CallControl.Mute) }
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        MoreRound(g, on, off, onControl, onLater)
                        end()
                        SmallRound(CallControl.Keypad, g, CallControl.Keypad in on, CallControl.Keypad !in off) {
                            onControl(CallControl.Keypad)
                        }
                    }
                }
            }
        }
    }
}

/** Their face at the top: the sharp photo in its circle, or their initial on their colour. */
@Composable
private fun CallerFace(
    call: LiveCall,
    title: String,
    photo: PosterPhoto?,
    size: Dp,
) {
    if (photo != null) {
        Portrait(photo, size, size, shadow = false)
    } else {
        // No photo: their initial on a glass circle, so it reads on their colour, as iOS shows initials.
        val g = posterLook(call, null, call.contact.name != null, glassColors).glass
        Box(Modifier.size(size).glass(g, CircleShape).clearAndSetSemantics {}, Alignment.Center) {
            Text(
                title.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "",
                color = g.text,
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** Closes the keys and brings the buttons back. */
@Composable
private fun HideKeys(
    g: GlassColors,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .width(ROUND_SLOT)
            .height(ROUND)
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick),
        Alignment.Center,
    ) {
        Text(stringResource(R.string.call_keypad_hide), color = g.text, fontSize = 17.sp, fontWeight = FontWeight.Medium)
    }
}

/**
 * More, as on iOS: what does not fit on the six buttons. Add someone, Text, and end now with a reminder, each as it was
 * on its own button before 1.4.0.
 */
@Composable
private fun MoreRound(
    g: GlassColors,
    on: Set<CallControl>,
    off: Set<CallControl>,
    onControl: (CallControl) -> Unit,
    onLater: (RemindIn) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val more = stringResource(R.string.call_more)
    Box {
        Column(
            Modifier
                .width(ROUND_SLOT)
                .clip(RoundedCornerShape(20.dp))
                .clickable(role = Role.DropdownList, onClickLabel = more) { open = true },
            Arrangement.spacedBy(7.dp),
            Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(ROUND).glass(g, CircleShape), Alignment.Center) {
                Icon(painterResource(BubbleIcons.More), contentDescription = null, Modifier.size(ICON), tint = g.text)
            }
            ButtonName(more, g)
        }
        DropdownMenu(
            open,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = if (glassColors.light) Color.White else Color(0xFF1A1E29),
        ) {
            val ink = if (glassColors.light) PaperInk else Color.White
            val soft = ink.copy(alpha = 0.6f)
            for (control in listOf(CallControl.Add, CallControl.Text)) {
                val enabled = control !in off
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(control.label),
                            color = if (control in on) glassColors.accent else ink,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    leadingIcon = { Icon(painterResource(control.icon), contentDescription = null, Modifier.size(20.dp), tint = ink) },
                    enabled = enabled,
                    onClick = {
                        open = false
                        onControl(control)
                    },
                )
            }
            if (CallControl.Later !in off) {
                Text(
                    stringResource(R.string.call_later_title),
                    Modifier.padding(horizontal = 16.dp).padding(top = 10.dp, bottom = 4.dp),
                    color = soft,
                    fontSize = 13.sp,
                )
                for ((choice, label) in LATER) {
                    DropdownMenuItem(
                        text = { Text(stringResource(label), color = ink, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = {
                            Icon(
                                painterResource(BubbleIcons.Later),
                                contentDescription = null,
                                Modifier.size(20.dp),
                                tint = ink,
                            )
                        },
                        onClick = {
                            open = false
                            onLater(choice)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ButtonName(
    text: String,
    g: GlassColors,
) {
    Text(
        text,
        color = g.text,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** How far this call has come towards how long you talked last time. */
@Composable
private fun RingLine(
    ring: Float,
    g: GlassColors,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(g.track)
            .clearAndSetSemantics {},
    ) {
        Box(Modifier.fillMaxWidth(ring.coerceIn(0f, 1f)).fillMaxHeight().background(g.accent, RoundedCornerShape(2.dp)))
    }
}

/** "6 min left on your pack", on the accent. */
@Composable
private fun Chip(
    text: String,
    g: GlassColors,
) {
    Box(
        Modifier
            .heightIn(min = 28.dp)
            .background(g.accent, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        Alignment.Center,
    ) {
        Text(text, color = g.onAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun HeldBar(
    held: HeldCall,
    g: GlassColors,
    onSwap: () -> Unit,
    onMerge: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .glass(g, RoundedCornerShape(30.dp))
            .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.call_on_hold_who, held.name),
                color = g.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(stringResource(R.string.call_waiting, held.waiting), color = g.soft, fontSize = 12.sp)
        }
        SmallButton(stringResource(R.string.call_swap), g.button, g.text, onSwap)
        if (held.canMerge) SmallButton(stringResource(R.string.call_merge), g.accent, g.onAccent, onMerge)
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
    val g = glassColors
    Column(Modifier.fillMaxWidth().notesPaper().padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(stringResource(R.string.call_pressed_last), color = g.soft, fontSize = 13.sp)
        val spoken = keys.joinToString(" ") { it.digit.toString() }
        Row(
            Modifier.padding(top = 6.dp).semantics(mergeDescendants = true) { contentDescription = spoken },
            Arrangement.spacedBy(7.dp),
        ) {
            for (key in keys) {
                Box(Modifier.size(40.dp).background(g.track, RoundedCornerShape(12.dp)).clearAndSetSemantics {}, Alignment.Center) {
                    Text(key.digit.toString(), color = g.text, style = BubbleType.headline(28f, 1f))
                }
            }
        }
        Box(Modifier.padding(top = 10.dp)) {
            Box(
                Modifier
                    .squashClickable(Modifier.clip(RoundedCornerShape(22.dp)).background(g.accent), onClick = onPressAgain)
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 18.dp),
                Alignment.Center,
            ) {
                Text(stringResource(R.string.call_press_again), color = g.onAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * The sound button. With only the phone and the speaker it switches the speaker on and off; with a headset or a
 * Bluetooth device too it opens the list, each by its own name.
 */
@Composable
private fun SoundRound(
    routes: List<RouteOption>,
    route: AudioRoute,
    g: GlassColors,
    onRoute: (AudioRoute) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val near = routes.firstOrNull()?.route ?: AudioRoute.Earpiece
    val canSpeak = routes.any { it.route == AudioRoute.Speaker }
    val many = routes.size > 2
    val on = route == AudioRoute.Speaker || route == AudioRoute.Bluetooth
    val label = stringResource(R.string.call_route)
    val name =
        when {
            many -> stringResource(R.string.call_sound)
            else -> stringResource(R.string.call_speaker)
        }
    Box(Modifier.semantics { contentDescription = label }) {
        Column(
            Modifier
                .width(ROUND_SLOT)
                .alpha(if (many || canSpeak) 1f else 0.45f)
                .clip(RoundedCornerShape(20.dp))
                .then(
                    if (many) {
                        Modifier.clickable(role = Role.DropdownList) { open = true }
                    } else {
                        Modifier.toggleable(on, canSpeak, Role.Switch) {
                            onRoute(
                                if (route ==
                                    AudioRoute.Speaker
                                ) {
                                    near
                                } else {
                                    AudioRoute.Speaker
                                },
                            )
                        }
                    },
                ),
            Arrangement.spacedBy(7.dp),
            Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .size(ROUND)
                    .then(if (on) Modifier.background(g.text, CircleShape) else Modifier.glass(g, CircleShape)),
                Alignment.Center,
            ) {
                Icon(
                    painterResource(if (route == AudioRoute.Bluetooth) BubbleIcons.Buzz else BubbleIcons.Speaker),
                    contentDescription = null,
                    Modifier.size(ICON),
                    tint = if (on) onText(g) else g.text,
                )
            }
            ButtonName(name, g)
        }
        DropdownMenu(
            open,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = if (glassColors.light) Color.White else Color(0xFF1A1E29),
        ) {
            for (option in routes) {
                val selected = option.route == route
                val ink = if (glassColors.light) Color(0xFF111113) else Color.White
                DropdownMenuItem(
                    text = {
                        Text(
                            option.name ?: stringResource(option.route.label),
                            color = if (selected) glassColors.accent else ink,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        )
                    },
                    onClick = {
                        open = false
                        if (!selected) onRoute(option.route)
                    },
                )
            }
        }
    }
}

/** The ink on a control that is on: the ground behind the glass, so it reads as cut out of the white. */
private fun onText(g: GlassColors): Color = if (g.text.luminance() > 0.5f) Color(0xFF111113) else Color.White

private val AudioRoute.label: Int
    get() =
        when (this) {
            AudioRoute.Earpiece -> R.string.call_route_phone
            AudioRoute.Wired -> R.string.call_route_headset
            AudioRoute.Speaker -> R.string.call_speaker
            AudioRoute.Bluetooth -> R.string.call_route_bluetooth
        }

/** A small round button with its name under it; the accent and squarer when it is on. */
@Composable
private fun SmallRound(
    control: CallControl,
    g: GlassColors,
    on: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .width(ROUND_SLOT)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(20.dp))
            .toggleable(on, enabled, Role.Switch) { onClick() },
        Arrangement.spacedBy(7.dp),
        Alignment.CenterHorizontally,
    ) {
        RoundFace(control, g, on)
    }
}

private val LATER =
    listOf(
        RemindIn.Hour to R.string.call_later_hour,
        RemindIn.Tonight to R.string.call_later_tonight,
        RemindIn.Tomorrow to R.string.call_later_tomorrow,
    )

@Composable
private fun RoundFace(
    control: CallControl,
    g: GlassColors,
    on: Boolean,
) {
    // Glass when off; white (dark ink by day) when on, as iOS shows it.
    Box(
        Modifier
            .size(ROUND)
            .then(if (on) Modifier.background(g.text, CircleShape) else Modifier.glass(g, CircleShape)),
        Alignment.Center,
    ) {
        Icon(painterResource(control.icon), contentDescription = null, Modifier.size(ICON), tint = if (on) onText(g) else g.text)
    }
    ButtonName(stringResource(control.short), g)
}

/** The shorter names that fit under a small round button. */
private val CallControl.short: Int
    get() =
        when (this) {
            CallControl.Add -> R.string.call_add_short
            CallControl.Later -> R.string.call_later_short
            else -> label
        }

/** A call's length as a pill: 112 dp, and 4.2 dp more for each minute (spec, "Calls"). */
fun pillWidth(minutes: Float): Dp = 112.dp + 4.2.dp * minutes

/** The red End pill, the same by day and by night. */
@Composable
internal fun EndCall(
    onEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .squashClickable(Modifier.clip(RoundedCornerShape(32.dp)).background(EndRed), onClick = onEnd)
            .heightIn(min = 64.dp),
        Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(BubbleIcons.EndCall), contentDescription = null, Modifier.size(24.dp), tint = Color.White)
        Text(stringResource(R.string.call_end), color = Color.White, style = BubbleType.headline(20f, 1.2f))
    }
}

internal val PaperInk = Color(0xFF111113)

private const val NAME_SIZE = 30f
private const val KEYPAD_NAME_SIZE = 24f
private val ROUND = 72.dp
private val ROUND_SLOT = 84.dp
private val ICON = 28.dp
private val FACE = 60.dp
private val FACE_SMALL = 44.dp

/** Less room than this between the name and the cards, and the small face shows instead of the large person. */
private val MIN_PERSON = 150.dp
