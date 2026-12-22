package io.github.saif64.bubblephone.data

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class PostersTest {
    private val context = RuntimeEnvironment.getApplication()
    private val jpeg = byteArrayOf(1, 2, 3)

    @Test
    fun aKeptCopyIsFoundForTheSamePhoto() {
        Posters.save(context, 7, 70, jpeg)
        assertNotNull(Posters.uriFor(context, 7, 70))
    }

    @Test
    fun aPhotoChangedElsewhereNeverShowsTheOldCopy() {
        Posters.save(context, 8, 80, jpeg)
        assertNull(Posters.uriFor(context, 8, 81))
    }

    @Test
    fun aNewCopyReplacesTheOldOne() {
        Posters.save(context, 9, 90, jpeg)
        Posters.save(context, 9, 91, jpeg)
        assertNull(Posters.uriFor(context, 9, 90))
        assertNotNull(Posters.uriFor(context, 9, 91))
    }

    @Test
    fun forgettingRemovesTheCopy() {
        Posters.save(context, 10, 100, jpeg)
        Posters.forget(context, 10)
        assertNull(Posters.uriFor(context, 10, 100))
    }
}
