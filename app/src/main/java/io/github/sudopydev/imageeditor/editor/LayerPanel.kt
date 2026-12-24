package io.github.sudopydev.imageeditor.editor

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.PhotoLayer
import io.github.sudopydev.imageeditor.edit.Place
import io.github.sudopydev.imageeditor.edit.PlacedLayer
import io.github.sudopydev.imageeditor.edit.ShapeLayer
import io.github.sudopydev.imageeditor.edit.StickerLayer
import io.github.sudopydev.imageeditor.edit.TextFont
import io.github.sudopydev.imageeditor.edit.TextLayer
import io.github.sudopydev.imageeditor.edit.TextLook
import io.github.sudopydev.imageeditor.ui.AppChip
import io.github.sudopydev.imageeditor.ui.ColorRow
import io.github.sudopydev.imageeditor.ui.NamedSlider
import io.github.sudopydev.imageeditor.ui.ToolButton
import io.github.sudopydev.imageeditor.ui.ToolRow
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/** Everything fingers do on the photo can also be done here, for people who use TalkBack or a keyboard. */
@Composable
fun LayerPanel(layer: PlacedLayer, model: EditorViewModel) {
    var editing by rememberSaveable { mutableStateOf(false) } // why: Compose state
    val change = { new: PlacedLayer -> model.step { it.withLayer(new) } }
    when (layer) {
        is TextLayer -> TextLooks(layer, change)

        is ShapeLayer -> ColorRow(layer.color) { change(layer.copy(color = it)) }

        is PhotoLayer -> NamedSlider(
            stringResource(R.string.opacity),
            layer.opacity,
            5..100,
            { value -> model.live { it.withLayer(layer.copy(opacity = value)) } },
            model::done
        )

        is StickerLayer -> Unit
    }
    val place = { new: Place -> model.live { it.withLayer(layer.at(new)) } }
    NamedSlider(stringResource(R.string.size), sliderOf(layer.place.size), 0..100, {
        place(layer.place.copy(size = sizeOf(it)))
    }, model::done)
    NamedSlider(stringResource(R.string.angle), layer.place.angle.roundToInt(), -180..180, {
        place(layer.place.copy(angle = it.toFloat()))
    }, model::done)
    ToolRow {
        item { ToolButton(R.drawable.ic_check, stringResource(R.string.done), { model.tools { it.copy(selected = null) } }) }
        item {
            ToolButton(R.drawable.ic_delete, stringResource(R.string.delete), { model.step { it.copy(layers = it.layers - layer) } })
        }
        if (layer is TextLayer) {
            item { ToolButton(R.drawable.ic_edit, stringResource(R.string.edit_text), { editing = true }) }
        }
        if (layer is ShapeLayer) {
            item {
                val fill = { change(layer.copy(filled = !layer.filled)) }
                ToolButton(R.drawable.ic_format_color_fill, stringResource(R.string.fill), fill, selected = layer.filled)
            }
        }
        item {
            val copy = { model.addLayer { layer.withId(it).at(layer.place.moved(0.06f, 0.06f)) } }
            ToolButton(R.drawable.ic_content_copy, stringResource(R.string.duplicate), copy)
        }
        item {
            val toFront = { model.step { it.copy(layers = it.layers - layer + layer) } }
            ToolButton(R.drawable.ic_flip_to_front, stringResource(R.string.to_front), toFront)
        }
        moves(layer, change)
    }
    if (editing && layer is TextLayer) {
        TextSheet(layer.text) {
            editing = false
            if (it.isNotEmpty() && it != layer.text) change(layer.copy(text = it))
        }
    }
}

private fun LazyListScope.moves(layer: PlacedLayer, change: (PlacedLayer) -> Unit) {
    val steps = listOf(
        Triple(R.string.move_up, R.drawable.ic_arrow_upward, 0f to -STEP),
        Triple(R.string.move_down, R.drawable.ic_arrow_downward, 0f to STEP),
        Triple(R.string.move_left, R.drawable.ic_arrow_left, -STEP to 0f),
        Triple(R.string.move_right, R.drawable.ic_arrow_right, STEP to 0f)
    )
    items(steps) { (name, icon, by) ->
        ToolButton(icon, stringResource(name), { change(layer.at(layer.place.moved(by.first, by.second))) })
    }
}

private const val STEP = 0.02f

/** Each step makes it bigger by the same part, so small and big things are both easy to set. 50 is a fifth of the picture. */
private fun sizeOf(slider: Int) = SMALLEST * (BIGGEST / SMALLEST).pow(slider / 100f)

private fun sliderOf(size: Float) = (100 * ln(size / SMALLEST) / ln(BIGGEST / SMALLEST)).roundToInt().coerceIn(0, 100)

private const val SMALLEST = 0.02f
private const val BIGGEST = 2f

@Composable
private fun TextLooks(layer: TextLayer, change: (PlacedLayer) -> Unit) {
    ColorRow(layer.color) { change(layer.copy(color = it)) }
    ToolRow {
        items(TextLook.entries) { look -> AppChip(stringResource(look.label), look == layer.look, { change(layer.copy(look = look)) }) }
        item { AppChip(stringResource(R.string.bold), layer.bold, { change(layer.copy(bold = !layer.bold)) }) }
        item { AppChip(stringResource(R.string.italic), layer.italic, { change(layer.copy(italic = !layer.italic)) }) }
    }
    ToolRow {
        items(TextFont.entries) { font -> AppChip(stringResource(font.label), font == layer.font, { change(layer.copy(font = font)) }) }
    }
}
