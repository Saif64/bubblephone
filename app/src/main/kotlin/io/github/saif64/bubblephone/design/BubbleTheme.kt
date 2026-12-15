package io.github.saif64.bubblephone.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R

/** Colour tokens, from [LocalPalette]. */
object BubbleColors {
    val Background: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.background

    val Surface: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.surface

    val Border: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.border

    val TextPrimary: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.textPrimary

    val TextSecondary: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.textSecondary

    val Headline: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.headline

    val Accent: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.accent

    val OnAccent: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.onAccent

    /** Lime and butter mean the same by day and by night: here, and for now. */
    val Lime = Color(0xFFD4F54A)
    val Butter = Color(0xFFFFE27A)

    /** Text on lime, butter and white. */
    val OnLime = Color(0xFF111113)
    val SecondSim = Color(0xFFFF6242)

    val OnAccentSoft: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.onAccentSoft

    val Ink: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.ink

    val OnInk: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.onInk

    val Missed: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.missed

    val MissedText: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.missedText

    val NoAnswer: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.noAnswer

    val FirstSim: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.firstSim

    val Link: Color
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current.link
}

/**
 * Inter (OFL-1.1, `assets/licenses/LICENSE-inter.txt`), as in the mockups. Characters Inter lacks, such as Bangla,
 * fall back to the system font.
 */
val Inter =
    FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
        Font(R.font.inter_bold, FontWeight.Bold),
        Font(R.font.inter_extrabold, FontWeight.ExtraBold),
    )

/**
 * Bricolage Grotesque ExtraBold (OFL-1.1, `assets/licenses/LICENSE-bricolage.txt`): names, headlines and big numbers
 * only. Its shapes tighten as it grows, as in a browser, so each size asks for its own cut.
 */
private fun display(size: Float) =
    FontFamily(
        Font(
            R.font.bricolage,
            FontWeight.ExtraBold,
            variationSettings = FontVariation.Settings(FontVariation.weight(800), FontVariation.Setting("opsz", size.coerceIn(12f, 96f))),
        ),
    )

/** Type from the mockup CSS, 1px = 1sp. The line height spreads its extra space evenly above and below, as CSS does. */
object BubbleType {
    val Default =
        TextStyle(
            fontFamily = Inter,
            fontSize = 15.sp,
            lineHeight = 1.35.em,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        )

    /** Bricolage at [size], which is in sp. */
    fun headline(
        size: Float,
        line: Float = 1.05f,
    ): TextStyle =
        Default.copy(
            fontFamily = display(size),
            fontWeight = FontWeight.ExtraBold,
            fontSize = size.sp,
            lineHeight = line.em,
            letterSpacing = (-0.02).em,
        )
}

private const val MOCKUP_WIDTH_DP = 390f
private const val NARROWEST_SCALED_DP = 360f

/** Applies the day or night colours, the type and the springs. */
@Composable
fun BubbleTheme(
    mode: ThemeMode = ThemeMode.Auto,
    content: @Composable () -> Unit,
) {
    val palette = paletteOf(mode, isSystemInDarkTheme())
    val scheme = if (palette.light) lightColorScheme() else darkColorScheme()
    MaterialTheme(
        colorScheme =
            scheme.copy(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surface,
                onSurface = palette.textPrimary,
            ),
        motionScheme = MotionScheme.expressive(),
    ) {
        // A 360 dp phone scales down to the mockup's width. Anything narrower, such as a larger Display size, wraps instead.
        val width = LocalConfiguration.current.smallestScreenWidthDp.toFloat()
        val scale = width.coerceIn(NARROWEST_SCALED_DP, MOCKUP_WIDTH_DP) / MOCKUP_WIDTH_DP
        val system = LocalDensity.current
        val touch = LocalViewConfiguration.current
        // Touch targets stay a real 48 dp, whatever the scale.
        val realTouch =
            remember(touch, scale) {
                object : ViewConfiguration by touch {
                    override val minimumTouchTargetSize = touch.minimumTouchTargetSize / scale
                }
            }
        CompositionLocalProvider(
            LocalPalette provides palette,
            LocalDensity provides Density(system.density * scale, system.fontScale),
            LocalViewConfiguration provides realTouch,
            // Plain Text() gets the mockup's base text rather than Material's bodyLarge.
            LocalTextStyle provides BubbleType.Default,
            content = content,
        )
    }
}
