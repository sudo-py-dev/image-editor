package io.github.sudopydev.imageeditor.editor

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.PhotoLayer
import io.github.sudopydev.imageeditor.edit.PlacedLayer
import io.github.sudopydev.imageeditor.edit.ShapeLayer
import io.github.sudopydev.imageeditor.edit.StickerLayer
import io.github.sudopydev.imageeditor.edit.TextFont
import io.github.sudopydev.imageeditor.edit.TextLayer
import io.github.sudopydev.imageeditor.edit.TextLook
import io.github.sudopydev.imageeditor.ui.AppChip
import io.github.sudopydev.imageeditor.ui.ColorRow
import io.github.sudopydev.imageeditor.ui.Segments
import io.github.sudopydev.imageeditor.ui.ToolButton
import io.github.sudopydev.imageeditor.ui.ToolRow
import io.github.sudopydev.imageeditor.ui.ValueSlider
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/** One group of choices at a time. Everything fingers do on the photo is also here, for TalkBack or a keyboard. */
@Composable
fun LayerPanel(layer: PlacedLayer, chosen: LayerPart, model: EditorViewModel) {
    val change = { new: PlacedLayer -> model.step { it.withLayer(new) } }
    val parts = when (layer) {
        is TextLayer -> LayerPart.entries
        is ShapeLayer -> listOf(LayerPart.COLOR, LayerPart.SIZE)
        is PhotoLayer, is StickerLayer -> listOf(LayerPart.SIZE)
    }
    val part = chosen.takeIf { it in parts } ?: parts.first()
    when (part) {
        LayerPart.COLOR -> Colors(layer, change)
        LayerPart.STYLE -> if (layer is TextLayer) Styles(layer, change)
        LayerPart.FONT -> if (layer is TextLayer) Fonts(layer, change)
        LayerPart.SIZE -> Sizes(layer, model, change)
    }
    if (parts.size > 1) Segments(parts, part, { stringResource(it.label) }) { new -> model.tools { it.copy(layerPart = new) } }
}

@Composable
private fun Colors(layer: PlacedLayer, change: (PlacedLayer) -> Unit) {
    if (layer is TextLayer) ColorRow(layer.color) { change(layer.copy(color = it)) }
    if (layer is ShapeLayer) {
        ColorRow(layer.color) { change(layer.copy(color = it)) }
        ToolRow { item { AppChip(stringResource(R.string.fill), layer.filled, { change(layer.copy(filled = !layer.filled)) }) } }
    }
}

@Composable
private fun Styles(layer: TextLayer, change: (PlacedLayer) -> Unit) = ToolRow {
    items(TextLook.entries) { look -> AppChip(stringResource(look.label), look == layer.look, { change(layer.copy(look = look)) }) }
    item { AppChip(stringResource(R.string.bold), layer.bold, { change(layer.copy(bold = !layer.bold)) }) }
    item { AppChip(stringResource(R.string.italic), layer.italic, { change(layer.copy(italic = !layer.italic)) }) }
}

@Composable
private fun Fonts(layer: TextLayer, change: (PlacedLayer) -> Unit) = ToolRow(layer.font.ordinal) {
    items(TextFont.entries) { font -> AppChip(stringResource(font.label), font == layer.font, { change(layer.copy(font = font)) }) }
}

@Composable
private fun Sizes(layer: PlacedLayer, model: EditorViewModel, change: (PlacedLayer) -> Unit) {
    val live = { new: PlacedLayer -> model.live { it.withLayer(new) } }
    if (layer is PhotoLayer) {
        ValueSlider(stringResource(R.string.opacity), layer.opacity, 5..100, { live(layer.copy(opacity = it)) }, model::done)
    }
    val place = layer.place
    ValueSlider(stringResource(R.string.size), sliderOf(place.size), 0..100, { live(layer.at(place.copy(size = sizeOf(it)))) }, model::done)
    ValueSlider(stringResource(R.string.angle), place.angle.roundToInt(), -180..180, {
        live(layer.at(place.copy(angle = it.toFloat())))
    }, model::done)
    ToolRow {
        item {
            val copy = { model.addLayer { layer.withId(it).at(place.moved(0.06f, 0.06f)) } }
            ToolButton(R.drawable.ic_content_copy, stringResource(R.string.duplicate), copy)
        }
        item {
            val toFront = { model.step { it.copy(layers = it.layers - layer + layer) } }
            ToolButton(R.drawable.ic_flip_to_front, stringResource(R.string.to_front), toFront)
        }
        moves(layer, change)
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
