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
        background = Color(0xFFEEF1F5),
        surface = Color(0xFFFFFFFF),
        border = Color(0xFFDDE2EA),
        textPrimary = Color(0xFF111113),
        textSecondary = Color(0xFF55555C),
        headline = Color(0xFF111113),
        accent = Color(0xFF1D3CFF),
        onAccent = Color(0xFFFFFFFF),
        link = Color(0xFF1D3CFF),
        onAccentSoft = Color(0xFFE3E7FF),
        ink = Color(0xFF111113),
        onInk = Color(0xFFFFFFFF),
        missed = Color(0xFFE5322D),
        missedText = Color(0xFFC4211C),
        noAnswer = Color(0xFF8B8B92),
        firstSim = Color(0xFF2D4BFF),
        light = true,
    )

/** Night glass: deep navy with a periwinkle accent; lime stays for the call button. No pink, by day or by night. */
val NightPalette =
    Palette(
        background = Color(0xFF060912),
        surface = Color(0xFF141822),
        border = Color(0xFF262B36),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFB4B3AB),
        headline = Color(0xFFFFFFFF),
        accent = Color(0xFF7F9CFF),
        onAccent = Color(0xFF071A3A),
        link = Color(0xFFC9D3FF),
        onAccentSoft = Color(0xFF071A3A),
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
