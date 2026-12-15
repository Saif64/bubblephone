package io.github.saif64.bubblephone.design

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.github.saif64.bubblephone.testing.PHONE_SMALL
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class BubbleThemeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    @Config(qualifiers = PHONE_SMALL)
    fun `a narrow phone scales the layout but keeps 48 dp touch targets`() {
        var density = 0f
        var target = Size.Zero
        compose.setContent {
            BubbleTheme {
                density = LocalDensity.current.density
                target = with(LocalDensity.current) { LocalViewConfiguration.current.minimumTouchTargetSize.toSize() }
            }
        }
        compose.waitForIdle()
        assertEquals(3f * 360 / 390, density, 0.001f)
        assertEquals(3f * 48, target.width, 0.01f)
        assertEquals(3f * 48, target.height, 0.01f)
    }
}
