package io.github.saif64.bubblephone.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * The "Glass stack" colours from the approved board (2026-12-18): a soft ground with two blurred colour blobs behind
 * frosted cards. They follow the day or night palette, so every screen follows the phone's light or dark theme.
 */
@Immutable
data class GlassColors(
    val ground: Color,
    val text: Color,
    val soft: Color,
    /** A frosted card. */
    val glass: Color,
    val edge: Color,
    /** A round or pill button on the ground. */
    val button: Color,
    val blueBlob: Color,
    val tealBlob: Color,
    val accent: Color,
    val onAccent: Color,
    /** The empty part of a bar or a line. */
    val track: Color,
    val missed: Color,
    val missedText: Color,
    val light: Boolean,
)

val LightGlass =
    GlassColors(
        ground = Color(0xFFEEF1F5),
        text = Color(0xFF111113),
        soft = Color(0xFF5F646D),
        glass = Color.White.copy(alpha = 0.62f),
        edge = Color.White.copy(alpha = 0.9f),
        button = Color.White.copy(alpha = 0.75f),
        blueBlob = Color(0xFF7FB2FF).copy(alpha = 0.45f),
        tealBlob = Color(0xFF7FE3D3).copy(alpha = 0.45f),
        accent = Color(0xFF1D3CFF),
        onAccent = Color.White,
        track = Color(0xFF111113).copy(alpha = 0.08f),
        missed = Color(0xFFE5322D),
        missedText = Color(0xFFC4211C),
        light = true,
    )

val DarkGlass =
    GlassColors(
        ground = Color(0xFF060912),
        text = Color.White,
        soft = Color.White.copy(alpha = 0.62f),
        glass = Color.White.copy(alpha = 0.07f),
        edge = Color.White.copy(alpha = 0.12f),
        button = Color.White.copy(alpha = 0.09f),
        blueBlob = Color(0xFF1F6FFF).copy(alpha = 0.42f),
        tealBlob = Color(0xFF17B3A3).copy(alpha = 0.32f),
        accent = Color(0xFF7F9CFF),
        onAccent = Color(0xFF071A3A),
        track = Color.White.copy(alpha = 0.1f),
        missed = Color(0xFFE5322D),
        missedText = Color(0xFFFF8A80),
        light = false,
    )

/** The glass colours for the day or night palette in use. */
val glassColors: GlassColors
    @Composable
    @ReadOnlyComposable
    get() = if (LocalPalette.current.light) LightGlass else DarkGlass

/** Red for End and for a missed call, in both themes. */
val EndRed = Color(0xFFE5322D)

/** Green for Answer, in both themes. */
val AnswerGreen = Color(0xFF1FA463)

/** The chips that sit on a photo: light in both themes, so they read on any face. */
val PhotoChip = Color.White.copy(alpha = 0.72f)
val PhotoChipInk = Color(0xFF14161A)

/** The ground, with the blue blob up left and the teal one lower right. Cheap: two radial gradients, no blur. */
fun Modifier.aurora(colors: GlassColors): Modifier =
    drawBehind {
        drawRect(colors.ground)
        val blue = Offset(size.width * 0.12f, size.height * 0.1f)
        val blueRadius = size.width * 0.9f
        drawCircle(Brush.radialGradient(listOf(colors.blueBlob, Color.Transparent), blue, blueRadius), blueRadius, blue)
        val teal = Offset(size.width * 0.95f, size.height * 0.55f)
        val tealRadius = size.width * 0.8f
        drawCircle(Brush.radialGradient(listOf(colors.tealBlob, Color.Transparent), teal, tealRadius), tealRadius, teal)
    }

/** A frosted card with a hairline edge. */
fun Modifier.glass(
    colors: GlassColors,
    shape: Shape,
): Modifier = background(colors.glass, shape).border(1.dp, colors.edge, shape)

/**
 * The call's own colour, kept from the first design ("one colour for the whole call"): the two glows take the
 * caller's palette, so each call still has its colour while the cards and words follow the theme. A stranger has
 * no colour and keeps the plain glows.
 */
fun GlassColors.tintedBy(
    ground: Color,
    near: Color,
    stranger: Boolean,
): GlassColors =
    if (stranger) {
        this
    } else {
        copy(blueBlob = ground.copy(alpha = if (light) 0.55f else 0.5f), tealBlob = near.copy(alpha = if (light) 0.4f else 0.32f))
    }
