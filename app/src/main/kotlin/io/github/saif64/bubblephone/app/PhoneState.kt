package io.github.saif64.bubblephone.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.saif64.bubblephone.AppGraph
import io.github.saif64.bubblephone.call.RemindIn
import io.github.saif64.bubblephone.call.remindAt
import io.github.saif64.bubblephone.data.CallNote
import io.github.saif64.bubblephone.data.Contact
import io.github.saif64.bubblephone.data.Look
import io.github.saif64.bubblephone.data.NextTime
import io.github.saif64.bubblephone.data.Pack
import io.github.saif64.bubblephone.data.PastCall
import io.github.saif64.bubblephone.data.PhoneDao
import io.github.saif64.bubblephone.data.Reminder
import io.github.saif64.bubblephone.data.WeekNumber
import io.github.saif64.bubblephone.data.numberKey
import io.github.saif64.bubblephone.phone.Sim
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId

/** What this app keeps beside Android's own stores. */
data class Kept(
    val weeks: List<WeekNumber> = emptyList(),
    val reminders: List<Reminder> = emptyList(),
    val nextTimes: List<NextTime> = emptyList(),
    val notes: List<CallNote> = emptyList(),
    val looks: List<Look> = emptyList(),
    val packs: List<Pack> = emptyList(),
)

/** Everything the tabs show. */
data class PhoneState(
    val now: Long,
    val zone: ZoneId,
    val sims: List<Sim> = emptyList(),
    /** The SIM every tab is narrowed to, or null for both. */
    val sim: Sim? = null,
    val calls: List<PastCall> = emptyList(),
    val contacts: List<Contact> = emptyList(),
    val kept: Kept = Kept(),
    val loaded: Boolean = false,
    /** On every SIM, for counting minutes. */
    val everyCall: List<PastCall> = calls,
) {
    private val contactByKey: Map<String, Contact> =
        buildMap { for (contact in contacts) for (number in contact.numbers) putIfAbsent(numberKey(number), contact) }
    private val weekByKey = kept.weeks.associateBy { it.person }
    private val lookByKey = kept.looks.associateBy { it.person }
    private val callsByKey = calls.groupBy { it.key }

    fun contact(key: String): Contact? = contactByKey[key]

    fun week(key: String): WeekNumber? = weekByKey[key]

    /** A saved name, or null for a stranger. */
    fun savedName(key: String): String? = contactByKey[key]?.name ?: weekByKey[key]?.name

    /** Everything kept about a person is under their first number, whichever one they called from. */
    fun personKey(key: String): String = contactByKey[key]?.let { numberKey(it.numbers.first()) } ?: key

    fun look(key: String): Look? = lookByKey[personKey(key)]

    /** Calls with a person, on any of their numbers, newest first. */
    fun callsWith(key: String): List<PastCall> {
        val contact = contactByKey[key] ?: return callsByKey[key].orEmpty()
        return contact.numbers.flatMap { callsByKey[numberKey(it)].orEmpty() }.sortedByDescending { it.at }
    }

    fun lastTalk(key: String): PastCall? = callsWith(key).firstOrNull { it.talked }

    fun reminder(key: String): Reminder? = kept.reminders.find { it.person == personKey(key) }

    fun simOf(call: PastCall): Sim? = sims.find { it.handle.id == call.simId }

    /** The SIM chosen for a person, else the one used with them last. Null lets Android choose or ask. */
    fun simFor(key: String): Sim? {
        val chosen = look(key)?.simId ?: callsWith(key).firstOrNull()?.simId
        return sims.find { it.handle.id == chosen } ?: sims.singleOrNull()
    }
}

class PhoneViewModel(
    private val graph: AppGraph,
) : ViewModel() {
    private val simIndex = MutableStateFlow<Int?>(null)

    /** Each minute: "missed", "talked today" and local times move with the clock. */
    private val clock =
        flow {
            while (true) {
                val now = System.currentTimeMillis()
                emit(now)
                delay(60_000 - now % 60_000)
            }
        }
    private val contacts =
        graph.contacts.version
            .map { graph.people.all() }
            .flowOn(Dispatchers.IO)
    private val kept =
        with(graph.store) {
            combine(
                weekNumbers(System.currentTimeMillis()),
                reminders(),
                nextTimes(),
                notes(),
                looks(),
            ) { weeks, reminders, nextTimes, notes, looks ->
                Kept(weeks, reminders, nextTimes, notes, looks)
            }.combine(packs()) { kept, packs -> kept.copy(packs = packs) }
        }

    val state: StateFlow<PhoneState> =
        combine(graph.history.calls, contacts, kept, simIndex, clock) { calls, people, kept, index, now ->
            val sims = graph.sims.all()
            val sim = index?.let(sims::getOrNull)
            PhoneState(
                now = now,
                zone = ZoneId.systemDefault(),
                sims = sims,
                sim = sim,
                calls = if (sim == null) calls else calls.filter { it.simId == sim.handle.id },
                contacts = people,
                kept = kept,
                loaded = true,
                everyCall = calls,
            )
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PhoneState(System.currentTimeMillis(), ZoneId.systemDefault()))

    init {
        graph.contacts.watch()
        viewModelScope.launch { graph.store.forgetWeekNumbers(System.currentTimeMillis()) }
    }

    /** Both, then each SIM in turn. */
    fun nextSim(step: Int = 1) {
        val stops = listOf(null) + graph.sims.all().indices
        simIndex.value = stops[Math.floorMod(stops.indexOf(simIndex.value) + step, stops.size)]
    }

    fun call(
        number: String,
        sim: Sim? = null,
    ) {
        graph.dialer.call(number, sim ?: state.value.simFor(numberKey(number)))
    }

    fun addNextTime(
        person: String,
        text: String,
    ) = act { add(NextTime(person = person, text = text.trim())) }

    fun tick(item: NextTime) = act { deleteNextTime(item.id) }

    /** A reminder to call back, from a long press. */
    fun remind(
        key: String,
        number: String,
        choice: RemindIn,
    ) {
        val at = remindAt(choice, System.currentTimeMillis(), ZoneId.systemDefault())
        viewModelScope.launch { graph.reminders.set(Reminder(state.value.personKey(key), number, at)) }
    }

    fun block(number: String) {
        viewModelScope.launch(Dispatchers.IO) { graph.blocked.add(number) }
    }

    /** Out of the phone's call log, for good. */
    fun forget(call: PastCall) {
        viewModelScope.launch(Dispatchers.IO) { graph.history.delete(call.id) }
    }

    fun save(look: Look) = act { save(look) }

    fun save(pack: Pack) = act { save(pack) }

    fun delete(pack: Pack) = act { deletePack(pack.simId) }

    private fun act(change: suspend PhoneDao.() -> Unit) {
        viewModelScope.launch { graph.store.change() }
    }
}
