package io.github.saif64.bubblephone.home

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.call.HeroText
import io.github.saif64.bubblephone.call.rememberFitted
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.PhotoChip
import io.github.saif64.bubblephone.design.PhotoChipInk
import io.github.saif64.bubblephone.design.PillButton
import io.github.saif64.bubblephone.design.avatarColor
import io.github.saif64.bubblephone.design.glassColors
import io.github.saif64.bubblephone.design.heroFrom
import io.github.saif64.bubblephone.design.heroPick
import io.github.saif64.bubblephone.design.initialOf
import io.github.saif64.bubblephone.design.personHeroKey
import io.github.saif64.bubblephone.design.rememberPhoto
import io.github.saif64.bubblephone.design.squashClickable
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/** One card in Home's stack: someone who rang, or someone you said you would call. */
data class StackCard(
    val key: String,
    val number: String,
    val name: String,
    val photo: String?,
    /** "Missed twice, 9:12 and 9:31", or "You said 6 PM". */
    val why: String,
    /** The first thing on their "next time you talk" list. */
    val note: String?,
)

/**
 * Who is waiting on you as a stack of photo cards (approved board, 2026-12-18). The front one is the whole photo
 * with the name over its fade, and Call back and Text. Swipe it either way for the next; the next two peek out
 * underneath. Without a photo the card is the person's colour with their letter, large.
 */
@Composable
fun PhotoStack(
    cards: List<StackCard>,
    onCall: (String) -> Unit,
    onText: (String) -> Unit,
    onPerson: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (cards.isEmpty()) return
    val g = glassColors
    var front by rememberSaveable { mutableIntStateOf(0) }
    val count = cards.size
    val at = Math.floorMod(front, count)
    val card = cards[at]
    val scope = rememberCoroutineScope()
    val drag = remember { Animatable(0f) }
    val spring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val next = stringResource(R.string.home_next)
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(CARD + PEEK * 2)) {
            // The next two, smaller and fainter, peeking out under the front one.
            for (depth in 2 downTo 1) {
                if (count > depth) {
                    val behind = cards[(at + depth) % count]
                    Box(
                        Modifier
                            .padding(horizontal = PEEK * depth, vertical = 0.dp)
                            .padding(top = PEEK * depth)
                            .fillMaxWidth()
                            .height(CARD)
                            .alpha(if (depth == 1) 0.8f else 0.55f)
                            .clip(SHAPE)
                            .clearAndSetSemantics {},
                    ) {
                        Face(behind, CARD)
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(CARD)
                    .graphicsLayer {
                        translationX = drag.value
                        rotationZ = if (size.width > 0f) drag.value / size.width * TILT else 0f
                        shadowElevation = 18.dp.toPx()
                        shape = SHAPE
                        clip = true
                    }.pointerInput(count) {
                        if (count < 2) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                scope.launch {
                                    if (abs(drag.value) > size.width * FAR_ENOUGH) {
                                        drag.animateTo(sign(drag.value) * size.width * 1.2f, spring)
                                        front = Math.floorMod(front + 1, count)
                                        drag.snapTo(0f)
                                    } else {
                                        drag.animateTo(0f, spring)
                                    }
                                }
                            },
                            onDragCancel = { scope.launch { drag.animateTo(0f, spring) } },
                        ) { change, by ->
                            change.consume()
                            scope.launch { drag.snapTo(drag.value + by) }
                        }
                    }.semantics {
                        if (count > 1) {
                            customActions =
                                listOf(
                                    CustomAccessibilityAction(next) {
                                        front = Math.floorMod(front + 1, count)
                                        true
                                    },
                                )
                        }
                    }.heroPick("stack/${card.key}")
                    .squashClickable(Modifier, stringResource(R.string.home_open_person, card.name)) { onPerson(card.key) },
            ) {
                Box(Modifier.fillMaxSize().heroFrom(personHeroKey(card.key), "stack/${card.key}")) { Face(card, CARD) }
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.2f),
                            0.25f to Color.Transparent,
                            0.4f to Color.Transparent,
                            1f to Night.copy(alpha = 0.88f),
                        ),
                    ),
                )
                Row(
                    Modifier.fillMaxWidth().padding(14.dp),
                    Arrangement.SpaceBetween,
                    Alignment.CenterVertically,
                ) {
                    Chip(card.why, Modifier.weight(1f, fill = false))
                    if (count > 1) Chip(stringResource(R.string.home_stack_position, at + 1, count), Modifier.padding(start = 8.dp))
                }
                Column(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
                ) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val fitted = rememberFitted(card.name, maxWidth, NAME)
                        Column { for (line in fitted.lines) HeroText(line, fitted, Color.White) }
                    }
                    card.note?.let {
                        Text(
                            stringResource(R.string.home_note_line, it),
                            Modifier.padding(top = 2.dp),
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp)) {
                        PillButton(
                            stringResource(R.string.call_back),
                            { onCall(card.number) },
                            Color.White,
                            PhotoChipInk,
                            Modifier.weight(1f),
                            BubbleIcons.Call,
                            height = 52.dp,
                            size = 15.sp,
                        )
                        PillButton(
                            stringResource(R.string.call_text),
                            { onText(card.number) },
                            Color.White.copy(alpha = 0.16f),
                            Color.White,
                            Modifier.width(110.dp),
                            BubbleIcons.Text,
                            height = 52.dp,
                            size = 15.sp,
                            border = Color.White.copy(alpha = 0.3f),
                        )
                    }
                }
            }
        }
        if (count > 1) {
            Row(
                Modifier.fillMaxWidth().padding(top = 2.dp).heightIn(min = 20.dp),
                Arrangement.SpaceBetween,
                Alignment.CenterVertically,
            ) {
                val others = (1 until minOf(count, 3)).map { cards[(at + it) % count].name.substringBefore(' ') }
                Text(
                    stringResource(R.string.home_swipe_for, others.joinToString(stringResource(R.string.home_and))),
                    Modifier.weight(1f),
                    color = g.soft,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(Modifier.clearAndSetSemantics {}, Arrangement.spacedBy(4.dp)) {
                    for (i in 0 until minOf(count, 5)) {
                        val on = i == at % 5
                        Box(Modifier.size(if (on) 18.dp else 6.dp, 6.dp).background(if (on) g.text else g.track, RoundedCornerShape(3.dp)))
                    }
                }
            }
        }
    }
}

/** The photo, or the person's colour with their letter, filling the card. */
@Composable
private fun Face(
    card: StackCard,
    height: Dp,
) {
    val photo = rememberPhoto(card.photo, height)
    if (photo != null) {
        Image(photo, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = FaceAlignment)
    } else {
        val ground = avatarColor(card.name)
        BoxWithConstraints(Modifier.fillMaxSize().background(ground), BiasAlignment(0f, -0.5f)) {
            val size = with(LocalDensity.current) { (maxHeight * 0.42f).toSp() }
            Text(
                initialOf(card.name),
                Modifier.clearAndSetSemantics {},
                color = Color.White.copy(alpha = 0.9f),
                style = BubbleType.headline(96f, 1f).copy(fontSize = size),
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

/** A light chip on the photo. */
@Composable
private fun Chip(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .background(PhotoChip, RoundedCornerShape(15.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(text, color = PhotoChipInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val CARD = 330.dp
private val PEEK = 14.dp
private val NAME = 40.dp
private val SHAPE = RoundedCornerShape(32.dp)
private const val TILT = 8f
private const val FAR_ENOUGH = 0.28f

/** The fade under the words is night in both themes, so white words always read. */
private val Night = Color(0xFF060912)

/** A face sits in the upper part of most photos. */
private val FaceAlignment = BiasAlignment(0f, -0.4f)
