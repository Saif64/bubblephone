package io.github.saif64.bubblephone.design

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

enum class ThemeMode { Day, Night, Auto }

/** The colours that change between day and night (`design/screens`, 01 and 02). [BubbleColors] reads them from [LocalPalette]. */
data class Palette(
    val background: Color,
    val surface: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val headline: Color,
    val accent: Color,
    val onAccent: Color,
    /** Small call icons in lists. */
    val link: Color,
    /** Smaller text on [accent]. */
    val onAccentSoft: Color,
    /** The solid button: Keypad. */
    val ink: Color,
    val onInk: Color,
    /** The outline and the words of a call you missed. */
    val missed: Color,
    val missedText: Color,
    /** The outline of a call nobody answered. */
    val noAnswer: Color,
    val firstSim: Color,
    val light: Boolean,
)

val DayPalette =
    Palette(
        background = Color(0xFFF3F3EE),
        surface = Color(0xFFFFFFFF),
        border = Color(0xFFDEDED6),
        textPrimary = Color(0xFF111113),
        textSecondary = Color(0xFF55555C),
        headline = Color(0xFF111113),
        accent = Color(0xFF2D4BFF),
        onAccent = Color(0xFFFFFFFF),
        link = Color(0xFF2D4BFF),
        onAccentSoft = Color(0xFFE3E7FF),
        ink = Color(0xFF111113),
        onInk = Color(0xFFFFFFFF),
        missed = Color(0xFFC23A1E),
        missedText = Color(0xFFB3311A),
        noAnswer = Color(0xFF8B8B92),
        firstSim = Color(0xFF2D4BFF),
        light = true,
    )

/** Ink after dark, with lime for what matters. No pink, by day or by night. */
val NightPalette =
    Palette(
        background = Color(0xFF111113),
        surface = Color(0xFF1D1D20),
        border = Color(0xFF2E2E33),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFB4B3AB),
        headline = Color(0xFFD4F54A),
        accent = Color(0xFFD4F54A),
        onAccent = Color(0xFF111113),
        link = Color(0xFFC9D3FF),
        onAccentSoft = Color(0xFF111113),
        ink = Color(0xFFD4F54A),
        onInk = Color(0xFF111113),
        missed = Color(0xFFFF7A45),
        missedText = Color(0xFFFFA366),
        noAnswer = Color(0xFF8E8D86),
        firstSim = Color(0xFF8FA3FF),
        light = false,
    )

fun paletteOf(
    mode: ThemeMode,
    systemDark: Boolean,
): Palette =
    when (mode) {
        ThemeMode.Day -> DayPalette
        ThemeMode.Night -> NightPalette
        ThemeMode.Auto -> if (systemDark) NightPalette else DayPalette
    }

/** White where it reaches 4.5:1 on [ground], otherwise black, which then always does. */
fun readableOn(ground: Color): Color = if (ground.luminance() <= 0.18f) Color.White else Color.Black

val LocalPalette = staticCompositionLocalOf { DayPalette }
