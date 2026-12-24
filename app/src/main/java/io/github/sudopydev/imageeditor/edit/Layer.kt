package io.github.sudopydev.imageeditor.edit

import kotlinx.serialization.Serializable

/**
 * Where a layer is on the finished picture. [x] and [y] are its middle, as a part of the width and height.
 * [size] is its height as a part of the shorter side, and [angle] is in degrees.
 */
@Serializable
data class Place(val x: Float = 0.5f, val y: Float = 0.5f, val size: Float = 0.2f, val angle: Float = 0f) {
    fun moved(dx: Float, dy: Float) = copy(x = (x + dx).coerceIn(0f, 1f), y = (y + dy).coerceIn(0f, 1f))

    fun turned(zoom: Float, degrees: Float) = copy(size = (size * zoom).coerceIn(MIN_SIZE, MAX_SIZE), angle = normal(angle + degrees))

    companion object {
        const val MIN_SIZE = 0.02f
        const val MAX_SIZE = 2f

        private fun normal(angle: Float) = ((angle + 180f).mod(360f)) - 180f
    }
}

@Serializable
sealed interface Layer {
    val id: Long
}

/** A layer that can be moved, sized and turned. A drawn line is not one. */
@Serializable
sealed interface PlacedLayer : Layer {
    val place: Place

    fun at(place: Place): PlacedLayer

    fun withId(id: Long): PlacedLayer
}

enum class Pen { PEN, MARKER, NEON }

/** [width] is a part of the picture's shorter side. */
@Serializable
data class DrawLayer(override val id: Long, val pen: Pen, val color: Int, val width: Float, val spots: List<Spot>) : Layer

enum class TextFont { SANS, SERIF, MONO, CONDENSED, SCRIPT }

enum class TextLook { PLAIN, OUTLINE, SHADOW, BOX }

@Serializable
data class TextLayer(
    override val id: Long,
    val text: String,
    val color: Int = 0xFFFFFFFF.toInt(),
    val font: TextFont = TextFont.SANS,
    val look: TextLook = TextLook.SHADOW,
    val bold: Boolean = true,
    val italic: Boolean = false,
    override val place: Place = Place(size = 0.1f)
) : PlacedLayer {
    override fun at(place: Place) = copy(place = place)

    override fun withId(id: Long) = copy(id = id)
}

@Serializable
data class StickerLayer(override val id: Long, val emoji: String, override val place: Place = Place()) : PlacedLayer {
    override fun at(place: Place) = copy(place = place)

    override fun withId(id: Long) = copy(id = id)
}

enum class ShapeKind { RECTANGLE, CIRCLE, LINE, ARROW, STAR, HEART }

@Serializable
data class ShapeLayer(
    override val id: Long,
    val kind: ShapeKind,
    val color: Int = 0xFFFFFFFF.toInt(),
    val filled: Boolean = false,
    override val place: Place = Place(size = 0.35f)
) : PlacedLayer {
    override fun at(place: Place) = copy(place = place)

    override fun withId(id: Long) = copy(id = id)
}

/** [file] is a name in the edit's own folder. */
@Serializable
data class PhotoLayer(override val id: Long, val file: String, val opacity: Int = 100, override val place: Place = Place(size = 0.5f)) :
    PlacedLayer {
    override fun at(place: Place) = copy(place = place)

    override fun withId(id: Long) = copy(id = id)
}
