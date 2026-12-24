package io.github.sudopydev.imageeditor.image

import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.RectF
import io.github.sudopydev.imageeditor.edit.Retouch
import io.github.sudopydev.imageeditor.edit.RetouchTool
import io.github.sudopydev.imageeditor.edit.Spot
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A plan for one retouch, worked out once on the small preview. For each cell of a small grid over [area]
 * (a part of the photo, from 0 to 1): how much to change, where to copy from, and which color to add.
 * The same plan then paints the full photo, so the saved picture looks like the preview.
 */
class Patch(
    val area: RectF,
    val width: Int,
    val height: Int,
    val amount: FloatArray,
    val fromX: FloatArray,
    val fromY: FloatArray,
    val add: RgbGrid
)

fun planPatch(photo: Bitmap, retouch: Retouch): Patch? {
    val radius = retouch.radius * minOf(photo.width, photo.height)
    val spots = retouch.spots.map { Spot(it.x * photo.width, it.y * photo.height) }
    val margin = when (retouch.tool) {
        RetouchTool.HEAL -> radius * 6
        RetouchTool.REMOVE -> maxOf(radius * 5, minOf(photo.width, photo.height) * 0.12f)
        else -> radius * 1.5f
    }
    val area = areaAround(spots, margin, photo) ?: return null
    val grid = RgbGrid.of(photo, area, longest = GRID)
    val far = distances(spots, area, grid.width, grid.height)
    val cells = radius * grid.width / area.width()
    return when (retouch.tool) {
        RetouchTool.CLONE -> {
            val start = retouch.source ?: return null
            val dx = start.x - retouch.spots.first().x
            val dy = start.y - retouch.spots.first().y
            val amount = FloatArray(grid.size) { 1 - smooth(cells * 0.7f, cells, far[it]) }
            patch(area, photo, grid, amount, { dx }, { dy }, RgbGrid(grid.width, grid.height))
        }

        RetouchTool.HEAL -> heal(area, photo, grid, far, cells)

        else -> remove(area, photo, grid, far, cells)
    }
}

private const val GRID = 256

private fun areaAround(spots: List<Spot>, margin: Float, photo: Bitmap): Rect? = Rect(
    (spots.minOf { it.x } - margin).toInt().coerceAtLeast(0),
    (spots.minOf { it.y } - margin).toInt().coerceAtLeast(0),
    ceil(spots.maxOf { it.x } + margin).toInt().coerceAtMost(photo.width),
    ceil(spots.maxOf { it.y } + margin).toInt().coerceAtMost(photo.height)
).takeIf { it.width() > 0 && it.height() > 0 }

private fun patch(
    area: Rect,
    photo: Bitmap,
    grid: RgbGrid,
    amount: FloatArray,
    dx: (Int) -> Float,
    dy: (Int) -> Float,
    add: RgbGrid
): Patch {
    val w = photo.width.toFloat()
    val h = photo.height.toFloat()
    val part = RectF(area.left / w, area.top / h, area.right / w, area.bottom / h)
    return Patch(part, grid.width, grid.height, amount, FloatArray(grid.size, dx), FloatArray(grid.size, dy), add)
}

/** Copies the best looking place close by, and matches its color to the edge of the spot. */
private fun heal(area: Rect, photo: Bitmap, grid: RgbGrid, far: FloatArray, cells: Float): Patch? {
    val hole = BooleanArray(grid.size) { far[it] <= cells }
    val ring = far.indices.filter { far[it] > cells && far[it] <= cells + maxOf(2f, cells * 0.4f) }
    val inside = hole.indices.filter { hole[it] } + ring
    val best = (0 until 72).mapNotNull { n ->
        val reach = cells * (2.4f + (n / 24) * 0.9f)
        val angle = n % 24 * PI.toFloat() / 12
        val dx = (cos(angle) * reach).roundToInt()
        val dy = (sin(angle) * reach).roundToInt()
        val fits = inside.all { at ->
            val x = at % grid.width + dx
            val y = at / grid.width + dy
            x in 0 until grid.width && y in 0 until grid.height && !hole[y * grid.width + x]
        }
        if (fits) (dx to dy) to ring.sumOf { difference(grid, it, it + dy * grid.width + dx) } else null
    }.minByOrNull { it.second }?.first ?: return remove(area, photo, grid, far, cells)

    val (dx, dy) = best
    val shift = dy * grid.width + dx
    val change = RgbGrid(grid.width, grid.height)
    for (at in ring) for (c in 0..2) change.rgb[at * 3 + c] = grid.rgb[at * 3 + c] - grid.rgb[(at + shift) * 3 + c]
    val amount = FloatArray(grid.size) { 1 - smooth(cells, cells + maxOf(1.5f, cells * 0.25f), far[it]) }
    val x = dx.toFloat() / grid.width * area.width() / photo.width
    val y = dy.toFloat() / grid.height * area.height() / photo.height
    return patch(area, photo, grid, amount, { x }, { y }, spreadColors(change, hole))
}

private fun difference(grid: RgbGrid, a: Int, b: Int): Double {
    val r = grid.rgb[a * 3] - grid.rgb[b * 3]
    val g = grid.rgb[a * 3 + 1] - grid.rgb[b * 3 + 1]
    val blue = grid.rgb[a * 3 + 2] - grid.rgb[b * 3 + 2]
    return (r * r + g * g + blue * blue).toDouble()
}

private fun remove(area: Rect, photo: Bitmap, grid: RgbGrid, far: FloatArray, cells: Float): Patch? {
    val hole = BooleanArray(grid.size) { far[it] <= cells + 1 }
    val filled = patchFill(grid, hole) ?: return null
    val add = RgbGrid(grid.width, grid.height)
    for (at in hole.indices) {
        val from = filled.from[at]
        if (from >= 0) for (c in 0..2) add.rgb[at * 3 + c] = filled.grid.rgb[at * 3 + c] - grid.rgb[from * 3 + c]
    }
    val amount = FloatArray(grid.size) { if (filled.from[it] < 0) 0f else 1 - smooth(cells + 0.5f, cells + 2f, far[it]) }
    return patch(
        area,
        photo,
        grid,
        amount,
        {
            if (filled.from[it] <
                0
            ) {
                0f
            } else {
                (filled.from[it] % grid.width - it % grid.width).toFloat() / grid.width * area.width() / photo.width
            }
        },
        {
            if (filled.from[it] <
                0
            ) {
                0f
            } else {
                (filled.from[it] / grid.width - it / grid.width).toFloat() / grid.height * area.height() / photo.height
            }
        },
        add
    )
}
