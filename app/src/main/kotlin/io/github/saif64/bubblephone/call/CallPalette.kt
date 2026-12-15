package io.github.saif64.bubblephone.call

import androidx.compose.ui.graphics.Color
import kotlin.random.Random

/** A call screen's colours. The echoes go from far to near. [reply] lies on [ground]. */
data class CallColors(
    val ground: Color,
    val echoes: List<Color>,
    val text: Color,
    val bar: Color,
    val knob: Color,
    val reply: Color,
)

/** The seven palettes a known caller can ring in (spec, "Colour"). */
enum class CallPalette(
    val colors: CallColors,
) {
    Coral(colors(0xFFFF6242, 0xFFF65A3B, 0xFFE24A2C, 0xFFB93519, 0xFF111113, 0xFF111113, 0xFFD4F54A, 0.34f)),
    Violet(colors(0xFF4C1FD1, 0xFF5D33E3, 0xFF8259FF, 0xFFFF8FD0, 0xFFFFE8F6, 0xFF17044F, 0xFFFF8FD0, 0.20f)),
    Pink(colors(0xFFFF9CC8, 0xFFFF86BA, 0xFFF0579C, 0xFFC2146A, 0xFF4A0029, 0xFF4A0029, 0xFFFFD0A8, 0.42f)),
    Mint(colors(0xFF86ECC8, 0xFF6BDCB4, 0xFF2BBD90, 0xFF0B7A5C, 0xFF00291D, 0xFF00291D, 0xFFCDB8FF, 0.50f)),
    Forest(colors(0xFF006B4F, 0xFF0B7F61, 0xFF23A37F, 0xFFFFB38A, 0xFFEAFFF3, 0xFF00261B, 0xFFFFB38A, 0.13f)),
    Berry(colors(0xFF8C0F4F, 0xFFA81F63, 0xFFDC4684, 0xFFFFB59E, 0xFFFFE9E0, 0xFF33001B, 0xFFFFB59E, 0.20f)),
    Sky(colors(0xFFA5CCFF, 0xFF8FBDFF, 0xFF5B97FF, 0xFF2D4BFF, 0xFF06154F, 0xFF06154F, 0xFFFF9A7A, 0.45f)),
}

/** Grey is a stranger and is never shuffled. */
val StrangerColors =
    CallColors(
        ground = Color(0xFFD9D9D2),
        echoes = emptyList(),
        text = Color(0xFF111113),
        bar = Color(0xFF111113),
        knob = Color(0xFFD4F54A),
        reply = Color.White,
    )

/** A random palette, never the [last] one used. */
fun nextPalette(
    last: CallPalette?,
    random: Random = Random,
): CallPalette = (CallPalette.entries - setOfNotNull(last)).random(random)

private fun colors(
    ground: Long,
    far: Long,
    middle: Long,
    near: Long,
    text: Long,
    bar: Long,
    knob: Long,
    replyAlpha: Float,
) = CallColors(
    Color(ground),
    listOf(Color(far), Color(middle), Color(near)),
    Color(text),
    Color(bar),
    Color(knob),
    Color.White.copy(alpha = replyAlpha),
)
