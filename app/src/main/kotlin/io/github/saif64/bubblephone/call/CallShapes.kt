package io.github.saif64.bubblephone.call

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The approved pictures' shape: [lobes] waves around a circle, the first at the top, dipping to [valley] of the
 * radius between them. [turn] rotates it by a fraction of one lobe.
 */
data class LobedShape(
    val lobes: Int,
    val valley: Float,
    val turn: Float = 0f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val radius = size.minDimension / 2
        val path = Path()
        repeat(POINTS) { i ->
            val angle = 2 * PI * i / POINTS
            val r = radius * ((1 + valley) / 2 + (1 - valley) / 2 * cos(lobes * angle))
            val turned = angle + 2 * PI * turn / lobes
            val x = size.width / 2 + (r * sin(turned)).toFloat()
            val y = size.height / 2 - (r * cos(turned)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }

    private companion object {
        const val POINTS = 288
    }
}

/** What a caller's photo sits in, picked at random for each call. */
enum class PhotoShape(
    val shape: LobedShape,
) {
    Cookie(LobedShape(9, 0.86f)),
    Clover(LobedShape(4, 0.77f)),
    Flower(LobedShape(8, 0.818f)),
}

val KnobShape = LobedShape(8, 0.885f)

/** A control that is on changes shape as well as colour. */
val SwitchedOnShape = LobedShape(8, 0.868f)

/**
 * Material 3 Expressive shapes for the faces on the home tab's pills: a cookie, a clover, a sun and a burst.
 * Each person keeps theirs, so the row reads the same every day.
 */
val PeopleShapes =
    listOf(
        PhotoShape.Cookie.shape,
        PhotoShape.Clover.shape,
        LobedShape(12, 0.9f),
        LobedShape(16, 0.84f),
    )

/** The same expressive shape for [key] every time. */
fun peopleShape(key: String): LobedShape = PeopleShapes[Math.floorMod(key.hashCode(), PeopleShapes.size)]
