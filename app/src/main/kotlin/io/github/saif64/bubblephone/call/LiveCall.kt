package io.github.saif64.bubblephone.call

import io.github.saif64.bubblephone.data.ContactInfo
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
) {
    /** The person's colour for someone you know, grey for a stranger. */
    val colors: CallColors get() = if (contact.name != null || conference) palette.colors else StrangerColors
}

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
