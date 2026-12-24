package io.github.sudopydev.imageeditor.image

import io.github.sudopydev.imageeditor.edit.ColorRange
import io.github.sudopydev.imageeditor.edit.ColorShift
import io.github.sudopydev.imageeditor.edit.PhotoFilter
import kotlin.math.abs

/** One pixel, reused for a whole strip, because a new object for each pixel would be very slow. */
class Pixel {
    var r = 0f // why: changes for every pixel
    var g = 0f // why: changes for every pixel
    var b = 0f // why: changes for every pixel

    val light get() = luma(r, g, b)

    fun scale(red: Float, green: Float, blue: Float) {
        r *= red
        g *= green
        b *= blue
    }

    fun add(red: Float, green: Float, blue: Float) {
        r += red
        g += green
        b += blue
    }

    fun clamp() {
        r = clamp(r)
        g = clamp(g)
        b = clamp(b)
    }

    fun saturate(amount: Float) {
        val grey = light
        r = grey + (r - grey) * amount
        g = grey + (g - grey) * amount
        b = grey + (b - grey) * amount
    }

    /** More than 1 makes it brighter and less than 1 darker, and white never burns out. */
    fun relight(gain: Float) {
        if (gain <= 1f) return scale(gain, gain, gain)
        r = lift(r, gain)
        g = lift(g, gain)
        b = lift(b, gain)
    }

    private fun lift(value: Float, gain: Float) = value * gain / (1 + value * (gain - 1))

    fun argb(alpha: Int): Int {
        clamp()
        return rgb((r * 255 + 0.5f).toInt(), (g * 255 + 0.5f).toInt(), (b * 255 + 0.5f).toInt(), alpha)
    }
}

fun Pixel.warm(warmth: Float, tint: Float) = scale(1 + warmth * 0.22f, 1 - tint * 0.16f, 1 - warmth * 0.22f)

/** Lifts dull colors more than strong ones, and is careful with skin. */
fun Pixel.vibrance(amount: Float) {
    val strongest = maxOf(r, g, b)
    val weakest = minOf(r, g, b)
    val strength = if (strongest <= 0f) 0f else (strongest - weakest) / strongest
    val skin = if (r > g && g > b) 0.6f else 1f
    saturate(1 + amount * (1 - strength) * skin)
}

fun Pixel.filter(look: PhotoFilter, strength: Float) {
    val r0 = r
    val g0 = g
    val b0 = b
    warm(look.warmth, 0f)
    saturate(1 + look.saturation)
    clamp()
    r = withContrast(r, look.contrast)
    g = withContrast(g, look.contrast)
    b = withContrast(b, look.contrast)
    val bright = light
    val dark = 1 - bright
    add(
        look.shadows.red * dark + look.lights.red * bright,
        look.shadows.green * dark + look.lights.green * bright,
        look.shadows.blue * dark + look.lights.blue * bright
    )
    if (look.fade > 0) {
        scale(1 - look.fade, 1 - look.fade, 1 - look.fade)
        add(look.fade, look.fade, look.fade)
    }
    r = r0 + (r - r0) * strength
    g = g0 + (g - g0) * strength
    b = b0 + (b - b0) * strength
}

/** Changes only some colors, such as a bluer sky. For each degree of hue: how much hue, saturation and light change. */
class ColorTable(colors: Map<ColorRange, ColorShift>) {
    private val hue = table(colors) { it.hue * 0.3f }
    private val saturation = table(colors) { it.saturation / 100f }
    private val light = table(colors) { it.light / 100f * 0.4f }

    fun apply(pixel: Pixel) {
        val most = maxOf(pixel.r, pixel.g, pixel.b)
        val least = minOf(pixel.r, pixel.g, pixel.b)
        val range = most - least
        if (range < 0.004f) return
        val degrees = hueOf(pixel, most, range)
        val at = degrees.toInt().coerceIn(0, 359)
        val strength = clamp(range * 3f)
        val turned = (degrees + hue[at] * strength).mod(360f)
        val newRange = range * (1 + saturation[at] * strength)
        val middle = (most + least) / 2 + light[at] * strength
        setHue(pixel, turned, middle, newRange)
    }

    private fun hueOf(pixel: Pixel, most: Float, range: Float): Float = 60 * when (most) {
        pixel.r -> ((pixel.g - pixel.b) / range).mod(6f)
        pixel.g -> (pixel.b - pixel.r) / range + 2
        else -> (pixel.r - pixel.g) / range + 4
    }

    private fun setHue(pixel: Pixel, hue: Float, middle: Float, range: Float) {
        val sector = hue / 60
        val second = range * (1 - abs(sector.mod(2f) - 1))
        val base = middle - range / 2
        val high = base + range
        val mid = base + second
        when (sector.toInt()) {
            0 -> pixel.set(high, mid, base)
            1 -> pixel.set(mid, high, base)
            2 -> pixel.set(base, high, mid)
            3 -> pixel.set(base, mid, high)
            4 -> pixel.set(mid, base, high)
            else -> pixel.set(high, base, mid)
        }
        pixel.clamp()
    }

    private fun Pixel.set(red: Float, green: Float, blue: Float) {
        r = red
        g = green
        b = blue
    }

    private fun table(colors: Map<ColorRange, ColorShift>, part: (ColorShift) -> Float): FloatArray {
        val ranges = ColorRange.entries
        return FloatArray(360) { degree ->
            val after = ranges.indexOfFirst { it.hue > degree }
            val high = if (after == -1) ranges.first() else ranges[after]
            val low = if (after == -1) ranges.last() else ranges[after - 1]
            val end = if (after == -1) 360f else high.hue
            val mix = (degree - low.hue) / (end - low.hue)
            val a = colors[low]?.let(part) ?: 0f
            val b = colors[high]?.let(part) ?: 0f
            a * (1 - mix) + b * mix
        }
    }
}
