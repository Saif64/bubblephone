package io.github.saif64.bubblephone.design

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/** Set around the app's screens; null in previews and screenshot tests, where the hero modifiers do nothing. */
val LocalSharedScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalHeroVisibility = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Whether a back swipe is driving the screens right now (read when a flight starts). */
val LocalBackSwipe = staticCompositionLocalOf { { false } }

/**
 * The row last pressed. Only its picture flies, so a person shown twice on one screen (two calls, a tile and a row)
 * flies from the one you tapped, and back to it.
 */
val LocalHeroPick = staticCompositionLocalOf<MutableState<String?>> { mutableStateOf(null) }

/** Marks this row as the one pressed, the moment a finger lands, so its picture is ready to fly when the tap ends. */
@Composable
fun Modifier.heroPick(id: String): Modifier {
    val pick = LocalHeroPick.current
    return pointerInput(id) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            pick.value = id
        }
    }
}

/** A row's picture that flies into the screen it opens, as a Flutter `Hero` does, if [id] is the row pressed. */
@Composable
fun Modifier.heroFrom(
    key: String,
    id: String,
): Modifier = if (LocalHeroPick.current.value == id) heroBounds(key) else this

/**
 * The two ends of a flight share their bounds: the small picture grows into the big one and the two cross-fade
 * inside, then the same in reverse on the way back.
 */
@Composable
fun Modifier.heroBounds(key: String): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val visibility = LocalHeroVisibility.current ?: return this
    return with(shared) { this@heroBounds.sharedBounds(rememberSharedContentState(key), visibility, boundsTransform = flight()) }
}

/** Flights move on the screens' own clock, so a picture lands as its screen settles, or follows the finger in a back swipe. */
@Composable
private fun flight(): BoundsTransform {
    val swiping = LocalBackSwipe.current
    return remember(swiping) {
        BoundsTransform { _, _ -> if (swiping()) tween(FLIGHT_MS, easing = LinearEasing) else tween(FLIGHT_MS, easing = Emphasized) }
    }
}

fun personHeroKey(key: String) = "person/$key"

private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** As long as a screen takes to slide in. */
private const val FLIGHT_MS = 400
