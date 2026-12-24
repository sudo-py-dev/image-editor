package io.github.sudopydev.imageeditor.image

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** Works on a picture in strips on all cores, so a big photo never has to be in memory twice. */
suspend fun forBands(height: Int, bandHeight: Int = 64, work: (top: Int, rows: Int) -> Unit) = coroutineScope {
    val workers = Runtime.getRuntime().availableProcessors().coerceIn(1, 8)
    val bands = (0 until height step bandHeight).toList()
    repeat(workers) { worker ->
        launch {
            for (index in worker until bands.size step workers) {
                ensureActive()
                work(bands[index], minOf(bandHeight, height - bands[index]))
            }
        }
    }
}

fun clamp(value: Float): Float = if (value < 0f) {
    0f
} else if (value > 1f) {
    1f
} else {
    value
}

fun smooth(from: Float, to: Float, value: Float): Float {
    val t = clamp((value - from) / (to - from))
    return t * t * (3 - 2 * t)
}

fun luma(r: Float, g: Float, b: Float): Float = 0.2126f * r + 0.7152f * g + 0.0722f * b

fun alphaOf(color: Int) = color ushr 24
fun redOf(color: Int) = (color shr 16) and 255
fun greenOf(color: Int) = (color shr 8) and 255
fun blueOf(color: Int) = color and 255
fun rgb(r: Int, g: Int, b: Int, a: Int = 255) = (a shl 24) or (r shl 16) or (g shl 8) or b
