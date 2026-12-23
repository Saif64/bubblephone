package io.github.saif64.bubblephone.call

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.tensorflow.lite.Interpreter
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The person lifted out of their photo, for iOS 27's look where the head stands in front of the name.
 *
 * Made on the phone by MediaPipe's selfie segmentation model (Apache 2.0, `assets/models`, 249 KB) run through LiteRT,
 * both packed in the app: no Google Play services, nothing downloaded, no internet permission. It runs once per photo,
 * after a call or when a photo is set, never while a call rings, and the result is saved, so the next call only reads a
 * file. When the model finds no clear person, or the edge is too ragged, there is no cut-out and the sharp circle shows.
 */
@Immutable
class Cutout(
    /** The person on a clear ground, cropped to them, at the photo's own pixels. */
    val image: ImageBitmap,
    /** Where the middle of the head is, from the left, as a share of [image]'s width: the screen centres on this. */
    val headX: Float = 0.5f,
)

/** A [Cutout] of [bitmap], with the head found as the middle of the person's top rows. */
internal fun cutoutOf(bitmap: Bitmap): Cutout = Cutout(bitmap.asImageBitmap(), headX(bitmap))

/** The middle of what is opaque in the top [HEAD_SHARE] of [bitmap], as a share of its width; the head sits there. */
internal fun headX(bitmap: Bitmap): Float {
    val w = bitmap.width
    val rows = (bitmap.height * HEAD_SHARE).toInt().coerceAtLeast(1)
    val line = IntArray(w)
    var sum = 0.0
    var count = 0
    for (y in 0 until rows step 4) {
        bitmap.getPixels(line, 0, w, 0, y, w, 1)
        for (x in 0 until w step 2) {
            if ((line[x] ushr 24) > 128) {
                sum += x
                count++
            }
        }
    }
    return if (count == 0) 0.5f else (sum / count / w).toFloat()
}

private const val HEAD_SHARE = 0.3f

/** Saved cut-outs, one PNG a photo, in the app's own storage. */
internal object Cutouts {
    /** The saved cut-out for the photo at [uri], or null when there is none yet or the photo has none. */
    fun saved(
        context: Context,
        uri: String,
    ): Cutout? =
        fileFor(context, uri).takeIf { it.isFile && it.length() > 0 }?.let { f ->
            BitmapFactory.decodeFile(f.path)?.let { cutoutOf(it) }
        }

    /** True once this photo was looked at, with or without a person in it, so it is never looked at twice. */
    fun looked(
        context: Context,
        uri: String,
    ): Boolean = fileFor(context, uri).exists()

    /**
     * Looks for the person in [bitmap] and saves the result for [uri]: a PNG, or an empty file for "no clear person".
     * When the model can't run, nothing is saved.
     * Call it off the main thread and never while a call rings: it takes about 60 ms on a recent phone.
     */
    fun make(
        context: Context,
        uri: String,
        bitmap: Bitmap,
    ) {
        val file = fileFor(context, uri)
        if (file.exists() || noModel) return
        val mask =
            try {
                segment(context, bitmap)
            } catch (e: LinkageError) {
                // LiteRT is packed for 64-bit Arm only; elsewhere its library is missing and the circle stays.
                noModel = true
                return
            } catch (e: Exception) {
                // Nothing is saved, so the photo is tried again after its next call.
                return
            }
        save(file, cutoutBitmap(bitmap, mask))
    }

    /** Saves "no clear person" for [uri], for a photo that is never cut out, such as a group. */
    fun none(
        context: Context,
        uri: String,
    ) {
        val file = fileFor(context, uri)
        if (!file.exists()) save(file, null)
    }

    /** True once the model could not load on this phone, so it is not tried again until the app restarts. */
    @Volatile
    private var noModel = false

    private fun save(
        file: File,
        cut: Bitmap?,
    ) {
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.outputStream().use { out -> cut?.compress(Bitmap.CompressFormat.PNG, 100, out) }
        tmp.renameTo(file)
        cut?.recycle()
    }

    /** Forgets every saved cut-out, for when photos change or a test starts clean. */
    fun forgetAll(context: Context) {
        File(context.filesDir, DIR).deleteRecursively()
    }

    private fun fileFor(
        context: Context,
        uri: String,
    ): File {
        val hash =
            MessageDigest
                .getInstance("SHA-256")
                .digest(uri.toByteArray())
                .joinToString("") { "%02x".format(it) }
                .take(32)
        return File(File(context.filesDir, DIR), "$hash.png")
    }

    /** The model's answer for each of its 256 x 256 cells: how likely a person is there, 0 to 1. */
    private fun segment(
        context: Context,
        bitmap: Bitmap,
    ): FloatArray {
        val model = context.assets.open(MODEL).use { it.readBytes() }
        val modelBuffer =
            ByteBuffer
                .allocateDirect(model.size)
                .order(ByteOrder.nativeOrder())
                .put(model)
                .also { it.rewind() }
        val small = Bitmap.createScaledBitmap(bitmap, MODEL_SIDE, MODEL_SIDE, true)
        val px = IntArray(MODEL_SIDE * MODEL_SIDE)
        small.getPixels(px, 0, MODEL_SIDE, 0, 0, MODEL_SIDE, MODEL_SIDE)
        if (small !== bitmap) small.recycle()
        val input = ByteBuffer.allocateDirect(MODEL_SIDE * MODEL_SIDE * 3 * 4).order(ByteOrder.nativeOrder())
        for (c in px) {
            input.putFloat(((c shr 16) and 0xFF) / 255f)
            input.putFloat(((c shr 8) and 0xFF) / 255f)
            input.putFloat((c and 0xFF) / 255f)
        }
        input.rewind()
        val output = ByteBuffer.allocateDirect(MODEL_SIDE * MODEL_SIDE * 4).order(ByteOrder.nativeOrder())
        Interpreter(modelBuffer, Interpreter.Options().setNumThreads(2)).use { it.run(input, output) }
        output.rewind()
        return FloatArray(MODEL_SIDE * MODEL_SIDE) { output.float }
    }

    private const val DIR = "cutouts"
    private const val MODEL = "models/selfie_segmentation.tflite"
}

/** The side of the model's square input and output. */
internal const val MODEL_SIDE = 256

/**
 * The person from [bitmap], cut along [mask] (the model's 256 x 256 answer) and cropped to them, or null when the photo
 * has no clear person: less than 6% or more than 90% of it, or an edge that is mostly unsure.
 */
internal fun cutoutBitmap(
    bitmap: Bitmap,
    raw: FloatArray,
): Bitmap? {
    val mask = tidy(raw)
    var unsure = 0
    var person = 0
    for (v in mask) {
        if (v > 0.5f) person++
        if (v in 0.15f..0.85f) unsure++
    }
    val share = person / mask.size.toFloat()
    if (share < MIN_PERSON || share > MAX_PERSON) return null
    // A clean outline is a thin band of unsure cells; a ragged or unsure one is wide.
    if (unsure / person.toFloat() > MAX_UNSURE) return null

    val w = bitmap.width
    val h = bitmap.height
    val alpha = ByteArray(w * h)
    var minX = w
    var minY = h
    var maxX = -1
    var maxY = -1
    for (y in 0 until h) {
        val my = (y + 0.5f) * MODEL_SIDE / h - 0.5f
        val y0 = my.toInt().coerceIn(0, MODEL_SIDE - 1)
        val y1 = min(y0 + 1, MODEL_SIDE - 1)
        val fy = (my - y0).coerceIn(0f, 1f)
        for (x in 0 until w) {
            val mx = (x + 0.5f) * MODEL_SIDE / w - 0.5f
            val x0 = mx.toInt().coerceIn(0, MODEL_SIDE - 1)
            val x1 = min(x0 + 1, MODEL_SIDE - 1)
            val fx = (mx - x0).coerceIn(0f, 1f)
            val top = mask[y0 * MODEL_SIDE + x0] * (1 - fx) + mask[y0 * MODEL_SIDE + x1] * fx
            val bottom = mask[y1 * MODEL_SIDE + x0] * (1 - fx) + mask[y1 * MODEL_SIDE + x1] * fx
            val v = edge(top * (1 - fy) + bottom * fy)
            val a = (v * 255).roundToInt()
            alpha[y * w + x] = a.toByte()
            if (a > 24) {
                minX = min(minX, x)
                maxX = max(maxX, x)
                minY = min(minY, y)
                maxY = max(maxY, y)
            }
        }
    }
    if (maxX < minX || maxY < minY) return null
    val cw = maxX - minX + 1
    val ch = maxY - minY + 1
    val px = IntArray(cw * ch)
    bitmap.getPixels(px, 0, cw, minX, minY, cw, ch)
    for (y in 0 until ch) {
        for (x in 0 until cw) {
            val i = y * cw + x
            val a = alpha[(y + minY) * w + x + minX].toInt() and 0xFF
            px[i] = (a shl 24) or (px[i] and 0xFFFFFF)
        }
    }
    return Bitmap.createBitmap(px, cw, ch, Bitmap.Config.ARGB_8888)
}

/**
 * Cleans the model's answer before cutting: keeps only the largest person (stray flecks of background go), then an
 * opening of two cells takes off thin slivers along the shoulders, and one more cell pulls the edge in so no fringe of
 * the old background shows.
 */
internal fun tidy(raw: FloatArray): FloatArray {
    val n = MODEL_SIDE
    val label = IntArray(n * n)
    var best = 0
    var bestSize = 0
    var next = 0
    val queue = IntArray(n * n)
    for (start in 0 until n * n) {
        if (raw[start] <= 0.5f || label[start] != 0) continue
        next++
        var head = 0
        var tail = 0
        queue[tail++] = start
        label[start] = next
        while (head < tail) {
            val i = queue[head++]
            val x = i % n
            val y = i / n
            for ((dx, dy) in NEIGHBOURS) {
                val nx = x + dx
                val ny = y + dy
                if (nx !in 0 until n || ny !in 0 until n) continue
                val j = ny * n + nx
                if (raw[j] > 0.5f && label[j] == 0) {
                    label[j] = next
                    queue[tail++] = j
                }
            }
        }
        if (tail > bestSize) {
            bestSize = tail
            best = next
        }
    }
    // Everything more than two cells from the largest person is background.
    var keep = BooleanArray(n * n) { label[it] == best && best != 0 }
    repeat(2) { keep = grow(keep, n) }
    var m = FloatArray(n * n) { if (keep[it]) raw[it] else 0f }
    m = spread(m, n, OPENING) { a, b -> min(a, b) }
    m = spread(m, n, OPENING) { a, b -> max(a, b) }
    return spread(m, n, 1) { a, b -> min(a, b) }
}

private val NEIGHBOURS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)

private fun grow(
    a: BooleanArray,
    n: Int,
): BooleanArray =
    BooleanArray(n * n) { i ->
        val x = i % n
        val y = i / n
        a[i] || (x > 0 && a[i - 1]) || (x < n - 1 && a[i + 1]) || (y > 0 && a[i - n]) || (y < n - 1 && a[i + n])
    }

/** A square minimum or maximum filter of radius [r], done as two passes. */
private fun spread(
    a: FloatArray,
    n: Int,
    r: Int,
    pick: (Float, Float) -> Float,
): FloatArray {
    val rows = FloatArray(n * n)
    for (y in 0 until n) {
        for (x in 0 until n) {
            var v = a[y * n + x]
            for (d in -r..r) v = pick(v, a[y * n + (x + d).coerceIn(0, n - 1)])
            rows[y * n + x] = v
        }
    }
    val out = FloatArray(n * n)
    for (y in 0 until n) {
        for (x in 0 until n) {
            var v = rows[y * n + x]
            for (d in -r..r) v = pick(v, rows[(y + d).coerceIn(0, n - 1) * n + x])
            out[y * n + x] = v
        }
    }
    return out
}

private const val OPENING = 2

/** Tightens the model's soft edge so no halo of the old background shows around the hair. */
private fun edge(v: Float): Float {
    val t = ((v - EDGE_LOW) / (EDGE_HIGH - EDGE_LOW)).coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}

private const val EDGE_LOW = 0.55f
private const val EDGE_HIGH = 0.9f
private const val MIN_PERSON = 0.06f
private const val MAX_PERSON = 0.9f
private const val MAX_UNSURE = 0.35f
