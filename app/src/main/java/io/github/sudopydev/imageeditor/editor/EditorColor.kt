package io.github.sudopydev.imageeditor.editor

import androidx.compose.runtime.Composable
import io.github.sudopydev.imageeditor.edit.Background
import io.github.sudopydev.imageeditor.edit.Fill
import io.github.sudopydev.imageeditor.edit.FrameStyle
import io.github.sudopydev.imageeditor.edit.ShapeLayer
import io.github.sudopydev.imageeditor.edit.TextLayer
import io.github.sudopydev.imageeditor.ui.ColorRow
import io.github.sudopydev.imageeditor.ui.Mixer

/** The color that the open tool works with, or null when it has none. */
val EditorState.fill: Fill?
    get() = when (tools.tab) {
        Tab.CUTOUT -> edit.cutout.color.takeIf { edit.cutout.background == Background.COLOR && tools.maskBrush == null }

        Tab.FRAME -> edit.frame.color.takeIf { edit.frame.style != FrameStyle.NONE }

        Tab.ADD -> if (tools.drawing) {
            tools.penColor.takeIf { !tools.erasing }
        } else {
            when (val layer = edit.layer(tools.selected)) {
                is TextLayer -> layer.color
                is ShapeLayer -> layer.color
                else -> null
            }
        }

        else -> null
    }

/** Seen at once. [EditorViewModel.done] makes it a step. */
fun EditorViewModel.fillWith(fill: Fill) {
    val now = state.value
    val layer = now.edit.layer(now.tools.selected)
    when {
        now.tools.tab == Tab.CUTOUT -> live { it.copy(cutout = it.cutout.copy(color = fill)) }
        now.tools.tab == Tab.FRAME -> live { it.copy(frame = it.frame.copy(color = fill)) }
        now.tools.drawing -> tools { it.copy(penColor = fill) }
        layer is TextLayer -> live { it.withLayer(layer.copy(color = fill)) }
        layer is ShapeLayer -> live { it.withLayer(layer.copy(color = fill)) }
    }
}

/** A finger on the photo gives its color to what the mixer works with. */
fun EditorViewModel.pick(color: Int) {
    val now = state.value
    val fill = now.fill ?: return
    now.tools.mixer?.let { fillWith(it.changed(fill, color)) }
}

@Composable
fun EditorColors(state: EditorState, model: EditorViewModel) {
    ColorRow(state.fill ?: return, { model.tools { it.copy(mixer = Mixer()) } }) {
        model.fillWith(it)
        model.done()
    }
}
