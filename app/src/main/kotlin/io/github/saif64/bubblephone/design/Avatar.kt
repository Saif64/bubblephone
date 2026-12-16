package io.github.saif64.bubblephone.design

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val AvatarColors =
    listOf(0xFFFF6242, 0xFF0F4A3A, 0xFFF0A552, 0xFFD40F63, 0xFF6A4FD8, 0xFF0B7A5C, 0xFFB5367F, 0xFFA9C9FF).map { Color(it) }

/** First letter for an avatar, "?" for numbers and short codes. */
fun initialOf(title: String): String =
    title
        .trim()
        .firstOrNull()
        ?.takeIf { it.isLetter() }
        ?.uppercase() ?: "?"

/** Stable colour per person, from the pictures' own set. */
fun avatarColor(key: String): Color {
    if (initialOf(key) == "?") return Color(0xFF6A6A71)
    return AvatarColors[Math.floorMod(key.hashCode(), AvatarColors.size)]
}

/** Decoded contact photos by URI and size, up to 8 MB, so one already seen shows at once. */
private object Photos : LruCache<String, ImageBitmap>(8 * 1024 * 1024) {
    override fun sizeOf(
        key: String,
        value: ImageBitmap,
    ) = value.width * value.height * 4
}

/**
 * The picture at [uri], null until it is loaded or when there is none.
 *
 * With a [size], a large photo is decoded only as big as it is drawn, so the full contact photo can be
 * used everywhere: the 96 px thumbnail is blurry at 38 dp on a modern screen.
 */
@Composable
fun rememberPhoto(
    uri: String?,
    size: Dp = Dp.Unspecified,
): ImageBitmap? {
    val context = LocalContext.current
    val px = if (size.isSpecified) with(LocalDensity.current) { size.roundToPx() } else 0
    val cacheKey = uri?.let { "$it#$px" }
    // Keyed, so one person's photo never shows under another's name while the next one loads.
    val photo by key(cacheKey) {
        produceState(cacheKey?.let(Photos::get)) {
            if (uri == null || cacheKey == null || value != null) return@produceState
            value =
                withContext(Dispatchers.IO) { runCatching { decode(context, uri.toUri(), px) }.getOrNull() }
                    ?.also { Photos.put(cacheKey, it) }
        }
    }
    return photo
}

/** Decodes [uri], halving it while it stays at least [px] on its short side. */
private fun decode(
    context: Context,
    uri: Uri,
    px: Int,
): ImageBitmap? {
    val resolver = context.contentResolver
    var sample = 1
    if (px > 0) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val shortest = minOf(bounds.outWidth, bounds.outHeight)
        while (shortest / (sample * 2) >= px) sample *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
}

/**
 * Contact photo when there is one, otherwise a coloured circle with the first letter.
 * Pass the full photo when there is one ([photoUri] before the thumbnail): it is decoded at this size.
 */
@Composable
fun Avatar(
    title: String,
    photoUri: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    initialSize: TextUnit = (size.value * 0.45f).sp,
    shape: Shape = CircleShape,
    ground: Color = avatarColor(title),
    ring: Color? = null,
) {
    val photo = rememberPhoto(photoUri, size)
    // A photo gets a thin ring in the page's colour, so it stands off a coloured pill.
    val edge = if (photo != null && ring != null) Modifier.border(2.dp, ring, shape) else Modifier
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(ground)
            .then(edge),
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) {
            Image(photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(size))
        } else {
            // The name is always written beside it, so TalkBack skips the letter.
            Text(
                initialOf(title),
                Modifier.clearAndSetSemantics {},
                color = readableOn(ground),
                fontWeight = FontWeight.ExtraBold,
                fontSize = initialSize,
            )
        }
    }
}
