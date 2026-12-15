package io.github.saif64.bubblephone.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import io.github.saif64.bubblephone.testing.PHONE
import io.github.saif64.bubblephone.testing.PHONE_SMALL
import io.github.saif64.bubblephone.testing.snap
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The shared pieces on one page: type, colours, avatar, icon and button. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DesignScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    @Config(qualifiers = PHONE)
    fun design_412x915() = compose.snap { Pieces() }

    @Test
    @Config(qualifiers = PHONE)
    fun design_412x915_night() = compose.snap(mode = ThemeMode.Night) { Pieces() }

    @Test
    @Config(qualifiers = PHONE_SMALL)
    fun design_360x800_font130() = compose.snap(fontScale = 1.3f) { Pieces() }
}

@Composable
private fun Pieces() {
    Column(
        Modifier.fillMaxSize().background(BubbleColors.Background).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Nobody is waiting on you.", style = BubbleType.headline(35f), color = BubbleColors.Headline)
        Text("You talked for 59 minutes today, with four people.", color = BubbleColors.TextSecondary)
        for (name in listOf("Rafi Ahmed", "আম্মু", "01700 000000")) {
            val card = RoundedCornerShape(18.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(BubbleColors.Surface, card)
                    .border(1.dp, BubbleColors.Border, card)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(name, photoUri = null, size = 38.dp)
                Text(name, Modifier.weight(1f), color = BubbleColors.TextPrimary)
                Icon(painterResource(BubbleIcons.Call), contentDescription = null, tint = BubbleColors.Accent)
            }
        }
        PrimaryButton("Call back", onClick = {})
    }
}
