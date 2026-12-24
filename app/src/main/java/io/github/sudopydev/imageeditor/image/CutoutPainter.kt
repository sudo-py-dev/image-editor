package io.github.sudopydev.imageeditor.image

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import io.github.sudopydev.imageeditor.edit.Background
import io.github.sudopydev.imageeditor.edit.Cutout

/** A new picture with the background of [cutout] behind what the mask keeps. */
fun paintCutout(photo: Bitmap, mask: Mask, cutout: Cutout, backgroundPhoto: Bitmap?): Bitmap {
    val out = photo.editableCopy()
    val canvas = Canvas(out)
    val all = Rect(0, 0, out.width, out.height)
    canvas.drawBitmap(mask.toBitmap(), null, all, paint(PorterDuff.Mode.DST_IN))
    val behind = paint(PorterDuff.Mode.DST_OVER)
    when (cutout.background) {
        Background.ORIGINAL, Background.NONE -> Unit
        Background.COLOR -> canvas.drawPaint(behind.apply { fillWith(cutout.color, RectF(all)) })
        Background.BLUR -> canvas.drawBitmap(blurredBackground(photo, mask, cutout.blur), null, all, behind)
        Background.PHOTO -> if (backgroundPhoto != null) canvas.drawBitmap(backgroundPhoto, cover(backgroundPhoto, out), behind)
    }
    return out
}

private fun paint(mode: PorterDuff.Mode) = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(mode) }

private fun cover(picture: Bitmap, into: Bitmap) = Matrix().apply {
    val zoom = maxOf(into.width.toFloat() / picture.width, into.height.toFloat() / picture.height)
    postScale(zoom, zoom)
    postTranslate((into.width - picture.width * zoom) / 2, (into.height - picture.height * zoom) / 2)
}

/** The person is left out of the blur, so there is no bright shadow around them. */
private fun blurredBackground(photo: Bitmap, mask: Mask, blur: Int): Bitmap {
    val grid = RgbGrid.of(photo, Rect(0, 0, photo.width, photo.height), longest = 320)
    val width = grid.width
    val height = grid.height
    val radius = 1 + blur * 14 / 100
    val open = FloatArray(grid.size) { i ->
        val x = (i % width + 0.5f) / width * mask.width - 0.5f
        val y = (i / width + 0.5f) / height * mask.height - 0.5f
        1.001f - sample(mask.keep, mask.width, mask.height, x, y)
    }
    val weight = boxBlur(open, width, height, radius, passes = 2)
    val channels = List(3) { c -> boxBlur(FloatArray(grid.size) { grid.rgb[it * 3 + c] * open[it] }, width, height, radius, passes = 2) }
    val pixels = IntArray(grid.size) { i ->
        val (r, g, b) = channels.map { (it[i] / weight[i] + 0.5f).toInt().coerceIn(0, 255) }
        rgb(r, g, b)
    }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}
