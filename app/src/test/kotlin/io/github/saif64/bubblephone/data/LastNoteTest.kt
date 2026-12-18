package io.github.saif64.bubblephone.data

import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** A note saved with one call comes back on the next call with the same person, and only theirs. */
@RunWith(RobolectricTestRunner::class)
class LastNoteTest {
    private val db =
        Room
            .inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), PhoneDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    private val dao = db.dao()

    @After
    fun close() = db.close()

    @Test
    fun theNewestEarlierNoteOfThatPersonComesBack() =
        runBlocking {
            dao.save(CallNote(100, "1711000001", "Dinner on Friday, 8 pm"))
            dao.save(CallNote(200, "1711000001", "Bring dessert"))
            dao.save(CallNote(250, "1811000002", "Someone else's"))
            assertEquals("Bring dessert", dao.lastNote("1711000001", 300)?.text)
        }

    @Test
    fun theNoteOfThisVeryCallIsNotLastTimes() =
        runBlocking {
            dao.save(CallNote(100, "1711000001", "Dinner on Friday, 8 pm"))
            dao.save(CallNote(200, "1711000001", "Typed during this call"))
            assertEquals("Dinner on Friday, 8 pm", dao.lastNote("1711000001", 200)?.text)
        }

    @Test
    fun nobodyElsesNoteShows() =
        runBlocking {
            dao.save(CallNote(100, "1811000002", "Someone else's"))
            assertNull(dao.lastNote("1711000001", 300))
        }
}
