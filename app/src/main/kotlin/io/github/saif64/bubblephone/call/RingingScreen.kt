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
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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

/** Screens 7, 9, 12, 18, 19 and 21 to 23: the name is the picture, or the photo sits in a turned shape. */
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
        // Whatever the buttons leave over. The echoes go first when it is little.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            when {
                !known -> Number(title, call, maxHeight)
                photo != null -> PhotoAndName(title, photo, call, maxHeight)
                else -> EchoingName(title, colors, maxHeight, top = if (words.note != null) 0.dp else 14.dp)
            }
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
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
            words.line?.let {
                Text(
                    it,
                    Modifier.padding(start = 2.dp, end = 2.dp, top = if (words.note != null) 18.dp else 0.dp),
                    color = colors.text,
                    fontSize = if (words.note != null) 15.sp else 16.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 1.4.em,
                )
            }
            Row(
                Modifier.padding(top = 20.dp, bottom = 14.dp).horizontalScroll(rememberScrollState()),
                Arrangement.spacedBy(8.dp),
            ) {
                for (reply in words.replies) ReplyButton(reply, colors) { onReply(reply) }
            }
            SlideBar(colors, round = !known, onAnswer, onDecline)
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

/** The name, with three echoes behind it that arrive one by one. */
@Composable
private fun EchoingName(
    name: String,
    colors: CallColors,
    height: Dp,
    top: Dp,
) {
    val fitted = rememberFitted(name, NAME_WIDTH, MAX_NAME)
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

/** The photo in its shape over two turned copies, with the name across its foot. */
@Composable
private fun PhotoAndName(
    name: String,
    photo: ImageBitmap,
    call: LiveCall,
    height: Dp,
) {
    val colors = call.colors
    val fitted = rememberFitted(name, NAME_WIDTH, MAX_PHOTO_NAME)
    val scale = ((height - fitted.height) / PHOTO_NAME_TOP).coerceIn(0.2f, 1f)
    BoxWithConstraints(Modifier.fillMaxSize().semantics { contentDescription = name }) {
        val left = (maxWidth - MOCKUP_WIDTH * scale) / 2

        @Composable
        fun copy(
            size: Dp,
            turn: Float,
            color: Color,
            arrived: State<Float>,
        ) = Box(
            Modifier
                .offset(left + (MOCKUP_WIDTH - size) / 2 * scale, (PHOTO_CENTRE - size / 2) * scale)
                .size(size * scale)
                .graphicsLayer {
                    scaleX = 0.8f + 0.2f * arrived.value
                    scaleY = scaleX
                }.background(color, call.shape.shape.copy(turn = turn)),
        )
        copy(366.dp, 0.5f, colors.echoes[1], arrival(2))
        copy(344.dp, 0.25f, colors.echoes[2], arrival(1))
        Image(
            photo,
            contentDescription = null,
            Modifier
                .offset(left + (MOCKUP_WIDTH - PHOTO) / 2 * scale, (PHOTO_CENTRE - PHOTO / 2) * scale)
                .size(PHOTO * scale)
                .clip(call.shape.shape),
            contentScale = ContentScale.Crop,
        )
        Lines(fitted, colors.text, Modifier.offset(NAME_LEFT, PHOTO_NAME_TOP * scale))
    }
}

/** A stranger has no colour and no echoes: just the number, large. */
@Composable
private fun Number(
    title: String,
    call: LiveCall,
    height: Dp,
) {
    val lines = remember(call.number, title) { call.number?.let(::numberLines) ?: title.split(' ') }
    val widest = rememberFitted(lines.maxBy { it.length }, NAME_WIDTH, MAX_NUMBER)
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
            .rotate(-1.2f)
            .paper()
            .padding(start = 17.dp, end = 17.dp, top = 15.dp, bottom = 16.dp),
    ) {
        Text(label, color = PaperSoft, fontSize = 13.sp)
        Text(
            text,
            Modifier.padding(top = 3.dp),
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
            .squashClickable(Modifier.clip(RoundedCornerShape(23.dp)).background(colors.reply), onClick = onClick)
            .heightIn(min = 46.dp)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        Alignment.Center,
    ) {
        Text(text, color = colors.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

/** Slide the knob right to answer or left to decline. Both words are buttons too. */
@Composable
private fun SlideBar(
    colors: CallColors,
    round: Boolean,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val knob = remember { Animatable(0f) }
    val back = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    // Right is always Answer, whichever way the language reads.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(84.dp)
                .background(colors.bar, RoundedCornerShape(42.dp))
                .padding(horizontal = 12.dp),
            Alignment.Center,
        ) {
            val reach = constraints.maxWidth / 2f - constraints.maxHeight / 2f
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BarButton(stringResource(R.string.call_decline), onDecline, Modifier.weight(1f), BubbleIcons.Close, iconFirst = true)
                Box(Modifier.size(72.dp))
                BarButton(stringResource(R.string.call_answer), onAnswer, Modifier.weight(1f), BubbleIcons.Chevron, iconFirst = false)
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
                    ).size(if (round) 66.dp else 72.dp)
                    .background(colors.knob, if (round) CircleShape else KnobShape)
                    .clearAndSetSemantics {},
                Alignment.Center,
            ) {
                Icon(
                    painterResource(BubbleIcons.Call),
                    contentDescription = null,
                    Modifier.size(if (round) 27.dp else 28.dp),
                    tint = colors.bar,
                )
            }
        }
    }
}

@Composable
private fun BarButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    icon: Int,
    iconFirst: Boolean,
) {
    Row(
        modifier.height(60.dp).clip(RoundedCornerShape(30.dp)).clickable(role = Role.Button, onClick = onClick),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        val mark = @Composable { Icon(painterResource(icon), contentDescription = null, Modifier.size(19.dp), tint = Color.White) }
        if (iconFirst) mark()
        Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        if (!iconFirst) mark()
    }
}

// The mockup's measures. Heights count from the foot of the 20 dp header line, 64 dp down the screen.
private val MOCKUP_WIDTH = 390.dp
private val NAME_LEFT = 14.dp
private val NAME_WIDTH = 358.dp
private val MAX_NAME = 158.dp
private val MAX_PHOTO_NAME = 122.dp
private val MAX_NUMBER = 84.dp
private const val NUMBER_LINE = 0.94f
private val NUMBER_TOP = 28.dp
private val PHOTO = 322.dp
private val PHOTO_CENTRE = 190.dp
private val PHOTO_NAME_TOP = 332.dp
private const val ECHO_DELAY_MS = 120L
private const val FAR_ENOUGH = 0.6f
