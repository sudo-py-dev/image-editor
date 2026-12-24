package io.github.sudopydev.imageeditor.image

import kotlin.math.abs
import kotlin.math.exp
import kotlin.random.Random

/** For each cell of the hole: the cell to copy from, and the finished color. */
class Filled(val grid: RgbGrid, val from: IntArray)

/**
 * Fills a hole with small pieces from the rest of the picture that fit around it (the PatchMatch idea).
 * It starts on a tiny copy, where the hole is only a few pixels, and gets finer step by step.
 * Returns null when there is nothing to copy from. The same picture always gives the same result.
 */
fun patchFill(picture: RgbGrid, hole: BooleanArray): Filled? {
    val levels = generateSequence(picture to hole) { (grid, mask) ->
        if (minOf(grid.width, grid.height) < 24 || mask.count { it } < 24) null else grid.halved(mask)
    }.toList().reversed()
    val usable = levels.dropWhile { (grid, mask) -> sources(grid, mask).isEmpty() }
    if (usable.isEmpty()) return null

    return usable.foldIndexed(null as Filled?) { index, coarser, (grid, mask) ->
        val start = if (coarser == null) spreadColors(grid, mask) else grid.copy()
        val rounds = if (index == 0) 14 else maxOf(2, 8 - 2 * index)
        PatchLevel(start, mask, Random(SEED + index)).run(coarser, rounds)
    }
}

private const val REACH = 3
private const val SEED = 7

private fun sources(grid: RgbGrid, hole: BooleanArray): IntArray {
    val blocked = BooleanArray(grid.size)
    for (i in hole.indices) if (hole[i]) forNear(i, grid.width, grid.height) { blocked[it] = true }
    return (0 until grid.size).filter { i ->
        val x = i % grid.width
        val y = i / grid.width
        !blocked[i] && x >= REACH && y >= REACH && x < grid.width - REACH && y < grid.height - REACH
    }.toIntArray()
}

private inline fun forNear(at: Int, width: Int, height: Int, action: (Int) -> Unit) {
    val x = at % width
    val y = at / width
    for (ny in maxOf(0, y - REACH)..minOf(height - 1, y + REACH)) {
        for (nx in maxOf(0, x - REACH)..minOf(width - 1, x + REACH)) action(ny * width + nx)
    }
}

/** A first soft guess: the colors around the hole flow into it. */
fun spreadColors(grid: RgbGrid, hole: BooleanArray): RgbGrid {
    val out = grid.copy()
    val known = BooleanArray(grid.size) { !hole[it] }
    val order = mutableListOf<Int>()
    generateSequence(edgeOf(known, grid.width, grid.height)) { edge ->
        edge.forEach { at -> average(out, known, at) }
        edge.forEach { known[it] = true }
        order += edge
        edgeOf(known, grid.width, grid.height)
    }.takeWhile { it.isNotEmpty() }.forEach { _ -> }
    val all = BooleanArray(grid.size) { true }
    repeat(minOf(200, order.size)) { order.forEach { average(out, all, it) } }
    return out
}

private fun edgeOf(known: BooleanArray, width: Int, height: Int): List<Int> =
    known.indices.filter { i -> !known[i] && beside(i, width, height).any { known[it] } }

private fun beside(i: Int, width: Int, height: Int): List<Int> = buildList(4) {
    if (i % width > 0) add(i - 1)
    if (i % width < width - 1) add(i + 1)
    if (i >= width) add(i - width)
    if (i < width * (height - 1)) add(i + width)
}

private fun average(grid: RgbGrid, known: BooleanArray, at: Int) {
    val near = beside(at, grid.width, grid.height).filter { known[it] }
    for (c in 0..2) grid.rgb[at * 3 + c] = near.sumOf { grid.rgb[it * 3 + c].toDouble() }.toFloat() / near.size
}

private class PatchLevel(private val grid: RgbGrid, private val hole: BooleanArray, private val random: Random) {
    private val width = grid.width
    private val height = grid.height
    private val sources = sources(grid, hole)
    private val allowed = BooleanArray(grid.size).also { all -> sources.forEach { all[it] = true } }
    private val targets = BooleanArray(grid.size).also { near ->
        for (i in hole.indices) if (hole[i]) forNear(i, width, height) { near[it] = true }
    }.let { near -> near.indices.filter { near[it] }.toIntArray() }
    private val from = IntArray(grid.size) { -1 }
    private val cost = FloatArray(grid.size)

    fun run(coarser: Filled?, rounds: Int): Filled {
        for (at in targets) from[at] = coarser?.let { bigger(it, at) } ?: sources.random(random)
        if (coarser != null) vote(useCost = false)
        repeat(rounds) {
            for (at in targets) cost[at] = compare(at, from[at], Float.MAX_VALUE)
            repeat(3) { pass -> search(backwards = pass % 2 == 1) }
            vote(useCost = true)
        }
        return Filled(grid, from)
    }

    private fun bigger(coarser: Filled, at: Int): Int? {
        val x = at % width
        val y = at / width
        val source = coarser.from[(y / 2) * coarser.grid.width + x / 2]
        if (source < 0) return null
        val sx = (source % coarser.grid.width) * 2 + x % 2
        val sy = (source / coarser.grid.width) * 2 + y % 2
        return if (sx < width && sy < height) (sy * width + sx).takeIf { allowed[it] } else null
    }

    private fun search(backwards: Boolean) {
        val step = if (backwards) -1 else 1
        for (n in targets.indices) {
            val at = targets[if (backwards) targets.lastIndex - n else n]
            // A neighbor's good place, moved by one, is often good here too.
            val x = at % width
            if (x - step in 0 until width) follow(at, at - step, step)
            if (at - step * width in 0 until grid.size) follow(at, at - step * width, step * width)
            generateSequence(maxOf(width, height)) { it / 2 }.takeWhile { it >= 1 }.forEach { reach ->
                val sx = from[at] % width + random.nextInt(-reach, reach + 1)
                val sy = from[at] / width + random.nextInt(-reach, reach + 1)
                if (sx in 0 until width && sy in 0 until height) attempt(at, sy * width + sx)
            }
        }
    }

    private fun follow(at: Int, neighbor: Int, step: Int) {
        if (from[neighbor] >= 0) attempt(at, from[neighbor] + step)
    }

    private fun attempt(at: Int, source: Int) {
        if (source !in 0 until grid.size || !allowed[source] || source == from[at]) return
        val found = compare(at, source, cost[at])
        if (found < cost[at]) {
            cost[at] = found
            from[at] = source
        }
    }

    private fun compare(at: Int, source: Int, limit: Float): Float {
        val x = at % width
        val y = at / width
        var sum = 0f // why: the hottest loop here, it stops as soon as this is worse than before
        for (dy in -REACH..REACH) {
            if (y + dy !in 0 until height) continue
            for (dx in -REACH..REACH) {
                if (x + dx !in 0 until width) continue
                val a = (at + dy * width + dx) * 3
                val b = (source + dy * width + dx) * 3
                val r = grid.rgb[a] - grid.rgb[b]
                val g = grid.rgb[a + 1] - grid.rgb[b + 1]
                val blue = grid.rgb[a + 2] - grid.rgb[b + 2]
                sum += r * r + g * g + blue * blue
            }
            if (sum > limit) return sum
        }
        return sum
    }

    /** Every piece that covers a pixel has a say in its color, and the best fitting ones count most. */
    private fun vote(useCost: Boolean) {
        val sums = FloatArray(grid.size * 4)
        val typical = if (useCost) targets.map { cost[it] }.sorted()[targets.size * 3 / 4].coerceAtLeast(1f) else 1f
        for (at in targets) {
            val weight = if (useCost) exp(-cost[at] / typical) + 1e-6f else 1f
            val shift = from[at] - at
            forNear(at, width, height) { cell ->
                val source = cell + shift
                if (hole[cell] && source in 0 until grid.size && !hole[source] && abs(source % width - from[at] % width) <= REACH) {
                    for (c in 0..2) sums[cell * 4 + c] += grid.rgb[source * 3 + c] * weight
                    sums[cell * 4 + 3] += weight
                }
            }
        }
        for (i in hole.indices) {
            val weight = sums[i * 4 + 3]
            if (hole[i] && weight > 0) for (c in 0..2) grid.rgb[i * 3 + c] = sums[i * 4 + c] / weight
        }
    }
}
