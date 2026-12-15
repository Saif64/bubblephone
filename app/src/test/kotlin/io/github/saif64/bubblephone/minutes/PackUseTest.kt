package io.github.saif64.bubblephone.minutes

import io.github.saif64.bubblephone.app.Samples
import io.github.saif64.bubblephone.app.Samples.at
import io.github.saif64.bubblephone.app.Samples.call
import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.Pack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class PackUseTest {
    private val pack = Pack("1", 100, at(10, 9), LocalDate.of(2026, 12, 20).toEpochDay())

    @Test
    fun `counts only calls you made, on that SIM, since the pack began`() {
        val use =
            packUse(
                pack,
                listOf(
                    call(Samples.AMMU, CallKind.Outgoing, at(14, 9), 20),
                    call(Samples.AMMU, CallKind.Incoming, at(14, 8), 30),
                    call(Samples.RAFI, CallKind.Outgoing, at(13, 8), 10).copy(simId = "2"),
                    call(Samples.RAFI, CallKind.Outgoing, at(10, 8), 10),
                    call(Samples.RAFI, CallKind.Outgoing, at(12, 8)).copy(seconds = 61),
                ),
                at(14, 12),
                Samples.zone,
            )
        assertEquals(22, use.used)
        assertEquals(78, use.left)
        assertEquals(6, use.daysLeft)
        assertEquals(listOf(20, 2), use.people.map { it.second })
        // 22 in 5 days is 26 more in the 6 that are left.
        assertEquals(52, use.spare)
    }

    @Test
    fun `an overused pack has nothing left, and an old one has ended`() {
        val use = packUse(pack, listOf(call(Samples.AMMU, CallKind.Outgoing, at(14, 9), 140)), at(22, 12), Samples.zone)
        assertEquals(0, use.left)
        assertTrue(use.daysLeft < 0)
        assertTrue(use.spare < 0)
    }
}
