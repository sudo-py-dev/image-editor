package io.github.sudopydev.imageeditor.image

/** A square stack of [channels] pictures, each [side] by [side]. The channels of one pixel are next to each other. */
class Cube(val side: Int, val channels: Int, val data: FloatArray = FloatArray(side * side * channels)) {
    inline fun map(change: (Float) -> Float) = Cube(side, channels, FloatArray(data.size) { change(data[it]) })
}

class Weights(val step: Int, val side: Int, val channels: Int, val kernel: FloatArray, val bias: FloatArray)

/** Empty cells before the first pixel, so the output is exactly the input divided by the step. */
private fun padding(side: Int, weights: Weights): Int {
    val out = (side + weights.step - 1) / weights.step
    return maxOf(0, (out - 1) * weights.step + weights.side - side) / 2
}

suspend fun convolve(from: Cube, weights: Weights): Cube {
    val out = Cube((from.side + weights.step - 1) / weights.step, weights.channels)
    val pad = padding(from.side, weights)
    val rowSize = weights.side * from.channels
    forBands(out.side, bandHeight = 4) { top, rows ->
        for (y in top until top + rows) {
            for (x in 0 until out.side) {
                val startX = x * weights.step - pad
                val skip = maxOf(0, -startX) * from.channels
                val length = (minOf(from.side, startX + weights.side) - startX) * from.channels
                for (c in 0 until out.channels) {
                    var sum = weights.bias[c] // why: the inner loop of the model, it runs millions of times
                    for (ky in 0 until weights.side) {
                        val sourceY = y * weights.step - pad + ky
                        if (sourceY < 0 || sourceY >= from.side) continue
                        val kernel = (c * weights.side + ky) * rowSize
                        val source = (sourceY * from.side + startX) * from.channels
                        for (i in skip until length) sum += from.data[source + i] * weights.kernel[kernel + i]
                    }
                    out.data[(y * out.side + x) * out.channels + c] = sum
                }
            }
        }
    }
    return out
}

suspend fun convolveDepth(from: Cube, weights: Weights): Cube {
    val out = Cube((from.side + weights.step - 1) / weights.step, from.channels)
    val pad = padding(from.side, weights)
    val channels = from.channels
    forBands(out.side, bandHeight = 4) { top, rows ->
        for (y in top until top + rows) {
            for (x in 0 until out.side) {
                val target = (y * out.side + x) * channels
                for (c in 0 until channels) out.data[target + c] = weights.bias[c]
                for (k in 0 until weights.side * weights.side) {
                    val sourceX = x * weights.step - pad + k % weights.side
                    val sourceY = y * weights.step - pad + k / weights.side
                    if (sourceX < 0 || sourceY < 0 || sourceX >= from.side || sourceY >= from.side) continue
                    val source = (sourceY * from.side + sourceX) * channels
                    for (c in 0 until channels) out.data[target + c] += from.data[source + c] * weights.kernel[k * channels + c]
                }
            }
        }
    }
    return out
}

/** Each pixel becomes 2 by 2 pixels in one channel. */
fun grow(from: Cube, weights: Weights): Cube {
    val out = Cube(from.side * 2, 1)
    for (i in out.data.indices) {
        val x = i % out.side
        val y = i / out.side
        val source = (y / 2 * from.side + x / 2) * from.channels
        val kernel = (y % 2 * 2 + x % 2) * from.channels
        out.data[i] = (0 until from.channels).fold(weights.bias[0]) { sum, c ->
            sum + from.data[source + c] * weights.kernel[kernel + c]
        }
    }
    return out
}

/** The second cube can also be one pixel, which then counts for all of them. */
inline fun join(a: Cube, b: Cube, change: (Float, Float) -> Float): Cube {
    val whole = if (a.side >= b.side) a else b
    val part = if (a.side >= b.side) b else a
    return Cube(whole.side, whole.channels, FloatArray(whole.data.size) { change(whole.data[it], part.data[it % part.data.size]) })
}

fun average(from: Cube): Cube {
    val sums = FloatArray(from.channels)
    from.data.forEachIndexed { i, value -> sums[i % from.channels] += value }
    return Cube(1, from.channels, FloatArray(from.channels) { sums[it] / (from.side * from.side) })
}

fun doubled(from: Cube): Cube {
    val out = Cube(from.side * 2, from.channels)
    for (y in 0 until out.side) {
        val (y0, y1, fy) = between(y, from.side)
        for (x in 0 until out.side) {
            val (x0, x1, fx) = between(x, from.side)
            for (c in 0 until from.channels) {
                fun at(px: Int, py: Int) = from.data[(py * from.side + px) * from.channels + c]
                val upper = at(x0, y0) * (1 - fx) + at(x1, y0) * fx
                val lower = at(x0, y1) * (1 - fx) + at(x1, y1) * fx
                out.data[(y * out.side + x) * from.channels + c] = upper * (1 - fy) + lower * fy
            }
        }
    }
    return out
}

private fun between(at: Int, side: Int): Triple<Int, Int, Float> {
    val place = maxOf(0f, (at + 0.5f) / 2 - 0.5f)
    return Triple(place.toInt(), minOf(place.toInt() + 1, side - 1), place - place.toInt())
}
