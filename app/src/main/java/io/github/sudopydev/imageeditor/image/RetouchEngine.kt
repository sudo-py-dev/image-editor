package io.github.sudopydev.imageeditor.image

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import androidx.core.graphics.get
import io.github.sudopydev.imageeditor.edit.Retouch
import io.github.sudopydev.imageeditor.edit.RetouchTool
import io.github.sudopydev.imageeditor.edit.Spot
import kotlin.math.roundToInt

/** Changes [photo] itself. [patch] comes from [planPatch], and blur and pixelate do not need one. */
suspend fun paintRetouch(photo: Bitmap, retouch: Retouch, patch: Patch?) {
    when (retouch.tool) {
        RetouchTool.BLUR, RetouchTool.PIXELATE -> hide(photo, retouch)
        else -> if (patch != null) paintPatch(photo, patch)
    }
}

/** Blur and pixelate throw the details away: the area is first made tiny, so nobody can bring them back. */
private fun hide(photo: Bitmap, retouch: Retouch) {
    val pixelate = retouch.tool == RetouchTool.PIXELATE
    val cell = minOf(photo.width, photo.height) * maxOf(0.018f, retouch.radius * 0.28f)
    val small = photo.shrunk((photo.width / cell).roundToInt().coerceAtLeast(2), (photo.height / cell).roundToInt().coerceAtLeast(2))
    val canvas = Canvas(photo)
    val all = Rect(0, 0, photo.width, photo.height)
    canvas.saveLayer(null, null)
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = retouch.radius * minOf(photo.width, photo.height) * 2
    }
    canvas.drawPath(linePath(retouch.spots, photo.width.toFloat(), photo.height.toFloat()), line)
    val paint = Paint(if (pixelate) 0 else Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN) }
    canvas.drawBitmap(small, null, all, paint)
    canvas.restore()
}

fun linePath(spots: List<Spot>, width: Float, height: Float) = android.graphics.Path().apply {
    val first = spots.first()
    moveTo(first.x * width, first.y * height)
    // why: a line to the same place, so one touch draws a dot
    if (spots.size == 1) lineTo(first.x * width + 0.01f, first.y * height)
    spots.zipWithNext().forEach { (a, b) ->
        quadTo(a.x * width, a.y * height, (a.x + b.x) / 2 * width, (a.y + b.y) / 2 * height)
    }
    lineTo(spots.last().x * width, spots.last().y * height)
}

private suspend fun paintPatch(photo: Bitmap, patch: Patch) {
    val w = photo.width
    val h = photo.height
    val left = (patch.area.left * w).roundToInt().coerceIn(0, w - 1)
    val top = (patch.area.top * h).roundToInt().coerceIn(0, h - 1)
    val width = ((patch.area.right * w).roundToInt() - left).coerceIn(1, w - left)
    val height = ((patch.area.bottom * h).roundToInt() - top).coerceIn(1, h - top)
    val before = beforePainting(photo, patch)
    forBands(height) { bandTop, rows ->
        val pixels = IntArray(width * rows)
        photo.getPixels(pixels, 0, width, left, top + bandTop, width, rows)
        val mix = Mix(patch, before.first, before.second, w, h)
        for (y in 0 until rows) {
            for (x in 0 until width) {
                val gx = (x + 0.5f) / width * patch.width - 0.5f
                val gy = (bandTop + y + 0.5f) / height * patch.height - 0.5f
                val at = y * width + x
                pixels[at] = mix.paint(pixels[at], left + x, top + bandTop + y, gx, gy)
            }
        }
        photo.setPixels(pixels, 0, width, left, top + bandTop, width, rows)
    }
}

/** A copy of only the part the patch copies from, and where that part is. */
private fun beforePainting(photo: Bitmap, patch: Patch): Pair<Bitmap, Rect> {
    val used = patch.amount.indices.filter { patch.amount[it] > 0 }
    val cellX = patch.area.width() / patch.width
    val cellY = patch.area.height() / patch.height
    fun x(at: Int) = (patch.area.left + (at % patch.width) * cellX + patch.fromX[at]) * photo.width
    fun y(at: Int) = (patch.area.top + (at / patch.width) * cellY + patch.fromY[at]) * photo.height
    val more = 3 * cellX * photo.width + 3
    val from = Rect(
        ((used.minOfOrNull(::x) ?: 0f) - more).toInt().coerceIn(0, photo.width - 1),
        ((used.minOfOrNull(::y) ?: 0f) - more).toInt().coerceIn(0, photo.height - 1),
        ((used.maxOfOrNull(::x) ?: 0f) + more).toInt().coerceIn(1, photo.width),
        ((used.maxOfOrNull(::y) ?: 0f) + more).toInt().coerceIn(1, photo.height)
    )
    from.right = maxOf(from.right, from.left + 1)
    from.bottom = maxOf(from.bottom, from.top + 1)
    val copy = Bitmap.createBitmap(photo, from.left, from.top, from.width(), from.height())
    return (if (copy === photo) photo.editableCopy() else copy) to from
}

/** Blends the four closest cells of the plan, so the borders between copied pieces are soft. */
private class Mix(
    private val patch: Patch,
    private val before: Bitmap,
    private val from: Rect,
    private val width: Int,
    private val height: Int
) {
    private val sum = FloatArray(4)

    fun paint(old: Int, x: Int, y: Int, gx: Float, gy: Float): Int {
        val amount = sample(patch.amount, patch.width, patch.height, gx, gy)
        if (amount <= 0f) return old
        sum.fill(0f)
        val x0 = kotlin.math.floor(gx).toInt()
        val y0 = kotlin.math.floor(gy).toInt()
        val fx = gx - x0
        val fy = gy - y0
        add(x0, y0, (1 - fx) * (1 - fy), x, y)
        add(x0 + 1, y0, fx * (1 - fy), x, y)
        add(x0, y0 + 1, (1 - fx) * fy, x, y)
        add(x0 + 1, y0 + 1, fx * fy, x, y)
        if (sum[3] <= 0f) return old
        fun part(c: Int, was: Int) = (was + (sum[c] / sum[3] - was) * amount + 0.5f).toInt().coerceIn(0, 255)
        return rgb(part(0, redOf(old)), part(1, greenOf(old)), part(2, blueOf(old)), alphaOf(old))
    }

    private fun add(cellX: Int, cellY: Int, weight: Float, x: Int, y: Int) {
        if (weight <= 0f) return
        val cell = cellY.coerceIn(0, patch.height - 1) * patch.width + cellX.coerceIn(0, patch.width - 1)
        if (patch.amount[cell] <= 0f) return
        val sx = (x + patch.fromX[cell] * width).roundToInt().coerceIn(from.left, from.right - 1) - from.left
        val sy = (y + patch.fromY[cell] * height).roundToInt().coerceIn(from.top, from.bottom - 1) - from.top
        val color = before[sx, sy]
        sum[0] += (redOf(color) + patch.add.rgb[cell * 3]) * weight
        sum[1] += (greenOf(color) + patch.add.rgb[cell * 3 + 1]) * weight
        sum[2] += (blueOf(color) + patch.add.rgb[cell * 3 + 2]) * weight
        sum[3] += weight
    }
}
