package io.github.saif64.bubblephone.design

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val AvatarColors =
    listOf(0xFF3A7BD5, 0xFFC9762A, 0xFFE2136E, 0xFF5E5CE6, 0xFFF15A29, 0xFF0A84FF, 0xFFBF5AF2, 0xFF30A46C).map { Color(it) }

/** First letter for an avatar, "#" for numbers and short codes. */
fun initialOf(title: String): String =
    title
        .trim()
        .firstOrNull()
        ?.takeIf { it.isLetter() }
        ?.uppercase() ?: "#"

/** Stable colour per person, worked out as Bubble does, so a person matches in both apps. */
fun avatarColor(key: String): Color {
    if (initialOf(key) == "#") return Color(0xFF48484A)
    return AvatarColors[Math.floorMod(key.hashCode(), AvatarColors.size)]
}

/** Decoded contact photos by URI, up to 8 MB, so one already seen shows at once. */
private object Photos : LruCache<String, ImageBitmap>(8 * 1024 * 1024) {
    override fun sizeOf(
        key: String,
        value: ImageBitmap,
    ) = value.width * value.height * 4
}

/** The picture at [uri], null until it is loaded or when there is none. */
@Composable
fun rememberPhoto(uri: String?): ImageBitmap? {
    val context = LocalContext.current
    // Keyed, so one person's photo never shows under another's name while the next one loads.
    val photo by key(uri) {
        produceState(uri?.let(Photos::get)) {
            if (uri == null || value != null) return@produceState
            value =
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri.toUri())?.use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
                    }.getOrNull()
                }?.also { Photos.put(uri, it) }
        }
    }
    return photo
}

/** Contact photo when there is one, otherwise a coloured circle with the first letter. */
@Composable
fun Avatar(
    title: String,
    photoUri: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    initialSize: TextUnit = (size.value * 0.45f).sp,
) {
    val photo = rememberPhoto(photoUri)
    val ground = avatarColor(title)
    Box(modifier.size(size).clip(CircleShape).background(ground), contentAlignment = Alignment.Center) {
        if (photo != null) {
            Image(photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(size))
        } else {
            // The name is always written beside it, so TalkBack skips the letter.
            Text(
                initialOf(title),
                Modifier.clearAndSetSemantics {},
                color = readableOn(ground),
                fontWeight = FontWeight.Bold,
                fontSize = initialSize,
            )
        }
    }
}
