package io.github.sudopydev.imageeditor.image

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import io.github.sudopydev.imageeditor.edit.Frame
import io.github.sudopydev.imageeditor.edit.FrameStyle

/** Frames lie on the edge of the picture, so its size never changes. */
fun drawFrame(canvas: Canvas, frame: Frame, width: Float, height: Float) {
    if (frame.style == FrameStyle.NONE) return
    val thick = minOf(width, height) * (0.01f + frame.size / 100f * 0.11f)
    val inner = RectF(thick, thick, width - thick, height - thick)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { fillWith(frame.color, RectF(0f, 0f, width, height)) }
    val hole = Path().apply {
        when (frame.style) {
            FrameStyle.POLAROID -> addRect(RectF(thick, thick, width - thick, height - thick * 3.2f), Path.Direction.CW)
            FrameStyle.ROUNDED -> addRoundRect(inner, thick * 1.6f, thick * 1.6f, Path.Direction.CW)
            FrameStyle.FILM -> film(width, height, thick * 1.5f)
            else -> addRect(inner, Path.Direction.CW)
        }
    }
    val border = Path().apply {
        fillType = Path.FillType.EVEN_ODD
        addRect(RectF(0f, 0f, width, height), Path.Direction.CW)
        addPath(hole)
    }
    if (frame.style != FrameStyle.DOUBLE) {
        canvas.drawPath(border, paint)
        return
    }
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = thick * 0.35f
    canvas.drawRect(RectF(inner).apply { inset(-thick * 0.45f, -thick * 0.45f) }, paint)
    paint.strokeWidth = thick * 0.12f
    canvas.drawRect(RectF(inner).apply { inset(thick * 0.25f, thick * 0.25f) }, paint)
}

/** Strips with holes on the two longer sides. */
private fun Path.film(width: Float, height: Float, strip: Float) {
    val across = width >= height
    val long = maxOf(width, height)
    val short = minOf(width, height)
    fun box(a: Float, b: Float, c: Float, d: Float) = if (across) RectF(a, b, c, d) else RectF(b, a, d, c)
    addRect(box(0f, strip, long, short - strip), Path.Direction.CW)
    val count = (long / strip).toInt().coerceAtLeast(3)
    val step = long / count
    for (n in 0 until count) {
        val start = n * step + step * 0.28f
        val end = start + step * 0.44f
        addRoundRect(box(start, strip * 0.28f, end, strip * 0.72f), strip * 0.08f, strip * 0.08f, Path.Direction.CW)
        addRoundRect(box(start, short - strip * 0.72f, end, short - strip * 0.28f), strip * 0.08f, strip * 0.08f, Path.Direction.CW)
    }
}
