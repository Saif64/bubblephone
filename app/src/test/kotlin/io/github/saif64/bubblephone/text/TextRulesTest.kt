package io.github.saif64.bubblephone.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TextRulesTest {
    private fun clue(vararg bodies: String) = clueFor("01000482019", bodies.mapIndexed { i, body -> Sms("City Courier", body, i.toLong()) })

    @Test
    fun `a delivery text with the number is a clue, and names the rider`() {
        assertEquals("Karim", clue("Your parcel is out for delivery. Rider Karim, 01000 482 019, will call you.")?.name)
        assertEquals("Abdul Karim", clue("Delivery man: Abdul Karim (+8801000-482019) has your package")?.name)
        assertNull(clue("Your rider will call from 01000482019")!!.name)
    }

    @Test
    fun `Bangla digits count, and other texts don't`() {
        assertEquals("City Courier", clue("আপনার পার্সেল আসছে, রাইডার ০১০০০৪৮২০১৯")?.text?.sender)
        assertNull(clue("Call me at 01000482019"))
        assertNull(clue("Your parcel is coming, rider 01000482018"))
        assertNull(clue("Parcel 9901000482019123 shipped"))
    }

    @Test
    fun `the newest clue wins, and short codes have none`() {
        assertEquals("Karim", clue("Parcel: rider Jamal 01000482019", "Parcel: rider Karim 01000482019")?.name)
        assertNull(clueFor("16247", listOf(Sms("a", "parcel 16247", 0))))
    }

    @Test
    fun `finds codes as Bubble does`() {
        assertEquals("482913", codeIn("Your My Bank OTP is 482913. Do not share it."))
        assertEquals("482913", codeIn("482-913 is your verification code"))
        assertEquals("4829", codeIn("আপনার কোড ৪৮২৯"))
        assertNull(codeIn("Use promo code 2026 today"))
        assertNull(codeIn("Tk 5000 received. Your code of conduct"))
        assertNull(codeIn("See you at 1830"))
    }
}
