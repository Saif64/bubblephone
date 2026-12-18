package io.github.saif64.bubblephone.call

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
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
import io.github.saif64.bubblephone.design.PhotoChip
import io.github.saif64.bubblephone.design.PhotoChipInk
import io.github.saif64.bubblephone.design.aurora
import io.github.saif64.bubblephone.design.glass
import io.github.saif64.bubblephone.design.glassColors
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.design.tintedBy
import io.github.saif64.bubblephone.phone.Sim
import io.github.saif64.bubblephone.text.Clue
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
)

/**
 * The ringing screen from the approved board (2026-12-18). A known caller's photo fills the top and fades into the
 * ground; without a photo their first letter sits in their shape on frosted glass. A stranger has only the number,
 * large. Under the name: one line, the note you left, what a delivery text said, the quick replies, then red Decline
 * and the green Answer, which you swipe up so a phone in a pocket never picks up.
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
) {
    val g = glassColors
    val known = call.contact.name != null
    BoxWithConstraints(
        Modifier.fillMaxSize().aurora(
            g.tintedBy(
                call.colors.ground,
                call.colors.echoes.lastOrNull() ?: call.colors.ground,
                call.colors == StrangerColors,
            ),
        ),
    ) {
        val full = maxHeight
        if (photo != null && known) {
            Box(Modifier.fillMaxWidth().height(full * PHOTO_SHARE)) {
                Image(photo, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = FaceAlignment)
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.25f),
                            0.2f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1f to g.ground,
                        ),
                    ),
                )
            }
        }
        Column(Modifier.fillMaxSize().padding(callPadding())) {
            val header = listOfNotNull(words.header, call.sim?.label).joinToString(" \u00B7 ")
            Box(Modifier.fillMaxWidth(), Alignment.Center) {
                Box(
                    Modifier
                        .then(if (photo != null && known) Modifier.background(PhotoChip, CHIP) else Modifier.glass(g, CHIP))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        header,
                        color = if (photo != null && known) PhotoChipInk else g.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                if (known && photo == null) {
                    val side = minOf(maxWidth * 0.5f, maxHeight - 24.dp, LETTER_BOX)
                    if (side >= SMALLEST_LETTER) Letter(title, call, side, g)
                }
            }
            Column(Modifier.padding(horizontal = SIDE), Arrangement.spacedBy(10.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (known) {
                        val fitted = rememberFitted(title, maxWidth, MAX_NAME)
                        Column(Modifier.semantics(mergeDescendants = true) { heading() }) {
                            for (part in fitted.lines) HeroText(part, fitted, g.text)
                        }
                    } else {
                        Number(title, call, maxWidth, g)
                    }
                }
                words.line?.let { Text(it, color = g.soft, fontSize = 15.sp, lineHeight = 1.4.em, maxLines = 2) }
                words.note?.let { NoteChip(it, g) }
                words.clue?.let {
                    ClueCard(it, words.clueTime)
                    Text(
                        stringResource(R.string.clue_warning, it.text.sender),
                        Modifier.padding(horizontal = 2.dp),
                        color = g.soft,
                        fontSize = 14.sp,
                        lineHeight = 1.45.em,
                    )
                }
                if (words.replies.isNotEmpty()) {
                    Row(
                        Modifier.padding(top = 4.dp).horizontalScroll(rememberScrollState()),
                        Arrangement.spacedBy(8.dp),
                    ) {
                        for (reply in words.replies) ReplyButton(reply, g) { onReply(reply) }
                    }
                }
                Buttons(onAnswer, onDecline, Modifier.padding(top = 14.dp))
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

/** Their first letter, large, in their shape on frosted glass. */
@Composable
private fun Letter(
    title: String,
    call: LiveCall,
    side: Dp,
    g: GlassColors,
) {
    val arrived = arrival()
    Box(
        Modifier
            .size(side)
            .graphicsLayer {
                scaleX = 0.85f + 0.15f * arrived.value
                scaleY = scaleX
                rotationZ = -8f * (1f - arrived.value)
            }.glass(g, call.shape.shape)
            .clearAndSetSemantics {},
        Alignment.Center,
    ) {
        val letter = title.firstOrNull { it.isLetter() }?.uppercase() ?: "?"
        val size = with(LocalDensity.current) { (side * 0.42f).toSp() }
        Text(letter, color = g.text, style = BubbleType.headline(72f, 1f).copy(fontSize = size), maxLines = 1)
    }
}

/** A stranger has no photo and no colour: just the number, large. */
@Composable
private fun Number(
    title: String,
    call: LiveCall,
    width: Dp,
    g: GlassColors,
) {
    val lines = remember(call.number, title) { call.number?.let(::numberLines) ?: title.split(' ') }
    val widest = rememberFitted(lines.maxBy { it.length }, width, MAX_NUMBER)
    Column(Modifier.semantics(mergeDescendants = true) { contentDescription = title }) {
        val fitted = FittedText(lines, widest.size, NUMBER_LINE)
        for (line in lines) HeroText(line, fitted, g.text, Modifier.clearAndSetSemantics {})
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

/** Up and back down as [t] goes from 0 to 1. */
private fun hop(t: Float): Float = 4f * t * (1f - t)

/** "You wanted to say", as a frosted chip with a note icon. */
@Composable
private fun NoteChip(
    text: String,
    g: GlassColors,
) {
    val label = stringResource(R.string.call_wanted_to_say)
    Row(
        Modifier
            .glass(g, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$label: $text" },
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(BubbleIcons.Note), contentDescription = null, Modifier.size(16.dp), tint = g.accent)
        Text(text, color = g.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, lineHeight = 1.35.em)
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
        Text(text, color = g.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * Red Decline on the left, a tap. The green Answer on the right, in the cookie shape: swipe it up to answer, so a
 * touch in a pocket does nothing. TalkBack can answer it with a tap.
 */
@Composable
private fun Buttons(
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val lift = remember { Animatable(0f) }
    val back = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val answer = stringResource(R.string.call_answer)
    val decline = stringResource(R.string.call_decline)
    val reach = with(LocalDensity.current) { REACH.toPx() }
    // One small hop up when the call arrives, to show which way it goes. A loop would never let the screen rest.
    val arrived = arrival()
    // Right is always Answer, whichever way the language reads.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier.fillMaxWidth().padding(horizontal = 8.dp), Arrangement.SpaceBetween, Alignment.Bottom) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .size(BUTTON)
                        .clip(CircleShape)
                        .background(EndRed)
                        .clickable(role = Role.Button, onClickLabel = decline, onClick = onDecline)
                        .semantics { contentDescription = decline },
                    Alignment.Center,
                ) {
                    Icon(painterResource(BubbleIcons.EndCall), contentDescription = null, Modifier.size(30.dp), tint = Color.White)
                }
                Text(decline, color = glassColors.soft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .offset { IntOffset(0, (lift.value - hop(arrived.value) * NUDGE_PX * density).roundToInt()) }
                        .draggable(
                            rememberDraggableState { delta ->
                                scope.launch { lift.snapTo((lift.value + delta).coerceIn(-reach, 0f)) }
                            },
                            Orientation.Vertical,
                            onDragStopped = {
                                if (-lift.value > reach * FAR_ENOUGH) onAnswer()
                                scope.launch { lift.animateTo(0f, back) }
                            },
                        ).size(BUTTON)
                        .background(AnswerGreen, PhotoShape.Cookie.shape)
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
                    Icon(painterResource(BubbleIcons.Call), contentDescription = null, Modifier.size(30.dp), tint = Color.White)
                }
                Text(
                    stringResource(R.string.call_swipe_up),
                    Modifier.clearAndSetSemantics {},
                    color = glassColors.soft,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private val CHIP = RoundedCornerShape(16.dp)
private val SIDE = 24.dp
private val MAX_NAME = 52.dp
private val MAX_NUMBER = 64.dp
private const val NUMBER_LINE = 0.94f
private const val PHOTO_SHARE = 0.6f
private val LETTER_BOX = 200.dp
private val SMALLEST_LETTER = 96.dp
private val BUTTON = 78.dp
private val REACH = 120.dp
private const val NUDGE_PX = 10f
private const val FAR_ENOUGH = 0.6f

/** A face sits in the upper part of most photos. */
private val FaceAlignment = BiasAlignment(0f, -0.4f)
