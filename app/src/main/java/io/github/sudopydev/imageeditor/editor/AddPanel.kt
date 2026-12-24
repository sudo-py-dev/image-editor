package io.github.sudopydev.imageeditor.editor

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.Pen
import io.github.sudopydev.imageeditor.edit.PlacedLayer
import io.github.sudopydev.imageeditor.edit.ShapeKind
import io.github.sudopydev.imageeditor.edit.ShapeLayer
import io.github.sudopydev.imageeditor.edit.StickerLayer
import io.github.sudopydev.imageeditor.edit.TextLayer
import io.github.sudopydev.imageeditor.ui.AppChip
import io.github.sudopydev.imageeditor.ui.ColorRow
import io.github.sudopydev.imageeditor.ui.ToolButton
import io.github.sudopydev.imageeditor.ui.ToolRow
import io.github.sudopydev.imageeditor.ui.ValueSlider

private enum class Asking { TEXT, STICKER, SHAPE }

@Composable
fun AddPanel(state: EditorState, model: EditorViewModel, onPickPhoto: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf<Asking?>(null) } // why: Compose state
    val selected = state.edit.layer(state.tools.selected) as? PlacedLayer
    when {
        state.tools.drawing -> DrawPanel(state.tools, model)

        selected != null -> LayerPanel(selected, model)

        else -> {
            if (asking == Asking.SHAPE) {
                ToolRow {
                    items(ShapeKind.entries) { kind ->
                        AppChip(stringResource(kind.label), selected = false, {
                            asking = null
                            model.addLayer { ShapeLayer(it, kind) }
                        })
                    }
                }
            } else {
                Hint(R.string.hint_add)
            }
            ToolRow {
                item { ToolButton(R.drawable.ic_title, stringResource(R.string.text), { asking = Asking.TEXT }) }
                item { ToolButton(R.drawable.ic_brush, stringResource(R.string.draw), { model.tools { it.copy(drawing = true) } }) }
                item { ToolButton(R.drawable.ic_mood, stringResource(R.string.stickers), { asking = Asking.STICKER }) }
                item { ToolButton(R.drawable.ic_shapes, stringResource(R.string.shapes), { asking = Asking.SHAPE }) }
                item { ToolButton(R.drawable.ic_photo_library, stringResource(R.string.photo), onPickPhoto) }
            }
        }
    }
    when (asking) {
        Asking.TEXT -> TextSheet("") { text ->
            asking = null
            if (text.isNotEmpty()) model.addLayer { TextLayer(it, text) }
        }

        Asking.STICKER -> StickerSheet({ asking = null }) { emoji ->
            asking = null
            model.addLayer { StickerLayer(it, emoji) }
        }

        Asking.SHAPE, null -> Unit
    }
}

@Composable
private fun DrawPanel(tools: Tools, model: EditorViewModel) {
    if (tools.erasing) {
        Hint(R.string.hint_eraser)
    } else {
        ValueSlider(stringResource(R.string.size), tools.penWidth, 1..100, { size -> model.tools { it.copy(penWidth = size) } }, {})
        ColorRow(tools.penColor) { color -> model.tools { it.copy(penColor = color) } }
    }
    ToolRow {
        item {
            ToolButton(R.drawable.ic_check, stringResource(R.string.done), { model.tools { it.copy(drawing = false, erasing = false) } })
        }
        items(Pen.entries) { pen ->
            val label = pen.label
            val choose = { model.tools { it.copy(pen = pen, erasing = false) } }
            ToolButton(label.icon, stringResource(label.name), choose, selected = !tools.erasing && pen == tools.pen)
        }
        item {
            val erase = { model.tools { it.copy(erasing = true) } }
            ToolButton(R.drawable.ic_ink_eraser, stringResource(R.string.eraser), erase, selected = tools.erasing)
        }
    }
}
