package io.github.saif64.bubblephone.call

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.telecom.PhoneAccountHandle
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import io.github.saif64.bubblephone.data.ContactInfo
import io.github.saif64.bubblephone.data.NextTime
import io.github.saif64.bubblephone.design.ThemeMode
import io.github.saif64.bubblephone.phone.Sim
import io.github.saif64.bubblephone.testing.MOCKUP
import io.github.saif64.bubblephone.testing.PHONE_SMALL
import io.github.saif64.bubblephone.testing.snap
import io.github.saif64.bubblephone.text.ArrivedCode
import io.github.saif64.bubblephone.text.Clue
import io.github.saif64.bubblephone.text.Sms
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The call screens with the mockups' own content, at the mockups' own size. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = MOCKUP)
class CallScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val handle = PhoneAccountHandle(android.content.ComponentName("a", "b"), "1")
    private val personal = Sim(handle, "Personal", 0)
    private val work = Sim(handle, "Work", 1)
    private val busy = listOf("Can't talk, in a meeting", "I'll call at six")

    @Test
    fun violet_18() =
        ringing("Rafi", CallPalette.Violet, RingingWords("Incoming call", "You said you would call at six.", null, busy), sim = work)

    @Test
    fun pink_19() =
        ringing(
            "Nusrat",
            CallPalette.Pink,
            RingingWords("Incoming call", "You talked today, for 12 minutes.", null, listOf("On my way", "Call you tonight")),
            PhotoShape.Cookie,
            "19-call-pink",
        )

    @Test
    fun mint_21() =
        ringing("ছোট মামা", CallPalette.Mint, RingingWords("Incoming call", "You last talked yesterday, for 8 minutes.", null, busy))

    @Test
    fun forest_22() =
        ringing(
            "Bhaiya",
            CallPalette.Forest,
            RingingWords("Incoming call", "It's 3:41 at night in Toronto.", null, listOf("Is everything ok?", "I'll call at six")),
            PhotoShape.Clover,
            "22-call-forest",
        )

    @Test
    fun berry_23() =
        ringing(
            "Ammu",
            CallPalette.Berry,
            RingingWords("Incoming call", "Ask about Thursday's check-up.", null, busy),
            PhotoShape.Flower,
            "23-call-berry",
        )

    @Test
    fun coral_07() =
        ringing(
            "Ammu",
            CallPalette.Coral,
            RingingWords(
                "Incoming call",
                withKind("Mobile", "You last talked yesterday, for 24 minutes."),
                "Ask about Thursday's check-up",
                busy,
            ),
        )

    @Test
    fun stranger() =
        ringing(null, CallPalette.Sky, RingingWords("Not in your contacts", null, null, listOf("Leave it with the guard", "Who is this?")))

    @Test
    @Config(qualifiers = PHONE_SMALL)
    fun longName_360x800_font130() =
        ringing(
            "Mohammad Abdur Rahman Chowdhury",
            CallPalette.Sky,
            RingingWords("Incoming call", "You last talked yesterday, for 8 minutes.", null, busy),
            fontScale = 1.3f,
        )

    @Test
    fun onCall_20() =
        compose.snap {
            OnCallScreen(
                title = "Nusrat",
                call = call("Nusrat", CallPalette.Pink).copy(phase = Phase.Active),
                timer = "06:20",
                minutes = 6.33f,
                lastCallMinutes = 12,
                on = setOf(CallControl.Speaker),
                off = emptySet(),
                other = null,
                onControl = {},
                onSwitch = {},
                onEnd = {},
                notes = { NotesCard(emptyList(), "Dinner on Friday, 8 pm. Bring dessert", {}, {}) },
            )
        }

    @Test
    fun onCall_08() =
        compose.snap {
            OnCallScreen(
                title = "Ammu",
                call = call("Ammu", CallPalette.Coral).copy(phase = Phase.Active),
                timer = "04:12",
                minutes = 4.2f,
                lastCallMinutes = 24,
                on = emptySet(),
                off = emptySet(),
                other = null,
                onControl = {},
                onSwitch = {},
                onEnd = {},
                notes = {
                    NotesCard(listOf(NextTime(1, "a", "Ask about Thursday's check-up", true)), "Third floor. Bring the old reports", {}, {})
                },
            )
        }

    @Test
    fun stranger_09() = ringing(null, CallPalette.Sky, clued)

    @Test
    @Config(qualifiers = PHONE_SMALL)
    fun stranger_360x800_font130() = ringing(null, CallPalette.Sky, clued, fontScale = 1.3f)

    private val clued =
        RingingWords(
            "First time calling",
            replies = listOf("Leave it with the guard", "Who is this?"),
            clue =
                Clue(
                    Sms("City Courier", "Your parcel is out for delivery. Rider Karim, 01000 482 019, will call you.", 0),
                    "Karim",
                ),
            clueTime = "10:12",
        )

    @Test
    fun codeAlert_10() = compose.snap { CodeAlertScreen("01000 615 203", "1:52", ArrivedCode("My Bank", "482913"), false, {}, {}, {}, {}) }

    @Test
    @Config(qualifiers = PHONE_SMALL)
    fun codeAlert_360x800_font130() =
        compose.snap(1.3f) { CodeAlertScreen("01000 615 203", "1:52", ArrivedCode("My Bank", "482913"), true, {}, {}, {}, {}) }

    @Test
    fun afterCall_11() = compose.snap { AfterCallScreen("01000 482 019", "2 min", "22 December", "Karim", {}, {}, {}, {}, {}, {}) }

    @Test
    fun afterCall_night() =
        compose.snap(mode = ThemeMode.Night) { AfterCallScreen("01000 482 019", "2 min", "22 December", null, {}, {}, {}, {}, {}, {}) }

    @Test
    fun banner() =
        compose.snap {
            CallBanner(call("Nusrat", CallPalette.Pink), null, {}, {}, {})
        }

    @Test
    fun pill() =
        compose.snap {
            CallPill(call("Nusrat", CallPalette.Violet).copy(phase = Phase.Dialing), IslandFit(gap = 26.dp), {})
        }

    @Test
    fun island() =
        compose.snap {
            CallIsland(
                call("Ammu", CallPalette.Coral).copy(phase = Phase.Dialing),
                muted = false,
                speaker = true,
                onCollapse = {},
                onOpen = {},
                onMute = {},
                onSpeaker = {},
                onEnd = {},
            )
        }

    private fun ringing(
        name: String?,
        palette: CallPalette,
        words: RingingWords,
        shape: PhotoShape = PhotoShape.Cookie,
        photoFrom: String? = null,
        sim: Sim = personal,
        fontScale: Float = 1f,
    ) = compose.snap(fontScale) {
        val call = call(name, palette).copy(shape = shape, sim = sim)
        RingingScreen(name ?: "01000 482019", call, photoFrom?.let(::photoIn), words, {}, {}, {})
    }

    private fun call(
        name: String?,
        palette: CallPalette,
    ) = LiveCall(1, "01000482019", ContactInfo(name), personal, Phase.Ringing, null, palette, PhotoShape.Cookie)

    /** The face drawn in a mockup, cut out where the photo lies. */
    private fun photoIn(screen: String) =
        Bitmap.createBitmap(BitmapFactory.decodeFile("../design/screens/$screen.png"), 84, 202, 644, 644).asImageBitmap()
}
