package io.github.saif64.bubblephone.call

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CallPaletteTest {
    @Test
    fun `200 shuffles never repeat the last one and reach all seven`() {
        val random = Random(7)
        var last: CallPalette? = null
        val seen = mutableSetOf<CallPalette>()
        repeat(200) {
            val next = nextPalette(last, random)
            assertNotEquals(last, next)
            seen += next
            last = next
        }
        assertEquals(CallPalette.entries.toSet(), seen)
    }

    @Test
    fun `text is readable on the ground, the reply buttons and the knob`() {
        for (colors in CallPalette.entries.map { it.colors } + StrangerColors) {
            assertTrue("ground of $colors", contrast(colors.text, colors.ground) >= 4.5f)
            assertTrue("reply of $colors", contrast(colors.text, colors.reply.compositeOver(colors.ground)) >= 4.5f)
            assertTrue("bar of $colors", contrast(Color.White, colors.bar) >= 4.5f)
            assertTrue("knob of $colors", contrast(colors.bar, colors.knob) >= 4.5f)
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
