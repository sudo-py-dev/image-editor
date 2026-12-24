package io.github.sudopydev.imageeditor.image

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import io.github.sudopydev.imageeditor.edit.PixelSize
import io.github.sudopydev.imageeditor.edit.Spot
import kotlin.math.hypot

/** A small picture as numbers, three for each pixel. The heavy tools think on this and then paint the big photo. */
class RgbGrid(val width: Int, val height: Int, val rgb: FloatArray = FloatArray(width * height * 3)) {
    val size get() = width * height

    fun copy() = RgbGrid(width, height, rgb.copyOf())

    /** Half the size. Pixels in the [hole] are left out, so they do not leak their color. */
    fun halved(hole: BooleanArray): Pair<RgbGrid, BooleanArray> {
        val out = RgbGrid((width + 1) / 2, (height + 1) / 2)
        val outHole = BooleanArray(out.size)
        for (y in 0 until out.height) {
            for (x in 0 until out.width) {
                val from = listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1)
                    .map { (dx, dy) -> minOf(y * 2 + dy, height - 1) * width + minOf(x * 2 + dx, width - 1) }
                val at = y * out.width + x
                outHole[at] = from.any { hole[it] }
                val good = from.filterNot { hole[it] }.ifEmpty { from }
                for (c in 0..2) out.rgb[at * 3 + c] = good.sumOf { rgb[it * 3 + c].toDouble() }.toFloat() / good.size
            }
        }
        return out to outHole
    }

    companion object {
        fun of(bitmap: Bitmap, area: Rect, longest: Int): RgbGrid {
            val size = PixelSize(area.width(), area.height()).fitted(longest)
            val part = Bitmap.createBitmap(bitmap, area.left, area.top, area.width(), area.height()).shrunk(size.width, size.height)
            val pixels = IntArray(size.width * size.height)
            part.getPixels(pixels, 0, size.width, 0, 0, size.width, size.height)
            val grid = RgbGrid(size.width, size.height)
            pixels.forEachIndexed { i, color ->
                grid.rgb[i * 3] = redOf(color).toFloat()
                grid.rgb[i * 3 + 1] = greenOf(color).toFloat()
                grid.rgb[i * 3 + 2] = blueOf(color).toFloat()
            }
            return grid
        }
    }
}

/** Halves again and again, so thin lines are averaged and not skipped. */
fun Bitmap.shrunk(toWidth: Int, toHeight: Int): Bitmap = when {
    width == toWidth && height == toHeight -> this
    width >= toWidth * 2 && height >= toHeight * 2 -> scale((width + 1) / 2, (height + 1) / 2).shrunk(toWidth, toHeight)
    else -> scale(toWidth, toHeight)
}

fun Bitmap.editableCopy(): Bitmap = createBitmap(width, height).also { android.graphics.Canvas(it).drawBitmap(this, 0f, 0f, null) }

/** How far each cell is from a painted line, in cells. [area] and [spots] are in pixels of the photo. */
fun distances(spots: List<Spot>, area: Rect, width: Int, height: Int): FloatArray {
    val scaleX = width.toFloat() / area.width()
    val scaleY = height.toFloat() / area.height()
    val points = spots.map { Spot((it.x - area.left) * scaleX - 0.5f, (it.y - area.top) * scaleY - 0.5f) }
    val lines = if (points.size == 1) listOf(points[0] to points[0]) else points.zipWithNext()
    return FloatArray(width * height) { i ->
        val x = (i % width).toFloat()
        val y = (i / width).toFloat()
        lines.minOf { (a, b) -> distance(x, y, a, b) }
    }
}

private fun distance(x: Float, y: Float, a: Spot, b: Spot): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val length = dx * dx + dy * dy
    val t = if (length == 0f) 0f else clamp(((x - a.x) * dx + (y - a.y) * dy) / length)
    return hypot(x - a.x - t * dx, y - a.y - t * dy)
}
