package io.github.saif64.bubblephone.call

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WithKindTest {
    @Test
    fun kindLeadsTheLine() = assertEquals("Mobile \u00B7 you talked today", withKind("Mobile", "You talked today."))

    @Test
    fun kindAlone() = assertEquals("Work", withKind("Work", null))

    @Test
    fun noKindKeepsTheLine() = assertEquals("You talked today.", withKind(null, "You talked today."))

    @Test
    fun nothing() = assertNull(withKind(" ", null))
}
