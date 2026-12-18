package io.github.saif64.bubblephone.call

import io.github.saif64.bubblephone.data.CallHistory
import io.github.saif64.bubblephone.data.CallNote
import io.github.saif64.bubblephone.data.Look
import io.github.saif64.bubblephone.data.NextTime
import io.github.saif64.bubblephone.data.PastCall
import io.github.saif64.bubblephone.data.PhoneDao
import io.github.saif64.bubblephone.data.Reminder
import io.github.saif64.bubblephone.minutes.packUse
import io.github.saif64.bubblephone.notify.Reminders
import io.github.saif64.bubblephone.text.ArrivedCode
import io.github.saif64.bubblephone.text.Clue
import io.github.saif64.bubblephone.text.TextClues
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.time.ZoneId

/** What the app knows about a caller beside the call itself. */
data class SideInfo(
    /** Calls with them before this one, newest first. */
    val past: List<PastCall> = emptyList(),
    val nextTimes: List<NextTime> = emptyList(),
    val reminder: Reminder? = null,
    val look: Look? = null,
    val clue: Clue? = null,
    /** A code that arrived while this stranger was on the line. */
    val code: ArrivedCode? = null,
    val note: String = "",
    /** The note saved with the last call with them, shown again on this one. */
    val lastNote: CallNote? = null,
    /** The keys pressed last time on this number's phone menu. */
    val keys: List<KeyPress> = emptyList(),
    /** Minutes left on the pack of the SIM you rang from, before this call. */
    val packLeft: Int? = null,
    /** "Call back later" was picked, so ending this call keeps the reminder. */
    val later: Boolean = false,
) {
    val lastTalk: PastCall? get() = past.firstOrNull { it.talked }
}

/** Loads and keeps [SideInfo] for the calls on the line, by call id. Dropped when the call ends, codes and texts with it. */
class CallSide(
    private val store: PhoneDao,
    private val history: CallHistory,
    private val texts: TextClues,
    private val reminders: Reminders,
    private val keyMemory: KeyMemory,
) {
    private val known = MutableStateFlow(emptyMap<Int, SideInfo>())
    val info: StateFlow<Map<Int, SideInfo>> = known

    suspend fun load(call: LiveCall): SideInfo =
        withContext(Dispatchers.IO) {
            val stranger = call.contact.name == null
            val simId = call.sim?.handle?.id
            val pack = if (call.outgoing && simId != null) store.packs().first().find { it.simId == simId } else null
            val info =
                SideInfo(
                    past =
                        call.number
                            ?.let { history.read(it, PAST) }
                            .orEmpty()
                            .filter { it.at < call.startedAt },
                    nextTimes = store.nextTimes().first().filter { it.person == call.person },
                    reminder = store.reminders().first().find { it.person == call.person },
                    look = store.look(call.person),
                    clue = if (stranger) call.number?.let { texts.clue(it) } else null,
                    note = store.note(call.startedAt)?.text.orEmpty(),
                    lastNote = call.person.takeIf { it.isNotEmpty() }?.let { store.lastNote(it, call.startedAt) },
                    keys = call.number?.let(keyMemory::of).orEmpty(),
                    packLeft =
                        pack?.let {
                            val now = System.currentTimeMillis()
                            packUse(it, history.read(limit = PACK_CALLS), now, ZoneId.systemDefault()).left
                        },
                )
            known.update { it + (call.id to info) }
            info
        }

    /** Runs for as long as a stranger is on the line. */
    suspend fun watchCodes(call: LiveCall) {
        texts.codes(since = System.currentTimeMillis()).collect { code -> change(call.id) { copy(code = code) } }
    }

    /** "I know this caller", or the code has been dealt with. */
    fun dismissCode(id: Int) = change(id) { copy(code = null) }

    suspend fun saveNote(
        call: LiveCall,
        text: String,
    ) {
        // Kept even when the side info never loaded, so the words are there when the screen comes back.
        known.update { all -> all + (call.id to (all[call.id] ?: SideInfo()).copy(note = text)) }
        if (text.isBlank()) store.deleteNote(call.startedAt) else store.save(CallNote(call.startedAt, call.person, text))
    }

    suspend fun tick(
        call: LiveCall,
        item: NextTime,
    ) {
        change(call.id) { copy(nextTimes = nextTimes.map { if (it.id == item.id) it.copy(done = !it.done) else it }) }
        store.tick(item.id, !item.done)
    }

    /** "Call back later": a reminder that outlives the end of this call. */
    suspend fun remindLater(
        call: LiveCall,
        at: Long,
    ) {
        val number = call.number ?: return
        change(call.id) { copy(later = true) }
        reminders.set(Reminder(call.person, number, at))
    }

    /** What was ticked is done, and talking keeps a promise to call back, unless you just made a new one. */
    suspend fun ended(
        call: LiveCall,
        talked: Boolean,
    ) {
        val later = known.value[call.id]?.later == true
        known.update { it - call.id }
        if (call.person.isEmpty()) return
        store.clearTicked(call.person)
        if (talked && !later) reminders.forget(call.person)
    }

    private fun change(
        id: Int,
        edit: SideInfo.() -> SideInfo,
    ) = known.update { all -> all[id]?.let { all + (id to it.edit()) } ?: all }

    private companion object {
        const val PAST = 50
        const val PACK_CALLS = 2_000
    }
}
