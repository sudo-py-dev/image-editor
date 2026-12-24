package io.github.sudopydev.imageeditor.editor

import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.CropShape
import io.github.sudopydev.imageeditor.edit.Geometry
import io.github.sudopydev.imageeditor.edit.shapedAs
import io.github.sudopydev.imageeditor.ui.AppChip
import io.github.sudopydev.imageeditor.ui.EvenRow
import io.github.sudopydev.imageeditor.ui.ToolButton
import io.github.sudopydev.imageeditor.ui.ToolRow
import io.github.sudopydev.imageeditor.ui.ValueSlider
import java.text.NumberFormat
import kotlin.math.roundToInt

@Composable
fun CropPanel(state: EditorState, model: EditorViewModel) {
    val geometry = state.edit.geometry
    val angle = state.tools.angle
    var more by rememberSaveable { mutableStateOf(false) } // why: Compose state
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
    val turns = listOf<Pair<Label, (Geometry) -> Geometry>>(
        Label(R.string.rotate, R.drawable.ic_rotate_90_degrees_ccw) to Geometry::turnedLeft,
        Label(R.string.mirror, R.drawable.ic_flip) to Geometry::mirror,
        Label(R.string.flip, R.drawable.ic_flip_down) to Geometry::flip
    ).map { (label, turn) ->
        @Composable { modifier: Modifier -> ToolButton(label.icon, stringResource(label.name), { model.geometry(true, turn) }, modifier) }
    }
    val straighten = @Composable { modifier: Modifier -> AngleButton(Angle.STRAIGHTEN, state, model, modifier) }
    val others = @Composable { modifier: Modifier ->
        val changed = geometry.tiltAcross != 0 || geometry.tiltUp != 0
        ToolButton(R.drawable.ic_more, stringResource(R.string.more), { more = true }, modifier, angle != Angle.STRAIGHTEN, changed)
    }
    EvenRow(turns + straighten + others)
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
    if (more) MoreAngles(state, model) { more = false }
}

@Composable
private fun MoreAngles(state: EditorState, model: EditorViewModel, onClose: () -> Unit) = ToolSheet(R.string.crop, onClose) {
    items(Angle.entries - Angle.STRAIGHTEN) { AngleButton(it, state, model, onChosen = onClose) }
    item {
        val reset = {
            model.tools { it.copy(shape = CropShape.FREE) }
            model.geometry(true) { Geometry() }
            onClose()
        }
        ToolButton(R.drawable.ic_restart_alt, stringResource(R.string.reset), reset, enabled = state.edit.geometry != Geometry())
    }
}

@Composable
private fun AngleButton(
    angle: Angle,
    state: EditorState,
    model: EditorViewModel,
    modifier: Modifier = Modifier,
    onChosen: () -> Unit = {}
) {
    val geometry = state.edit.geometry
    val used = when (angle) {
        Angle.STRAIGHTEN -> geometry.straighten != 0f
        Angle.ACROSS -> geometry.tiltAcross != 0
        Angle.UP -> geometry.tiltUp != 0
    }
    val choose = {
        model.tools { it.copy(angle = angle) }
        onChosen()
    }
    ToolButton(angle.label.icon, stringResource(angle.label.name), choose, modifier, angle == state.tools.angle, used)
}

@Composable
private fun shapeName(shape: CropShape): String {
    shape.label?.let { return stringResource(it) }
    val numbers = NumberFormat.getIntegerInstance()
    return stringResource(R.string.shape_numbers, numbers.format(shape.across), numbers.format(shape.down))
}
