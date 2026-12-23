package io.github.saif64.bubblephone.call

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which part of a photo the call screen shows sharp: always inside the photo, never a sliver, nobody cut out. */
class PhotoFrameTest {
    @Test
    fun oneFaceGetsACircleAroundHeadAndShoulders() {
        val f = frameFor(1080, 1920, listOf(Face(540f, 700f, 130f)))
        assertTrue(f.round)
        assertEquals(f.width, f.height)
        assertInside(f, 1080, 1920)
        assertTrue("face inside", 540 in f.left..(f.left + f.width) && 700 in f.top..(f.top + f.height))
        assertTrue("head and shoulders, not a close crop", f.width >= 130 * 5)
    }

    @Test
    fun aFaceNearTheEdgeStaysInsideThePhoto() {
        val f = frameFor(1920, 1080, listOf(Face(1850f, 150f, 120f)))
        assertInside(f, 1920, 1080)
    }

    @Test
    fun aCloseUpShowsTheWholePhoto() {
        val f = frameFor(1080, 1080, listOf(Face(500f, 550f, 320f)))
        assertEquals(PhotoFrame(0, 0, 1080, 1080, true), f)
    }

    @Test
    fun aGroupKeepsEveryone() {
        val faces = listOf(Face(330f, 530f, 95f), Face(950f, 500f, 95f), Face(1570f, 530f, 95f))
        val f = frameFor(1920, 1080, faces)
        assertFalse(f.round)
        assertInside(f, 1920, 1080)
        for (face in faces) assertTrue("$face kept", face.x.toInt() in f.left..(f.left + f.width))
    }

    @Test
    fun noFaceTallPhotoTakesAPictureFromTheTop() {
        val f = frameFor(1080, 2400, emptyList())
        assertInside(f, 1080, 2400)
        assertEquals(1080, f.width)
        assertEquals(1350, f.height)
    }

    @Test
    fun noFaceWidePhotoTakesAFourByThreeFromTheMiddle() {
        val f = frameFor(1600, 900, emptyList())
        assertInside(f, 1600, 900)
        assertEquals(1200, f.width)
        assertEquals(200, f.left)
    }

    @Test
    fun noFaceSquarePhotoIsAWholeCircle() {
        assertEquals(PhotoFrame(0, 0, 720, 720, true), frameFor(720, 720, emptyList()))
    }

    @Test
    fun flowerKeepsBothFacesOfASmallGroupInside() {
        val faces = listOf(Face(110f, 111f, 26f), Face(280f, 221f, 26f))
        val f = flowerFrame(470, 470, faces)
        assertEquals(f.width, f.height)
        assertInside(f, 470, 470)
        for (face in faces) assertTrue("$face inside $f", face.x in f.left.toFloat()..(f.left + f.width).toFloat())
    }

    @Test
    fun flowerIsSquareAndInsideForAWideOrTallPhoto() {
        val wide = flowerFrame(1280, 720, listOf(Face(919f, 232f, 56f)))
        assertEquals(wide.width, wide.height)
        assertInside(wide, 1280, 720)
        assertTrue(919f in wide.left.toFloat()..(wide.left + wide.width).toFloat())
        val tall = flowerFrame(720, 2400, emptyList())
        assertEquals(720, tall.width)
        assertTrue("a tall photo shows its upper part", tall.top < 2400 / 3)
    }

    @Test
    fun flowerKeepsTheMiddleFaceWhenTheyCantAllFit() {
        val middle = Face(800f, 300f, 40f)
        val f = flowerFrame(1600, 600, listOf(Face(60f, 300f, 40f), middle, Face(1540f, 300f, 40f)))
        assertTrue(middle.x in f.left.toFloat()..(f.left + f.width).toFloat())
        assertInside(f, 1600, 600)
    }

    private fun assertInside(
        f: PhotoFrame,
        w: Int,
        h: Int,
    ) {
        assertTrue("$f inside $w x $h", f.left >= 0 && f.top >= 0 && f.left + f.width <= w && f.top + f.height <= h)
        assertTrue("$f not a sliver", f.width >= minOf(w, h) / 3 && f.height >= minOf(w, h) / 3)
    }
}
