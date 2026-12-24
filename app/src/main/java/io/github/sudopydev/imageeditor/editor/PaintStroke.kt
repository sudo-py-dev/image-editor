package io.github.sudopydev.imageeditor.editor

import android.graphics.Matrix
import io.github.sudopydev.imageeditor.edit.DrawLayer
import io.github.sudopydev.imageeditor.edit.Edit
import io.github.sudopydev.imageeditor.edit.MaskStroke
import io.github.sudopydev.imageeditor.edit.PixelSize
import io.github.sudopydev.imageeditor.edit.Retouch
import io.github.sudopydev.imageeditor.edit.RetouchTool
import io.github.sudopydev.imageeditor.edit.Spot
import kotlin.math.hypot

data class Painted(val edit: Edit, val tools: Tools)

/** One line of the finger over the picture becomes a retouch, a mask or a drawing. [photo] is the size before crop. */
fun paintStroke(edit: Edit, tools: Tools, stroke: List<Spot>, photo: PixelSize): Painted {
    if (stroke.isEmpty()) return Painted(edit, tools)
    return when (tools.tab) {
        Tab.RETOUCH -> retouch(edit, tools, OnPhoto(edit, photo), stroke)

        Tab.CUTOUT -> {
            val on = OnPhoto(edit, photo)
            val line = MaskStroke(stroke.map(on::spot), on.length(tools.brushRadius), tools.maskBrush == MaskBrush.KEEP)
            Painted(edit.copy(cutout = edit.cutout.copy(strokes = edit.cutout.strokes + line)), tools)
        }

        else -> if (tools.erasing) {
            Painted(edit.copy(layers = edit.layers.filterNot { it is DrawLayer && touches(it, stroke) }), tools)
        } else {
            val line = DrawLayer(edit.nextLayerId(), tools.pen, tools.penColor, tools.penLine, stroke)
            Painted(edit.copy(layers = edit.layers + line), tools)
        }
    }
}

private fun retouch(edit: Edit, tools: Tools, on: OnPhoto, stroke: List<Spot>): Painted {
    // The first touch of the clone tool only says where to copy from.
    if (tools.retouch == RetouchTool.CLONE && tools.cloneFrom == null) {
        return Painted(edit, tools.copy(cloneFrom = on.spot(stroke.last())))
    }
    val source = tools.cloneFrom.takeIf { tools.retouch == RetouchTool.CLONE }
    val retouch = Retouch(tools.retouch, stroke.map(on::spot), on.length(tools.brushRadius), source)
    return Painted(edit.copy(retouch = edit.retouch + retouch), tools)
}

private fun touches(line: DrawLayer, stroke: List<Spot>) =
    line.spots.any { a -> stroke.any { b -> hypot(a.x - b.x, a.y - b.y) < line.width / 2 + ERASER } }

private const val ERASER = 0.025f

/** From a place on the cropped and turned picture back to the same place on the photo. */
private class OnPhoto(edit: Edit, private val photo: PixelSize) {
    private val output = edit.geometry.outputSize(photo)
    private val back = Matrix().also { edit.geometry.matrix(photo).invert(it) }

    fun spot(spot: Spot): Spot {
        val point = floatArrayOf(spot.x * output.width, spot.y * output.height).also(back::mapPoints)
        return Spot(point[0] / photo.width, point[1] / photo.height)
    }

    fun length(part: Float) = back.mapRadius(part * output.shorter) / photo.shorter
}

/** Where a place on the photo is on the picture now. */
fun onPicture(spot: Spot, edit: Edit, photo: PixelSize): Spot {
    val output = edit.geometry.outputSize(photo)
    val point = floatArrayOf(spot.x * photo.width, spot.y * photo.height).also(edit.geometry.matrix(photo)::mapPoints)
    return Spot(point[0] / output.width, point[1] / output.height)
}
