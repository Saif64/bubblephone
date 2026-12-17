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

/** The palettes; never pink (Saif, 2026-12-17). The six a known caller can ring in (spec, "Colour"). */
enum class CallPalette(
    val colors: CallColors,
) {
    // Ink over coral, not white: white over coral reads as pink.
    Coral(colors(0xFFFF6242, 0xFFF65A3B, 0xFFE24A2C, 0xFFB93519, 0xFF111113, 0xFF111113, 0xFFD4F54A, 0.14f, 0xFF111113)),
    Violet(colors(0xFF4C1FD1, 0xFF5D33E3, 0xFF8259FF, 0xFFB9A4FF, 0xFFF1EDFF, 0xFF17044F, 0xFFD4F54A, 0.20f)),
    Mint(colors(0xFF86ECC8, 0xFF6BDCB4, 0xFF2BBD90, 0xFF0B7A5C, 0xFF00291D, 0xFF00291D, 0xFFCDB8FF, 0.50f)),
    Forest(colors(0xFF006B4F, 0xFF0B7F61, 0xFF23A37F, 0xFFFFB38A, 0xFFEAFFF3, 0xFF00261B, 0xFFFFB38A, 0.13f)),
    Amber(colors(0xFFFFB627, 0xFFFFAA12, 0xFFF39200, 0xFFC76A00, 0xFF2B1700, 0xFF2B1700, 0xFFD4F54A, 0.45f)),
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
    replyOver: Long = 0xFFFFFFFF,
) = CallColors(
    Color(ground),
    listOf(Color(far), Color(middle), Color(near)),
    Color(text),
    Color(bar),
    Color(knob),
    Color(replyOver).copy(alpha = replyAlpha),
)
