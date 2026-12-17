package io.github.saif64.bubblephone.edit

import android.provider.ContactsContract.CommonDataKinds.Phone
import io.github.saif64.bubblephone.data.ContactDraft
import io.github.saif64.bubblephone.data.Labelled
import org.junit.Assert.assertEquals
import org.junit.Test

class FilledTest {
    @Test
    fun aNumberAlreadySavedIsNotAddedTwice() {
        val saved = ContactDraft(contactId = 1, name = "Rafi", numbers = listOf(Labelled("01711-000001", Phone.TYPE_MOBILE, dataId = 5)))
        val draft = filled(saved, EditAsk(numbers = listOf("+8801711000001", "01811000002")))
        assertEquals(listOf("01711-000001", "01811000002"), draft.numbers.map { it.value })
        assertEquals("Rafi", draft.name)
    }

    @Test
    fun someoneNewStartsWithAnEmptyNumber() {
        val draft = filled(ContactDraft(), EditAsk(name = "Karim"))
        assertEquals(listOf(""), draft.numbers.map { it.value })
        assertEquals("Karim", draft.name)
    }

    @Test
    fun aSavedNameIsKept() {
        val draft = filled(ContactDraft(contactId = 1, name = "Ammu"), EditAsk(name = "Mother"))
        assertEquals("Ammu", draft.name)
    }
}
