package io.github.sudopydev.imageeditor.editor

import android.graphics.Matrix
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.sudopydev.imageeditor.edit.CropBox
import io.github.sudopydev.imageeditor.edit.CropHandle
import io.github.sudopydev.imageeditor.edit.PlacedLayer
import io.github.sudopydev.imageeditor.edit.Spot
import io.github.sudopydev.imageeditor.image.LayerPainter
import kotlin.math.abs
import kotlin.math.hypot

/** Where the picture is on the screen, with the zoom of two fingers. */
@Stable
class StageView {
    var room by mutableStateOf(Size.Zero) // why: Compose state, the space on the screen
    var picture by mutableStateOf(Size.Zero) // why: Compose state, the picture in pixels
    private var zoom by mutableFloatStateOf(1f) // why: Compose state
    private var shift by mutableStateOf(Offset.Zero) // why: Compose state

    val zoomed get() = zoom > 1.01f

    val box: Rect
        get() {
            if (picture.minDimension <= 0 || room.minDimension <= 0) return Rect.Zero
            val fit = minOf(room.width / picture.width, room.height / picture.height) * zoom
            val size = Size(picture.width * fit, picture.height * fit)
            return Rect(Offset((room.width - size.width) / 2, (room.height - size.height) / 2) + shift, size)
        }

    fun toPicture(at: Offset) = box.let { Spot((at.x - it.left) / it.width, (at.y - it.top) / it.height) }

    fun pinch(center: Offset, by: Offset, change: Float) {
        val next = (zoom * change).coerceIn(1f, 12f)
        val middle = Offset(room.width / 2, room.height / 2)
        val moved = (shift - (center - middle)) * (next / zoom) + (center - middle) + by
        zoom = next
        shift = limited(moved)
    }

    fun move(by: Offset) {
        shift = limited(shift + by)
    }

    fun reset() {
        zoom = 1f
        shift = Offset.Zero
    }

    private fun limited(wanted: Offset): Offset {
        val x = maxOf(0f, (box.width - room.width) / 2)
        val y = maxOf(0f, (box.height - room.height) / 2)
        return Offset(wanted.x.coerceIn(-x, x), wanted.y.coerceIn(-y, y))
    }
}

/** The top layer under the finger. Small ones are a little easier to hit. */
fun layerAt(at: Offset, box: Rect, layers: List<PlacedLayer>, painter: LayerPainter, slack: Float): PlacedLayer? =
    layers.lastOrNull { layer ->
        val place = layer.place
        val back = Matrix().apply { setRotate(-place.angle) }
        val point = floatArrayOf(at.x - box.left - place.x * box.width, at.y - box.top - place.y * box.height).also(back::mapPoints)
        val size = painter.box(layer, box.minDimension)
        abs(point[0]) <= size.width() / 2 + slack && abs(point[1]) <= size.height() / 2 + slack
    }

fun handleAt(at: Offset, box: Rect, crop: CropBox, reach: Float): CropHandle? {
    val left = box.left + crop.left * box.width
    val top = box.top + crop.top * box.height
    val right = box.left + crop.right * box.width
    val bottom = box.top + crop.bottom * box.height
    val corners = listOf(
        CropHandle.TOP_LEFT to Offset(left, top),
        CropHandle.TOP_RIGHT to Offset(right, top),
        CropHandle.BOTTOM_LEFT to Offset(left, bottom),
        CropHandle.BOTTOM_RIGHT to Offset(right, bottom)
    )
    val corner = corners.minBy { (it.second - at).getDistance() }
    val beside = at.y in top..bottom
    val between = at.x in left..right
    return when {
        hypot(corner.second.x - at.x, corner.second.y - at.y) < reach -> corner.first
        beside && abs(at.x - left) < reach -> CropHandle.LEFT
        beside && abs(at.x - right) < reach -> CropHandle.RIGHT
        between && abs(at.y - top) < reach -> CropHandle.TOP
        between && abs(at.y - bottom) < reach -> CropHandle.BOTTOM
        beside && between -> CropHandle.MOVE
        else -> null
    }
}
