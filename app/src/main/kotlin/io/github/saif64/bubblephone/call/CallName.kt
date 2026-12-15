package io.github.saif64.bubblephone.call

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import io.github.saif64.bubblephone.design.BubbleType

/** A name or number broken into [lines] and sized to fill the width. */
data class FittedText(
    val lines: List<String>,
    val size: Dp,
    /** Line height in ems: Bangla needs taller lines. */
    val line: Float,
) {
    val height: Dp get() = size * line * lines.size

    /** How far apart the echoes lie. */
    val step: Dp get() = size * if (line > 1f) 0.92f else 0.557f
}

/** Large, so it ignores the text size setting: it already fills the width. */
@Composable
fun rememberFitted(
    text: String,
    width: Dp,
    max: Dp,
): FittedText {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(text, width, max, density) {
        val probe = 100.dp

        fun fit(lines: List<String>): Dp {
            // The cut depends on the size and the width on the cut, so the second look is with the right one.
            var size = max
            repeat(2) {
                val style = heroStyle(size).copy(fontSize = with(density) { probe.toSp() })
                val widest = lines.maxOf { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width }
                size = minOf(max, probe * (with(density) { width.toPx() } / widest.coerceAtLeast(1)))
            }
            return size
        }
        val choices = listOf(listOf(text)) + splits(text)
        val single = fit(choices.first())
        // One line while it stays big, else the two lines that are biggest.
        val lines = if (single >= SMALLEST_SINGLE) choices.first() else choices.maxBy(::fit)
        FittedText(lines, fit(lines), if (text.any { it in BANGLA }) 1.3f else 1f)
    }
}

/** Every way to break [text] in two at a space. */
internal fun splits(text: String): List<List<String>> =
    text.indices.filter { text[it] == ' ' }.map { listOf(text.take(it), text.drop(it + 1)) }

@Composable
fun HeroText(
    text: String,
    fitted: FittedText,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val size = with(LocalDensity.current) { fitted.size.toSp() }
    Text(
        text,
        modifier.lineBox(fitted.size * fitted.line),
        color = color,
        style = heroStyle(fitted.size).copy(fontSize = size),
        softWrap = false,
        overflow = TextOverflow.Visible,
    )
}

internal fun heroStyle(size: Dp): TextStyle = BubbleType.headline(size.value).copy(lineHeight = TextUnit.Unspecified, letterSpacing = 0.em)

/** One line of text in a box of exactly [height], as CSS sets it: Compose would pad it to the font's own height. */
internal fun Modifier.lineBox(height: Dp): Modifier =
    layout { measurable, constraints ->
        val text = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val box = height.roundToPx()
        layout(text.width, box) { text.place(0, (box - text.height) / 2) }
    }

/**
 * A number in up to three lines, as on the stranger's screen: 01000 / 482 / 019. A Bangladeshi number loses its
 * country code, the way people here read it.
 */
fun numberLines(number: String): List<String> {
    val digits = number.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
    val local = if (digits.startsWith("+8801") && digits.length == 14) digits.drop(3) else digits
    return when {
        local.length == 11 && local.startsWith("01") -> listOf(local.take(5), local.substring(5, 8), local.drop(8))
        local.length <= 6 -> listOf(local)
        else -> local.chunked((local.length + 2) / 3)
    }
}

private val BANGLA = 'ঀ'..'৿'
private val SMALLEST_SINGLE = 64.dp
