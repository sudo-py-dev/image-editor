package io.github.sudopydev.imageeditor.editor

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import io.github.sudopydev.imageeditor.ui.EvenRow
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

        selected != null -> LayerPanel(selected, state.tools.layerPart, model)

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
            }
            val choices = listOf(
                Label(R.string.text, R.drawable.ic_title) to { asking = Asking.TEXT },
                Label(R.string.draw, R.drawable.ic_brush) to { model.tools { it.copy(drawing = true) } },
                Label(R.string.stickers, R.drawable.ic_mood) to { asking = Asking.STICKER },
                Label(R.string.shapes, R.drawable.ic_shapes) to { asking = Asking.SHAPE },
                Label(R.string.photo, R.drawable.ic_photo_library) to onPickPhoto
            )
            EvenRow(
                choices.map { (label, choose) ->
                    @Composable { modifier: Modifier -> ToolButton(label.icon, stringResource(label.name), choose, modifier) }
                }
            )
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
    val pens = Pen.entries.map { pen ->
        @Composable { modifier: Modifier ->
            val choose = { model.tools { it.copy(pen = pen, erasing = false) } }
            ToolButton(pen.label.icon, stringResource(pen.label.name), choose, modifier, !tools.erasing && pen == tools.pen)
        }
    }
    val eraser = @Composable { modifier: Modifier ->
        val erase = { model.tools { it.copy(erasing = true) } }
        ToolButton(R.drawable.ic_ink_eraser, stringResource(R.string.eraser), erase, modifier, tools.erasing)
    }
    EvenRow(pens + eraser)
}
