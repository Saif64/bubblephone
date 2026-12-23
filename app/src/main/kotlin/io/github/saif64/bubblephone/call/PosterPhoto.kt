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
    /** The person cut out, once it was made after an earlier call; null until then, for groups, or with no clear person. */
    val cutout: Cutout? = null,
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
    cutout: Cutout? = null,
): PosterPhoto =
    PosterPhoto(
        bitmap.asImageBitmap(),
        backdropOf(bitmap).asImageBitmap(),
        frameFor(bitmap.width, bitmap.height, faces),
        // A group stays together in its soft square; the cut-out is for one person.
        cutout.takeIf { faces.size <= 1 },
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
    val made by CutoutWork.made.collectAsState()
    // When a cut-out is made while the photo shows, the photo already showing stays until the new one is ready.
    var last by remember(uri) { mutableStateOf<PosterPhoto?>(null) }
    val ready by key(uri, made) {
        produceState(uri?.let(Ready::get) ?: last) {
            if (uri == null || Ready.get(uri) != null) return@produceState
            if (uri == null || value != null) return@produceState
            value =
                withContext(Dispatchers.Default) {
                    runCatching {
                        decode(context, uri.toUri())?.let { posterPhotoOf(it, cutout = Cutouts.saved(context, uri)) }
                    }.getOrNull()
                }?.also { Ready.put(uri, it) } ?: value
        }
    }
    last = ready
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

/** The cut-out person, as large as the room allows without enlarging a photo pixel past [MAX_ENLARGE]. */
@Composable
internal fun StandingPerson(
    cutout: Cutout,
    top: Float,
    bottom: Float,
) {
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val image = cutout.image
        val roomW = constraints.maxWidth * 0.94f
        val roomH = (bottom - top).coerceAtLeast(1f)
        val k = minOf(MAX_ENLARGE, roomW / image.width, roomH / image.height)
        val w = image.width * k
        val h = image.height * k
        Image(
            image,
            contentDescription = null,
            Modifier
                // The head, not the whole cut-out, stands in the middle, as iOS centres the face under the name.
                .offset { IntOffset((constraints.maxWidth / 2f - w * cutout.headX).roundToInt(), top.roundToInt()) }
                .size(with(density) { w.toDp() }, with(density) { h.toDp() })
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(Brush.verticalGradient(0.68f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
                }.clearAndSetSemantics {},
            contentScale = ContentScale.FillBounds,
            filterQuality = FilterQuality.High,
        )
    }
}

/**
 * The photo itself, large and sharp, while there is no cut-out yet: the part around the face, as big as the room between
 * [top] and [bottom] (screen pixels) allows without passing [MAX_ENLARGE], its edges fading into the blur so it reads as
 * the person on the ground and not as a pasted rectangle. A small photo stays as large as it stays sharp.
 */
@Composable
internal fun LargePhoto(
    poster: PosterPhoto,
    top: Float,
    bottom: Float,
) {
    val photo = poster.photo
    val f = poster.frame
    Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.clearAndSetSemantics {}) {
        val roomW = size.width * ROOM_WIDTH
        val roomH = (bottom - top).coerceAtLeast(1f)
        // The part of the photo to show: the room's shape, kept between a tall portrait and a square.
        val aspect = (roomW / roomH).coerceIn(TALLEST, WIDEST)
        // One face: the room's shape around it. A group: the whole group with a margin, so nobody is cut in half.
        val cropW =
            if (f.round) min(photo.width.toFloat(), photo.height * aspect) else min(photo.width.toFloat(), f.width * GROUP_MARGIN)
        val cropH =
            if (f.round) cropW / aspect else min(photo.height.toFloat(), f.height * GROUP_MARGIN)
        val faceX = f.left + f.width / 2f
        val faceY = f.top + f.height / 2f
        val srcLeft = (faceX - cropW / 2f).coerceIn(0f, photo.width - cropW)
        val srcTop = (faceY - cropH * FACE_HEIGHT).coerceIn(0f, photo.height - cropH)
        val k = minOf(MAX_ENLARGE, roomW / cropW, roomH / cropH)
        val w = cropW * k
        val h = cropH * k
        val left = (size.width - w) / 2f
        val y = top + (roomH - h) * SINK
        drawImage(
            photo,
            srcOffset = IntOffset(srcLeft.roundToInt(), srcTop.roundToInt()),
            srcSize = IntSize(cropW.roundToInt(), cropH.roundToInt()),
            dstOffset = IntOffset(left.roundToInt(), y.roundToInt()),
            dstSize = IntSize(w.roundToInt(), h.roundToInt()),
            filterQuality = FilterQuality.High,
        )
        // Soft on all four sides, softest at the foot, as the cut-out fades into the buttons.
        drawRect(
            Brush.verticalGradient(
                0f to Color.Transparent,
                EDGE to Color.Black,
                FOOT to Color.Black,
                1f to Color.Transparent,
                startY = y,
                endY = y + h,
            ),
            blendMode = BlendMode.DstIn,
        )
        drawRect(
            Brush.horizontalGradient(
                0f to Color.Transparent,
                EDGE to Color.Black,
                1f - EDGE to Color.Black,
                1f to Color.Transparent,
                startX = left,
                endX = left + w,
            ),
            blendMode = BlendMode.DstIn,
        )
    }
}

private const val ROOM_WIDTH = 0.94f
private const val TALLEST = 0.7f
private const val WIDEST = 1f
private const val FACE_HEIGHT = 0.42f
private const val SINK = 0.3f
private const val EDGE = 0.18f
private const val GROUP_MARGIN = 1.16f
private const val FOOT = 0.7f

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

/** Cut-outs are made one at a time, in the background, after a call has stopped ringing. */
internal object CutoutWork {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))

    /** Makes the cut-out for the photo at [uri] if it was never looked at, then lets the next call use it. */
    fun after(
        context: Context,
        uri: String,
    ) {
        val app = context.applicationContext
        if (Cutouts.looked(app, uri)) return
        scope.launch {
            runCatching {
                val bitmap = decode(app, uri.toUri()) ?: return@launch
                if (findFaces(bitmap).size > 1) {
                    Cutouts.none(app, uri)
                    return@launch
                }
                Cutouts.make(app, uri, bitmap)
                Ready.remove(uri)
                made.value = made.value + 1
            }
        }
    }

    /** Counts cut-outs made, so a screen showing that photo now picks its cut-out up without waiting for the next call. */
    val made = MutableStateFlow(0)
}
