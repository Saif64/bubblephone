package io.github.saif64.bubblephone.card

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** [text] as QR modules, made on the phone. UTF-8, so a Bangla name reads back as written. */
fun qrModules(text: String): BitMatrix =
    QRCodeWriter().encode(
        text,
        BarcodeFormat.QR_CODE,
        0,
        0,
        mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 0,
        ),
    )

/** The code drawn square, one dark square per module. Size it with [modifier]. */
@Composable
fun QrCode(
    text: String,
    label: String,
    modifier: Modifier = Modifier,
    ink: Color = Color(0xFF111113),
) {
    val modules = remember(text) { qrModules(text) }
    Canvas(modifier.semantics { contentDescription = label }) {
        val cell = size.minDimension / modules.width
        val square = Size(cell + 0.5f, cell + 0.5f)
        for (y in 0 until modules.height) {
            for (x in 0 until modules.width) {
                if (modules[x, y]) drawRect(ink, Offset(x * cell, y * cell), square)
            }
        }
    }
}

/** The code as a picture to share: black on white with a quiet border, [side] px square. */
fun qrPicture(
    text: String,
    side: Int = SHARE_SIDE,
): Bitmap {
    val modules = qrModules(text)
    val quiet = QUIET_MODULES
    val cells = modules.width + quiet * 2
    val cell = (side / cells).coerceAtLeast(1)
    val drawn = cell * cells
    val pixels = IntArray(drawn * drawn) { WHITE }
    for (y in 0 until modules.height) {
        for (x in 0 until modules.width) {
            if (!modules[x, y]) continue
            val left = (x + quiet) * cell
            val top = (y + quiet) * cell
            for (row in top until top + cell) pixels.fill(BLACK, row * drawn + left, row * drawn + left + cell)
        }
    }
    return Bitmap.createBitmap(pixels, drawn, drawn, Bitmap.Config.ARGB_8888)
}

/** The text in a QR code in [source], or null when there is none to read. */
fun readQr(
    source: LuminanceSource,
    harder: Boolean = false,
): String? =
    try {
        val hints =
            buildMap {
                put(DecodeHintType.CHARACTER_SET, "UTF-8")
                if (harder) put(DecodeHintType.TRY_HARDER, true)
            }
        QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source)), hints).text
    } catch (e: ReaderException) {
        null
    }

private const val SHARE_SIDE = 1080
private const val QUIET_MODULES = 4
private const val WHITE = -0x1
private const val BLACK = -0x1000000
