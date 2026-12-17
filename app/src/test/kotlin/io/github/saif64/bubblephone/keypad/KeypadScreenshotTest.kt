package io.github.saif64.bubblephone.keypad

import android.content.ComponentName
import android.telecom.PhoneAccountHandle
import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.github.saif64.bubblephone.data.Contact
import io.github.saif64.bubblephone.design.ThemeMode
import io.github.saif64.bubblephone.phone.Sim
import io.github.saif64.bubblephone.testing.MOCKUP
import io.github.saif64.bubblephone.testing.PHONE_SMALL
import io.github.saif64.bubblephone.testing.snap
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = MOCKUP)
class KeypadScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun keypad_06() = show()

    @Test
    fun keypad_night() = show(mode = ThemeMode.Night)

    @Test
    @Config(qualifiers = PHONE_SMALL)
    fun keypad_360x800_font130() = show("+8801711000001", fontScale = 1.3f)

    private fun show(
        typed: String = "7234",
        mode: ThemeMode = ThemeMode.Day,
        fontScale: Float = 1f,
    ) = compose.snap(fontScale, mode) {
        val handle = PhoneAccountHandle(ComponentName("a", "b"), "1")
        val rows =
            listOf(
                KeypadRow(KeypadMatch(Contact(1, "", "Rafi Ahmed", listOf("1")), "1", 0..3), "You called yesterday, 4 min"),
                KeypadRow(KeypadMatch(Contact(2, "", "Safia Noor", listOf("2")), "2", 0..3), "Called you in October"),
            )
        KeypadScreen(typed, rows, listOf(Sim(handle, "Personal", 0), Sim(handle, "Work", 1)), {
        }, {}, {}, { _, _ -> }, {}, hint = "You last called Rafi from Personal")
    }
}
