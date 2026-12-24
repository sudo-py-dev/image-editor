package io.github.sudopydev.imageeditor.image

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Half
import androidx.core.graphics.scale
import java.io.DataInputStream
import java.io.InputStream
import kotlin.math.exp

/**
 * Finds people in a photo, on the phone and without internet. It runs Google's small "selfie segmenter" model
 * (Apache 2.0), which scripts/convert_model.py turned into the simple file that is read here.
 */
class PersonFinder(open: () -> InputStream) {
    private val steps: List<Step>
    private val input: Int
    private val output: Int

    init {
        DataInputStream(open().buffered(1 shl 16)).use { data ->
            val count = data.readShort().toInt()
            input = data.readShort().toInt()
            output = data.readShort().toInt()
            steps = List(count) { readStep(data) }
        }
    }

    /** For each cell of a [SIDE] by [SIDE] grid over the photo: how sure it is that a person is there, 0 to 1. */
    suspend fun find(photo: Bitmap): FloatArray {
        val pixels = IntArray(SIDE * SIDE)
        photo.scale(SIDE, SIDE).getPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE)
        return run(pixels)
    }

    suspend fun run(pixels: IntArray): FloatArray {
        val picture = Cube(SIDE, 3)
        pixels.forEachIndexed { i, color ->
            picture.data[i * 3] = Color.red(color) / 255f
            picture.data[i * 3 + 1] = Color.green(color) / 255f
            picture.data[i * 3 + 2] = Color.blue(color) / 255f
        }
        val cubes = mutableMapOf(input to picture)
        for (step in steps) {
            val first = cubes.getValue(step.first)
            cubes[step.output] = when (step.kind) {
                CONV -> convolve(first, requireNotNull(step.weights))
                DEPTHWISE -> convolveDepth(first, requireNotNull(step.weights))
                GROW -> grow(first, requireNotNull(step.weights))
                ADD -> join(first, cubes.getValue(step.second)) { a, b -> a + b }
                MULTIPLY -> join(first, cubes.getValue(step.second)) { a, b -> a * b }
                AVERAGE -> average(first)
                DOUBLE -> doubled(first)
                RELU -> first.map { maxOf(0f, it) }
                HARD_SWISH -> first.map { it * minOf(6f, maxOf(0f, it + 3)) / 6 }
                else -> first.map { 1 / (1 + exp(-it)) }
            }
        }
        return cubes.getValue(output).data
    }

    private fun readStep(data: DataInputStream): Step {
        val kind = data.readByte().toInt()
        val first = data.readShort().toInt()
        val second = data.readShort().toInt()
        val output = data.readShort().toInt()
        return Step(kind, first, second, output, if (kind <= GROW) readWeights(data) else null)
    }

    private fun readWeights(data: DataInputStream) = Weights(
        step = data.readByte().toInt(),
        side = data.readByte().toInt(),
        channels = data.readShort().toInt(),
        kernel = readHalves(data),
        bias = readHalves(data)
    )

    private fun readHalves(data: DataInputStream) = FloatArray(data.readInt()) { Half.valueOf(data.readShort()).toFloat() }

    companion object {
        const val SIDE = 256
        private const val CONV = 0
        private const val DEPTHWISE = 1
        private const val GROW = 2
        private const val ADD = 3
        private const val MULTIPLY = 4
        private const val AVERAGE = 5
        private const val DOUBLE = 6
        private const val RELU = 7
        private const val HARD_SWISH = 8
    }
}

private class Step(val kind: Int, val first: Int, val second: Int, val output: Int, val weights: Weights?)
