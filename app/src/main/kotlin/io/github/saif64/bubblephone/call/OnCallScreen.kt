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
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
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
import io.github.saif64.bubblephone.phone.Sim

enum class CallControl(
    @param:DrawableRes val icon: Int,
    @param:StringRes val label: Int,
) {
    Mute(CallIcons.Mute, R.string.call_mute),
    Keypad(CallIcons.Keypad, R.string.call_keypad),
    Hold(CallIcons.Hold, R.string.call_hold),
    Add(CallIcons.Add, R.string.call_add),
    Later(CallIcons.Later, R.string.call_later),
    Text(CallIcons.Message, R.string.call_text),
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
    /** What the phone knows about this call, for the information card; the first shows, the rest a swipe away. */
    facts: List<FactCard> = emptyList(),
    /** Start with the notes open instead of the card, as after its round button is pressed. */
    noting: Boolean = false,
) {
    val theme = glassColors
    val known = call.contact.name != null
    val look = posterLook(call, photo, known, theme)
    val g = look.glass
    val density = LocalDensity.current
    val bars = WindowInsets.safeDrawing.asPaddingValues()
    var chipBottom by remember { mutableFloatStateOf(Float.NaN) }
    var cardsTop by remember { mutableFloatStateOf(Float.NaN) }
    Box(Modifier.fillMaxSize()) {
        PosterGround(call, title, look, theme, dim = true)
        // A photo large enough fills the screen edge to edge (1.4.2); otherwise it shows in the flower.
        look.poster?.takeIf { it.fullInCall }?.let { FullPhoto(it) }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Every place below is a share of the screen, measured from the owner's iOS 27 picture of a call (1.4.1).
            val w = constraints.maxWidth.toFloat()
            val h = constraints.maxHeight.toFloat()

            fun Dp.px() = with(density) { toPx() }
            val round = w * KEY_D
            val labelLine = with(density) { KEY_LABEL_LINE.toPx() }
            // Only a tall navigation bar or a short screen moves the buttons up from iOS's places.
            val lift = maxOf(0f, bars.calculateBottomPadding().px() + 4.dp.px() - h * (1f - LOWEST))
            val row1 = h * ROW1_Y - lift
            val row2 = h * ROW2_Y - lift
            val gap = (h * LABEL_BELOW - round / 2f - labelLine / 2f).coerceAtLeast(2.dp.px())
            val keySize =
                with(density) {
                    KeySize(round.toDp(), gap.toDp(), (w * SLOT_W).toDp(), KEY_LABEL, (round * KEY_ICON).toDp())
                }
            val cardsBottom = h * CARD_BOTTOM - lift
            var writing by rememberSaveable(call.id) { mutableStateOf(noting) }
            val hasCards = held != null || keys.isNotEmpty() || notes != null || facts.isNotEmpty()
            val sim = call.sim
            val status = if (call.phase == Phase.Held) stringResource(R.string.call_on_hold) else timer
            var nameBottom by remember { mutableFloatStateOf(Float.NaN) }
            val headTop: Float
            if (onKey == null) {
                // 1.4.2 (the owner's pick): what is happening at the top left and the SIM at the top right, the name
                // large in the middle, and the photo in the flower under it.
                TopRow(w, h * ROW_Y, status, sim, g)
                Spot(w / 2f, h * BIG_NAME_Y, maxWidth = w * (CARD_RIGHT - CARD_LEFT), onPlaced = { _, b -> nameBottom = b }) {
                    CallName(title, g.text, with(density) { (w * BIG_NAME).toSp() })
                }
                val under = if (nameBottom.isNaN()) h * (BIG_NAME_Y + 0.03f) else nameBottom
                if (chip != null || ring != null) {
                    Spot(w / 2f, under + 6.dp.px(), ay = 0f, maxWidth = w * (CARD_RIGHT - CARD_LEFT), onPlaced = {
                        _,
                        b,
                        ->
                        chipBottom = b
                    }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (chip != null) Chip(chip, g)
                            if (ring != null) RingLine(ring, g)
                        }
                    }
                }
                headTop = if ((chip != null || ring != null) && !chipBottom.isNaN()) chipBottom + 8.dp.px() else under + 8.dp.px()
                if (photo != null && !photo.fullInCall) {
                    // The lowest petal may sit just behind the frosted card, as in the owner's pick.
                    val floor = if (hasCards && !cardsTop.isNaN()) cardsTop + h * UNDER_CARD else row1 - round / 2f - 16.dp.px()
                    val side = minOf(w * FLOWER_W, floor - headTop).coerceAtLeast(0f)
                    val cy = (h * FLOWER_Y).coerceIn(headTop + side / 2f, maxOf(headTop + side / 2f, floor - side / 2f))
                    Spot(w / 2f, cy) { FlowerPhoto(photo, with(density) { side.toDp() }) }
                }
            } else {
                // The keys open: the small face, the time and the name at the top left, as on iOS.
                val faceSize = with(density) { (w * FACE_W).toDp() }
                Spot(w * FACE_X, h * FACE_Y, ax = 0f) { CallerFace(call, title, photo, faceSize) }
                val textX = w * TEXT_X
                val textW = w * (1f - TEXT_X) - 20.dp.px()
                Spot(textX, h * TIMER_Y, ax = 0f, maxWidth = textW) {
                    Text(
                        if (sim != null) "$status · ${sim.label}" else status,
                        color = g.soft,
                        fontSize = TIMER_SIZE.sp,
                        lineHeight = (TIMER_SIZE * 1.2f).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = BubbleType.Default.copy(fontFeatureSettings = "tnum"),
                    )
                }
                Spot(textX, h * NAME_Y, ax = 0f, maxWidth = textW) {
                    Text(
                        title,
                        Modifier.semantics { heading() },
                        color = g.text,
                        fontSize = NAME_SIZE.sp,
                        lineHeight = (NAME_SIZE * 1.2f).sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                headTop = h * PERSON_TOP
            }
            CompositionLocalProvider(LocalKeySize provides keySize) {
                if (onKey != null) {
                    // As on iOS the keys take the buttons' place; End stays in the middle and Hide closes the keys.
                    var keysTop by remember { mutableFloatStateOf(Float.NaN) }
                    Spot(w / 2f, row2 - round / 2f - 20.dp.px(), ay = 1f, maxWidth = w * KEYPAD_W, onPlaced = { t, _ -> keysTop = t }) {
                        Keys(g.button, g.edge, g.text, g.soft, onKey)
                    }
                    if (held != null && !keysTop.isNaN()) {
                        Spot(
                            w / 2f,
                            keysTop - 12.dp.px(),
                            ay = 1f,
                            maxWidth = w * (1f - 2 * CARD_LEFT),
                        ) { HeldBar(held, g, onSwap, onMerge) }
                    }
                    Spot(w * 0.5f, row2 - round / 2f, ay = 0f) { EndKey(g, onEnd) }
                    Spot(w * 0.8f, row2 - round / 2f, ay = 0f) { HideKeys(g) { onControl(CallControl.Keypad) } }
                } else {
                    if (hasCards) {
                        Spot(
                            w / 2f,
                            cardsBottom,
                            ay = 1f,
                            maxWidth = w * (CARD_RIGHT - CARD_LEFT),
                            maxHeight = cardsBottom - headTop,
                            onPlaced = { t, _ -> cardsTop = t },
                        ) {
                            Column(
                                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                                Arrangement.spacedBy(12.dp),
                                Alignment.CenterHorizontally,
                            ) {
                                if (held != null) HeldBar(held, g, onSwap, onMerge)
                                if (keys.isNotEmpty()) PressedLast(keys, onPressAgain)
                                if (facts.isNotEmpty() && (!writing || notes == null)) {
                                    // As on iOS: the card with what matters, its round button opening the notes.
                                    InfoCard(
                                        facts,
                                        g,
                                        onWrite = if (notes != null) ({ writing = true }) else null,
                                        Modifier.fillMaxWidth().height(with(density) { (h * (CARD_BOTTOM - CARD_TOP)).toDp() }),
                                    )
                                } else if (notes != null) {
                                    if (facts.isNotEmpty()) BackToCard(g) { writing = false }
                                    notes()
                                }
                            }
                        }
                    }
                    val top1 = row1 - round / 2f
                    val top2 = row2 - round / 2f
                    Spot(w * 0.2f, top1, ay = 0f) { SoundRound(routes, route, g, onRoute) }
                    Spot(w * 0.5f, top1, ay = 0f) {
                        SmallRound(CallControl.Hold, g, CallControl.Hold in on, CallControl.Hold !in off) { onControl(CallControl.Hold) }
                    }
                    Spot(w * 0.8f, top1, ay = 0f) {
                        SmallRound(CallControl.Mute, g, CallControl.Mute in on, CallControl.Mute !in off) { onControl(CallControl.Mute) }
                    }
                    Spot(w * 0.2f, top2, ay = 0f) { MoreRound(g, on, off, onControl, onLater) }
                    Spot(w * 0.5f, top2, ay = 0f) { EndKey(g, onEnd) }
                    Spot(w * 0.8f, top2, ay = 0f) {
                        SmallRound(
                            CallControl.Keypad,
                            g,
                            CallControl.Keypad in on,
                            CallControl.Keypad !in off,
                        ) { onControl(CallControl.Keypad) }
                    }
                }
            }
        }
    }
}

/**
 * What is happening on the left (Calling, the time, On hold) and the SIM on the right, each lined up with the card's
 * edges, on one line at [y]; either shortens before they could meet. No SIM shows with one SIM.
 */
@Composable
internal fun TopRow(
    w: Float,
    y: Float,
    status: String,
    sim: Sim?,
    g: GlassColors,
) {
    Spot(w * CARD_LEFT, y, ax = 0f, maxWidth = w * if (sim != null) 0.46f else 0.8f) {
        Text(
            status,
            color = g.soft,
            fontSize = ROW_SIZE.sp,
            lineHeight = (ROW_SIZE * 1.2f).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = BubbleType.Default.copy(fontFeatureSettings = "tnum"),
        )
    }
    if (sim != null) {
        Spot(w * CARD_RIGHT, y, ax = 1f, maxWidth = w * 0.3f) { SimLabel(sim, g.text, size = ROW_SIZE.sp) }
    }
}

/**
 * Nunito Black (OFL-1.1, `assets/licenses/LICENSE-nunito.txt`), for the caller's name on the call screens only (the
 * owner's pick, 1.4.2). It has Latin letters only; a Bangla name falls back to the phone's own bold font.
 */
private val NameFont = FontFamily(Font(R.font.nunito_black, FontWeight.Black))

/** The caller's name, large and heavy, on one line: a long one shrinks to fit, down to 60%, then ends in "...". */
@Composable
internal fun CallName(
    text: String,
    color: Color,
    size: TextUnit,
    modifier: Modifier = Modifier,
) {
    // Nunito has Latin letters only; a name in another script (Bangla) uses the phone's own bold font, a little
    // smaller since those letters stand taller, and ends in "..." if it is too long.
    val latin = text.all { !it.isLetter() || it.code < LATIN_END }
    val style =
        BubbleType.Default.copy(
            color = color,
            fontFamily = if (latin) NameFont else FontFamily.Default,
            fontWeight = if (latin) FontWeight.Black else FontWeight.Bold,
            fontSize = if (latin) size else size * OTHER_SCRIPT,
            lineHeight = 1.15.em,
            letterSpacing = if (latin) (-0.02).em else 0.em,
            textAlign = TextAlign.Center,
        )
    if (latin) {
        BasicText(
            text,
            modifier.semantics { heading() },
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = size * 0.6f, maxFontSize = size, stepSize = 1.sp),
        )
    } else {
        BasicText(text, modifier.semantics { heading() }, style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

/** Letters below this code point are Latin, which Nunito draws. */
private const val LATIN_END = 0x250

/** A name in another script is drawn at this share of the Latin size. */
private const val OTHER_SCRIPT = 0.75f

private const val ROW_SIZE = 19f

/** Closes the notes and brings the information card back. */
@Composable
private fun BackToCard(
    g: GlassColors,
    onClick: () -> Unit,
) {
    val label = stringResource(R.string.call_back_to_card)
    Box(Modifier.fillMaxWidth(), Alignment.CenterEnd) {
        Box(
            Modifier.squashClickable(
                Modifier.size(40.dp).clip(CircleShape).frosted(g, CircleShape),
                onClickLabel = label,
                onClick = onClick,
            ),
            Alignment.Center,
        ) {
            Icon(painterResource(CallIcons.Info), contentDescription = label, Modifier.size(22.dp), tint = g.text)
        }
    }
}

/** The red End, the same size as the other keys, with its name under it. */
@Composable
private fun EndKey(
    g: GlassColors,
    onEnd: () -> Unit,
) {
    val k = LocalKeySize.current
    val label = stringResource(R.string.call_end_short)
    Column(Modifier.width(k.slot), Arrangement.spacedBy(k.gap), Alignment.CenterHorizontally) {
        Box(
            Modifier.squashClickable(Modifier.size(k.round).clip(CircleShape).background(EndRed), onClickLabel = label, onClick = onEnd),
            Alignment.Center,
        ) {
            Icon(
                painterResource(CallIcons.End),
                contentDescription = null,
                Modifier.size(k.round * CallIcons.share(CallIcons.End)),
                tint = Color.White,
            )
        }
        KeyName(label, g.text)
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
            .width(LocalKeySize.current.slot)
            .height(LocalKeySize.current.round)
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick),
        Alignment.Center,
    ) {
        Text(stringResource(R.string.call_keypad_hide), color = g.text, fontSize = 18.sp, fontWeight = FontWeight.Medium)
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
                .width(LocalKeySize.current.slot)
                .clip(RoundedCornerShape(20.dp))
                .clickable(role = Role.DropdownList, onClickLabel = more) { open = true },
            Arrangement.spacedBy(LocalKeySize.current.gap),
            Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(LocalKeySize.current.round).glass(g, CircleShape), Alignment.Center) {
                Icon(
                    painterResource(CallIcons.More),
                    contentDescription = null,
                    Modifier.size(LocalKeySize.current.round * CallIcons.share(CallIcons.More)),
                    tint = g.text,
                )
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
                                painterResource(CallIcons.Later),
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
) = KeyName(text, g.text)

@Composable
private fun KeyName(
    text: String,
    ink: Color,
) {
    Text(
        text,
        color = ink,
        fontSize = LocalKeySize.current.label,
        lineHeight = KEY_LABEL_LINE,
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
                .width(LocalKeySize.current.slot)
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
            Arrangement.spacedBy(LocalKeySize.current.gap),
            Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .size(LocalKeySize.current.round)
                    .then(if (on) Modifier.background(g.text, CircleShape) else Modifier.glass(g, CircleShape)),
                Alignment.Center,
            ) {
                val glyph = if (route == AudioRoute.Bluetooth) CallIcons.Bluetooth else CallIcons.Speaker
                Icon(
                    painterResource(glyph),
                    contentDescription = null,
                    Modifier.size(LocalKeySize.current.round * CallIcons.share(glyph)),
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
            .width(LocalKeySize.current.slot)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(20.dp))
            .toggleable(on, enabled, Role.Switch) { onClick() },
        Arrangement.spacedBy(LocalKeySize.current.gap),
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
            .size(LocalKeySize.current.round)
            .then(if (on) Modifier.background(g.text, CircleShape) else Modifier.glass(g, CircleShape)),
        Alignment.Center,
    ) {
        Icon(
            painterResource(control.icon),
            contentDescription = null,
            Modifier.size(LocalKeySize.current.round * CallIcons.share(control.icon)),
            tint = if (on) onText(g) else g.text,
        )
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
        Icon(painterResource(CallIcons.End), contentDescription = null, Modifier.size(24.dp), tint = Color.White)
        Text(stringResource(R.string.call_end), color = Color.White, style = BubbleType.headline(20f, 1.2f))
    }
}

internal val PaperInk = Color(0xFF111113)

// Measured from the owner's iOS 27 picture of a call, as shares of the screen's width (_W, _X) or height (_Y).
private const val KEY_D = 0.198f
private const val SLOT_W = 0.3f
private const val KEY_ICON = 0.42f
private const val ROW1_Y = 0.719f
private const val ROW2_Y = 0.865f
private const val LABEL_BELOW = 0.063f
private const val LOWEST = 0.94f
private const val FACE_X = 0.108f
private const val FACE_W = 0.148f
private const val FACE_Y = 0.143f
private const val TEXT_X = 0.288f
private const val TIMER_Y = 0.125f
private const val NAME_Y = 0.159f
private const val CARD_LEFT = 0.102f
private const val CARD_RIGHT = 0.898f
private const val CARD_TOP = 0.423f
private const val CARD_BOTTOM = 0.622f
private const val PERSON_TOP = 0.195f

// 1.4.2, from the owner's pick (flower-final): the status and SIM row, the large name and the flower, as shares.
private const val ROW_Y = 0.065f
private const val BIG_NAME_Y = 0.117f
private const val BIG_NAME = 0.157f
private const val FLOWER_W = 0.62f
private const val FLOWER_Y = 0.297f
private const val UNDER_CARD = 0.02f
private const val KEYPAD_W = 0.8f
private val KEY_LABEL = 15.sp
private const val NAME_SIZE = 33f
private const val TIMER_SIZE = 22f
