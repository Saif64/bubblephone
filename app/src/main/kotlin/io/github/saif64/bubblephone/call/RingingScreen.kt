package io.github.saif64.bubblephone.call

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.design.AnswerGreen
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.EndRed
import io.github.saif64.bubblephone.design.GlassColors
import io.github.saif64.bubblephone.design.glass
import io.github.saif64.bubblephone.design.glassColors
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.phone.Sim
import io.github.saif64.bubblephone.text.Clue
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Who is ringing, as the screen sorts it. Each kind has its own tag, so no caller lands on a blank screen. */
enum class CallerKind {
    /** Saved in your contacts. */
    Known,

    /** A locked phone with "hide names" on. */
    Locked,

    /** A number that never rang before. */
    New,

    /** A number that is not saved but has rung before. */
    Seen,

    /** A number a delivery text named. */
    Delivery,

    /** A stranger who rang several times today and hung up each time, from this phone's own call log. */
    Spam,

    /** The caller hid their number. */
    Private,

    /** Six digits or fewer: usually a company or a service. */
    Short,
}

/** What the ringing screen says around the name. */
data class RingingWords(
    val header: String,
    /** One line at most under the name. */
    val line: String? = null,
    /** "You wanted to say", on its own card. */
    val note: String? = null,
    val replies: List<String> = emptyList(),
    /** What a delivery text says about a stranger, and when it came. */
    val clue: Clue? = null,
    val clueTime: String = "",
    val kind: CallerKind = CallerKind.Known,
    /** Who is on the line while this one rings, which makes this a second call. */
    val onLine: String? = null,
)

/**
 * The "Poster" ringing screen for a locked phone, in iOS 27's layout since 1.4.0 (picked 2026-12-23 from the owner's
 * iOS 27 pictures). An unlocked phone gets the Pocket sheet over the open app instead ([CallBanner]).
 *
 * Centred at the top: what kind of call, then the name, large. A saved contact's photo is a soft blur over the screen
 * with the person sharp in the middle, never stretched ([PosterPhoto]); without a photo their colour fills it, with
 * their letter large in their shape. A stranger keeps the calm glass sky, a tag of their kind and the number large.
 * At the bottom: what you meant to say, Message, Decline and Remind me in a row, and Apple's wide slide to answer
 * with a big knob, so a pocket never picks up. A second call offers Decline, Hold and answer, and End and answer.
 */
@Composable
fun RingingScreen(
    title: String,
    call: LiveCall,
    photo: PosterPhoto?,
    words: RingingWords,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onReply: (String) -> Unit,
    onEndAndAnswer: (() -> Unit)? = null,
    locked: Boolean = false,
    onRemind: (() -> Unit)? = null,
) {
    val theme = glassColors
    val known = words.kind == CallerKind.Known
    val look = posterLook(call, photo, known, theme)
    val g = look.glass
    var replying by rememberSaveable(call.id) { mutableStateOf(false) }
    val density = LocalDensity.current
    val bars = WindowInsets.safeDrawing.asPaddingValues()
    // Measured as it is laid out, so the person can stand between the name and the buttons.
    var nameBottom by remember { mutableFloatStateOf(Float.NaN) }
    var nameLine by remember { mutableIntStateOf(0) }
    var stackHeight by remember { mutableFloatStateOf(0f) }
    var cardTop by remember { mutableFloatStateOf(Float.NaN) }
    Box(Modifier.fillMaxSize()) {
        PosterGround(call, title, look, theme, dim = false)
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Every place below is a share of the screen, measured from the owner's iOS 27 incoming picture (1.4.1).
            val w = constraints.maxWidth.toFloat()
            val h = constraints.maxHeight.toFloat()

            fun Dp.px() = with(density) { toPx() }
            val inner = w * TEXT_WIDTH
            // A long stack of lines above the name, or a tall status bar, moves the name down; nothing else does.
            val headerY = h * HEADER_Y
            val down = maxOf(0f, bars.calculateTopPadding().px() + 6.dp.px() - (headerY - 14.dp.px() - stackHeight))
            val lift = maxOf(0f, bars.calculateBottomPadding().px() + 8.dp.px() - h * (1f - DOCK_LOWEST))
            val keysY = h * KEYS_Y - lift
            val labelsY = h * LABELS_Y - lift
            val dockY = h * DOCK_Y - lift
            val side = w * SIDE_KEY_W
            val decline = w * DECLINE_W
            val hasCard = words.note != null || words.clue != null || (replying && words.replies.isNotEmpty())
            val controlsTop = if (!hasCard || cardTop.isNaN()) keysY - decline / 2f else cardTop
            val poster = look.poster
            if (poster != null && !nameBottom.isNaN()) {
                val cutout = poster.cutout
                if (cutout != null) {
                    // iOS 27: the head rises into the name, and the shoulders fade behind the buttons.
                    StandingPerson(cutout, top = nameBottom - nameLine * HEAD_INTO_NAME, bottom = controlsTop + FADE_UNDER_BUTTONS_PX)
                } else {
                    LargePhoto(poster, top = nameBottom, bottom = controlsTop - 12.dp.px())
                }
            }
            Spot(w / 2f, headerY + down - 14.dp.px(), ay = 1f, maxWidth = inner, onPlaced = { t, b -> stackHeight = b - t }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (locked) LockedLine(g)
                    words.onLine?.let { OnLinePill(it, g) }
                    if (!known && words.kind != CallerKind.Locked) Tag(words.kind)
                    words.line?.let {
                        Text(it, color = g.soft, fontSize = 15.sp, lineHeight = 1.4.em, textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
            }
            Spot(w / 2f, headerY + down, maxWidth = inner) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        words.header,
                        Modifier.weight(1f, fill = false),
                        color = g.soft,
                        fontSize = HEADER_SIZE.sp,
                        lineHeight = (HEADER_SIZE * 1.2f).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    call.sim?.let { SimLabel(it, g.soft) }
                }
            }
            val shown =
                if (known || words.kind == CallerKind.Locked) {
                    title
                } else {
                    call.number?.let { numberLines(it).joinToString(" ") } ?: title
                }
            Spot(w / 2f, h * NAME_Y + down, maxWidth = inner, onPlaced = { _, b -> nameBottom = b }) {
                Text(
                    shown,
                    Modifier.semantics { heading() },
                    color = g.text.copy(alpha = if (known) 0.92f else 1f),
                    fontSize = NAME_SIZE.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = (NAME_SIZE * 1.15f).sp,
                    letterSpacing = (-0.01).em,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { r -> nameLine = (r.getLineBottom(r.lineCount - 1) - r.getLineTop(r.lineCount - 1)).roundToInt() },
                )
            }
            val above = keysY - decline / 2f - 18.dp.px()
            if (hasCard) {
                Spot(w / 2f, above, ay = 1f, maxWidth = w * (1f - 2 * TRACK_LEFT), onPlaced = { t, _ -> cardTop = t }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (replying && words.replies.isNotEmpty()) {
                            for (reply in words.replies.take(3)) ReplyButton(reply, g) { onReply(reply) }
                        }
                        if (words.note != null || words.clue != null) {
                            Column(Modifier.fillMaxWidth().glass(g, CARD).padding(14.dp), Arrangement.spacedBy(10.dp)) {
                                words.note?.let { NoteChip(it, g) }
                                words.clue?.let { ClueLine(it, words.clueTime, g) }
                            }
                        }
                    }
                }
            }
            if (words.onLine != null) {
                Spot(w / 2f, dockY, maxWidth = w * (1f - 2 * TRACK_LEFT)) { SecondCallButtons(onAnswer, onDecline, onEndAndAnswer, g) }
            } else {
                // As on iOS: Message on the left, Remind me on the right; Decline, which iOS has not, between them.
                if (words.replies.isNotEmpty()) {
                    RingKey(w * 0.2f, keysY, labelsY, side, BubbleIcons.Text, stringResource(R.string.ring_message), g) {
                        replying =
                            !replying
                    }
                }
                RingKey(w * 0.5f, keysY, labelsY, decline, BubbleIcons.EndCall, stringResource(R.string.call_decline), g, EndRed, onDecline)
                if (onRemind != null) {
                    RingKey(
                        w * 0.8f,
                        keysY,
                        labelsY,
                        side,
                        BubbleIcons.Later,
                        stringResource(R.string.ring_remind_me),
                        g,
                        onClick = onRemind,
                    )
                }
                Spot(w / 2f, dockY) {
                    with(density) {
                        AnswerDock(
                            onAnswer,
                            g,
                            Modifier.width((w * (1f - 2 * TRACK_LEFT)).toDp()),
                            height = (w * TRACK_H).toDp(),
                            knob = (w * KNOB_W).toDp(),
                            pad = (w * KNOB_GAP).toDp(),
                        )
                    }
                }
            }
        }
    }
}

/** A round key with its name under it: the circle's middle at [cy] and the name's at [ly], in pixels. */
@Composable
private fun RingKey(
    x: Float,
    cy: Float,
    ly: Float,
    diameter: Float,
    icon: Int,
    label: String,
    g: GlassColors,
    fill: Color? = null,
    onClick: () -> Unit,
) {
    val density = LocalDensity.current
    val d = with(density) { diameter.toDp() }
    Spot(x, cy) {
        val circle =
            if (fill !=
                null
            ) {
                Modifier.clip(CircleShape).background(fill, CircleShape)
            } else {
                Modifier.clip(CircleShape).glass(g, CircleShape)
            }
        Box(
            Modifier.squashClickable(circle.size(d), onClickLabel = label, onClick = onClick).semantics { role = Role.Button },
            Alignment.Center,
        ) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                Modifier.size(d * KEY_GLYPH),
                tint =
                    if (fill !=
                        null
                    ) {
                        Color.White
                    } else {
                        g.text
                    },
            )
        }
    }
    Spot(x, ly, maxWidth = with(density) { 120.dp.toPx() }) {
        Text(
            label,
            Modifier.clearAndSetSemantics {},
            color = g.text,
            fontSize = KEY_LABEL_SIZE.sp,
            lineHeight = (KEY_LABEL_SIZE * 1.2f).sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "Locked", in small letters at the very top, as a lock screen says it. */
@Composable
private fun LockedLine(g: GlassColors) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        Icon(painterResource(BubbleIcons.Lock), contentDescription = null, Modifier.size(13.dp), tint = g.soft)
        Text(stringResource(R.string.ring_tag_locked), color = g.soft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** The mockup's margins, or the phone's bars where they need more. */
@Composable
internal fun callPadding(): PaddingValues {
    val bars = WindowInsets.safeDrawing.asPaddingValues()
    return PaddingValues(
        top = maxOf(44.dp, bars.calculateTopPadding() + 8.dp),
        bottom = maxOf(34.dp, bars.calculateBottomPadding() + 10.dp),
    )
}

@Composable
internal fun SimLabel(
    sim: Sim,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Row(modifier, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        Box(
            Modifier.size(17.dp).background(if (sim.index == 0) FirstSim else SecondSim, RoundedCornerShape(6.dp)).clearAndSetSemantics {},
            Alignment.Center,
        ) {
            Text(sim.label.take(1).uppercase(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, lineHeight = 1.em)
        }
        Text(sim.label, color = color, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

private val FirstSim = Color(0xFF2D4BFF)
private val SecondSim = Color(0xFFC23A1E)

/** "New number", "Seen before" and the rest, so a stranger's screen says what it knows at a glance. */
@Composable
private fun Tag(kind: CallerKind) {
    val (bg, ink) = tagColors(kind, glassColors.light)
    Box(Modifier.background(bg, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(stringResource(tagFor(kind)), color = ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private fun tagFor(kind: CallerKind): Int =
    when (kind) {
        CallerKind.Known, CallerKind.Locked -> R.string.ring_tag_locked
        CallerKind.New -> R.string.ring_tag_new
        CallerKind.Seen -> R.string.ring_tag_seen
        CallerKind.Delivery -> R.string.ring_tag_delivery
        CallerKind.Spam -> R.string.ring_tag_spam
        CallerKind.Private -> R.string.ring_tag_private
        CallerKind.Short -> R.string.ring_tag_short
    }

/** Soft tag colours from the board, light then dark: no pink, and each pair reads at 4.5:1 or better. */
private fun tagColors(
    kind: CallerKind,
    light: Boolean,
): Pair<Color, Color> {
    val (lightBg, lightInk, darkBg, darkInk) =
        when (kind) {
            CallerKind.Known, CallerKind.Locked, CallerKind.Private -> listOf(0xFFE4E7EC, 0xFF363B44, 0xFF1D2128, 0xFFC4CAD4)
            CallerKind.New -> listOf(0xFFFFF4C4, 0xFF665000, 0xFF2B260E, 0xFFF2D86B)
            CallerKind.Seen -> listOf(0xFFDFE7FF, 0xFF1D3CFF, 0xFF121C3D, 0xFF9DB2FF)
            CallerKind.Delivery -> listOf(0xFFE5F2D6, 0xFF3B6311, 0xFF1C2812, 0xFFB2E07F)
            CallerKind.Spam -> listOf(0xFFFFDCAA, 0xFF8F3600, 0xFF33200C, 0xFFFFA94D)
            CallerKind.Short -> listOf(0xFFE3E3FA, 0xFF3B35B0, 0xFF1B1A38, 0xFFB0ACFF)
        }
    return if (light) Color(lightBg) to Color(lightInk) else Color(darkBg) to Color(darkInk)
}

/** Who stays on the line if you answer, above the capsule. */
@Composable
private fun OnLinePill(
    name: String,
    g: GlassColors,
) {
    Box(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 8.dp), Alignment.Center) {
        Row(
            Modifier.glass(g, RoundedCornerShape(20.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
            Arrangement.spacedBy(8.dp),
            Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).background(AnswerGreen, CircleShape))
            Text(
                stringResource(R.string.ring_on_line, name),
                color = g.soft,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 0 to 1 on the expressive spring. Stands still with "Remove animations" on. */
@Composable
private fun arrival(): State<Float> {
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) {
            progress.snapTo(1f)
        } else {
            progress.animateTo(1f, spec)
        }
    }
    return progress.asState()
}

/** Out and back as [t] goes from 0 to 1. */
private fun hop(t: Float): Float = 4f * t * (1f - t)

/** "You wanted to say", as a tinted chip with a note icon. */
@Composable
private fun NoteChip(
    text: String,
    g: GlassColors,
) {
    val label = stringResource(R.string.call_wanted_to_say)
    Row(
        Modifier
            .fillMaxWidth()
            .background(g.accent.copy(alpha = if (g.light) 0.08f else 0.14f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$label: $text" },
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(BubbleIcons.Note), contentDescription = null, Modifier.size(16.dp), tint = g.accent)
        Text(text, color = g.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 1.35.em)
    }
}

/** Who the delivery text named, when it came, and the warning that anyone can send a text. */
@Composable
private fun ClueLine(
    clue: Clue,
    time: String,
    g: GlassColors,
) {
    Column(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(BubbleIcons.Parcel), contentDescription = null, Modifier.size(16.dp), tint = g.accent)
            Text(
                clue.name?.let { stringResource(R.string.clue_rider, it) } ?: stringResource(R.string.clue_delivery),
                color = g.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(stringResource(R.string.clue_found, time), color = g.soft, fontSize = 13.sp)
        Text(stringResource(R.string.clue_warning, clue.text.sender), color = g.soft, fontSize = 13.sp, lineHeight = 1.45.em)
    }
}

@Composable
private fun ReplyButton(
    text: String,
    g: GlassColors,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .squashClickable(Modifier.clip(RoundedCornerShape(22.dp)).glass(g, RoundedCornerShape(22.dp)), onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        Alignment.Center,
    ) {
        Text(text, color = g.text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/**
 * The glass dock, as on iOS 27: slide the big cream knob most of the way right to answer, so a touch in a pocket does nothing. It hops
 * right once when the call arrives to show the way. TalkBack answers it with a tap.
 */
@Composable
private fun AnswerDock(
    onAnswer: () -> Unit,
    g: GlassColors,
    modifier: Modifier = Modifier,
    height: Dp = DOCK,
    knob: Dp = KNOB,
    pad: Dp = DOCK_PAD,
) {
    val scope = rememberCoroutineScope()
    val slide = remember { Animatable(0f) }
    val back = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val answer = stringResource(R.string.call_answer)
    val arrived = arrival()
    val density = LocalDensity.current
    var far by remember { mutableFloatStateOf(1f) }
    // Right is always Answer, whichever way the language reads.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier
                .height(height)
                .glass(g, CircleShape)
                .onSizeChanged { far = (it.width - with(density) { (knob + pad * 2).toPx() }).coerceAtLeast(1f) }
                .padding(horizontal = pad),
            Alignment.CenterStart,
        ) {
            // iOS's light runs across the words every 2.6 s, and the words fade as the knob passes over them. Both are
            // read only while drawing, so the slide and the light never recompose the screen.
            val shine = rememberInfiniteTransition(label = "shine")
            val sweep by shine.animateFloat(
                -0.4f,
                1.4f,
                infiniteRepeatable(tween(SHINE_MS, easing = LinearEasing)),
                label = "sweep",
            )
            val light = g.text
            Row(
                Modifier.fillMaxWidth().padding(start = knob).clearAndSetSemantics {},
                Arrangement.Center,
                Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.ring_slide_to_answer),
                    Modifier
                        .graphicsLayer {
                            alpha = 1f - (slide.value / far * WORDS_FADE).coerceIn(0f, 1f)
                            compositingStrategy = CompositingStrategy.Offscreen
                        }.drawWithContent {
                            drawContent()
                            val band = size.width * 0.35f
                            val at = sweep * size.width
                            drawRect(
                                Brush.horizontalGradient(
                                    0f to Color.Transparent,
                                    0.5f to light.copy(alpha = 0.85f),
                                    1f to Color.Transparent,
                                    startX = at - band,
                                    endX = at + band,
                                ),
                                blendMode = BlendMode.SrcAtop,
                            )
                        },
                    color = g.soft,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Normal,
                )
            }
            Box(
                Modifier
                    .offset { IntOffset((slide.value + hop(arrived.value) * NUDGE_DP * density.density).roundToInt(), 0) }
                    .draggable(
                        rememberDraggableState { delta ->
                            scope.launch { slide.snapTo((slide.value + delta).coerceIn(0f, far)) }
                        },
                        Orientation.Horizontal,
                        onDragStopped = {
                            if (slide.value > far * FAR_ENOUGH) onAnswer()
                            scope.launch { slide.animateTo(0f, back) }
                        },
                    ).size(knob)
                    .shadow(6.dp, CircleShape)
                    .background(KnobCream, CircleShape)
                    .semantics {
                        role = Role.Button
                        contentDescription = answer
                        onClick(answer) {
                            onAnswer()
                            true
                        }
                    },
                Alignment.Center,
            ) {
                Icon(painterResource(BubbleIcons.Call), contentDescription = null, Modifier.size(knob * 0.4f), tint = AnswerGreen)
            }
        }
    }
}

/** A second call: decline it, put the first on hold and answer, or end the first and answer. */
@Composable
private fun SecondCallButtons(
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onEndAndAnswer: (() -> Unit)?,
    g: GlassColors,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().glass(g, RoundedCornerShape(40.dp)).padding(10.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        SecondCallButton(stringResource(R.string.call_decline), BubbleIcons.EndCall, EndRed, Color.White, onDecline)
        SecondCallButton(stringResource(R.string.ring_hold_answer), BubbleIcons.Hold, AnswerGreen, Color.White, onAnswer)
        if (onEndAndAnswer != null) {
            SecondCallButton(stringResource(R.string.ring_end_answer), BubbleIcons.Call, g.glass, g.text, onEndAndAnswer)
        }
    }
}

@Composable
private fun RowScope.SecondCallButton(
    label: String,
    icon: Int,
    bg: Color,
    ink: Color,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .weight(1f)
            .squashClickable(Modifier.clip(RoundedCornerShape(30.dp)).background(bg, RoundedCornerShape(30.dp)), onClick = onClick)
            .semantics { role = Role.Button }
            .heightIn(min = 64.dp)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp), tint = ink)
        Text(label, color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val CARD = RoundedCornerShape(26.dp)
private const val NAME_SIZE = 34f

// Measured from the owner's iOS 27 incoming picture, as shares of the screen's width (_W) or height (_Y).
private const val HEADER_Y = 0.147f
private const val NAME_Y = 0.188f
private const val KEYS_Y = 0.715f
private const val LABELS_Y = 0.758f
private const val DOCK_Y = 0.866f
private const val DOCK_LOWEST = 0.918f
private const val SIDE_KEY_W = 0.109f
private const val DECLINE_W = 0.15f
private const val TRACK_LEFT = 0.088f
private const val TRACK_H = 0.227f
private const val KNOB_W = 0.198f
private const val KNOB_GAP = 0.014f
private const val TEXT_WIDTH = 0.88f
private const val HEADER_SIZE = 20f
private const val KEY_LABEL_SIZE = 15f
private const val KEY_GLYPH = 0.46f

/** One sweep of light across "slide to answer", as on iOS. */
private const val SHINE_MS = 2600

/** The words are gone by the time the knob is half way across. */
private const val WORDS_FADE = 2f
private val DOCK = 86.dp
private val DOCK_PAD = 5.dp
private val KNOB = 76.dp

/** How much of the name's last line the head rises into, as on iOS 27. */
private const val HEAD_INTO_NAME = 0.42f

/** The shoulders run this far under the buttons before they fade out. */
private const val FADE_UNDER_BUTTONS_PX = 120f

/** Apple's warm white knob; the phone on it is green. */
private val KnobCream = Color(0xFFFBF8EE)
private const val NUDGE_DP = 12f
private const val FAR_ENOUGH = 0.8f
