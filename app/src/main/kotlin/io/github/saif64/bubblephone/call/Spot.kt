package io.github.saif64.bubblephone.call

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * Places [content] on the screen by a share of it, as iOS 27's call screens are measured (1.4.1): the point ([ax], [ay])
 * of [content] (0 is its left or top, 1 its right or bottom) lands at ([x], [y]) pixels from the screen's top left.
 * [maxWidth] limits its width in pixels. [onPlaced] gets its top and bottom in pixels once it is laid out.
 */
@Composable
internal fun Spot(
    x: Float,
    y: Float,
    ax: Float = 0.5f,
    ay: Float = 0.5f,
    maxWidth: Float = Float.NaN,
    maxHeight: Float = Float.NaN,
    onPlaced: ((top: Float, bottom: Float) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Layout(content, Modifier.fillMaxSize()) { measurables, constraints ->
        val w = if (maxWidth.isNaN()) constraints.maxWidth else maxWidth.roundToInt().coerceIn(0, constraints.maxWidth)
        val h = if (maxHeight.isNaN()) constraints.maxHeight else maxHeight.roundToInt().coerceIn(0, constraints.maxHeight)
        val placeables = measurables.map { it.measure(Constraints(maxWidth = w, maxHeight = h)) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            for (p in placeables) {
                val top = y - ay * p.height
                p.place((x - ax * p.width).roundToInt(), top.roundToInt())
                onPlaced?.invoke(top, top + p.height)
            }
        }
    }
}

/** The size of a round call button and its name, measured from the owner's iOS 27 pictures. */
@Immutable
internal data class KeySize(
    val round: Dp,
    /** Between the circle and its name. */
    val gap: Dp,
    val slot: Dp,
    val label: TextUnit,
    val icon: Dp,
)

internal val LocalKeySize = staticCompositionLocalOf { KeySize(72.dp, 7.dp, 84.dp, 15.sp, 28.dp) }

/** The fixed line height of a button's name, so its middle can be put where iOS puts it. */
internal val KEY_LABEL_LINE = 18.sp
