package io.github.saif64.bubblephone.keypad

import io.github.saif64.bubblephone.data.Contact
import io.github.saif64.bubblephone.data.numberKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LettersTest {
    private val people =
        listOf("Rafi Ahmed" to "01711 000001", "Safia Noor" to "+8801811000002", "ছোট মামা" to "01911-723400", "Ammu" to "01511000004")
            .mapIndexed { i, (name, number) -> Contact(i.toLong(), "", name, listOf(number)) }

    @Test
    fun `7234 is Rafi and Safi, then the number that holds it`() {
        assertEquals(listOf("Rafi Ahmed", "Safia Noor", "ছোট মামা"), matches(people, "7234").map { it.contact.name })
    }

    @Test
    fun `digits spell from the start of any word, and across spaces`() {
        assertEquals(0..3, spelled("Rafi Ahmed", "7234"))
        assertEquals(5..7, spelled("Rafi Ahmed", "246"))
        assertEquals(0..5, spelled("Rafi Ahmed", "72342"))
        assertNull(spelled("Rafi Ahmed", "234"))
        assertEquals(0..2, spelled("Éva", "382"))
    }

    @Test
    fun `a Bangla name is found by its number only`() {
        assertNull(spelled("ছোট মামা", "2"))
        assertEquals(listOf("ছোট মামা"), matches(people, "01911").map { it.contact.name })
    }

    @Test
    fun `a country code still finds the number, and codes find nobody`() {
        assertEquals(listOf("Ammu"), matches(people, "+8801511000004").map { it.contact.name })
        assertEquals(emptyList<KeypadMatch>(), matches(people, "*121#"))
        assertEquals(emptyList<KeypadMatch>(), matches(people, ""))
    }

    @Test
    fun `one number written three ways is one number`() {
        assertEquals(numberKey("01711000001"), numberKey("+880 1711-000001"))
        assertEquals(numberKey("01711000001"), numberKey("০১৭১১০০০০০১"))
    }
}
