package io.github.saif64.bubblephone.testing

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.saif64.bubblephone.design.BubbleTheme
import io.github.saif64.bubblephone.design.ThemeMode
import org.robolectric.RuntimeEnvironment

/** Renders [content] in bubblePhone's theme and compares it with the approved golden. */
fun ComposeContentTestRule.snap(
    fontScale: Float = 1f,
    mode: ThemeMode = ThemeMode.Day,
    content: @Composable () -> Unit,
) {
    RuntimeEnvironment.setFontScale(fontScale)
    setContent { BubbleTheme(mode) { content() } }
    // Past the entrances, so a picture shows the settled screen.
    mainClock.advanceTimeBy(5_000)
    onRoot().captureRoboImage()
}

const val PHONE_SMALL = "w360dp-h800dp-xxhdpi"
const val PHONE = "w412dp-h915dp-xxhdpi"

/** The mockups' own size, so a golden lies exactly over its picture in `design/screens`. */
const val MOCKUP = "w390dp-h844dp-xhdpi"
