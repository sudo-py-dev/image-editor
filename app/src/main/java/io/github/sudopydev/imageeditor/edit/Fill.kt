package io.github.sudopydev.imageeditor.edit

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/** What something is painted with: one color, or several that flow into each other. */
@Serializable(FillSerializer::class)
sealed interface Fill {
    /** One color, for where only one fits. */
    val main: Int
}

data class Solid(val color: Int) : Fill {
    override val main get() = color
}

/** [at] is where on the gradient this color is, from 0 to 1. */
@Serializable
data class ColorStop(val at: Float, val color: Int)

/** With [angle] 0 the colors go to the right, and with 90 down. A [round] one starts in the middle. */
@Serializable
data class Gradient(val stops: List<ColorStop>, val angle: Int = 0, val round: Boolean = false) : Fill {
    override val main get() = stops.first().color

    val sorted get() = stops.sortedBy { it.at }

    fun with(stop: Int, change: (ColorStop) -> ColorStop) = copy(stops = stops.mapIndexed { i, old -> if (i == stop) change(old) else old })

    /** One more color in the widest gap. It looks the same until the new color is changed. */
    fun more(): Gradient {
        val (left, right) = sorted.zipWithNext().maxBy { (a, b) -> b.at - a.at }
        return copy(stops = stops + ColorStop((left.at + right.at) / 2, mixed(left.color, right.color)))
    }

    fun without(stop: Int) = if (stops.size > FEWEST) copy(stops = stops.filterIndexed { i, _ -> i != stop }) else this

    fun turnedOver() = copy(stops = stops.map { it.copy(at = 1 - it.at) })

    companion object {
        const val FEWEST = 2
        const val MOST = 6
    }
}

private fun mixed(a: Int, b: Int) = listOf(24, 16, 8, 0).fold(0) { all, shift ->
    all or ((((a ushr shift) and 255) + ((b ushr shift) and 255)) / 2 shl shift)
}

val WHITE = Solid(0xFFFFFFFF.toInt())

/** One color is only its number, as it was before there were gradients, so old edits still open. */
object FillSerializer : KSerializer<Fill> {
    override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor

    override fun serialize(encoder: Encoder, value: Fill) = when (value) {
        is Solid -> encoder.encodeSerializableValue(JsonElement.serializer(), JsonPrimitive(value.color))
        is Gradient -> encoder.encodeSerializableValue(Gradient.serializer(), value)
    }

    override fun deserialize(decoder: Decoder): Fill {
        val json = decoder as? JsonDecoder ?: throw SerializationException("Only JSON")
        val saved = json.decodeJsonElement()
        if (saved is JsonPrimitive) return Solid(saved.jsonPrimitive.intOrNull ?: throw SerializationException("Not a color"))
        val gradient = json.json.decodeFromJsonElement(Gradient.serializer(), saved)
        if (gradient.stops.size < Gradient.FEWEST) throw SerializationException("Too few colors")
        return gradient
    }
}
