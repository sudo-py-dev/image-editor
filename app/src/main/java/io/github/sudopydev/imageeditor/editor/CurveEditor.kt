package io.github.sudopydev.imageeditor.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.Channel
import io.github.sudopydev.imageeditor.edit.ColorRange
import io.github.sudopydev.imageeditor.edit.CurvePoint
import io.github.sudopydev.imageeditor.image.curveTable
import io.github.sudopydev.imageeditor.ui.ControlShape
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space
import io.github.sudopydev.imageeditor.ui.theme.Stroke as Lines
import kotlin.math.abs

private val STRAIGHT = listOf(CurvePoint(0f, 0f), CurvePoint(1f, 1f))
private const val NEAR = 0.07f

/** Takes the point under the finger, or makes a new one there. Returns the points and which one is held. */
fun List<CurvePoint>.held(at: CurvePoint): Pair<List<CurvePoint>, Int> {
    val points = ifEmpty { STRAIGHT }
    val near = points.indices.minBy { abs(points[it].x - at.x) }
    if (abs(points[near].x - at.x) < NEAR) return points to near
    val all = (points + at).sortedBy { it.x }
    return all to all.indexOf(at)
}

/** The first and the last point only move up and down, and no point passes its neighbor. */
fun List<CurvePoint>.moved(held: Int, to: CurvePoint): List<CurvePoint> {
    val x = when (held) {
        0 -> first().x
        lastIndex -> last().x
        else -> to.x.coerceIn(this[held - 1].x + 0.02f, maxOf(this[held - 1].x + 0.02f, this[held + 1].x - 0.02f))
    }
    return mapIndexed { i, point -> if (i == held) CurvePoint(x, to.y.coerceIn(0f, 1f)) else point }
}

@Composable
fun CurveEditor(points: List<CurvePoint>, channel: Channel, onChange: (List<CurvePoint>) -> Unit, onDone: () -> Unit) {
    val now by rememberUpdatedState(points)
    val change by rememberUpdatedState(onChange)
    val colors = MaterialTheme.colorScheme
    val name = stringResource(R.string.curve_editor)
    val line = when (channel) {
        Channel.ALL -> colors.onSurface
        Channel.RED -> Color.hsv(ColorRange.RED.hue, 0.7f, 0.9f)
        Channel.GREEN -> Color.hsv(ColorRange.GREEN.hue, 0.7f, 0.75f)
        Channel.BLUE -> Color.hsv(ColorRange.BLUE.hue, 0.7f, 0.95f)
    }
    Canvas(
        Modifier.fillMaxWidth().height(Size.curve).padding(horizontal = Space.xl)
            .background(colors.surfaceContainerHigh, ControlShape).padding(Space.s)
            .semantics { contentDescription = name }
            .pointerInput(channel) {
                fun place(at: Offset) = CurvePoint((at.x / size.width).coerceIn(0f, 1f), (1 - at.y / size.height).coerceIn(0f, 1f))
                awaitEachGesture {
                    val down = awaitFirstDown().also { it.consume() }
                    val (start, held) = now.held(place(down.position))
                    change(start.moved(held, place(down.position)))
                    drag(down.id) {
                        it.consume()
                        change(now.moved(held, place(it.position)))
                    }
                    onDone()
                }
            }
    ) {
        for (n in 1..3) {
            val x = size.width * n / 4
            val y = size.height * n / 4
            drawLine(colors.outlineVariant, Offset(x, 0f), Offset(x, size.height))
            drawLine(colors.outlineVariant, Offset(0f, y), Offset(size.width, y))
        }
        val shown = points.ifEmpty { STRAIGHT }
        val path = Path()
        curveTable(shown).forEachIndexed { i, value ->
            val x = i / 255f * size.width
            val y = (1 - value) * size.height
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, line, style = Stroke(Lines.normal.toPx()))
        shown.forEach { drawCircle(line, Space.s.toPx() * 0.75f, Offset(it.x * size.width, (1 - it.y) * size.height)) }
    }
}
