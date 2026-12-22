package io.github.saif64.bubblephone.call

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlin.math.max

/**
 * The "Poster" full-screen call, picked on 2026-12-22 for a locked phone and for the call pulled out of the island.
 * A saved contact's photo fills the screen; without a photo, their colour does, with their letter large in their
 * shape; a stranger keeps the calm glass sky. Everything sits on still pictures and gradients: nothing is blurred
 * while it shows, so it costs no more battery than the screen it replaces.
 */
@Immutable
internal data class PosterLook(
    /** The glass, words and buttons that read on this ground. */
    val glass: GlassColors,
    val photo: ImageBitmap?,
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
    photo: ImageBitmap?,
    known: Boolean,
    theme: GlassColors,
): PosterLook =
    when {
        known && photo != null -> {
            PosterLook(PhotoGlass, photo, null)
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
    val photo = look.photo
    val colour = look.colour
    when {
        photo != null -> {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val stretch = max(constraints.maxWidth / photo.width.toFloat(), constraints.maxHeight / photo.height.toFloat())
                if (stretch <= SHARP_STRETCH) {
                    Image(
                        photo,
                        contentDescription = null,
                        Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alignment = PosterFace,
                        filterQuality = FilterQuality.High,
                    )
                } else {
                    SmallPhoto(photo)
                }
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = if (dim) 0.5f else 0.32f),
                            0.28f to Color.Black.copy(alpha = if (dim) 0.34f else 0.06f),
                            0.55f to Color.Black.copy(alpha = if (dim) 0.42f else 0.16f),
                            1f to Color.Black.copy(alpha = if (dim) 0.72f else 0.62f),
                        ),
                    ),
                )
            }
        }

        colour != null -> {
            BoxWithConstraints(Modifier.fillMaxSize().background(colour)) {
                val side = maxWidth * 0.95f
                val letter = title.firstOrNull { it.isLetter() }?.uppercase() ?: ""
                Box(
                    Modifier
                        .offset(x = maxWidth * 0.32f, y = maxHeight * 0.16f)
                        .size(side)
                        .background(look.glass.text.copy(alpha = 0.1f), call.shape.shape)
                        .clearAndSetSemantics {},
                    Alignment.Center,
                ) {
                    val size = with(LocalDensity.current) { (side * 0.6f).toSp() }
                    Text(
                        letter,
                        color = look.glass.text.copy(alpha = 0.3f),
                        style = BubbleType.headline(72f, 1f).copy(fontSize = size),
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

/**
 * A photo too small to fill the screen sharply, as Android keeps contact photos at most 720 px square: it fills the
 * width at the top, sharp, and fades into a blurred copy of itself that fills the rest. The blur is drawn once on a still
 * picture, so it costs nothing while the screen shows.
 */
@Composable
private fun SmallPhoto(photo: ImageBitmap) {
    Box(Modifier.fillMaxSize()) {
        Image(
            photo,
            contentDescription = null,
            Modifier.fillMaxSize().blur(BACK_BLUR, BlurredEdgeTreatment.Rectangle),
            contentScale = ContentScale.Crop,
            alignment = PosterFace,
        )
        Image(
            photo,
            contentDescription = null,
            Modifier
                .fillMaxWidth()
                .aspectRatio(photo.width / photo.height.toFloat())
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    // The sharp photo fades out at its foot, so there is no edge between it and the blur.
                    drawRect(Brush.verticalGradient(0.62f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
                },
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.High,
        )
    }
}

/** More than this, and a photo stretched over the screen looks soft. */
private const val SHARP_STRETCH = 1.6f
private val BACK_BLUR = 40.dp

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
