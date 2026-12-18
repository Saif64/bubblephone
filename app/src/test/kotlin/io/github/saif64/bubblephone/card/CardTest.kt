package io.github.saif64.bubblephone.card

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardTest {
    @Test
    fun aCardMakesTheRoundTrip() {
        val card = Card("Saif; the, one\\", listOf("+8801711000000", "01819000000"))
        assertEquals(card, parseCard(vCard(card)))
    }

    @Test
    fun aBanglaNameSurvives() {
        val card = Card("সাইফ", listOf("+8801711000000"))
        assertEquals(card, parseCard(vCard(card)))
    }

    @Test
    fun readsAnotherPhonesVCard() {
        val text =
            "BEGIN:VCARD\nVERSION:2.1\nN:Islam;Nadia;;;\nitem1.TEL;CELL;PREF:+880 1819-000000\nTEL;WORK:tel:01711 000 000\nEND:VCARD"
        assertEquals(Card("Nadia Islam", listOf("+8801819000000", "01711000000")), parseCard(text))
    }

    @Test
    fun foldedLinesAreJoined() {
        val text = "BEGIN:VCARD\r\nFN:Nadia\r\n  Islam\r\nTEL:+8801819000000\r\nEND:VCARD"
        assertEquals("Nadia Islam", parseCard(text)?.name)
    }

    @Test
    fun readsAMeCard() {
        assertEquals(Card("Nadia Islam", listOf("+8801819000000")), parseCard("MECARD:N:Islam,Nadia;TEL:+8801819000000;;"))
    }

    @Test
    fun aLinkOrACardWithoutANumberIsNoContact() {
        assertNull(parseCard("https://example.com"))
        assertNull(parseCard("BEGIN:VCARD\nFN:Nadia\nEND:VCARD"))
    }
}
