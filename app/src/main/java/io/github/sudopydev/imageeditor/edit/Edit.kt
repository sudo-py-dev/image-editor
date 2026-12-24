package io.github.sudopydev.imageeditor.edit

import kotlinx.serialization.Serializable

/** Everything the person did to one photo. The photo itself never changes, so each step can be undone. */
@Serializable
data class Edit(
    val geometry: Geometry = Geometry(),
    val tones: Map<Tone, Int> = emptyMap(),
    val curves: Map<Channel, List<CurvePoint>> = emptyMap(),
    val colors: Map<ColorRange, ColorShift> = emptyMap(),
    val filter: PhotoFilter = PhotoFilter.NONE,
    val filterStrength: Int = 100,
    val retouch: List<Retouch> = emptyList(),
    val cutout: Cutout = Cutout(),
    val layers: List<Layer> = emptyList(),
    val frame: Frame = Frame()
) {
    fun tone(tone: Tone): Int = tones[tone] ?: 0

    fun with(tone: Tone, value: Int): Edit = copy(tones = if (value == 0) tones - tone else tones + (tone to value))

    fun layer(id: Long?): Layer? = layers.firstOrNull { it.id == id }

    fun withLayer(layer: Layer): Edit = copy(layers = layers.map { if (it.id == layer.id) layer else it })

    fun nextLayerId(): Long = (layers.maxOfOrNull { it.id } ?: 0) + 1
}

enum class Tone(val twoSided: Boolean = true) {
    BRIGHTNESS,
    EXPOSURE,
    CONTRAST,
    HIGHLIGHTS,
    SHADOWS,
    WARMTH,
    TINT,
    SATURATION,
    VIBRANCE,
    CLARITY,
    SHARPNESS(twoSided = false),
    NOISE(twoSided = false),
    GRAIN(twoSided = false),
    VIGNETTE
}

enum class Channel { ALL, RED, GREEN, BLUE }

/** Both from 0 to 1: a light level going in, and the one coming out. */
@Serializable
data class CurvePoint(val x: Float, val y: Float)

enum class ColorRange(val hue: Float) {
    RED(0f),
    ORANGE(30f),
    YELLOW(60f),
    GREEN(120f),
    AQUA(180f),
    BLUE(225f),
    PURPLE(270f),
    PINK(315f)
}

/** Each from -100 to 100. */
@Serializable
data class ColorShift(val hue: Int = 0, val saturation: Int = 0, val light: Int = 0)

enum class RetouchTool { HEAL, REMOVE, CLONE, BLUR, PIXELATE }

/** A place on the photo before crop and rotation, from 0 to 1. */
@Serializable
data class Spot(val x: Float, val y: Float)

/** [radius] is a part of the photo's shorter side. [source] is where a clone copies from, for the first spot. */
@Serializable
data class Retouch(val tool: RetouchTool, val spots: List<Spot>, val radius: Float, val source: Spot? = null)

enum class Background { ORIGINAL, NONE, BLUR, COLOR, PHOTO }

@Serializable
data class Cutout(
    val background: Background = Background.ORIGINAL,
    val color: Int = 0xFFFFFFFF.toInt(),
    val photo: String? = null,
    val blur: Int = 50,
    val strokes: List<MaskStroke> = emptyList()
)

@Serializable
data class MaskStroke(val spots: List<Spot>, val radius: Float, val keep: Boolean)

enum class FrameStyle { NONE, LINE, ROUNDED, POLAROID, FILM, DOUBLE }

@Serializable
data class Frame(val style: FrameStyle = FrameStyle.NONE, val color: Int = 0xFFFFFFFF.toInt(), val size: Int = 40)
