package io.github.sudopydev.imageeditor.collage

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.core.graphics.withClip
import io.github.sudopydev.imageeditor.edit.Fill
import io.github.sudopydev.imageeditor.edit.WHITE
import io.github.sudopydev.imageeditor.image.fillWith
import io.github.sudopydev.imageeditor.ui.OPAQUE

const val FEWEST_PHOTOS = 2
const val MOST_PHOTOS = 9

/** A photo, its name in the [CollageDraft], and which part of it is seen: 0.5 is the middle. */
data class CollagePhoto(val picture: Bitmap, val file: String = "", val focusX: Float = 0.5f, val focusY: Float = 0.5f)

enum class CollageShape(val across: Int, val down: Int) {
    SQUARE(
        1,
        1
    ),
    PORTRAIT(4, 5),
    TALL(3, 4),
    STORY(9, 16),
    WIDE(4, 3),
    CINEMA(16, 9)
}

data class Collage(
    val photos: List<CollagePhoto> = emptyList(),
    val layout: Int = 0,
    val shape: CollageShape = CollageShape.SQUARE,
    val gap: Int = 20,
    val corner: Int = 10,
    val color: Fill = WHITE
) {
    val cells: List<RectF> get() = layoutsFor(photos.size).let { it[layout.coerceIn(0, it.lastIndex)] }

    fun swapped(a: Int, b: Int): Collage {
        val changed = photos.toMutableList()
        changed[a] = photos[b]
        changed[b] = photos[a]
        return copy(photos = changed)
    }
}

/** How many photos are in each row. Each one is also used turned, with columns instead of rows. */
private val ROWS = mapOf(
    2 to listOf(listOf(2)),
    3 to listOf(listOf(1, 2), listOf(2, 1), listOf(3)),
    4 to listOf(listOf(2, 2), listOf(1, 3), listOf(3, 1), listOf(1, 2, 1)),
    5 to listOf(listOf(2, 3), listOf(3, 2), listOf(1, 2, 2), listOf(1, 4)),
    6 to listOf(listOf(3, 3), listOf(1, 2, 3), listOf(2, 1, 3), listOf(1, 3, 2)),
    7 to listOf(listOf(2, 3, 2), listOf(1, 3, 3), listOf(3, 1, 3), listOf(3, 4)),
    8 to listOf(listOf(3, 2, 3), listOf(2, 3, 3), listOf(4, 4), listOf(1, 3, 4)),
    9 to listOf(listOf(3, 3, 3), listOf(2, 3, 4), listOf(1, 4, 4), listOf(4, 1, 4))
)

/** The places for this many photos, from 0 to 1. */
fun layoutsFor(count: Int): List<List<RectF>> = ROWS.getValue(count.coerceIn(FEWEST_PHOTOS, MOST_PHOTOS)).flatMap { rows ->
    val places = rows.flatMapIndexed { row, across ->
        List(across) { n ->
            RectF(n.toFloat() / across, row.toFloat() / rows.size, (n + 1f) / across, (row + 1f) / rows.size)
        }
    }
    listOf(places, places.map { RectF(it.top, it.left, it.bottom, it.right) })
}.distinctBy { it.toSet() }

/** The same drawing for the screen and for the finished picture. */
fun drawCollage(canvas: Canvas, collage: Collage, width: Float, height: Float) {
    canvas.drawPaint(Paint().apply { fillWith(collage.color, RectF(0f, 0f, width, height)) })
    val gap = collage.gap / 100f * minOf(width, height) * 0.08f
    val round = collage.corner / 100f * minOf(width, height) * 0.16f
    collage.photos.zip(collage.cells).forEach { (photo, cell) ->
        val box = placeOf(cell, gap, width, height)
        canvas.withClip(Path().apply { addRoundRect(box, round, round, Path.Direction.CW) }) {
            drawBitmap(photo.picture, filling(photo, box), Paint(Paint.FILTER_BITMAP_FLAG))
        }
    }
}

/** The color at one place of the finished picture. */
fun Collage.colorAt(x: Float, y: Float, width: Float, height: Float): Int {
    val dot = createBitmap(1, 1)
    val canvas = Canvas(dot).apply { translate(-x.coerceIn(0f, width - 1), -y.coerceIn(0f, height - 1)) }
    drawCollage(canvas, this, width, height)
    return dot[0, 0] or OPAQUE
}

fun placeOf(cell: RectF, gap: Float, width: Float, height: Float): RectF {
    val w = width - gap
    val h = height - gap
    return RectF(cell.left * w + gap, cell.top * h + gap, cell.right * w, cell.bottom * h)
}

private fun filling(photo: CollagePhoto, box: RectF): Matrix {
    val zoom = zoomOf(photo, box)
    return Matrix().apply {
        postScale(zoom, zoom)
        postTranslate(
            box.left - (photo.picture.width * zoom - box.width()) * photo.focusX,
            box.top - (photo.picture.height * zoom - box.height()) * photo.focusY
        )
    }
}

private fun zoomOf(photo: CollagePhoto, box: RectF) = maxOf(box.width() / photo.picture.width, box.height() / photo.picture.height)

/** The finger moved the photo inside its place. */
fun CollagePhoto.dragged(dx: Float, dy: Float, box: RectF): CollagePhoto {
    val zoom = zoomOf(this, box)
    val roomX = picture.width * zoom - box.width()
    val roomY = picture.height * zoom - box.height()
    return copy(
        focusX = if (roomX > 1) (focusX - dx / roomX).coerceIn(0f, 1f) else focusX,
        focusY = if (roomY > 1) (focusY - dy / roomY).coerceIn(0f, 1f) else focusY
    )
}
