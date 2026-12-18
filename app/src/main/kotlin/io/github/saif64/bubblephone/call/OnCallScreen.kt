package io.github.saif64.bubblephone.call

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.ContentScale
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
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.EndRed
import io.github.saif64.bubblephone.design.GlassColors
import io.github.saif64.bubblephone.design.PhotoChip
import io.github.saif64.bubblephone.design.PhotoChipInk
import io.github.saif64.bubblephone.design.aurora
import io.github.saif64.bubblephone.design.glass
import io.github.saif64.bubblephone.design.glassColors
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.design.tintedBy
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
 * The on-call screen from the approved board (2026-12-18): the photo fills the top with the name over its fade and
 * two chips, the SIM and the time; under it the call on hold, the keys pressed last time and the notes; then two big
 * tiles for the sound and the microphone, a row of small round buttons, and a red End pill. It follows the phone's
 * light or dark theme. [timer] is the time so far, or what is happening before it starts.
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
    val g = glassColors
    val bars = WindowInsets.safeDrawing.asPaddingValues()
    val top = bars.calculateTopPadding()
    val bottom = maxOf(24.dp, bars.calculateBottomPadding() + 10.dp)
    BoxWithConstraints(
        Modifier.fillMaxSize().aurora(
            g.tintedBy(
                call.colors.ground,
                call.colors.echoes.lastOrNull() ?: call.colors.ground,
                call.colors == StrangerColors,
            ),
        ),
    ) {
        val share = if (onKey != null) KEYPAD_HERO_SHARE else HERO_SHARE
        val hero = (maxHeight * share).coerceIn(MIN_HERO + top, MAX_HERO + top)
        Column(Modifier.fillMaxSize()) {
            Hero(title, call, photo, timer, chip, ring, hero, top, g)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp),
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
            Column(
                Modifier.padding(horizontal = 20.dp).padding(top = 12.dp, bottom = bottom),
                Arrangement.spacedBy(14.dp),
            ) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                    SoundTile(routes, route, g, Modifier.weight(1f), onRoute)
                    BigTile(
                        icon = BubbleIcons.Mute,
                        label = stringResource(R.string.call_mute),
                        sub = stringResource(if (CallControl.Mute in on) R.string.call_mic_off else R.string.call_mic_on),
                        on = CallControl.Mute in on,
                        enabled = CallControl.Mute !in off,
                        colors = g,
                        modifier = Modifier.weight(1f),
                        role = Role.Switch,
                    ) { onControl(CallControl.Mute) }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                    for (control in SMALL) {
                        val enabled = control !in off
                        if (control == CallControl.Later) {
                            Later(g, enabled, onLater)
                        } else {
                            SmallRound(control, g, control in on, enabled) { onControl(control) }
                        }
                    }
                }
                EndCall(onEnd)
            }
        }
    }
}

private val SMALL = listOf(CallControl.Keypad, CallControl.Hold, CallControl.Add, CallControl.Later, CallControl.Text)

/** The photo, or the first letter in the call's shape, with the chips on top and the name over the fade. */
@Composable
private fun Hero(
    title: String,
    call: LiveCall,
    photo: ImageBitmap?,
    timer: String,
    chip: String?,
    ring: Float?,
    height: Dp,
    top: Dp,
    g: GlassColors,
) {
    Box(Modifier.fillMaxWidth().height(height)) {
        if (photo != null) {
            Image(
                photo,
                contentDescription = null,
                Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alignment = FaceAlignment,
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.28f),
                        0.22f to Color.Transparent,
                        0.5f to Color.Transparent,
                        1f to g.ground,
                    ),
                ),
            )
        } else {
            BoxWithConstraints(Modifier.fillMaxSize().padding(top = top + 52.dp, bottom = 96.dp), Alignment.Center) {
                val side = minOf(maxWidth, maxHeight, MAX_LETTER)
                Box(
                    Modifier.size(side).glass(g, call.shape.shape).clearAndSetSemantics {},
                    Alignment.Center,
                ) {
                    val letter = title.firstOrNull { it.isLetter() }
                    if (call.contact.name != null && letter != null) {
                        val size = with(LocalDensity.current) { (side * LETTER_SHARE).toSp() }
                        Text(
                            letter.uppercase(),
                            color = g.text,
                            style = BubbleType.headline(LETTER_OPSZ, 1f).copy(fontSize = size),
                            maxLines = 1,
                        )
                    } else {
                        Icon(painterResource(BubbleIcons.People), contentDescription = null, Modifier.size(side * 0.36f), g.text)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = top + 10.dp, start = 16.dp, end = 16.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically,
        ) {
            val sim = call.sim
            if (sim != null) {
                PhotoPill(sim.label, Modifier.weight(1f, fill = false))
            } else {
                Box(Modifier)
            }
            PhotoPill(timer, Modifier.padding(start = 10.dp), numbers = true)
        }
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 6.dp),
            Arrangement.spacedBy(8.dp),
        ) {
            Text(
                title,
                Modifier.semantics { heading() },
                color = g.text,
                style = BubbleType.headline(NAME_SIZE, 1.05f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (chip != null) Chip(chip, g)
            if (ring != null) RingLine(ring, g)
        }
    }
}

/** A light chip on the photo, readable on any face, by day or by night. */
@Composable
private fun PhotoPill(
    text: String,
    modifier: Modifier = Modifier,
    numbers: Boolean = false,
) {
    Box(
        modifier
            .heightIn(min = 32.dp)
            .background(PhotoChip, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        Alignment.Center,
    ) {
        Text(
            text,
            color = PhotoChipInk,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = if (numbers) LocalTextStyle.current.copy(fontFeatureSettings = "tnum") else LocalTextStyle.current,
        )
    }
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
            Arrangement.spacedBy(6.dp),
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
 * The sound tile. With only the phone and the speaker it switches the speaker on and off; with a headset or a
 * Bluetooth device too it opens the list, each by its own name.
 */
@Composable
private fun SoundTile(
    routes: List<RouteOption>,
    route: AudioRoute,
    g: GlassColors,
    modifier: Modifier,
    onRoute: (AudioRoute) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val current = routes.firstOrNull { it.route == route }
    val near = routes.firstOrNull()?.route ?: AudioRoute.Earpiece
    val canSpeak = routes.any { it.route == AudioRoute.Speaker }
    val many = routes.size > 2
    val label = stringResource(R.string.call_route)
    Box(modifier.semantics { contentDescription = label }) {
        BigTile(
            icon = if (route == AudioRoute.Bluetooth) BubbleIcons.Buzz else BubbleIcons.Speaker,
            label = if (many) stringResource(R.string.call_sound) else stringResource(R.string.call_speaker),
            sub = current?.name ?: stringResource(route.label),
            on = route == AudioRoute.Speaker || route == AudioRoute.Bluetooth,
            enabled = many || canSpeak,
            colors = g,
            modifier = Modifier.fillMaxWidth(),
            role = if (many) Role.DropdownList else Role.Switch,
        ) {
            when {
                many -> open = true
                route == AudioRoute.Speaker -> onRoute(near)
                else -> onRoute(AudioRoute.Speaker)
            }
        }
        DropdownMenu(
            open,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = if (g.light) Color.White else Color(0xFF1A1E29),
        ) {
            for (option in routes) {
                val selected = option.route == route
                DropdownMenuItem(
                    text = {
                        Text(
                            option.name ?: stringResource(option.route.label),
                            color = if (selected) g.accent else g.text,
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

private val AudioRoute.label: Int
    get() =
        when (this) {
            AudioRoute.Earpiece -> R.string.call_route_phone
            AudioRoute.Wired -> R.string.call_route_headset
            AudioRoute.Speaker -> R.string.call_speaker
            AudioRoute.Bluetooth -> R.string.call_route_bluetooth
        }

/** A big tile: an icon in a circle, a label and a line under it. The accent when it is on. */
@Composable
private fun BigTile(
    @DrawableRes icon: Int,
    label: String,
    sub: String,
    on: Boolean,
    enabled: Boolean,
    colors: GlassColors,
    modifier: Modifier,
    role: Role,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
    val ink = if (on) colors.onAccent else colors.text
    val tile =
        if (role == Role.Switch) {
            Modifier.clip(shape).toggleable(on, enabled, role) { onClick() }
        } else {
            Modifier.clip(shape).clickable(enabled, role = role, onClick = onClick)
        }
    Row(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 76.dp)
            .then(if (on) Modifier.background(colors.accent, shape) else Modifier.glass(colors, shape))
            .then(tile)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).background(if (on) colors.onAccent.copy(alpha = 0.14f) else colors.button, CircleShape),
            Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp), tint = ink)
        }
        Column(Modifier.weight(1f)) {
            Text(label, color = ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                sub,
                color = if (on) ink.copy(alpha = 0.75f) else colors.soft,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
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
            .width(64.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(20.dp))
            .toggleable(on, enabled, Role.Switch) { onClick() },
        Arrangement.spacedBy(6.dp),
        Alignment.CenterHorizontally,
    ) {
        RoundFace(control, g, on)
    }
}

/** Ends the call and sets a reminder for the time picked. */
@Composable
private fun Later(
    g: GlassColors,
    enabled: Boolean,
    onLater: (RemindIn) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        Column(
            Modifier
                .width(64.dp)
                .alpha(if (enabled) 1f else 0.45f)
                .clip(RoundedCornerShape(20.dp))
                .squashClickable(Modifier, onClick = { if (enabled) open = true }),
            Arrangement.spacedBy(6.dp),
            Alignment.CenterHorizontally,
        ) {
            RoundFace(CallControl.Later, g, on = false)
        }
        DropdownMenu(
            open,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = if (g.light) Color.White else Color(0xFF1A1E29),
        ) {
            Text(
                stringResource(R.string.call_later_title),
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = g.soft,
                fontSize = 13.sp,
            )
            for ((choice, label) in LATER) {
                DropdownMenuItem(
                    text = { Text(stringResource(label), color = g.text, fontWeight = FontWeight.SemiBold) },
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

@Composable
private fun RoundFace(
    control: CallControl,
    g: GlassColors,
    on: Boolean,
) {
    Box(
        Modifier
            .size(52.dp)
            .background(if (on) g.accent else g.button, RoundedCornerShape(if (on) 16.dp else 26.dp)),
        Alignment.Center,
    ) {
        Icon(painterResource(control.icon), contentDescription = null, Modifier.size(22.dp), tint = if (on) g.onAccent else g.text)
    }
    Text(
        stringResource(control.short),
        color = g.text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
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

/** The cream paper that notes are written on. */
internal fun Modifier.paper(corner: Dp = 8.dp): Modifier {
    val shape = RoundedCornerShape(corner)
    return dropShadow(shape, Shadow(radius = 18.dp, spread = (-10).dp, color = Color.Black, offset = DpOffset(0.dp, 10.dp), alpha = 0.45f))
        .background(Color(0xFFFFFDF6), shape)
}

internal val PaperInk = Color(0xFF111113)
internal val PaperSoft = Color(0xFF55555C)

private const val HERO_SHARE = 0.46f
private const val KEYPAD_HERO_SHARE = 0.24f
private val MIN_HERO = 150.dp
private val MAX_HERO = 400.dp
private val MAX_LETTER = 180.dp
private const val NAME_SIZE = 40f
private const val LETTER_SHARE = 0.42f
private const val LETTER_OPSZ = 72f
private val FaceAlignment = BiasAlignment(0f, -0.4f)
