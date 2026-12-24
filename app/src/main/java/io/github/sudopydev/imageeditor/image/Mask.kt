package io.github.sudopydev.imageeditor.image

import android.graphics.Bitmap
import android.graphics.Rect
import io.github.sudopydev.imageeditor.edit.MaskStroke
import io.github.sudopydev.imageeditor.edit.Spot

/** For each cell over the photo: 1 is kept, 0 is background. */
class Mask(val width: Int, val height: Int, val keep: FloatArray) {
    val isEmpty get() = keep.none { it > 0.5f }

    fun toBitmap(): Bitmap = Bitmap.createBitmap(
        IntArray(keep.size) { rgb(255, 255, 255, (keep[it] * 255 + 0.5f).toInt()) },
        width,
        height,
        Bitmap.Config.ARGB_8888
    )
}

private const val LONGEST = 640

/** Makes the rough answer of the model follow the real edges in the photo, then adds what the person painted. */
fun buildMask(photo: Bitmap, found: FloatArray, strokes: List<MaskStroke>): Mask {
    val grid = RgbGrid.of(photo, Rect(0, 0, photo.width, photo.height), LONGEST)
    val width = grid.width
    val height = grid.height
    val side = PersonFinder.SIDE
    val rough = FloatArray(grid.size) { i ->
        sample(found, side, side, (i % width + 0.5f) / width * side - 0.5f, (i / width + 0.5f) / height * side - 0.5f)
    }
    val light = FloatArray(grid.size) { luma(grid.rgb[it * 3], grid.rgb[it * 3 + 1], grid.rgb[it * 3 + 2]) / 255 }
    val fine = followEdges(light, rough, width, height, radius = maxOf(2, minOf(width, height) / 60))
    val sharp = FloatArray(grid.size) { smooth(0.25f, 0.75f, fine[it]) }
    return Mask(width, height, strokes.fold(sharp) { keep, stroke -> painted(keep, stroke, width, height) })
}

/** A guided filter: where the photo has an edge the mask gets one too, elsewhere it is smooth. */
private fun followEdges(guide: FloatArray, mask: FloatArray, width: Int, height: Int, radius: Int): FloatArray {
    fun blur(values: FloatArray) = boxBlur(values, width, height, radius)
    val meanGuide = blur(guide)
    val meanMask = blur(mask)
    val both = blur(FloatArray(guide.size) { guide[it] * mask[it] })
    val square = blur(FloatArray(guide.size) { guide[it] * guide[it] })
    val slope = FloatArray(guide.size) {
        (both[it] - meanGuide[it] * meanMask[it]) / (square[it] - meanGuide[it] * meanGuide[it] + 0.0004f)
    }
    val offset = FloatArray(guide.size) { meanMask[it] - slope[it] * meanGuide[it] }
    val meanSlope = blur(slope)
    val meanOffset = blur(offset)
    return FloatArray(guide.size) { clamp(meanSlope[it] * guide[it] + meanOffset[it]) }
}

private fun painted(keep: FloatArray, stroke: MaskStroke, width: Int, height: Int): FloatArray {
    val radius = stroke.radius * minOf(width, height)
    val spots = stroke.spots.map { Spot(it.x * width, it.y * height) }
    val far = distances(spots, Rect(0, 0, width, height), width, height)
    return FloatArray(keep.size) {
        val amount = 1 - smooth(radius * 0.75f, radius, far[it])
        if (stroke.keep) maxOf(keep[it], amount) else minOf(keep[it], 1 - amount)
    }
}
