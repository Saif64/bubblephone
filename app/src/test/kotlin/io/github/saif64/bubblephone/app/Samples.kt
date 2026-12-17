package io.github.saif64.bubblephone.app

import android.content.ComponentName
import android.telecom.PhoneAccountHandle
import io.github.saif64.bubblephone.data.CallKind
import io.github.saif64.bubblephone.data.CallKind.Incoming
import io.github.saif64.bubblephone.data.CallKind.Missed
import io.github.saif64.bubblephone.data.CallKind.Outgoing
import io.github.saif64.bubblephone.data.CallNote
import io.github.saif64.bubblephone.data.Contact
import io.github.saif64.bubblephone.data.Look
import io.github.saif64.bubblephone.data.NextTime
import io.github.saif64.bubblephone.data.Pack
import io.github.saif64.bubblephone.data.PastCall
import io.github.saif64.bubblephone.data.Reminder
import io.github.saif64.bubblephone.data.WeekNumber
import io.github.saif64.bubblephone.phone.Sim
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** The people and calls drawn in the mockups. */
object Samples {
    val zone: ZoneId = ZoneId.of("Asia/Dhaka")
    const val AMMU = "01000000001"
    const val RAFI = "01000000002"
    const val NUSRAT = "01000000003"
    const val TANVIR = "01000000004"
    const val BHAIYA = "01000000005"
    const val SADIA = "01000000006"
    const val MAMA = "01000000007"
    const val ABBU = "01000000008"
    const val AYESHA = "01000000009"
    const val RIDER = "01000482019"

    private fun handle(id: String) = PhoneAccountHandle(ComponentName("a", "b"), id)

    private val personal = Sim(handle("1"), "Personal", 0)
    private val work = Sim(handle("2"), "Work", 1)

    fun at(
        day: Int,
        hour: Int,
        minute: Int = 0,
    ): Long = ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    private var id = 0L

    fun call(
        number: String,
        kind: CallKind,
        at: Long,
        minutes: Int = 0,
    ) = PastCall(id++, number, kind, at, minutes * 60L, "1")

    private fun person(
        id: Long,
        name: String,
        number: String,
        starred: Boolean = false,
        birthday: String? = null,
    ) = Contact(id, "", name, listOf(number), starred = starred, birthday = birthday)

    private val contacts =
        listOf(
            person(8, "Abbu", ABBU),
            person(1, "Ammu", AMMU, starred = true),
            person(9, "Ayesha Rahman", AYESHA),
            person(5, "Bhaiya", BHAIYA, starred = true),
            person(3, "Nusrat", NUSRAT, starred = true),
            person(2, "Rafi", RAFI, starred = true),
            person(6, "Sadia", SADIA, birthday = "1996-12-15"),
            person(4, "Tanvir", TANVIR),
            person(7, "ছোট মামা", MAMA),
        )

    /** Screen 1: Ammu rang twice, a stranger rang at 10:20, and Rafi is owed a call at six. */
    val waiting =
        state(
            at(15, 10, 30),
            listOf(call(RIDER, Missed, at(15, 10, 20)), call(AMMU, Missed, at(15, 9, 31)), call(AMMU, Missed, at(15, 9, 12))) +
                listOf(NUSRAT to 5, ABBU to 4, TANVIR to 3, SADIA to 2).flatMap { (n, times) ->
                    (1..times).map { call(n, Outgoing, at(14 - it, 10, 10), 3) }
                },
            Kept(
                reminders = listOf(Reminder("1000000002", RAFI, at(15, 18))),
                packs = listOf(Pack("1", 300, at(1, 0), LocalDate.of(2026, 12, 18).toEpochDay())),
            ),
        )

    /** Screen 2: nobody is waiting. */
    val clear =
        state(
            at(15, 21, 8),
            listOf(
                call(RAFI, Outgoing, at(15, 18), 18),
                call(AMMU, Outgoing, at(15, 17), 26),
                call(NUSRAT, Outgoing, at(15, 14, 5), 12),
                call(TANVIR, Incoming, at(15, 13, 20), 3),
            ) + listOf(11, 18, 25, 32, 39).map { call(BHAIYA, Outgoing, at(1, 19) - it * 24 * 3_600_000L, 20) },
            Kept(looks = listOf(Look("1000000005", zone = "America/Toronto"))),
        )

    /** Screen 3. */
    val calls =
        state(
            at(15, 15),
            listOf(
                call(NUSRAT, Outgoing, at(15, 14, 5), 12),
                call(TANVIR, Incoming, at(15, 13, 20), 3),
                call(RIDER, Missed, at(15, 10, 20)),
                call(AMMU, Missed, at(15, 9, 31)),
                call(AMMU, Missed, at(15, 9, 12)),
                call(BHAIYA, Outgoing, at(14, 21, 15), 46),
                call(AMMU, Incoming, at(14, 18, 40), 24),
                call(SADIA, Outgoing, at(14, 12, 2)),
                call(MAMA, Incoming, at(14, 11, 10), 8),
            ),
            Kept(weeks = listOf(WeekNumber("1000482019", RIDER, "Parcel rider", at(20, 12)))),
        )

    /** Screen 4. */
    val people =
        state(
            at(15, 14, 41),
            listOf(
                call(NUSRAT, Outgoing, at(15, 14, 5), 12),
                call(AMMU, Incoming, at(14, 18, 40), 24),
                call(MAMA, Incoming, at(14, 11, 10), 8),
                call(AYESHA, Incoming, at(1, 11) - 5 * 24 * 3_600_000L, 8),
            ),
            Kept(
                weeks = listOf(WeekNumber("1000000099", "01000000099", "Jamal, AC repair", at(20, 12))),
                reminders = listOf(Reminder("1000000002", RAFI, at(15, 18))),
                looks = listOf(Look("1000000005", zone = "America/Toronto")),
            ),
        )

    /** Screen 5. */
    val ammu =
        state(
            at(15, 10),
            listOf(
                call(AMMU, Missed, at(15, 9, 31)),
                call(AMMU, Missed, at(15, 9, 12)),
                call(AMMU, Incoming, at(14, 18, 40), 24),
                call(AMMU, Outgoing, at(10, 18), 31),
                call(AMMU, Incoming, at(7, 18), 9),
                call(AMMU, Outgoing, at(3, 18), 18),
            ),
            Kept(
                nextTimes =
                    listOf(
                        NextTime(1, "1000000001", "Ask about Thursday's check-up"),
                        NextTime(2, "1000000001", "Send the Sylhet photos"),
                    ),
                notes = listOf(CallNote(at(14, 18, 40), "1000000001", "Check-up moved to Thursday 11:00.")),
            ),
        )

    /** Screen 17: 212 of 300 minutes used. */
    val minutes =
        state(
            at(15, 12),
            listOf(call(RAFI, Outgoing, at(14, 12), 92), call(AMMU, Outgoing, at(13, 12), 49), call(NUSRAT, Outgoing, at(12, 12), 38)) +
                (1..9).map { call("0199900000$it", Outgoing, at(11, 12), if (it <= 6) 4 else 3) } +
                (1..4).map { call(RAFI, Outgoing, at(2, 12), 15).copy(simId = "2") },
            Kept(
                packs =
                    listOf(
                        Pack(
                            "1",
                            300,
                            at(1, 0) - 7 * 24 * 3_600_000L,
                            java.time.LocalDate
                                .of(2026, 12, 22)
                                .toEpochDay(),
                        ),
                    ),
            ),
        )

    private fun state(
        now: Long,
        calls: List<PastCall>,
        kept: Kept = Kept(),
    ) = PhoneState(now, zone, listOf(personal, work), null, calls, contacts, kept, loaded = true)
}
