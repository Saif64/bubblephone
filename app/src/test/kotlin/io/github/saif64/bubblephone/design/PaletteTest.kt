package io.github.saif64.bubblephone.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {
    @Test
    fun `auto follows the phone, day and night don't`() {
        assertEquals(NightPalette, paletteOf(ThemeMode.Auto, systemDark = true))
        assertEquals(DayPalette, paletteOf(ThemeMode.Auto, systemDark = false))
        assertEquals(DayPalette, paletteOf(ThemeMode.Day, systemDark = true))
        assertEquals(NightPalette, paletteOf(ThemeMode.Night, systemDark = false))
    }

    /** The spec's accessibility rule: text contrast of at least 4.5:1. */
    @Test
    fun `text is readable by day and by night`() {
        for (palette in listOf(DayPalette, NightPalette)) {
            for (ground in listOf(palette.background, palette.surface)) {
                for (text in listOf(palette.textPrimary, palette.textSecondary, palette.headline)) {
                    assertTrue("$text on $ground", contrast(text, ground) >= 4.5f)
                }
            }
            assertTrue("accent of $palette", contrast(palette.onAccent, palette.accent) >= 4.5f)
        }
    }

    @Test
    fun `avatar letters are readable on every colour`() {
        for (ground in AvatarColors + avatarColor("01711")) {
            assertTrue("letter on $ground", contrast(readableOn(ground), ground) >= 4.5f)
        }
    }

    private fun contrast(
        a: Color,
        b: Color,
    ): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
