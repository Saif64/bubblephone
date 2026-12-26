package io.github.saif64.bubblephone.call

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.DarkGlass
import io.github.saif64.bubblephone.design.GlassColors
import io.github.saif64.bubblephone.design.LightGlass
import io.github.saif64.bubblephone.design.aurora
import io.github.saif64.bubblephone.design.glass
import io.github.saif64.bubblephone.design.squashClickable
import io.github.saif64.bubblephone.design.tintedBy

/**
 * The "Poster" full-screen call, picked on 2026-12-22 for a locked phone and for the call pulled out of the island.
 * A saved contact's photo becomes a soft blur over the screen with the person sharp in it (1.4.0, iOS 27's layout);
 * without a photo, their colour fills it, with their letter large in their shape; a stranger keeps the calm glass sky.
 * Everything sits on still pictures and gradients, blurred once beforehand, so it costs no more battery than the
 * screen it replaces.
 */
@Immutable
internal data class PosterLook(
    /** The glass, words and buttons that read on this ground. */
    val glass: GlassColors,
    val poster: PosterPhoto?,
    /** The caller's colour fills the screen. */
    val colour: Color?,
)

/** Glass for words on a photo or a deep colour: white, by day and by night. */
internal val PhotoGlass =
    DarkGlass.copy(
        ground = Color.Transparent,
        text = Color.White,
        soft = Color.White.copy(alpha = 0.84f),
        glass = Color.White.copy(alpha = 0.16f),
        edge = Color.White.copy(alpha = 0.24f),
        button = Color.White.copy(alpha = 0.18f),
        track = Color.White.copy(alpha = 0.22f),
    )

/** Glass for words on a pale colour, such as Mint, Amber or Sky by day. */
private val PaleGlass =
    LightGlass.copy(
        ground = Color.Transparent,
        glass = Color.White.copy(alpha = 0.5f),
        edge = Color.White.copy(alpha = 0.75f),
        button = Color.White.copy(alpha = 0.55f),
    )

/** How a Poster screen looks for [call]: on its photo, its colour, or the theme's glass sky. */
internal fun posterLook(
    call: LiveCall,
    poster: PosterPhoto?,
    known: Boolean,
    theme: GlassColors,
): PosterLook =
    when {
        // On a photo's blur: dark words on a pale veil by day, white words by night, as iOS does.
        known && poster != null -> {
            PosterLook(if (theme.light) PaleGlass else PhotoGlass, poster, null)
        }

        known && call.colors != StrangerColors -> {
            val colour = if (theme.light) call.colors.ground else lerp(call.colors.ground, Color.Black, 0.5f)
            val pale = theme.light && call.colors.text.luminance() < 0.5f
            PosterLook(
                if (pale) PaleGlass.copy(text = call.colors.text, soft = call.colors.text.copy(alpha = 0.78f)) else PhotoGlass,
                null,
                colour,
            )
        }

        else -> {
            PosterLook(theme, null, null)
        }
    }

/** The ground of a Poster screen. [dim] darkens a photo more while you talk, so the controls read. */
@Composable
internal fun PosterGround(
    call: LiveCall,
    title: String,
    look: PosterLook,
    theme: GlassColors,
    dim: Boolean,
) {
    val poster = look.poster
    val colour = look.colour
    when {
        poster != null -> {
            // The blurred copy is about 96 px wide; stretched over the screen it is the soft ground iOS uses.
            Image(
                poster.backdrop,
                contentDescription = null,
                Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High,
            )
            val veil = if (theme.light) Color.White else Color.Black
            val (top, bottom) =
                when {
                    // A little stronger while you talk, so the six buttons and the cards read; light enough by day that the photo's
                    // colours still show instead of a washed-out white.
                    dim -> (if (theme.light) 0.3f else 0.5f) to (if (theme.light) 0.42f else 0.66f)

                    theme.light -> 0.34f to 0.46f

                    else -> 0.36f to 0.55f
                }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to veil.copy(alpha = top), 1f to veil.copy(alpha = bottom))))
        }

        colour != null -> {
            // No photo (1.5.0): their colour fills the screen, deeper at the foot, with their initial large and whole in
            // the middle, where a photo's face would be, never cut by the screen's edge.
            BoxWithConstraints(
                Modifier.fillMaxSize().background(Brush.verticalGradient(0f to colour, 1f to lerp(colour, Color.Black, 0.45f))),
            ) {
                val side = maxWidth * MONOGRAM_W
                val letter = title.firstOrNull { it.isLetter() }?.uppercase() ?: ""
                Box(
                    Modifier
                        .offset(x = (maxWidth - side) / 2f, y = maxHeight * MONOGRAM_Y - side / 2f)
                        .size(side)
                        .background(look.glass.text.copy(alpha = 0.1f), call.shape.shape)
                        .clearAndSetSemantics {},
                    Alignment.Center,
                ) {
                    val size = with(LocalDensity.current) { (side * 0.56f).toSp() }
                    val latin = letter.all { it.code < 0x250 }
                    Text(
                        letter,
                        color = look.glass.text.copy(alpha = 0.88f),
                        style =
                            BubbleType.headline(72f, 1f).copy(
                                fontSize = size,
                                fontFamily = if (latin) NameFont else FontFamily.Default,
                                fontWeight = if (latin) FontWeight.Black else FontWeight.Bold,
                            ),
                        maxLines = 1,
                    )
                }
            }
        }

        else -> {
            Box(
                Modifier.fillMaxSize().aurora(
                    theme.tintedBy(
                        call.colors.ground,
                        call.colors.echoes.lastOrNull() ?: call.colors.ground,
                        call.colors == StrangerColors,
                    ),
                ),
            )
        }
    }
}

/** A saved name set large over two lines, "Nadia" over "Rahman", as on a poster. */
@Composable
internal fun PosterName(
    title: String,
    color: Color,
    size: Float,
    modifier: Modifier = Modifier,
    split: Boolean = true,
) {
    val words = title.trim().split(' ', limit = 2)
    val shown = if (split && words.size == 2) words[0] + "\n" + words[1] else title
    Text(
        shown,
        modifier.semantics { contentDescription = title },
        color = color,
        fontSize = size.sp,
        fontWeight = FontWeight.ExtraBold,
        lineHeight = 1.02.em,
        letterSpacing = (-0.03).em,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
}

/** A small glass pill, for the SIM and the time on a photo. */
@Composable
internal fun GlassPill(
    text: String,
    g: GlassColors,
    modifier: Modifier = Modifier,
    numbers: Boolean = false,
) {
    Box(
        modifier
            .heightIn(min = 32.dp)
            .glass(g, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        Alignment.Center,
    ) {
        Text(
            text,
            color = g.text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = if (numbers) LocalTextStyle.current.copy(fontFeatureSettings = "tnum") else LocalTextStyle.current,
        )
    }
}

/** A round button with its name under it, as on the Poster: glass, or [fill] for Decline and End. */
@Composable
internal fun RoundAction(
    label: String,
    icon: Int,
    g: GlassColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 60.dp,
    fill: Color? = null,
    ink: Color = if (fill != null) Color.White else g.text,
    iconSize: Dp = 24.dp,
) {
    Column(
        modifier
            .width(maxOf(size, 76.dp))
            .semantics(mergeDescendants = true) { role = Role.Button },
        Arrangement.spacedBy(7.dp),
        Alignment.CenterHorizontally,
    ) {
        val circle =
            if (fill != null) {
                Modifier.clip(CircleShape).background(fill, CircleShape)
            } else {
                Modifier.clip(CircleShape).glass(g, CircleShape)
            }
        Box(Modifier.squashClickable(circle.size(size), onClickLabel = label, onClick = onClick), Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, Modifier.size(iconSize), tint = ink)
        }
        Text(
            label,
            color = g.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A face sits in the upper part of most photos. */
internal val PosterFace = BiasAlignment(0f, -0.4f)

/** The initial's shape on a contact with no photo: its width and the height of its middle, as shares of the screen. */
private const val MONOGRAM_W = 0.62f
private const val MONOGRAM_Y = 0.34f
