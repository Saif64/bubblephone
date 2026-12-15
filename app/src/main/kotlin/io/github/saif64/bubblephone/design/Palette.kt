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
        light = true,
    )

/** Plum after dark. */
val NightPalette =
    Palette(
        background = Color(0xFF3D112D),
        surface = Color(0xFF5A2145),
        border = Color(0xFF75395D),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFE6C4D6),
        headline = Color(0xFFFFC2A8),
        accent = Color(0xFFFFC2A8),
        onAccent = Color(0xFF111113),
        link = Color(0xFFFFC2A8),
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
