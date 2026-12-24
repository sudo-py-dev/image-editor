package io.github.sudopydev.imageeditor.image

import android.graphics.Bitmap
import io.github.sudopydev.imageeditor.edit.PixelSize

/** A tiny blurred black and white copy. It tells how bright the area around each pixel is, at any photo size. */
class LightMap private constructor(private val width: Int, private val height: Int, private val light: FloatArray) {
    fun at(x: Float, y: Float): Float = sample(light, width, height, x * width - 0.5f, y * height - 0.5f)

    companion object {
        private const val LONGEST = 128

        fun of(bitmap: Bitmap): LightMap {
            val size = PixelSize(bitmap.width, bitmap.height).fitted(LONGEST)
            val small = bitmap.shrunk(size.width, size.height)
            val pixels = IntArray(size.width * size.height)
            small.getPixels(pixels, 0, size.width, 0, 0, size.width, size.height)
            val light = FloatArray(pixels.size) { i ->
                luma(redOf(pixels[i]) / 255f, greenOf(pixels[i]) / 255f, blueOf(pixels[i]) / 255f)
            }
            return LightMap(size.width, size.height, boxBlur(light, size.width, size.height, radius = 3, passes = 2))
        }
    }
}

/** Reads between the pixels, and repeats the edge outside. */
fun sample(values: FloatArray, width: Int, height: Int, x: Float, y: Float): Float {
    val px = x.coerceIn(0f, width - 1f)
    val py = y.coerceIn(0f, height - 1f)
    val x0 = px.toInt()
    val y0 = py.toInt()
    val x1 = minOf(x0 + 1, width - 1)
    val y1 = minOf(y0 + 1, height - 1)
    val fx = px - x0
    val fy = py - y0
    val top = values[y0 * width + x0] * (1 - fx) + values[y0 * width + x1] * fx
    val bottom = values[y1 * width + x0] * (1 - fx) + values[y1 * width + x1] * fx
    return top * (1 - fy) + bottom * fy
}

fun boxBlur(values: FloatArray, width: Int, height: Int, radius: Int, passes: Int = 1): FloatArray =
    (0 until passes).fold(values) { now, _ -> blurRows(blurRows(now, width, height, radius), height, width, radius) }

/** Blurs along the rows and turns the picture, so doing it twice blurs both ways and turns it back. */
private fun blurRows(values: FloatArray, width: Int, height: Int, radius: Int): FloatArray {
    val out = FloatArray(values.size)
    for (y in 0 until height) {
        val row = y * width
        var sum = 0f // why: a running sum, so a big radius costs the same as a small one
        for (x in -radius..radius) sum += values[row + x.coerceIn(0, width - 1)]
        for (x in 0 until width) {
            out[x * height + y] = sum / (2 * radius + 1)
            sum += values[row + minOf(x + radius + 1, width - 1)] - values[row + maxOf(x - radius, 0)]
        }
    }
    return out
}
