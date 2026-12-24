package io.github.sudopydev.imageeditor.edit

import android.graphics.Matrix
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.serialization.Serializable

/** A part of the turned photo, from 0 to 1. */
@Serializable
data class CropBox(val left: Float = 0f, val top: Float = 0f, val right: Float = 1f, val bottom: Float = 1f) {
    val width get() = right - left
    val height get() = bottom - top

    fun turnedLeft() = CropBox(top, 1 - right, bottom, 1 - left)

    fun mirrored() = CropBox(1 - right, top, 1 - left, bottom)

    fun upsideDown() = CropBox(left, 1 - bottom, right, 1 - top)
}

data class PixelSize(val width: Int, val height: Int) {
    val shorter get() = minOf(width, height)
    val longer get() = maxOf(width, height)

    fun fitted(longest: Int): PixelSize {
        if (longer <= longest) return this
        val scale = longest.toFloat() / longer
        return PixelSize((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1))
    }
}

/**
 * Rotation, mirroring, straightening, perspective and crop, in that order.
 * Straightening and perspective zoom in just enough, so no empty corner is ever seen.
 */
@Serializable
data class Geometry(
    val turnsLeft: Int = 0,
    val mirrored: Boolean = false,
    val upsideDown: Boolean = false,
    val straighten: Float = 0f,
    val tiltAcross: Int = 0,
    val tiltUp: Int = 0,
    val crop: CropBox = CropBox()
) {
    fun turnedLeft() = copy(
        turnsLeft = (turnsLeft + 1) % 4,
        mirrored = upsideDown,
        upsideDown = mirrored,
        crop = crop.turnedLeft(),
        tiltAcross = tiltUp,
        tiltUp = -tiltAcross
    )

    fun mirror() = copy(mirrored = !mirrored, crop = crop.mirrored(), straighten = -straighten, tiltAcross = -tiltAcross)

    fun flip() = copy(upsideDown = !upsideDown, crop = crop.upsideDown(), straighten = -straighten, tiltUp = -tiltUp)

    fun turnedSize(source: PixelSize) = if (turnsLeft % 2 == 0) source else PixelSize(source.height, source.width)

    fun outputSize(source: PixelSize): PixelSize {
        val turned = turnedSize(source)
        return PixelSize(
            (turned.width * crop.width).roundToInt().coerceAtLeast(1),
            (turned.height * crop.height).roundToInt().coerceAtLeast(1)
        )
    }

    /** From a pixel of the photo to a pixel of the finished picture. */
    fun matrix(source: PixelSize): Matrix {
        val turned = turnedSize(source)
        val w = turned.width.toFloat()
        val h = turned.height.toFloat()
        return Matrix().apply {
            postRotate(-90f * turnsLeft)
            when (turnsLeft) {
                1 -> postTranslate(0f, h)
                2 -> postTranslate(w, h)
                3 -> postTranslate(w, 0f)
            }
            postScale(if (mirrored) -1f else 1f, if (upsideDown) -1f else 1f, w / 2, h / 2)
            postConcat(tilt(w, h))
            postRotate(straighten, w / 2, h / 2)
            val zoom = coverZoom(w, h)
            postScale(zoom, zoom, w / 2, h / 2)
            postTranslate(-crop.left * w, -crop.top * h)
        }
    }

    private fun tilt(w: Float, h: Float): Matrix {
        val across = tiltAcross / 100f * MAX_TILT
        val up = tiltUp / 100f * MAX_TILT
        val top = max(up, 0f) * w
        val bottom = max(-up, 0f) * w
        val start = max(across, 0f) * h
        val end = max(-across, 0f) * h
        val from = floatArrayOf(0f, 0f, w, 0f, w, h, 0f, h)
        val to = floatArrayOf(-top, -start, w + top, -end, w + bottom, h + end, -bottom, h + start)
        return Matrix().apply { setPolyToPoly(from, 0, to, 0, 4) }
    }

    private fun coverZoom(w: Float, h: Float): Float {
        val radians = Math.toRadians(abs(straighten).toDouble())
        return (cos(radians) + sin(radians) * max(w / h, h / w)).toFloat()
    }
}

private const val MAX_TILT = 0.35f

/** Keeps drawings and text on the same part of the photo when its crop or rotation changes. */
fun Edit.withGeometry(new: Geometry, source: PixelSize): Edit {
    if (layers.isEmpty()) return copy(geometry = new)
    val back = Matrix()
    if (!geometry.matrix(source).invert(back)) return copy(geometry = new)
    val move = Matrix(back).apply { postConcat(new.matrix(source)) }
    val before = geometry.outputSize(source)
    val after = new.outputSize(source)
    return copy(geometry = new, layers = layers.map { it.movedBy(move, before, after) })
}

private fun Layer.movedBy(move: Matrix, before: PixelSize, after: PixelSize): Layer {
    fun map(x: Float, y: Float) = floatArrayOf(x * before.width, y * before.height).also(move::mapPoints)
    return when (this) {
        is DrawLayer -> {
            val zoom = move.mapRadius(before.shorter / 2f) / (before.shorter / 2f)
            val moved = spots.map { spot -> map(spot.x, spot.y).let { Spot(it[0] / after.width, it[1] / after.height) } }
            copy(spots = moved, width = width * zoom * before.shorter / after.shorter)
        }

        is PlacedLayer -> {
            val middle = map(place.x, place.y)
            val side = map(place.x + STEP / before.width, place.y)
            val dx = side[0] - middle[0]
            val dy = side[1] - middle[1]
            val turn = Math.toDegrees(kotlin.math.atan2(dy, dx).toDouble()).toFloat()
            // why: after mirroring, "to the side" points the other way, but text must not turn around
            val degrees = if (isMirror(move)) turn - 180f * (turn / 180f).roundToInt() else turn
            val zoom = hypot(dx, dy) / STEP * before.shorter / after.shorter
            at(place.copy(x = middle[0] / after.width, y = middle[1] / after.height).turned(zoom, degrees))
        }
    }
}

private fun isMirror(matrix: Matrix): Boolean {
    val v = FloatArray(9).also(matrix::getValues)
    return v[Matrix.MSCALE_X] * v[Matrix.MSCALE_Y] - v[Matrix.MSKEW_X] * v[Matrix.MSKEW_Y] < 0
}

private const val STEP = 10f
