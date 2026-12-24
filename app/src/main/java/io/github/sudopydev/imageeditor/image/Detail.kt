package io.github.sudopydev.imageeditor.image

import android.graphics.Bitmap
import kotlin.math.abs

/** Sharpness and noise look at the pixels around each pixel, so a strip is read with a few more rows. */
class Detail(private val sharpen: Float, private val smooth: Float) {
    /** For each difference in color: how much a neighbor counts. */
    private val weights = FloatArray(256) { maxOf(0f, 1 - it / (12 + smooth * 50)) }

    fun read(source: Bitmap, top: Int, rows: Int): IntArray {
        val width = source.width
        if (sharpen == 0f && smooth == 0f) {
            return IntArray(width * rows).also { source.getPixels(it, 0, width, 0, top, width, rows) }
        }
        // why: far enough to be seen on a big photo too, and the same look in the small preview
        val step = maxOf(1, minOf(source.width, source.height) / 1200)
        val first = maxOf(0, top - 2 * step)
        val last = minOf(source.height, top + rows + 2 * step)
        val around = IntArray(width * (last - first))
        source.getPixels(around, 0, width, 0, first, width, last - first)
        val strip = Strip(around, width, last - first, step)
        return IntArray(width * rows) { strip.improved(it % width, it / width + top - first) }
    }

    private inner class Strip(private val pixels: IntArray, private val width: Int, private val height: Int, private val step: Int) {
        fun improved(x: Int, y: Int): Int {
            val center = pixels[y * width + x]
            val calm = if (smooth > 0) calmed(center, x, y) else center
            return if (sharpen > 0) sharpened(calm, x, y) else calm
        }

        private fun at(x: Int, y: Int) = pixels[y.coerceIn(0, height - 1) * width + x.coerceIn(0, width - 1)]

        /** The middle of the neighbors that look alike, so edges stay sharp. */
        private fun calmed(center: Int, x: Int, y: Int): Int {
            var r = 0f // why: a sum over the neighbors, for every pixel
            var g = 0f // why: a sum over the neighbors, for every pixel
            var b = 0f // why: a sum over the neighbors, for every pixel
            var total = 0f // why: a sum over the neighbors, for every pixel
            for (dy in -2..2) {
                for (dx in -2..2) {
                    val near = at(x + dx * step, y + dy * step)
                    val difference = maxOf(
                        abs(redOf(near) - redOf(center)),
                        abs(greenOf(near) - greenOf(center)),
                        abs(blueOf(near) - blueOf(center))
                    )
                    val weight = weights[difference]
                    r += redOf(near) * weight
                    g += greenOf(near) * weight
                    b += blueOf(near) * weight
                    total += weight
                }
            }
            return rgb(
                mix(redOf(center), r / total, smooth),
                mix(greenOf(center), g / total, smooth),
                mix(blueOf(center), b / total, smooth),
                alphaOf(center)
            )
        }

        private fun sharpened(center: Int, x: Int, y: Int): Int {
            fun part(shift: Int): Int {
                fun of(color: Int) = (color shr shift) and 255
                val near = of(at(x - step, y)) + of(at(x + step, y)) + of(at(x, y - step)) + of(at(x, y + step))
                val corners =
                    of(at(x - step, y - step)) + of(at(x + step, y - step)) + of(at(x - step, y + step)) + of(at(x + step, y + step))
                val average = (near * 2 + corners) / 12f
                return (of(center) + (of(center) - average) * sharpen * 1.8f).toInt().coerceIn(0, 255)
            }
            return rgb(part(16), part(8), part(0), alphaOf(center))
        }
    }

    private fun mix(from: Int, to: Float, amount: Float) = (from + (to - from) * minOf(1f, amount * 1.3f) + 0.5f).toInt().coerceIn(0, 255)
}
