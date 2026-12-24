package io.github.sudopydev.imageeditor.editor

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.CropShape
import io.github.sudopydev.imageeditor.edit.Geometry
import io.github.sudopydev.imageeditor.edit.shapedAs
import io.github.sudopydev.imageeditor.ui.AppChip
import io.github.sudopydev.imageeditor.ui.ToolButton
import io.github.sudopydev.imageeditor.ui.ToolRow
import io.github.sudopydev.imageeditor.ui.ValueSlider
import java.text.NumberFormat
import kotlin.math.roundToInt

@Composable
fun CropPanel(state: EditorState, model: EditorViewModel) {
    val geometry = state.edit.geometry
    val angle = state.tools.angle
    val (value, range) = when (angle) {
        Angle.STRAIGHTEN -> geometry.straighten.roundToInt() to -45..45
        Angle.ACROSS -> geometry.tiltAcross to -100..100
        Angle.UP -> geometry.tiltUp to -100..100
    }
    val change: (Int) -> Unit = { new ->
        model.geometry(finished = false) {
            when (angle) {
                Angle.STRAIGHTEN -> it.copy(straighten = new.toFloat())
                Angle.ACROSS -> it.copy(tiltAcross = new)
                Angle.UP -> it.copy(tiltUp = new)
            }
        }
    }
    ValueSlider(stringResource(angle.label.name), value, range, change, model::done)
    ToolRow {
        item {
            ToolButton(R.drawable.ic_rotate_90_degrees_ccw, stringResource(R.string.rotate), { model.geometry(true, Geometry::turnedLeft) })
        }
        item { ToolButton(R.drawable.ic_flip, stringResource(R.string.mirror), { model.geometry(true, Geometry::mirror) }) }
        item { ToolButton(R.drawable.ic_flip_down, stringResource(R.string.flip), { model.geometry(true, Geometry::flip) }) }
        items(Angle.entries) { tool ->
            val used = when (tool) {
                Angle.STRAIGHTEN -> geometry.straighten != 0f
                Angle.ACROSS -> geometry.tiltAcross != 0
                Angle.UP -> geometry.tiltUp != 0
            }
            val label = tool.label
            ToolButton(label.icon, stringResource(label.name), {
                model.tools { it.copy(angle = tool) }
            }, selected = tool == angle, changed = used)
        }
        item {
            val reset = {
                model.tools { it.copy(shape = CropShape.FREE) }
                model.geometry(true) { Geometry() }
            }
            ToolButton(R.drawable.ic_restart_alt, stringResource(R.string.reset), reset, enabled = geometry != Geometry())
        }
    }
    ToolRow(state.tools.shape.ordinal) {
        items(CropShape.entries) { shape ->
            AppChip(shapeName(shape), shape == state.tools.shape, {
                model.tools { it.copy(shape = shape) }
                state.photo?.let { photo ->
                    model.geometry(true) { it.copy(crop = it.crop.shapedAs(shape.ratioIn(it.turnedSize(photo)))) }
                }
            })
        }
    }
}

@Composable
private fun shapeName(shape: CropShape): String {
    shape.label?.let { return stringResource(it) }
    val numbers = NumberFormat.getIntegerInstance()
    return stringResource(R.string.shape_numbers, numbers.format(shape.across), numbers.format(shape.down))
}
