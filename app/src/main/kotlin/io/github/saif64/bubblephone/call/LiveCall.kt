package io.github.saif64.bubblephone.call

import io.github.saif64.bubblephone.data.ContactInfo
import io.github.saif64.bubblephone.data.numberKey
import io.github.saif64.bubblephone.phone.Sim

enum class Phase { ChooseSim, Ringing, Dialing, Active, Held, Ended }

enum class AudioRoute { Earpiece, Speaker, Bluetooth, Wired }

data class LiveCall(
    val id: Int,
    /** Null for a private number. */
    val number: String?,
    val contact: ContactInfo,
    val sim: Sim?,
    val phase: Phase,
    /** `SystemClock.elapsedRealtime()` when it became active. */
    val activeSince: Long?,
    val palette: CallPalette,
    val shape: PhotoShape,
    val conference: Boolean = false,
    val canHold: Boolean = false,
    /** Whether Android can decline this call with a text. */
    val canReply: Boolean = false,
    /** The contacts have been asked, so no name means a stranger. */
    val resolved: Boolean = true,
    /** When it began, as the call log will write it. */
    val startedAt: Long = 0,
    /** Android asks for silence, as in Do Not Disturb. */
    val quietByAndroid: Boolean = false,
) {
    /** The key this app keeps things under for the person. Empty for a private number. */
    val person: String get() = contact.person ?: number?.let(::numberKey).orEmpty()

    /** The person's colour for someone you know, grey for a stranger. */
    val colors: CallColors get() = if (contact.name != null || conference) palette.colors else StrangerColors
}

/** A stranger you just talked to, for "Who was that?" */
data class EndedCall(
    val call: LiveCall,
    val seconds: Long,
    val suggestedName: String?,
)

data class CallsState(
    val calls: List<LiveCall> = emptyList(),
    val muted: Boolean = false,
    val route: AudioRoute = AudioRoute.Earpiece,
) {
    val ringing: LiveCall? get() = calls.find { it.phase == Phase.Ringing }

    /** The call on the line: the one talking, else dialling or held. */
    val current: LiveCall?
        get() = calls.filter { it.phase != Phase.Ringing }.minByOrNull { ORDER.indexOf(it.phase) }

    private companion object {
        val ORDER = listOf(Phase.ChooseSim, Phase.Dialing, Phase.Active, Phase.Held, Phase.Ended)
    }
}
