package io.github.sudopydev.imageeditor.image

import io.github.sudopydev.imageeditor.edit.CurvePoint
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign

/** A smooth line through the points that never overshoots them (monotone cubic). 256 light levels, each 0 to 1. */
fun curveTable(points: List<CurvePoint>): FloatArray {
    val sorted = points.sortedBy { it.x }.distinctBy { it.x }
    if (sorted.size < 2) return FloatArray(256) { it / 255f }
    val slopes = slopes(sorted)
    return FloatArray(256) { level ->
        val x = level / 255f
        val next = sorted.indexOfFirst { it.x >= x }
        when (next) {
            -1 -> sorted.last().y
            0 -> sorted.first().y
            else -> between(sorted[next - 1], sorted[next], slopes[next - 1], slopes[next], x)
        }.coerceIn(0f, 1f)
    }
}

private fun slopes(points: List<CurvePoint>): FloatArray {
    val steps = points.zipWithNext { a, b -> (b.y - a.y) / (b.x - a.x) }
    return FloatArray(points.size) { i ->
        when (i) {
            0 -> steps.first()

            points.lastIndex -> steps.last()

            else -> {
                val before = steps[i - 1]
                val after = steps[i]
                if (before * after <= 0) 0f else sign(before) * min(abs(before + after) / 2, 2 * min(abs(before), abs(after)))
            }
        }
    }
}

private fun between(a: CurvePoint, b: CurvePoint, slopeA: Float, slopeB: Float, x: Float): Float {
    val width = b.x - a.x
    val t = (x - a.x) / width
    val t2 = t * t
    val t3 = t2 * t
    return (2 * t3 - 3 * t2 + 1) * a.y + (t3 - 2 * t2 + t) * width * slopeA + (3 * t2 - 2 * t3) * b.y + (t3 - t2) * width * slopeB
}

/** Exposure, brightness and contrast together. Each from -1 to 1. */
fun lightTable(exposure: Float, brightness: Float, contrast: Float): FloatArray {
    val gain = 2f.pow(exposure * 1.5f / 2.2f)
    val gamma = 2f.pow(-brightness)
    return FloatArray(256) { level ->
        val exposed = 1 - (1 - min(level / 255f, 0.9999f)).pow(gain)
        withContrast(exposed.pow(gamma), contrast)
    }
}

fun withContrast(value: Float, contrast: Float): Float {
    if (contrast == 0f) return value
    if (contrast < 0) return 0.5f + (value - 0.5f) * (1 + contrast * 0.7f)
    val curved = if (value < 0.5f) 0.5f * (2 * value).pow(1 + contrast * 1.6f) else 1 - 0.5f * (2 - 2 * value).pow(1 + contrast * 1.6f)
    return clamp(curved)
}

/** [withContrast] worked out once for fine steps, because it is too slow for every pixel. */
class ContrastTable(contrast: Float) {
    private val values = FloatArray(STEPS + 1) { withContrast(it.toFloat() / STEPS, contrast) }

    /** [value] is from 0 to 1. */
    fun at(value: Float) = values[(value * STEPS + 0.5f).toInt()]

    private companion object {
        const val STEPS = 4096
    }
}
