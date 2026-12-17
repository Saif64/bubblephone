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
import androidx.compose.foundation.layout.requiredSize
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
import androidx.compose.ui.draw.rotate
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.phone.Sim
import io.github.saif64.bubblephone.text.Clue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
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
 * A known caller with a photo is the Incoming board: the photo in their shape over two turned copies, the name
 * under it. Without a photo, the name is the picture and echoes (screens 7, 18, 21). A stranger has only the
 * number, large (screen 9).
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
    val colors = call.colors
    val known = call.contact.name != null
    Column(Modifier.fillMaxSize().background(colors.ground).padding(callPadding())) {
        CallHeader(words.header, call.sim, colors)
        // Whatever the cards and the bar leave over. The photo shrinks first when it is little.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            when {
                !known -> Number(title, call, maxHeight, maxWidth - 32.dp)
                photo != null -> Caller(title, photo, words.line, call, maxWidth - SIDE * 2)
                else -> EchoingName(title, colors, maxHeight, maxWidth - 32.dp, top = if (words.note != null) 0.dp else 14.dp)
            }
        }
        Column(Modifier.padding(horizontal = SIDE)) {
            words.note?.let { NoteCard(stringResource(R.string.call_wanted_to_say), it) }
            words.clue?.let {
                ClueCard(it, words.clueTime)
                Text(
                    stringResource(R.string.clue_warning, it.text.sender),
                    Modifier.padding(start = 2.dp, end = 2.dp, top = 16.dp),
                    color = Color(0xFF44444B),
                    fontSize = 14.sp,
                    lineHeight = 1.45.em,
                )
            }
            // Under the photo it goes with the name; a name that fills the screen leaves it for here.
            if (photo == null || !known) {
                words.line?.let {
                    Text(
                        it,
                        Modifier.padding(start = 2.dp, end = 2.dp, top = if (words.note != null) 18.dp else 0.dp),
                        color = colors.text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 1.4.em,
                    )
                }
            }
            if (words.replies.isNotEmpty()) {
                Row(
                    Modifier.padding(top = 16.dp).horizontalScroll(rememberScrollState()),
                    Arrangement.spacedBy(8.dp),
                ) {
                    for (reply in words.replies) ReplyButton(reply, colors) { onReply(reply) }
                }
            }
            SlideBar(colors, onAnswer, onDecline, Modifier.padding(top = 16.dp))
            Text(
                stringResource(if (colors.knob == Lime) R.string.call_slide_lime else R.string.call_slide),
                Modifier.fillMaxWidth().padding(top = 10.dp),
                color = colors.text,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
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
internal fun CallHeader(
    text: String,
    sim: Sim?,
    colors: CallColors,
    photo: String? = null,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Row(Modifier.weight(1f, fill = false), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            if (photo != null) Avatar(text, photo, 36.dp)
            Text(text, color = colors.text, fontWeight = if (photo != null) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1)
        }
        if (sim != null) SimLabel(sim, colors.text, Modifier.padding(start = 12.dp))
    }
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

/** The shaped photo, the name under it and one line under that, centred as on the board. */
@Composable
private fun Caller(
    name: String,
    photo: ImageBitmap,
    line: String?,
    call: LiveCall,
    width: Dp,
) {
    val colors = call.colors
    val fitted = rememberFitted(name, width, MAX_NAME)
    Column(Modifier.fillMaxSize().padding(horizontal = SIDE), horizontalAlignment = Alignment.CenterHorizontally) {
        // Measured after the name and the line, so it gets only the room they leave.
        BoxWithConstraints(Modifier.weight(1f, fill = false), Alignment.Center) {
            val size = minOf(PHOTO, maxHeight - PHOTO_TOP - NAME_GAP - COPY_REACH, maxWidth - COPY_REACH * 2)
            if (size >= SMALLEST_PHOTO) {
                ShapedPhoto(photo, call, size, Modifier.padding(top = PHOTO_TOP + COPY_REACH, bottom = NAME_GAP))
            } else {
                Box(Modifier.height(PHOTO_TOP))
            }
        }
        Column(Modifier.semantics(mergeDescendants = true) { heading() }, horizontalAlignment = Alignment.CenterHorizontally) {
            for (part in fitted.lines) HeroText(part, fitted, colors.text)
        }
        line?.let {
            Text(
                it,
                Modifier.padding(top = 8.dp),
                color = colors.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 1.35.em,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

/** The photo in the caller's shape, over two copies turned 8 and 16 degrees. */
@Composable
private fun ShapedPhoto(
    photo: ImageBitmap,
    call: LiveCall,
    size: Dp,
    modifier: Modifier,
) {
    val colors = call.colors
    val shape = call.shape.shape
    val far = arrival(2)
    val near = arrival(1)
    Box(modifier.size(size), Alignment.Center) {
        @Composable
        fun copy(
            grow: Float,
            turn: Float,
            color: Color,
            arrived: State<Float>,
        ) = Box(
            Modifier
                .requiredSize(size * grow)
                .graphicsLayer {
                    // Turned and grown by the spring, so the copies fan out once and then stand still.
                    rotationZ = turn * arrived.value
                    scaleX = 0.8f + 0.2f * arrived.value
                    scaleY = scaleX
                }.background(color, shape),
        )
        copy(FAR_GROW, 16f, colors.echoes[1], far)
        copy(NEAR_GROW, 8f, colors.echoes[0], near)
        Image(
            photo,
            contentDescription = null,
            Modifier.size(size).clip(shape),
            contentScale = ContentScale.Crop,
            alignment = FaceAlignment,
        )
    }
}

/** The name, with three echoes behind it that arrive one by one. */
@Composable
private fun EchoingName(
    name: String,
    colors: CallColors,
    height: Dp,
    width: Dp,
    top: Dp,
) {
    val fitted = rememberFitted(name, width, MAX_ECHO_NAME)
    val room = height - top - fitted.height
    val echoes = (colors.echoes.size downTo 0).first { it == 0 || fitted.step * it <= room }
    val nameTop = top + fitted.step * echoes
    Box(Modifier.fillMaxSize().semantics { contentDescription = name }) {
        repeat(echoes) { i ->
            // Far to near: the farthest is drawn first and arrives last.
            val distance = echoes - i
            val arrived = arrival(distance)
            HeroText(
                fitted.lines.first(),
                fitted,
                colors.echoes[colors.echoes.size - distance],
                Modifier
                    .offset(NAME_LEFT, nameTop)
                    .graphicsLayer {
                        translationY = -fitted.step.toPx() * distance * arrived.value
                        alpha = arrived.value.coerceIn(0f, 1f)
                    }.clearAndSetSemantics {},
            )
        }
        Lines(fitted, colors.text, Modifier.offset(NAME_LEFT, nameTop))
    }
}

/** A stranger has no colour and no echoes: just the number, large. */
@Composable
private fun Number(
    title: String,
    call: LiveCall,
    height: Dp,
    width: Dp,
) {
    val lines = remember(call.number, title) { call.number?.let(::numberLines) ?: title.split(' ') }
    val widest = rememberFitted(lines.maxBy { it.length }, width, MAX_NUMBER)
    val size = minOf(widest.size, (height - NUMBER_TOP) / (NUMBER_LINE * lines.size))
    Lines(
        FittedText(lines, size, NUMBER_LINE),
        call.colors.text,
        Modifier.offset(16.dp, NUMBER_TOP).semantics(mergeDescendants = true) { contentDescription = title },
    )
}

@Composable
private fun Lines(
    fitted: FittedText,
    color: Color,
    modifier: Modifier,
) {
    Column(modifier.semantics { heading() }) {
        for (line in fitted.lines) HeroText(line, fitted, color)
    }
}

/** 0 to 1 on the expressive spring, later for copies farther away. Stands still with "Remove animations" on. */
@Composable
private fun arrival(distance: Int): State<Float> {
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) {
            progress.snapTo(1f)
        } else {
            delay(ECHO_DELAY_MS * distance)
            progress.animateTo(1f, spec)
        }
    }
    return progress.asState()
}

/** The slightly turned paper card. */
@Composable
internal fun NoteCard(
    label: String,
    text: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .rotate(-1.5f)
            .paper(18.dp)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Text(label, color = PaperSoft, fontSize = 13.sp)
        Text(
            text,
            Modifier.padding(top = 2.dp),
            color = PaperInk,
            style = BubbleType.headline(21f, 1.25f),
        )
    }
}

@Composable
private fun ReplyButton(
    text: String,
    colors: CallColors,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .squashClickable(Modifier.clip(RoundedCornerShape(22.dp)).background(colors.reply), onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        Alignment.Center,
    ) {
        Text(text, color = colors.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * Slide the round button right to answer or left to decline. Decline is a button too, and TalkBack can answer from
 * the round button, but a touch on it alone does nothing: a phone in a pocket must not pick up.
 */
@Composable
private fun SlideBar(
    colors: CallColors,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val knob = remember { Animatable(0f) }
    val back = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val answer = stringResource(R.string.call_answer)
    val big = BubbleType.headline(20f, 1f)
    // Right is always Answer, whichever way the language reads.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier
                .fillMaxWidth()
                .height(BAR)
                .background(colors.bar, RoundedCornerShape(BAR / 2))
                .padding(horizontal = 24.dp),
            Alignment.Center,
        ) {
            // From the middle to either end, less the knob's own half and a little of the bar's edge.
            val reach = constraints.maxWidth / 2f - with(LocalDensity.current) { (KNOB / 2 - 14.dp).toPx() }
            // Two equal halves around the knob, so it sits in the very middle whatever the words' lengths.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Row(
                        Modifier.height(56.dp).clip(RoundedCornerShape(28.dp)).clickable(role = Role.Button, onClick = onDecline),
                        Arrangement.spacedBy(8.dp),
                        Alignment.CenterVertically,
                    ) {
                        Icon(painterResource(BubbleIcons.Close), contentDescription = null, Modifier.size(18.dp), tint = Color.White)
                        Text(stringResource(R.string.call_decline), color = Color.White, style = big, maxLines = 1)
                    }
                    Text("\u2039 \u2039", Modifier.padding(end = 8.dp).clearAndSetSemantics {}, color = Hint, fontSize = 16.sp)
                }
                Box(Modifier.size(KNOB))
                Row(Modifier.weight(1f), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("\u203A \u203A", Modifier.padding(start = 8.dp).clearAndSetSemantics {}, color = Hint, fontSize = 16.sp)
                    Text(answer, Modifier.clearAndSetSemantics {}, color = Color.White, style = big, maxLines = 1)
                }
            }
            Box(
                Modifier
                    .offset { IntOffset(knob.value.roundToInt(), 0) }
                    .draggable(
                        rememberDraggableState { delta ->
                            scope.launch { knob.snapTo((knob.value + delta).coerceIn(-reach, reach)) }
                        },
                        Orientation.Horizontal,
                        onDragStopped = {
                            if (abs(knob.value) > reach * FAR_ENOUGH) {
                                if (knob.value > 0) onAnswer() else onDecline()
                            }
                            scope.launch { knob.animateTo(0f, back) }
                        },
                    ).size(KNOB)
                    .background(colors.knob, CircleShape)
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
                Icon(painterResource(BubbleIcons.Call), contentDescription = null, Modifier.size(26.dp), tint = colors.bar)
            }
        }
    }
}

// The Incoming board's measures, on a 390 dp wide screen.
private val SIDE = 20.dp
private val MAX_NAME = 92.dp
private val MAX_ECHO_NAME = 158.dp
private val NAME_LEFT = 14.dp
private val MAX_NUMBER = 84.dp
private const val NUMBER_LINE = 0.94f
private val NUMBER_TOP = 28.dp
private val PHOTO = 250.dp
private val SMALLEST_PHOTO = 96.dp
private val PHOTO_TOP = 16.dp
private val NAME_GAP = 22.dp

/** How far the farther copy reaches past the photo: 10 dp on 250. */
private val COPY_REACH = 10.dp
private const val FAR_GROW = 1.08f
private const val NEAR_GROW = 1.032f
private val BAR = 76.dp
private val KNOB = 60.dp
private val Hint = Color(0xFF7D7C78)
private val Lime = Color(0xFFD4F54A)

/** A face sits in the upper part of most photos. */
private val FaceAlignment = BiasAlignment(0f, -0.4f)
private const val ECHO_DELAY_MS = 120L
private const val FAR_ENOUGH = 0.6f
