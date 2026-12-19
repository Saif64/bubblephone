package io.github.saif64.bubblephone.call

import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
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
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.EndRed
import io.github.saif64.bubblephone.design.GlassColors
import io.github.saif64.bubblephone.design.aurora
import io.github.saif64.bubblephone.design.glass
import io.github.saif64.bubblephone.design.glassColors
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.design.tintedBy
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
 * The "Fluid cloud" ringing screen, picked on 2026-12-19 (ringing board, option 6). Everything about the caller sits in
 * one frosted capsule; the rest is calm sky in the caller's colour, or grey for a stranger.
 *
 * A saved contact with a photo gets the photo across the top two thirds, with the capsule under the face. Without a
 * photo their first letter stands large in their shape. A stranger gets a tag, and a large mark of the same kind, so
 * every caller has a screen of their own. Decline is a tap on the red pill; Answer slides along the dock, so a pocket never
 * picks up. A second call offers Decline, Hold and answer, and End and answer.
 */
@Composable
fun RingingScreen(
    title: String,
    call: LiveCall,
    photo: ImageBitmap?,
    words: RingingWords,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onReply: (String) -> Unit,
    onEndAndAnswer: (() -> Unit)? = null,
) {
    val g = glassColors
    val hero = words.kind == CallerKind.Known && words.onLine == null
    val heroPhoto = if (hero) photo else null
    BoxWithConstraints(
        Modifier.fillMaxSize().aurora(
            g.tintedBy(
                call.colors.ground,
                call.colors.echoes.lastOrNull() ?: call.colors.ground,
                call.colors == StrangerColors,
            ),
        ),
    ) {
        if (heroPhoto != null) PhotoBehind(heroPhoto, maxHeight * PHOTO_SHARE)
        Column(Modifier.fillMaxSize().padding(callPadding()).padding(horizontal = SIDE)) {
            words.onLine?.let { OnLinePill(it, g) }
            if (heroPhoto != null) Spacer(Modifier.weight(1f))
            Cloud(title, call, words, big = heroPhoto != null || words.onLine == null, g = g)
            if (heroPhoto == null) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                    val side = minOf(maxWidth * 0.56f, maxHeight - 24.dp, if (words.onLine == null) LETTER_BOX else SECOND_BOX)
                    if (side >= SMALLEST_LETTER) Mark(title, call, words.kind, photo, side, g)
                }
            }
            if (words.onLine != null) {
                SecondCallButtons(onAnswer, onDecline, onEndAndAnswer, g, Modifier.padding(top = 12.dp))
            } else {
                if (words.replies.isNotEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 14.dp),
                        Arrangement.spacedBy(8.dp),
                        Alignment.CenterHorizontally,
                    ) {
                        for (reply in words.replies.take(2)) ReplyButton(reply, g) { onReply(reply) }
                    }
                }
                DeclinePill(onDecline, Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp))
                AnswerDock(onAnswer, g)
            }
        }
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

/** Their photo across the top, fading into the sky so the capsule and the dock sit on calm ground. */
@Composable
private fun PhotoBehind(
    photo: ImageBitmap,
    height: Dp,
) {
    Box(Modifier.fillMaxWidth().height(height)) {
        Image(
            photo,
            contentDescription = null,
            Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    // The photo itself fades out, so the sky shows through and there is no edge.
                    drawRect(Brush.verticalGradient(0.5f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
                },
            contentScale = ContentScale.Crop,
            alignment = FaceAlignment,
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.18f), 0.3f to Color.Transparent)))
    }
}

/** The one glass capsule: what kind of call, which SIM, who, and what you meant to say. */
@Composable
private fun Cloud(
    title: String,
    call: LiveCall,
    words: RingingWords,
    big: Boolean,
    g: GlassColors,
) {
    val stranger = words.kind != CallerKind.Known
    val shown =
        if (words.kind == CallerKind.Known || words.kind == CallerKind.Locked) {
            title
        } else {
            call.number?.let { numberLines(it).joinToString(" ") } ?: title
        }
    Column(
        Modifier
            .fillMaxWidth()
            .glass(g, CLOUD)
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 18.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(
                words.header,
                Modifier.weight(1f, fill = false).padding(end = 8.dp),
                color = g.soft,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            call.sim?.let { SimLabel(it, g.soft) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                if (stranger) Tag(words.kind)
                Text(
                    shown,
                    Modifier.semantics {
                        heading()
                        contentDescription = title
                    },
                    color = g.text,
                    fontSize = if (big) 28.sp else 22.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 1.15.em,
                    letterSpacing = (-0.01).em,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                words.line?.let { Text(it, color = g.soft, fontSize = 14.sp, lineHeight = 1.4.em, maxLines = 2) }
            }
        }
        words.note?.let { NoteChip(it, g) }
        words.clue?.let { ClueLine(it, words.clueTime, g) }
    }
}

/**
 * The large piece in the middle, settling in on the expressive spring: their photo or first letter in their shape,
 * or for a stranger the icon of their kind in its tag colour, so a stranger's screen is never empty.
 */
@Composable
private fun Mark(
    title: String,
    call: LiveCall,
    kind: CallerKind,
    photo: ImageBitmap?,
    side: Dp,
    g: GlassColors,
) {
    val arrived = arrival()
    val settle =
        Modifier
            .size(side)
            .graphicsLayer {
                scaleX = 0.85f + 0.15f * arrived.value
                scaleY = scaleX
                rotationZ = -8f * (1f - arrived.value)
            }.clearAndSetSemantics {}
    when {
        kind == CallerKind.Known && photo != null -> {
            Image(
                photo,
                contentDescription = null,
                settle.clip(call.shape.shape),
                contentScale = ContentScale.Crop,
                alignment = FaceAlignment,
            )
        }

        kind == CallerKind.Known -> {
            Box(settle.background(call.colors.ground, call.shape.shape), Alignment.Center) {
                val size = with(LocalDensity.current) { (side * 0.46f).toSp() }
                Text(firstLetter(title), color = call.colors.text, style = BubbleType.headline(72f, 1f).copy(fontSize = size), maxLines = 1)
            }
        }

        else -> {
            val (bg, ink) = tagColors(kind, g.light)
            Box(settle.background(bg, PhotoShape.Cookie.shape), Alignment.Center) {
                Icon(painterResource(iconFor(kind)), contentDescription = null, Modifier.size(side * 0.34f), tint = ink)
            }
        }
    }
}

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

private fun iconFor(kind: CallerKind): Int =
    when (kind) {
        CallerKind.Known, CallerKind.Locked, CallerKind.Private -> BubbleIcons.Lock
        CallerKind.New -> BubbleIcons.Strangers
        CallerKind.Seen -> BubbleIcons.Calls
        CallerKind.Delivery -> BubbleIcons.Parcel
        CallerKind.Spam -> BubbleIcons.Block
        CallerKind.Short -> BubbleIcons.People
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

private fun firstLetter(title: String) = title.firstOrNull { it.isLetter() }?.uppercase() ?: "?"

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

/** Decline is one tap on a soft red pill, above the dock. */
@Composable
private fun DeclinePill(
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val g = glassColors
    val decline = stringResource(R.string.call_decline)
    val ink = if (g.light) DeclineInkLight else DeclineInkDark
    Row(
        modifier
            .squashClickable(
                Modifier.clip(CircleShape).background(EndRed.copy(alpha = if (g.light) 0.12f else 0.18f), CircleShape),
                onClickLabel = decline,
                onClick = onDecline,
            ).semantics { role = Role.Button }
            .heightIn(min = 48.dp)
            .padding(horizontal = 20.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(BubbleIcons.EndCall), contentDescription = null, Modifier.size(18.dp), tint = ink)
        Text(decline, color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

private val DeclineInkLight = Color(0xFFB42318)
private val DeclineInkDark = Color(0xFFFF5C52)

/**
 * The glass dock: slide the green knob most of the way right to answer, so a touch in a pocket does nothing. It hops
 * right once when the call arrives to show the way. TalkBack answers it with a tap.
 */
@Composable
private fun AnswerDock(
    onAnswer: () -> Unit,
    g: GlassColors,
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
            Modifier
                .fillMaxWidth()
                .height(DOCK)
                .glass(g, CircleShape)
                .onSizeChanged { far = (it.width - with(density) { (KNOB + DOCK_PAD * 2).toPx() }).coerceAtLeast(1f) }
                .padding(horizontal = DOCK_PAD),
            Alignment.CenterStart,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = KNOB).clearAndSetSemantics {},
                Arrangement.Center,
                Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.ring_slide_to_answer), color = g.soft, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Icon(painterResource(BubbleIcons.Chevron), contentDescription = null, Modifier.size(16.dp), tint = g.soft)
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
                    ).size(KNOB)
                    .background(AnswerGreen, CircleShape)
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
                Icon(painterResource(BubbleIcons.Call), contentDescription = null, Modifier.size(26.dp), tint = Color.White)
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

private val CLOUD = RoundedCornerShape(36.dp)
private val SIDE = 14.dp
private const val PHOTO_SHARE = 0.66f
private val LETTER_BOX = 200.dp
private val SMALLEST_LETTER = 96.dp
private val SECOND_BOX = 150.dp
private val DOCK = 76.dp
private val DOCK_PAD = 8.dp
private val KNOB = 60.dp
private const val NUDGE_DP = 12f
private const val FAR_ENOUGH = 0.8f

/** A face sits in the upper part of most photos. */
private val FaceAlignment = BiasAlignment(0f, -0.4f)
