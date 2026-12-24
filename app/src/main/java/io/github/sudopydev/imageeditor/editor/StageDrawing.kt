package io.github.sudopydev.imageeditor.editor

import android.graphics.Bitmap
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.sudopydev.imageeditor.edit.CropBox
import io.github.sudopydev.imageeditor.edit.DrawLayer
import io.github.sudopydev.imageeditor.edit.Edit
import io.github.sudopydev.imageeditor.edit.Pen
import io.github.sudopydev.imageeditor.edit.PlacedLayer
import io.github.sudopydev.imageeditor.edit.Solid
import io.github.sudopydev.imageeditor.edit.Spot
import io.github.sudopydev.imageeditor.image.LayerPainter
import io.github.sudopydev.imageeditor.image.drawFrame
import io.github.sudopydev.imageeditor.ui.theme.Fade
import io.github.sudopydev.imageeditor.ui.theme.Space
import io.github.sudopydev.imageeditor.ui.theme.Stroke
import kotlin.math.roundToInt

fun DrawScope.photo(picture: Bitmap, box: Rect) {
    if (picture.hasAlpha()) checkerboard(box)
    drawImage(
        picture.asImageBitmap(),
        dstOffset = IntOffset(box.left.roundToInt(), box.top.roundToInt()),
        dstSize = IntSize(box.width.roundToInt(), box.height.roundToInt()),
        filterQuality = FilterQuality.Medium
    )
}

/** Grey squares say "nothing is here". */
private fun DrawScope.checkerboard(box: Rect) = clipRect(box.left, box.top, box.right, box.bottom) {
    drawRect(Color.White, box.topLeft, box.size)
    val side = Space.m.toPx()
    val rows = (box.height / side).toInt()
    val columns = (box.width / side).toInt()
    for (row in 0..rows) {
        for (column in (row % 2)..columns step 2) {
            drawRect(Color.LightGray, box.topLeft + Offset(column * side, row * side), Size(side, side))
        }
    }
}

fun DrawScope.layersAndFrame(edit: Edit, painter: LayerPainter, box: Rect) = clipRect(box.left, box.top, box.right, box.bottom) {
    translate(box.left, box.top) {
        drawIntoCanvas {
            painter.draw(it.nativeCanvas, edit.layers, box.width, box.height)
            drawFrame(it.nativeCanvas, edit.frame, box.width, box.height)
        }
    }
}

fun DrawScope.selection(layer: PlacedLayer, painter: LayerPainter, box: Rect, color: Color) {
    val center = Offset(box.left + layer.place.x * box.width, box.top + layer.place.y * box.height)
    val size = painter.box(layer, box.minDimension)
    val gap = Space.xs.toPx()
    rotate(layer.place.angle, center) {
        val topLeft = center + Offset(size.left - gap, size.top - gap)
        val outer = Size(size.width() + 2 * gap, size.height() + 2 * gap)
        val style = androidx.compose.ui.graphics.drawscope.Stroke(Stroke.normal.toPx())
        drawRoundRect(color, topLeft, outer, CornerRadius(gap), style)
    }
}

/** The line that the finger paints now. A pen already draws it as it will be. */
fun DrawScope.paintedLine(spots: List<Spot>, tools: Tools, mark: Color, painter: LayerPainter, box: Rect) {
    if (spots.isEmpty()) return
    val pen = tools.drawing && !tools.erasing && tools.tab == Tab.ADD
    val line = if (pen) {
        DrawLayer(0, tools.pen, tools.penColor, tools.penLine, spots)
    } else {
        DrawLayer(0, Pen.PEN, Solid(mark.toArgb()), tools.brushRadius * 2, spots)
    }
    clipRect(box.left, box.top, box.right, box.bottom) {
        translate(box.left, box.top) { drawIntoCanvas { painter.drawLine(it.nativeCanvas, line, box.width, box.height) } }
    }
}

/** Shows where the clone tool copies from. */
fun DrawScope.cross(spot: Spot, box: Rect) {
    val at = Offset(box.left + spot.x * box.width, box.top + spot.y * box.height)
    val arm = Space.m.toPx()
    listOf(Color.Black to Stroke.thick, Color.White to Stroke.normal).forEach { (color, width) ->
        drawLine(color, at - Offset(arm, 0f), at + Offset(arm, 0f), width.toPx(), StrokeCap.Round)
        drawLine(color, at - Offset(0f, arm), at + Offset(0f, arm), width.toPx(), StrokeCap.Round)
    }
}

fun DrawScope.cropOverlay(crop: CropBox, box: Rect, shade: Color) {
    val left = box.left + crop.left * box.width
    val top = box.top + crop.top * box.height
    val size = Size(crop.width * box.width, crop.height * box.height)
    val right = left + size.width
    val bottom = top + size.height
    drawRect(shade, box.topLeft, Size(box.width, top - box.top))
    drawRect(shade, Offset(box.left, bottom), Size(box.width, box.bottom - bottom))
    drawRect(shade, Offset(box.left, top), Size(left - box.left, size.height))
    drawRect(shade, Offset(right, top), Size(box.right - right, size.height))

    val thin = Stroke.thin.toPx()
    val grid = Color.White.copy(alpha = Fade.GRID)
    for (n in 1..2) {
        drawLine(grid, Offset(left + size.width * n / 3, top), Offset(left + size.width * n / 3, bottom), thin)
        drawLine(grid, Offset(left, top + size.height * n / 3), Offset(right, top + size.height * n / 3), thin)
    }
    drawRect(Color.White, Offset(left, top), size, style = androidx.compose.ui.graphics.drawscope.Stroke(thin))
    val arm = minOf(Space.xl.toPx(), size.width / 3, size.height / 3)
    val thick = Stroke.thick.toPx()
    for ((x, inX) in listOf(left to arm, right to -arm)) {
        for ((y, inY) in listOf(top to arm, bottom to -arm)) {
            drawLine(Color.White, Offset(x, y), Offset(x + inX, y), thick, StrokeCap.Round)
            drawLine(Color.White, Offset(x, y), Offset(x, y + inY), thick, StrokeCap.Round)
        }
    }
}
