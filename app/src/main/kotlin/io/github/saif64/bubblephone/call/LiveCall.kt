package io.github.saif64.bubblephone.call

import io.github.saif64.bubblephone.data.ContactInfo
import io.github.saif64.bubblephone.data.numberKey
import io.github.saif64.bubblephone.phone.Sim

enum class Phase { ChooseSim, Ringing, Dialing, Active, Held, Ended }

enum class AudioRoute { Earpiece, Speaker, Bluetooth, Wired }

/** One place the sound can go. [name] is a Bluetooth device's own name, such as "Galaxy Buds". */
data class RouteOption(
    val route: AudioRoute,
    val name: String? = null,
)

/**
 * The places Android offers, as the three the call screen shows: the phone itself (a headset when one is plugged in),
 * the speaker, and the first Bluetooth device.
 */
fun routeOptions(found: List<Pair<AudioRoute, String?>>): List<RouteOption> {
    val near = if (found.any { it.first == AudioRoute.Wired }) AudioRoute.Wired else AudioRoute.Earpiece
    val bluetooth = found.firstOrNull { it.first == AudioRoute.Bluetooth }
    return listOfNotNull(
        RouteOption(near),
        RouteOption(AudioRoute.Speaker).takeIf { found.any { it.first == AudioRoute.Speaker } },
        bluetooth?.let { RouteOption(AudioRoute.Bluetooth, it.second?.takeIf(String::isNotBlank)) },
    )
}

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
    /** You rang them. */
    val outgoing: Boolean = false,
    /** The network can join this call with the other one. */
    val canMerge: Boolean = false,
    /** `SystemClock.elapsedRealtime()` when it went on hold, while it is held. */
    val heldSince: Long? = null,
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
    /** Where the sound can go now, earpiece or headset first. */
    val routes: List<RouteOption> = listOf(RouteOption(AudioRoute.Earpiece), RouteOption(AudioRoute.Speaker)),
) {
    val ringing: LiveCall? get() = calls.find { it.phase == Phase.Ringing }

    /** The call on the line: the one talking, else dialling or held. */
    val current: LiveCall?
        get() = calls.filter { it.phase != Phase.Ringing }.minByOrNull { ORDER.indexOf(it.phase) }

    /** A call that is still on the line, so another one only beeps in the ear. One that just ended doesn't count. */
    val onTheLine: Boolean get() = current.let { it != null && it.phase != Phase.Ended }

    private companion object {
        val ORDER = listOf(Phase.ChooseSim, Phase.Dialing, Phase.Active, Phase.Held, Phase.Ended)
    }
}
