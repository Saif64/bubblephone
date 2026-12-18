package io.github.saif64.bubblephone.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import io.github.saif64.bubblephone.calls.CallsScreen
import io.github.saif64.bubblephone.card.Card
import io.github.saif64.bubblephone.card.MyCard
import io.github.saif64.bubblephone.card.MyCardScreen
import io.github.saif64.bubblephone.card.ScanScreen
import io.github.saif64.bubblephone.card.Scanned
import io.github.saif64.bubblephone.data.Look
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.ThemeMode
import io.github.saif64.bubblephone.home.GlanceWidgets
import io.github.saif64.bubblephone.home.HomeScreen
import io.github.saif64.bubblephone.look.LookScreen
import io.github.saif64.bubblephone.minutes.MinutesScreen
import io.github.saif64.bubblephone.people.PeopleScreen
import io.github.saif64.bubblephone.people.PersonScreen
import io.github.saif64.bubblephone.ring.StrangerLog
import io.github.saif64.bubblephone.search.search
import io.github.saif64.bubblephone.settings.Settings
import io.github.saif64.bubblephone.settings.SettingsScreen
import io.github.saif64.bubblephone.settings.StrangersScreen
import io.github.saif64.bubblephone.testing.MOCKUP
import io.github.saif64.bubblephone.testing.PHONE_SMALL
import io.github.saif64.bubblephone.testing.snap
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The tabs with the mockups' own people and calls, at the mockups' own size. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = MOCKUP)
class ScreensScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun clockLikeTheMockups() {
        android.provider.Settings.System.putString(
            RuntimeEnvironment.getApplication().contentResolver,
            android.provider.Settings.System.TIME_12_24,
            "24",
        )
    }

    @Test
    fun home_01() = tab(Tab.Home) { Home(Samples.waiting, it) }

    @Test
    fun homeNight_02() = tab(Tab.Home, ThemeMode.Night) { Home(Samples.clear, it) }

    @Test
    fun calls_03() = tab(Tab.Calls) { CallsScreen(Samples.calls, it, { Bar(Samples.calls) }, {}) }

    @Test
    fun calls_night() = tab(Tab.Calls, ThemeMode.Night) { CallsScreen(Samples.calls, it, { Bar(Samples.calls) }, {}) }

    @Test
    fun people_04() = tab(Tab.People) { PeopleScreen(Samples.people, it, { Bar(Samples.people) }, {}, {}, {}, {}) }

    @Test
    fun person_05() = compose.snap { PersonScreen(Samples.ammu, "1000000001", 44.dp, 34.dp, {}, {}, {}, {}, {}, {}, {}) }

    /** Scrolled down: the photo has gone, and the bar holds the name and the call buttons (approved 2026-12-18). */
    @Test
    fun person_scrolled() =
        compose.snap {
            PersonScreen(Samples.ammu, "1000000001", 44.dp, 34.dp, {}, {}, {}, {}, {}, {}, {}, scroll = rememberScrollState(SCROLLED))
        }

    /** Scrolled down: the day, search and the week strip stay in a slim bar. */
    @Test
    fun calls_scrolled() = tab(Tab.Calls) { CallsScreen(Samples.calls, it, { Bar(Samples.calls) }, {}, list = rememberLazyListState(2)) }

    @Test
    fun myCard_25() =
        compose.snap {
            val sims = Samples.ammu.sims
            val numbers = mapOf(sims[0].handle.id to "+880 1711-000001", sims[1].handle.id to "+880 1811-000002")
            MyCardScreen(MyCard("Rafi Ahmed", numbers, setOf(sims[0].handle.id)), sims, 44.dp, 34.dp, {}, {}, {}, {})
        }

    @Test
    fun scanFound_26() =
        compose.snap {
            ScanScreen(
                Scanned.Found(Card("Nadia Islam", listOf("+880 1712-345678"))),
                torch = false,
                top = 44.dp,
                bottom = 34.dp,
                onBack = {},
                onTorch = {},
                onPhoto = {},
                onAllow = {},
                allowed = true,
                onDismiss = {},
                onSave = {},
                onUndo = {},
                onOpen = {},
                onCall = {},
            ) { Box(it.background(Color(0xFF2E3440))) }
        }

    /** One SIM: a single Call button with Text beside it. person_05 covers two SIMs. */
    @Test
    fun person_oneSim() =
        compose.snap {
            val ammu = Samples.ammu
            PersonScreen(ammu.copy(sims = ammu.sims.take(1)), "1000000001", 44.dp, 34.dp, {}, {}, {}, {}, {}, {}, {})
        }

    @Test
    @Config(qualifiers = PHONE_SMALL)
    fun home_360x800_font130() = tab(Tab.Home, fontScale = 1.3f) { Home(Samples.waiting, it) }

    @Test
    @Config(qualifiers = PHONE_SMALL)
    fun calls_360x800_font130() = tab(Tab.Calls, fontScale = 1.3f) { CallsScreen(Samples.calls, it, { Bar(Samples.calls) }, {}) }

    @Test
    fun widgets_24() =
        compose.snap {
            val state = Samples.waiting
            val phrases = Phrases(LocalContext.current, state.zone)
            Column(
                Modifier
                    .fillMaxSize()
                    .background(BubbleColors.Background)
                    .padding(top = 44.dp)
                    .padding(horizontal = 16.dp),
            ) {
                GlanceWidgets(state, phrases, {}, {}, {})
            }
        }

    @Test
    fun look_14() = compose.snap { Looks() }

    @Test
    fun settings_15() = compose.snap { SettingsScreen(Settings(), "88 left on Personal", 44.dp, 34.dp, {}, {}, {}, {}, {}) }

    @Test
    fun settings_night() =
        compose.snap(mode = ThemeMode.Night) { SettingsScreen(Settings(), "88 left on Personal", 44.dp, 34.dp, {}, {}, {}, {}, {}) }

    @Test
    fun strangers_16() = compose.snap { StrangersScreen(Settings(), StrangerLog.Week(2, 9), true, 44.dp, 34.dp, {}, {}) }

    @Test
    fun minutes_17() = compose.snap { MinutesScreen(Samples.minutes, 44.dp, 34.dp, {}, {}, {}) }

    @Test
    @Config(qualifiers = PHONE_SMALL)
    fun minutes_360x800_font130() = compose.snap(1.3f) { MinutesScreen(Samples.minutes, 44.dp, 34.dp, {}, {}, {}) }

    @Composable
    private fun Looks() =
        LookScreen(
            name = "Ammu",
            look = Look("1", buzz = "350,90,90,90,90,90,350", evenOnSilent = true, simId = "1", zone = "Asia/Dhaka"),
            photo = null,
            sims = Samples.minutes.sims,
            top = 44.dp,
            bottom = 34.dp,
            onBack = {},
            onChange = {},
            onChangePhoto = {},
            onPickRingtone = {},
        )

    @Test
    fun `search finds people by name, number and note, and strangers by number`() {
        assertEquals(listOf("Ammu"), search(Samples.ammu, "check-up").map { it.name })
        assertEquals(listOf("Rafi"), search(Samples.ammu, "raf").map { it.name })
        assertEquals(listOf("Parcel rider"), search(Samples.calls, "482").map { it.name })
        assertEquals(listOf("ছোট মামা"), search(Samples.calls, "+8801000000007").map { it.name })
        assertEquals(emptyList<String>(), search(Samples.calls, " ").map { it.name })
    }

    @Composable
    private fun Home(
        state: PhoneState,
        padding: PaddingValues,
    ) = Column(Modifier.padding(padding).padding(horizontal = 16.dp)) {
        Bar(state)
        HomeScreen(state, {}, {}, {})
    }

    @Composable
    private fun Bar(state: PhoneState) = TopBar(state.sims, state.sim, {}, {})

    private fun tab(
        tab: Tab,
        mode: ThemeMode = ThemeMode.Day,
        fontScale: Float = 1f,
        content: @Composable (PaddingValues) -> Unit,
    ) = compose.snap(fontScale, mode) {
        TabsFrame(
            tab.ordinal.toFloat(),
            waiting = 2,
            top = 44.dp,
            bottom = 18.dp,
            hint = true,
            onTab = {},
            onKeypad = {},
            content = content,
        )
    }
}

private const val SCROLLED = 1600
