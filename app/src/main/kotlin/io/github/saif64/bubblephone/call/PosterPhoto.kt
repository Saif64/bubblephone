package io.github.saif64.bubblephone.call

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.FaceDetector
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A caller's photo made ready for the full-screen call, once, off the main thread: the photo, a blurred copy for the
 * ground, and the part of it to show sharp.
 *
 * The photo is never stretched to fill the screen. A tall phone is about twice as tall as it is wide, so filling it
 * crops most photos to a narrow strip and blows the face up (1.3.0 and 1.3.1 did this). Instead the screen is a soft
 * blur of the photo, and the person sits in it at a size the photo can show sharply.
 */
@Immutable
class PosterPhoto(
    val photo: ImageBitmap,
    /** About 96 px wide and already blurred: drawn stretched over the screen, it costs nothing to show. */
    val backdrop: ImageBitmap,
    val frame: PhotoFrame,
    /** The square of the photo that fills the flower on the call screens, every face kept inside its outline. */
    val flower: PhotoFrame = frame,
)

/** The part of a photo to show sharp, in the photo's pixels. [round] for one face, a soft square for the rest. */
@Immutable
data class PhotoFrame(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
    val round: Boolean,
)

/** A face Android found: its middle and the distance between the eyes, in the photo's pixels. */
internal data class Face(
    val x: Float,
    val y: Float,
    val eyes: Float,
)

/**
 * Where to look in a [width] x [height] photo with these [faces]:
 * - one face: a circle around head and shoulders, the face a little above the middle;
 * - two or more: every face, with room around them, so nobody is cut out of a group;
 * - none: the middle of a square photo, or the upper part of a tall one, or the middle of a wide one.
 */
internal fun frameFor(
    width: Int,
    height: Int,
    faces: List<Face>,
): PhotoFrame {
    val shortest = min(width, height)
    if (faces.size == 1) {
        val f = faces[0]
        val side = (f.eyes * HEAD_AND_SHOULDERS).coerceIn(shortest * 0.35f, shortest.toFloat())
        val cx = f.x
        val cy = f.y + f.eyes * 0.75f
        return square(width, height, side.roundToInt(), cx, cy, round = true)
    }
    if (faces.size > 1) {
        val pad = faces.maxOf { it.eyes } * 2.4f
        var l = faces.minOf { it.x } - pad
        var r = faces.maxOf { it.x } + pad
        var t = faces.minOf { it.y } - pad
        var b = faces.maxOf { it.y } + pad * 1.4f
        // A group frame no wider than 3:2 and no taller than 4:5, so it reads as a picture, not a strip.
        val w0 = r - l
        val h0 = b - t
        if (w0 / h0 > 1.5f) {
            val grow = (w0 / 1.5f - h0) / 2
            t -= grow
            b += grow
        } else if (h0 / w0 > 1.25f) {
            val grow = (h0 / 1.25f - w0) / 2
            l -= grow
            r += grow
        }
        return box(width, height, l, t, r, b)
    }
    val aspect = width / height.toFloat()
    return when {
        aspect in SQUARE_ISH -> {
            square(width, height, shortest, width / 2f, height / 2f, round = true)
        }

        aspect < SQUARE_ISH.start -> {
            // Tall: a 4:5 picture from the upper part, where a person's head usually is.
            val h = min(height, (width * 1.25f).roundToInt())
            box(width, height, 0f, height * 0.12f, width.toFloat(), height * 0.12f + h)
        }

        else -> {
            // Wide: a 4:3 picture from the middle.
            val w = min(width, (height * 4 / 3f).roundToInt())
            box(width, height, (width - w) / 2f, 0f, (width + w) / 2f, height.toFloat())
        }
    }
}

private fun square(
    width: Int,
    height: Int,
    side: Int,
    cx: Float,
    cy: Float,
    round: Boolean,
): PhotoFrame {
    val s = min(side, min(width, height))
    val left = (cx - s / 2f).roundToInt().coerceIn(0, width - s)
    val top = (cy - s / 2f).roundToInt().coerceIn(0, height - s)
    return PhotoFrame(left, top, s, s, round)
}

private fun box(
    width: Int,
    height: Int,
    l: Float,
    t: Float,
    r: Float,
    b: Float,
): PhotoFrame {
    val w = (r - l).roundToInt().coerceIn(1, width)
    val h = (b - t).roundToInt().coerceIn(1, height)
    val left = l.roundToInt().coerceIn(0, width - w)
    val top = t.roundToInt().coerceIn(0, height - h)
    return PhotoFrame(left, top, w, h, round = false)
}

/**
 * The square of a [width] x [height] photo that fills the flower (1.4.2), chosen so every face stays whole inside the
 * flower's outline, never in a lobe or cut by it. One face shows with head and shoulders; a group shows everyone with
 * room around them. When the faces can't all fit in the largest square the photo has, the ones nearest its middle stay
 * whole and the outer ones go. With no face it is the middle of a square or wide photo, or the upper part of a tall one.
 */
internal fun flowerFrame(
    width: Int,
    height: Int,
    faces: List<Face>,
): PhotoFrame {
    val shortest = min(width, height)
    val cx0 = width / 2f
    val cy0 = height / 2f
    var kept = faces.sortedBy { (it.x - cx0) * (it.x - cx0) + (it.y - cy0) * (it.y - cy0) }
    while (kept.isNotEmpty()) {
        val points = kept.flatMap { facePoints(it) }
        val l = points.minOf { it.first }
        val r = points.maxOf { it.first }
        val t = points.minOf { it.second }
        val b = points.maxOf { it.second }
        val biggest = kept.maxOf { it.eyes }
        // A little below the faces' middle, so shoulders show under the chins.
        val cx = (l + r) / 2f
        val cy = (t + b) / 2f + biggest * 0.35f
        val reach = points.maxOf { hypot(it.first - cx, it.second - cy) }
        val least = if (kept.size == 1) biggest * HEAD_AND_SHOULDERS else 0f
        // From the smallest square the faces could fit, a little larger each time, up to the whole photo's width.
        var side = max(reach * 2f / FLOWER_OUTER * FLOWER_ROOM, max(least, shortest * 0.35f)).coerceAtMost(shortest.toFloat())
        while (true) {
            val f = square(width, height, side.roundToInt(), cx, cy, round = true)
            if (points.all { inFlower(it.first, it.second, f) }) return f
            if (side >= shortest) break
            side = (side * 1.08f).coerceAtMost(shortest.toFloat())
        }
        kept = kept.dropLast(1)
    }
    return if (width / height.toFloat() < SQUARE_ISH.start) {
        square(width, height, shortest, width / 2f, height * 0.08f + shortest / 2f, round = true)
    } else {
        square(width, height, shortest, width / 2f, height / 2f, round = true)
    }
}

/** The edges of a face from where its eyes are: the sides of the head, the top of the hair and the chin. */
private fun facePoints(f: Face): List<Pair<Float, Float>> {
    val e = f.eyes
    return listOf(
        f.x - e * 1.25f to f.y,
        f.x + e * 1.25f to f.y,
        f.x to f.y - e * 1.7f,
        f.x to f.y + e * 2.1f,
        f.x - e * 0.95f to f.y - e * 1.25f,
        f.x + e * 0.95f to f.y - e * 1.25f,
        f.x - e * 0.9f to f.y + e * 1.5f,
        f.x + e * 0.9f to f.y + e * 1.5f,
    )
}

/** True when ([x], [y]) is inside the flower drawn over [f], a little in from its outline, lobes included. */
private fun inFlower(
    x: Float,
    y: Float,
    f: PhotoFrame,
): Boolean {
    val r = f.width / 2f
    val dx = x - (f.left + r)
    val dy = y - (f.top + r)
    val shape = PhotoShape.Flower.shape
    // The same outline LobedShape draws: the first lobe at the top, going round clockwise.
    val angle = atan2(dx, -dy)
    val edge = r * ((1 + shape.valley) / 2 + (1 - shape.valley) / 2 * cos(shape.lobes * angle))
    return hypot(dx, dy) <= edge * FLOWER_MARGIN
}

/** Faces keep this share of the way to the outline, so none touches it. */
private const val FLOWER_MARGIN = 0.94f

/** The flower's average reach, as a share of its radius, for a first guess at the square's size. */
private const val FLOWER_OUTER = 0.9f

/** A little air around the faces, so nobody touches the outline. */
private const val FLOWER_ROOM = 1.12f

/** Faces in [bitmap], with Android's own detector: no library, nothing downloaded. Empty when it finds none or fails. */
internal fun findFaces(bitmap: Bitmap): List<Face> =
    runCatching {
        // The detector wants an even width in RGB 565; a 480 px copy is plenty to find a face and takes a few ms.
        val scale = min(1f, DETECT_PX / max(bitmap.width, bitmap.height).toFloat())
        val w = ((bitmap.width * scale).roundToInt() / 2 * 2).coerceAtLeast(2)
        val h = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(bitmap, w, h, true).copy(Bitmap.Config.RGB_565, false)
        val found = arrayOfNulls<FaceDetector.Face>(MAX_FACES)
        val count = FaceDetector(w, h, MAX_FACES).findFaces(small, found)
        small.recycle()
        val mid = android.graphics.PointF()
        found
            .take(count)
            .filterNotNull()
            .filter { it.confidence() >= MIN_CONFIDENCE }
            .map {
                it.getMidPoint(mid)
                Face(mid.x / scale, mid.y / scale, it.eyesDistance() / scale)
            }
    }.getOrDefault(emptyList())

/** A small, blurred copy of [bitmap] for the screen's ground: three box blurs on a 96 px copy, about a millisecond. */
internal fun backdropOf(bitmap: Bitmap): Bitmap {
    val w = BACKDROP_PX
    val h = (bitmap.height * w / bitmap.width.toFloat()).roundToInt().coerceAtLeast(1)
    val small = Bitmap.createScaledBitmap(bitmap, w, h, true).copy(Bitmap.Config.ARGB_8888, true)
    val px = IntArray(w * h)
    small.getPixels(px, 0, w, 0, 0, w, h)
    for (i in px.indices) px[i] = noPink(px[i])
    repeat(3) { boxBlur(px, w, h, BLUR_RADIUS) }
    small.setPixels(px, 0, w, 0, 0, w, h)
    return small
}

/**
 * The owner's rule is no pink, ever. A blur of a red or magenta photo turns pink under the day veil, so those hues move
 * toward amber and lose some colour before the blur. The move fades in smoothly (from 280 to 300 degrees and from 30
 * down to 10), so neighbouring pixels never jump and no outline appears; skin and brown hair, around 20 to 35 degrees,
 * keep most of their warmth. Yellows, greens and blues stay as they are.
 */
internal fun noPink(argb: Int): Int {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(argb, hsv)
    val w = pinkWeight(hsv[0])
    if (w <= 0f) return argb
    val toAmber = ((AMBER - hsv[0] + 540f) % 360f) - 180f
    hsv[0] = (hsv[0] + w * toAmber + 360f) % 360f
    hsv[1] *= 1f - PINK_DROP * w
    return android.graphics.Color.HSVToColor(argb ushr 24, hsv)
}

/** How much of the move toward amber a hue gets: 1 from magenta through red, 0 outside, smooth in between. */
internal fun pinkWeight(hue: Float): Float = if (hue >= 180f) smooth(PINK_FROM, PINK_FULL, hue) else 1f - smooth(RED_FULL, ORANGE_TO, hue)

private fun smooth(
    from: Float,
    to: Float,
    x: Float,
): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private const val PINK_FROM = 280f
private const val PINK_FULL = 300f
private const val RED_FULL = 10f
private const val ORANGE_TO = 30f
private const val PINK_DROP = 0.45f
private const val AMBER = 38f

/** One horizontal and one vertical running-sum blur, in place. */
private fun boxBlur(
    px: IntArray,
    w: Int,
    h: Int,
    r: Int,
) {
    val out = IntArray(px.size)
    for (pass in 0..1) {
        val (len, lines) = if (pass == 0) w to h else h to w
        val src = if (pass == 0) px else out
        val dst = if (pass == 0) out else px
        for (line in 0 until lines) {
            var a = 0
            var red = 0
            var green = 0
            var blue = 0

            fun at(i: Int) = if (pass == 0) line * w + i.coerceIn(0, len - 1) else i.coerceIn(0, len - 1) * w + line
            for (i in -r..r) {
                val c = src[at(i)]
                a += c ushr 24
                red += (c shr 16) and 0xFF
                green += (c shr 8) and 0xFF
                blue += c and 0xFF
            }
            val n = 2 * r + 1
            for (i in 0 until len) {
                dst[at(i)] = ((a / n) shl 24) or ((red / n) shl 16) or ((green / n) shl 8) or (blue / n)
                val add = src[at(i + r + 1)]
                val drop = src[at(i - r)]
                a += (add ushr 24) - (drop ushr 24)
                red += ((add shr 16) and 0xFF) - ((drop shr 16) and 0xFF)
                green += ((add shr 8) and 0xFF) - ((drop shr 8) and 0xFF)
                blue += (add and 0xFF) - (drop and 0xFF)
            }
        }
    }
}

/** Everything the call screens need from [bitmap]. Plain code, so tests can build one from any picture. */
internal fun posterPhotoOf(
    bitmap: Bitmap,
    faces: List<Face> = findFaces(bitmap),
): PosterPhoto =
    PosterPhoto(
        bitmap.asImageBitmap(),
        backdropOf(bitmap).asImageBitmap(),
        frameFor(bitmap.width, bitmap.height, faces),
        flowerFrame(bitmap.width, bitmap.height, faces),
    )

/** Ready photos by URI, so a second call from the same person shows at once. About 3 MB each at most. */
internal object Ready : LruCache<String, PosterPhoto>(12 * 1024 * 1024) {
    override fun sizeOf(
        key: String,
        value: PosterPhoto,
    ) = value.photo.width * value.photo.height * 4
}

/** The caller's photo at [uri] made ready on a background thread, null until then or when there is none. */
@Composable
internal fun rememberPosterPhoto(uri: String?): PosterPhoto? {
    val context = LocalContext.current
    val ready by produceState(uri?.let(Ready::get), uri) {
        if (uri == null || value != null) return@produceState
        value =
            withContext(Dispatchers.Default) {
                runCatching { decode(context, uri.toUri())?.let { posterPhotoOf(it) } }.getOrNull()
            }?.also { Ready.put(uri, it) }
    }
    return ready
}

/** Decodes [uri] no smaller than [PHOTO_PX] on its short side: enough for the sharp part, not the 12 MB of a camera shot. */
internal fun decode(
    context: Context,
    uri: Uri,
): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= PHOTO_PX) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}

/**
 * The sharp part of the photo, as large as fits in [maxWidth] x [maxHeight] without showing one photo pixel bigger than
 * [MAX_ENLARGE] screen pixels, so it never turns soft. A circle for one face, a soft square for the rest.
 */
@Composable
internal fun Portrait(
    poster: PosterPhoto,
    maxWidth: Dp,
    maxHeight: Dp,
    modifier: Modifier = Modifier,
    shadow: Boolean = true,
) {
    val f = poster.frame
    val painter =
        remember(poster) {
            BitmapPainter(poster.photo, IntOffset(f.left, f.top), IntSize(f.width, f.height), FilterQuality.High)
        }
    val density = LocalDensity.current.density
    // Screen pixels per photo pixel: as big as the room allows, never past MAX_ENLARGE.
    val k = minOf(MAX_ENLARGE, maxWidth.value * density / f.width, maxHeight.value * density / f.height)
    val shape = if (f.round) CircleShape else RoundedCornerShape(28.dp)
    Image(
        painter,
        contentDescription = null,
        modifier
            .clearAndSetSemantics {}
            .size((f.width * k / density).dp, (f.height * k / density).dp)
            .then(if (shadow) Modifier.shadow(18.dp, shape, clip = false) else Modifier)
            .clip(shape),
        contentScale = ContentScale.Crop,
    )
}

/**
 * The caller's photo in the flower (1.4.2, the owner's pick after 1.4.1's large photo): the [PosterPhoto.flower]
 * square, sharp to the edge, no fading, as wide as [maxSide] allows without one photo pixel covering more than
 * [FLOWER_ENLARGE] screen pixels, so a small photo makes a smaller flower rather than a soft one.
 */
@Composable
internal fun FlowerPhoto(
    poster: PosterPhoto,
    maxSide: Dp,
    modifier: Modifier = Modifier,
) {
    val f = poster.flower
    val painter =
        remember(poster) {
            BitmapPainter(poster.photo, IntOffset(f.left, f.top), IntSize(f.width, f.height), FilterQuality.High)
        }
    val density = LocalDensity.current.density
    val side = min(maxSide.value, f.width * FLOWER_ENLARGE / density)
    Image(
        painter,
        contentDescription = null,
        modifier.clearAndSetSemantics {}.size(side.dp).clip(PhotoShape.Flower.shape),
        contentScale = ContentScale.Crop,
    )
}

/** Screen pixels one photo pixel may cover in the flower: a usual 720 px contact photo fills it, never soft. */
internal const val FLOWER_ENLARGE = 1.6f

/** Head and shoulders are about this many eye-distances across. */
private const val HEAD_AND_SHOULDERS = 6.2f
private val SQUARE_ISH = 0.8f..1.25f
private const val DETECT_PX = 480f
private const val MAX_FACES = 6
private const val MIN_CONFIDENCE = 0.3f
private const val BACKDROP_PX = 96
private const val BLUR_RADIUS = 6
private const val PHOTO_PX = 900

/** One photo pixel may cover at most this many screen pixels. */
internal const val MAX_ENLARGE = 1.25f
