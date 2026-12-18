package io.github.saif64.bubblephone.card

import android.content.ContentResolver
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.camera.core.CameraControl
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import java.util.concurrent.Executors
import kotlin.math.max

/**
 * The back camera, read for QR codes. Frames are read one at a time on their own thread, the newest kept and the rest
 * dropped, and only the brightness plane is read. Nothing is saved or sent. [paused] stops reading while a result shows.
 */
@Composable
fun CameraFeed(
    torch: Boolean,
    paused: Boolean,
    onText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val stopped by rememberUpdatedState(paused)
    val found by rememberUpdatedState(onText)
    var control by remember { mutableStateOf<CameraControl?>(null) }
    DisposableEffect(owner) {
        val reader = Executors.newSingleThreadExecutor()
        val future = ProcessCameraProvider.getInstance(context)
        var gone = false
        var frame = ByteArray(0)
        future.addListener(
            {
                if (gone) return@addListener
                val provider = future.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                analysis.setAnalyzer(reader) { image ->
                    image.use {
                        if (!stopped) {
                            val size = it.planes[0].buffer.remaining()
                            if (frame.size != size) frame = ByteArray(size)
                            readFrame(it, frame)?.let { text -> view.post { found(text) } }
                        }
                    }
                }
                provider.unbindAll()
                control =
                    runCatching { provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis) }
                        .getOrNull()
                        ?.cameraControl
            },
            ContextCompat.getMainExecutor(context),
        )
        onDispose {
            gone = true
            control = null
            if (future.isDone) runCatching { future.get().unbindAll() }
            reader.shutdown()
        }
    }
    LaunchedEffect(control, torch) { control?.enableTorch(torch) }
    AndroidView({ view }, modifier)
}

/** The QR text in a camera frame, from its brightness plane alone. [frame] is reused from frame to frame. */
private fun readFrame(
    image: ImageProxy,
    frame: ByteArray,
): String? {
    val plane = image.planes[0]
    val buffer = plane.buffer
    buffer.rewind()
    buffer.get(frame, 0, frame.size)
    val stride = plane.rowStride
    // The last row can be shorter than the stride, so the data is as tall as it is whole.
    val rows = (frame.size + stride - image.width) / stride
    val height = minOf(image.height, rows)
    val source = PlanarYUVLuminanceSource(frame, stride, rows, 0, 0, image.width, height, false)
    return readQr(source)
}

/** The QR text in the picture at [uri], read harder than a camera frame. Runs off the main thread. */
fun readPicture(
    resolver: ContentResolver,
    uri: Uri,
): String? =
    runCatching {
        val picture =
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > MAX_PICTURE) decoder.setTargetSampleSize((longest + MAX_PICTURE - 1) / MAX_PICTURE)
            }
        val pixels = IntArray(picture.width * picture.height)
        picture.getPixels(pixels, 0, picture.width, 0, 0, picture.width, picture.height)
        readQr(RGBLuminanceSource(picture.width, picture.height, pixels), harder = true)
    }.getOrNull()

private const val MAX_PICTURE = 2000
