package io.github.saif64.bubblephone.call

import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.CallNote
import io.github.saif64.bubblephone.data.NextTime
import io.github.saif64.bubblephone.data.PastCall
import io.github.saif64.bubblephone.text.Clue
import io.github.saif64.bubblephone.text.Sms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** What the information card may show, and in which order (1.4.1). */
class CallFactsTest {
    private val today = LocalDate.of(2026, 12, 23)
    private val everything =
        SideInfo(
            past = listOf(PastCall(1, "01711000000", CallKind.Outgoing, 0L, 720, null)),
            nextTimes = listOf(NextTime(1, "a", "Ask about the launch"), NextTime(2, "a", "Done", done = true)),
            clue = Clue(Sms("Pathao", "Your rider Rahim is calling", 0L), "Rahim"),
            lastNote = CallNote(0L, "a", "Bring the flight plan"),
        )

    @Test
    fun the_most_useful_comes_first() {
        val facts = callFacts(everything, "1956-12-26", locked = false, hidden = false, today = today)
        assertEquals(
            listOf(
                CallFact.Delivery::class,
                CallFact.WantedToSay::class,
                CallFact.Birthday::class,
                CallFact.LastNote::class,
                CallFact.LastCall::class,
            ),
            facts.map { it::class },
        )
        val birthday = facts[2] as CallFact.Birthday
        assertEquals(3, birthday.daysAway)
        assertEquals(70, birthday.turns)
        assertEquals(0, (facts[1] as CallFact.WantedToSay).more)
    }

    @Test
    fun a_locked_phone_shows_no_words_of_yours_or_a_text() {
        val facts = callFacts(everything, "--12-23", locked = true, hidden = false, today = today)
        assertEquals(listOf(CallFact.Birthday::class, CallFact.LastCall::class), facts.map { it::class })
    }

    @Test
    fun hidden_names_show_nothing() {
        assertTrue(callFacts(everything, "--12-23", locked = true, hidden = true, today = today).isEmpty())
    }

    @Test
    fun a_birthday_more_than_a_week_away_is_not_shown() {
        val facts = callFacts(SideInfo(), "--01-05", locked = false, hidden = false, today = today)
        assertTrue(facts.isEmpty())
    }
}
