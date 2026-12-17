package io.github.saif64.bubblephone.call

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyMemoryTest {
    @Test
    fun aMenuChoiceIsWorthKeeping() {
        assertTrue(KeyMemory.worthKeeping(listOf(KeyPress('1', 0), KeyPress('#', 900))))
    }

    @Test
    fun fourPressesCanBeAPinSoTheyAreNotKept() {
        assertFalse(KeyMemory.worthKeeping(List(4) { KeyPress('1', 300) }))
        assertFalse(KeyMemory.worthKeeping(emptyList()))
        assertFalse(KeyMemory.worthKeeping(listOf(KeyPress('a', 0))))
    }

    @Test
    fun whatKeepWritesReadsBack() {
        assertEquals(listOf(KeyPress('2', 0), KeyPress('*', 1500)), KeyMemory.parse("2:0,*:1500"))
    }

    @Test
    fun anythingElseReadsAsNothing() {
        for (saved in listOf(null, "", "2", "2:", "2:-1", "22:0", "1:0,2:0,3:0,4:0", "x:5")) {
            assertEquals(saved.toString(), emptyList<KeyPress>(), KeyMemory.parse(saved))
        }
    }
}
