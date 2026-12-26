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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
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
    /** The photo made ready to fill the call screens from edge to edge, whatever its size. */
    val fill: Fill? = null,
)

/**
 * A photo made ready to fill the call screens from the top down (1.5.0): [image] is already the screen's width, its
 * faces at [faceY] (their middle), [headY] (top of the highest head) and [chinY] (lowest chin), in its pixels.
 * [topEdge] and [bottomEdge] are its first and last rows, averaged and softened across, one pixel tall: stretched
 * above and below the photo they carry on its own colours and light, so no band or box shows.
 */
@Immutable
class Fill(
    val image: ImageBitmap,
    val faceY: Float,
    val headY: Float,
    val chinY: Float,
    val topEdge: ImageBitmap,
    val bottomEdge: ImageBitmap,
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
data class Face(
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
    screen: IntSize = screenSize(),
): PosterPhoto =
    PosterPhoto(
        bitmap.asImageBitmap(),
        backdropOf(bitmap).asImageBitmap(),
        frameFor(bitmap.width, bitmap.height, faces),
        fillOf(bitmap, faces, screen),
    )

/** The phone's whole screen in pixels, upright. */
internal fun screenSize(): IntSize {
    val m =
        android.content.res.Resources
            .getSystem()
            .displayMetrics
    return IntSize(min(m.widthPixels, m.heightPixels), max(m.widthPixels, m.heightPixels))
}

/**
 * Every photo fills the call screen (1.5.0, the owner's ask: full screen like iOS, never a small photo). It is
 * enlarged until it reaches from the top of the screen down behind the buttons, but never past [MOST_ENLARGE] (1.3.0
 * stretched a 720 px photo 3.3 times, which he saw as pixelated), and cut at the sides around the faces; a wide photo
 * keeps the face nearest its middle when the faces are far apart. A photo too small to reach that far carries on below
 * in its own colours. Enlarging happens once, here, with a sharper filter than the screen's own and light sharpening.
 */
internal fun fillOf(
    bitmap: Bitmap,
    faces: List<Face>,
    screen: IntSize,
): Fill? {
    val w = bitmap.width
    val h = bitmap.height
    val sw = screen.width
    val sh = screen.height
    if (w <= 0 || h <= 0 || sw <= 0 || sh <= 0) return null
    var kept = faces
    val spread = (faces.maxOfOrNull { it.x + it.eyes * 2.4f } ?: 0f) - (faces.minOfOrNull { it.x - it.eyes * 2.4f } ?: 0f)
    if (spread > h * WIDE_MOST) kept = listOfNotNull(faces.minByOrNull { kotlin.math.abs(it.x - w / 2f) })
    val reach = sh * REACH
    // Fill the width at least; reach down behind the buttons when the photo allows it without going soft.
    val faceL = kept.minOfOrNull { it.x - it.eyes * 2.2f }
    val faceR = kept.maxOfOrNull { it.x + it.eyes * 2.2f }
    // Everyone in it stays in: two or more faces side by side hold the enlargement down to what shows them all.
    val group = if (kept.size > 1 && faceL != null && faceR != null) sw / (faceR - faceL).coerceAtLeast(1f) else Float.MAX_VALUE
    val k = max(sw / w.toFloat(), minOf(reach / h, MOST_ENLARGE, group))
    val cw = (sw / k).coerceAtMost(w.toFloat())
    val cx = if (faceL != null && faceR != null) (faceL + faceR) / 2f else w / 2f
    val left = (cx - cw / 2f).coerceIn(0f, w - cw).roundToInt()
    val outH = (h * k).roundToInt().coerceAtLeast(1)
    val big =
        if (k > ENLARGE_AT) {
            enlarge(bitmap, left, cw.roundToInt().coerceIn(1, w - left), sw, outH, sharpen = if (k >= 2f) 0.5f else 0.3f)
        } else {
            Bitmap.createScaledBitmap(Bitmap.createBitmap(bitmap, left, 0, cw.roundToInt().coerceIn(1, w - left), h), sw, outH, true)
        }
    val head = kept.minOfOrNull { it.y - it.eyes * 1.7f } ?: (h * 0.18f)
    val chin = kept.maxOfOrNull { it.y + it.eyes * 2.1f } ?: (h * 0.55f)
    val mid = if (kept.isEmpty()) h * 0.36f else (kept.minOf { it.y } + kept.maxOf { it.y }) / 2f
    return Fill(
        big.asImageBitmap(),
        mid * k,
        head * k,
        chin * k,
        edgeOf(big, top = true).asImageBitmap(),
        edgeOf(big, top = false).asImageBitmap(),
    )
}

/** The first or last [EDGE_ROWS] of [b] averaged into one row, then softened across, so stretching it shows no lines. */
private fun edgeOf(
    b: Bitmap,
    top: Boolean,
): Bitmap {
    val w = b.width
    val rows = max(1, (b.height * EDGE_ROWS).roundToInt())
    val px = IntArray(w * rows)
    b.getPixels(px, 0, w, 0, if (top) 0 else b.height - rows, w, rows)
    val sum = Array(3) { FloatArray(w) }
    for (y in 0 until rows) {
        for (x in 0 until w) {
            val c = px[y * w + x]
            sum[0][x] += ((c shr 16) and 0xFF).toFloat()
            sum[1][x] += ((c shr 8) and 0xFF).toFloat()
            sum[2][x] += (c and 0xFF).toFloat()
        }
    }
    val r = max(1, (w * EDGE_SOFT).roundToInt())
    val line = IntArray(w)
    for (x in 0 until w) {
        var n = 0
        val v = FloatArray(3)
        for (i in max(0, x - r)..min(w - 1, x + r)) {
            for (ch in 0..2) v[ch] += sum[ch][i]
            n++
        }
        val d = n * rows.toFloat()
        line[x] = (0xFF shl 24) or ((v[0] / d).roundToInt() shl 16) or ((v[1] / d).roundToInt() shl 8) or (v[2] / d).roundToInt()
    }
    for (i in line.indices) line[i] = noPink(line[i])
    val out = Bitmap.createBitmap(w, 1, Bitmap.Config.ARGB_8888)
    out.setPixels(line, 0, w, 0, 0, w, 1)
    return out
}

/** Faces spread wider than this share of the photo's height would make a strip: the middle one leads. */
private const val WIDE_MOST = 2.2f

/** How far down the photo reaches when it can, as a share of the screen's height: behind the buttons. */
private const val REACH = 0.86f

/** The most a photo is enlarged to reach down; past it, it carries on in its own colours. Fit to the width may pass it. */
internal const val MOST_ENLARGE = 2.5f

/** Below this enlargement the plain filter is sharp enough. */
private const val ENLARGE_AT = 1.05f

/** The share of the photo's height averaged into its edge, and how far across that edge is softened. */
private const val EDGE_ROWS = 0.08f
private const val EDGE_SOFT = 0.2f

/**
 * Columns [left] to [left] + [w] of [src], enlarged to [outW] x [outH] with a Catmull-Rom filter, which keeps edges
 * crisper than the bilinear one the screen uses, then sharpened by [sharpen]. Runs once per photo, off the main thread.
 */
internal fun enlarge(
    src: Bitmap,
    left: Int,
    w: Int,
    outW: Int,
    outH: Int,
    sharpen: Float,
): Bitmap {
    val h = src.height
    val px = IntArray(w * h)
    src.getPixels(px, 0, w, left, 0, w, h)
    // Rows first, into four channels, then columns.
    val a1 = FloatArray(outW * h)
    val r1 = FloatArray(outW * h)
    val g1 = FloatArray(outW * h)
    val b1 = FloatArray(outW * h)
    val sx = w / outW.toFloat()
    for (x in 0 until outW) {
        val fx = (x + 0.5f) * sx - 0.5f
        val x0 = kotlin.math.floor(fx).toInt()
        val t = fx - x0
        val wts = cubic(t)
        for (y in 0 until h) {
            var a = 0f
            var r = 0f
            var g = 0f
            var b = 0f
            for (i in 0..3) {
                val c = px[y * w + (x0 - 1 + i).coerceIn(0, w - 1)]
                val q = wts[i]
                a += q * (c ushr 24)
                r += q * ((c shr 16) and 0xFF)
                g += q * ((c shr 8) and 0xFF)
                b += q * (c and 0xFF)
            }
            val o = y * outW + x
            a1[o] = a
            r1[o] = r
            g1[o] = g
            b1[o] = b
        }
    }
    val out = IntArray(outW * outH)
    val sy = h / outH.toFloat()
    for (y in 0 until outH) {
        val fy = (y + 0.5f) * sy - 0.5f
        val y0 = kotlin.math.floor(fy).toInt()
        val wts = cubic(fy - y0)
        for (x in 0 until outW) {
            var a = 0f
            var r = 0f
            var g = 0f
            var b = 0f
            for (i in 0..3) {
                val o = (y0 - 1 + i).coerceIn(0, h - 1) * outW + x
                val q = wts[i]
                a += q * a1[o]
                r += q * r1[o]
                g += q * g1[o]
                b += q * b1[o]
            }
            val ai = a.roundToInt().coerceIn(0, 255)
            val ri = r.roundToInt().coerceIn(0, 255)
            val gi = g.roundToInt().coerceIn(0, 255)
            val bi = b.roundToInt().coerceIn(0, 255)
            out[y * outW + x] = (ai shl 24) or (ri shl 16) or (gi shl 8) or bi
        }
    }
    if (sharpen > 0f) sharpenInPlace(out, outW, outH, sharpen)
    val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    bitmap.setPixels(out, 0, outW, 0, 0, outW, outH)
    return bitmap
}

/** Catmull-Rom weights for the four pixels around a point [t] of the way from the second to the third. */
private fun cubic(t: Float): FloatArray {
    val t2 = t * t
    val t3 = t2 * t
    return floatArrayOf(
        (-t3 + 2 * t2 - t) / 2f,
        (3 * t3 - 5 * t2 + 2) / 2f,
        (-3 * t3 + 4 * t2 + t) / 2f,
        (t3 - t2) / 2f,
    )
}

/** An unsharp mask with a 3 x 3 blur: each colour moves away from its neighbours' average by [amount]. */
private fun sharpenInPlace(
    px: IntArray,
    w: Int,
    h: Int,
    amount: Float,
) {
    val src = px.copyOf()
    for (y in 1 until h - 1) {
        for (x in 1 until w - 1) {
            var r = 0
            var g = 0
            var b = 0
            for (dy in -1..1) {
                for (dx in -1..1) {
                    val c = src[(y + dy) * w + x + dx]
                    r += (c shr 16) and 0xFF
                    g += (c shr 8) and 0xFF
                    b += c and 0xFF
                }
            }
            val c = src[y * w + x]

            fun at(
                v: Int,
                sum: Int,
            ) = (v + amount * (v - sum / 9f)).roundToInt().coerceIn(0, 255)
            px[y * w + x] =
                (c and 0xFF000000.toInt()) or (at((c shr 16) and 0xFF, r) shl 16) or (at((c shr 8) and 0xFF, g) shl 8) or
                at(c and 0xFF, b)
        }
    }
}

/** Ready photos by URI, so a second call from the same person shows at once: a full-screen photo is about 12 MB. */
internal object Ready : LruCache<String, PosterPhoto>(28 * 1024 * 1024) {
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

/**
 * Decodes [uri] just large enough for the call screen: [PHOTO_PX] on its short side for the flower, and large enough to
 * cover the whole screen 1:1 when it can, never the full 48 MB of a camera shot.
 */
internal fun decode(
    context: Context,
    uri: Uri,
): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    val w = bounds.outWidth
    val h = bounds.outHeight
    if (w <= 0 || h <= 0) return null
    val screen = screenSize()
    val need = max(PHOTO_PX / min(w, h).toFloat(), max(screen.width / w.toFloat(), screen.height / h.toFloat()))
    val scale = need.coerceAtMost(1f)
    var sample = 1
    while (sample * 2 * scale <= 1f) sample *= 2
    val options =
        BitmapFactory.Options().apply {
            inSampleSize = sample
            // The rest of the way down in the same decode, so the large picture never sits in memory whole.
            val rest = scale * sample
            if (rest < 0.99f) {
                inScaled = true
                inDensity = 1000
                inTargetDensity = (1000 * rest).roundToInt()
            }
        }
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
 * The caller's photo over the whole screen, behind everything (1.5.0): from the top, behind the name, down behind the
 * buttons, never stretched one way more than the other, the face under the name. Where the photo ends inside the
 * screen it melts into its own edge colours. [inCall] lifts the face so the card never covers the chin. A light shade
 * sits only behind the words at the top and the buttons at the bottom, so white words read on a white photo too.
 */
@Composable
internal fun FillPhoto(
    poster: PosterPhoto,
    inCall: Boolean,
    modifier: Modifier = Modifier,
) {
    val f = poster.fill ?: return
    Canvas(modifier.fillMaxSize().clearAndSetSemantics {}) {
        val k = size.width / f.image.width
        val band = f.image.height * k
        val face = f.faceY * k
        val head = f.headY * k
        val chin = f.chinY * k
        val h = size.height
        val w = size.width
        var target = h * if (inCall) FACE_IN_CALL else FACE_RINGING
        // The top of the head stays under the name; in a call, the chin stays above the card.
        target = max(target, h * HEAD_LOWEST + (face - head))
        if (inCall) target = min(target, h * CHIN_IN_CALL - (chin - face))
        val reach = h * 0.86f
        val lo = if (inCall) min(-band * 0.4f, reach - band) else min(0f, reach - band)
        val hi = max(0f, reach - band)
        val top = (target - face).coerceIn(min(lo, hi), max(lo, hi))
        val bottom = top + band
        val fade = band * EDGE_FADE
        // Its own colours above and below, overlapping the photo where it fades.
        if (top > 0f) {
            drawImage(
                f.topEdge,
                IntOffset.Zero,
                IntSize(f.topEdge.width, 1),
                IntOffset.Zero,
                IntSize(w.roundToInt(), (top + fade).roundToInt()),
            )
        }
        if (bottom < h) {
            val from = (bottom - fade).roundToInt()
            drawImage(
                f.bottomEdge,
                IntOffset.Zero,
                IntSize(f.bottomEdge.width, 1),
                IntOffset(0, from),
                IntSize(w.roundToInt(), (h - from).roundToInt().coerceAtLeast(1)),
            )
        }
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, top, w, bottom), Paint())
            drawImage(
                f.image,
                dstOffset = IntOffset(0, top.roundToInt()),
                dstSize = IntSize(w.roundToInt(), band.roundToInt()),
                filterQuality = FilterQuality.High,
            )
            if (top > 0f || bottom < h) {
                val edge = (fade / band).coerceIn(0.01f, 0.45f)
                drawRect(
                    Brush.verticalGradient(
                        0f to if (top > 0f) Color.Transparent else Color.Black,
                        edge to Color.Black,
                        1f - edge to Color.Black,
                        1f to if (bottom < h) Color.Transparent else Color.Black,
                        startY = top,
                        endY = bottom,
                    ),
                    topLeft = Offset(0f, top),
                    size = Size(w, band),
                    blendMode = BlendMode.DstIn,
                )
            }
            canvas.restore()
        }
        drawRect(
            Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.55f),
                0.6f to Color.Black.copy(alpha = 0.28f),
                1f to Color.Transparent,
                endY = h * 0.26f,
            ),
        )
        drawRect(
            Brush.verticalGradient(
                0f to Color.Transparent,
                0.45f to Color.Black.copy(alpha = 0.3f),
                1f to Color.Black.copy(alpha = 0.7f),
                startY = h * 0.5f,
                endY = h,
            ),
        )
    }
}

/** Where the middle of the faces sits, as a share of the screen's height, while it rings and during a call. */
private const val FACE_RINGING = 0.3f
private const val FACE_IN_CALL = 0.27f

/** The top of the head stays below this, under the name; in a call the chin stays above the card. */
private const val HEAD_LOWEST = 0.165f
private const val CHIN_IN_CALL = 0.41f

/** How much of the photo's height melts into its edge colours where it ends inside the screen. */
private const val EDGE_FADE = 0.18f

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
