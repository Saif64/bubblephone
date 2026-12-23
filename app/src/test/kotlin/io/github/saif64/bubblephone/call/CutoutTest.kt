package io.github.saif64.bubblephone.call

import android.graphics.BitmapFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** When the person is cut out, and when the photo keeps its sharp circle instead. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CutoutTest {
    private val photo = BitmapFactory.decodeFile("src/test/resources/faces/astronaut.png")

    @Test
    fun aClearPersonIsCutOutAndCroppedToThem() {
        val cut = cutoutBitmap(photo, maskOf("astronaut-mask"))
        assertNotNull(cut)
        cut!!
        // Cropped to the person, and never larger than the photo: the cut-out is never enlarged here.
        assertTrue(cut.width <= photo.width && cut.height <= photo.height)
        assertTrue("the person, not a sliver", cut.width > photo.width / 2)
        // The corner above the shoulder is the old background: clear.
        assertEquals(0, cut.getPixel(0, 0) ushr 24)
        // The middle of the face is the person: solid.
        assertEquals(255, cut.getPixel(cut.width / 2 - 30, 120) ushr 24)
    }

    @Test
    fun noPersonKeepsTheCircle() {
        assertNull(cutoutBitmap(photo, FloatArray(MODEL_SIDE * MODEL_SIDE)))
    }

    @Test
    fun aPhotoThatIsAllPersonKeepsTheCircle() {
        assertNull(cutoutBitmap(photo, FloatArray(MODEL_SIDE * MODEL_SIDE) { 1f }))
    }

    @Test
    fun anUnsureEdgeKeepsTheCircle() {
        // Half the photo "maybe a person": the model is guessing, so no cut-out.
        val mask = FloatArray(MODEL_SIDE * MODEL_SIDE) { if (it % MODEL_SIDE < MODEL_SIDE / 2) 0.6f else 0f }
        assertNull(cutoutBitmap(photo, mask))
    }

    private fun maskOf(name: String): FloatArray {
        val m = BitmapFactory.decodeFile("src/test/resources/faces/$name.png")
        val px = IntArray(MODEL_SIDE * MODEL_SIDE)
        m.getPixels(px, 0, MODEL_SIDE, 0, 0, MODEL_SIDE, MODEL_SIDE)
        return FloatArray(px.size) { ((px[it] shr 16) and 0xFF) / 255f }
    }
}
