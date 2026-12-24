package io.github.sudopydev.imageeditor.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.Background
import io.github.sudopydev.imageeditor.edit.Frame
import io.github.sudopydev.imageeditor.edit.FrameStyle
import io.github.sudopydev.imageeditor.edit.PhotoFilter
import io.github.sudopydev.imageeditor.edit.RetouchTool
import io.github.sudopydev.imageeditor.ui.AppChip
import io.github.sudopydev.imageeditor.ui.ColorRow
import io.github.sudopydev.imageeditor.ui.ControlShape
import io.github.sudopydev.imageeditor.ui.ToolButton
import io.github.sudopydev.imageeditor.ui.ToolRow
import io.github.sudopydev.imageeditor.ui.ValueSlider
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space
import io.github.sudopydev.imageeditor.ui.theme.Stroke

@Composable
fun FilterPanel(state: EditorState, model: EditorViewModel) {
    val chosen = state.edit.filter
    if (chosen != PhotoFilter.NONE) {
        val change = { value: Int -> model.live { it.copy(filterStrength = value) } }
        ValueSlider(stringResource(R.string.strength), state.edit.filterStrength, 0..100, change, model::done)
    }
    ToolRow(chosen.ordinal) {
        items(PhotoFilter.entries) { filter ->
            val on = filter == chosen
            val colors = MaterialTheme.colorScheme
            Column(
                Modifier.width(Size.thumbWidth).clip(ControlShape)
                    .selectable(on, role = Role.RadioButton) { model.step { it.copy(filter = filter, filterStrength = 100) } },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.xs)
            ) {
                val ring = if (on) Modifier.border(Stroke.thick, colors.primary, ControlShape) else Modifier
                Box(
                    Modifier.size(Size.thumbWidth, Size.thumbHeight).clip(ControlShape).background(colors.surfaceContainerHigh).then(ring)
                ) {
                    state.filters[filter]?.let {
                        Image(
                            it.asImageBitmap(),
                            contentDescription = null,
                            Modifier.fillMaxSize().then(ring),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
                Text(
                    stringResource(filter.label),
                    color = if (on) colors.primary else colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun RetouchPanel(tools: Tools, model: EditorViewModel) {
    Hint(
        when (tools.retouch) {
            RetouchTool.HEAL -> R.string.hint_heal
            RetouchTool.REMOVE -> R.string.hint_remove
            RetouchTool.CLONE -> if (tools.cloneFrom == null) R.string.hint_clone_from else R.string.hint_clone
            RetouchTool.BLUR, RetouchTool.PIXELATE -> R.string.hint_hide
        }
    )
    BrushSize(tools, model)
    ToolRow {
        items(RetouchTool.entries) { tool ->
            val label = tool.label
            val choose = { model.tools { it.copy(retouch = tool, cloneFrom = null) } }
            ToolButton(label.icon, stringResource(label.name), choose, selected = tool == tools.retouch)
        }
    }
}

@Composable
fun Hint(text: Int) = Text(
    stringResource(text),
    Modifier.padding(horizontal = Space.xl),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    style = MaterialTheme.typography.bodyMedium,
    textAlign = TextAlign.Start
)

@Composable
private fun BrushSize(tools: Tools, model: EditorViewModel) =
    ValueSlider(stringResource(R.string.brush_size), tools.brush, 1..100, { size -> model.tools { it.copy(brush = size) } }, {})

@Composable
fun CutoutPanel(state: EditorState, model: EditorViewModel, onPickBackground: () -> Unit) {
    val cutout = state.edit.cutout
    val brush = state.tools.maskBrush
    when {
        brush != null -> {
            Hint(if (brush == MaskBrush.KEEP) R.string.hint_keep else R.string.hint_erase)
            BrushSize(state.tools, model)
        }

        cutout.background == Background.BLUR -> {
            val change = { value: Int -> model.live { it.copy(cutout = it.cutout.copy(blur = value)) } }
            ValueSlider(stringResource(R.string.strength), cutout.blur, 0..100, change, model::done)
        }

        cutout.background == Background.COLOR -> ColorRow(cutout.color) { model.background(Background.COLOR, it) }

        else -> Hint(R.string.hint_cutout)
    }
    ToolRow {
        item { BackgroundButton(R.drawable.ic_image, R.string.original, Background.ORIGINAL, cutout.background, model) }
        item { BackgroundButton(R.drawable.ic_person_cancel, R.string.no_background, Background.NONE, cutout.background, model) }
        item { BackgroundButton(R.drawable.ic_blur_on, R.string.blur, Background.BLUR, cutout.background, model) }
        item { BackgroundButton(R.drawable.ic_format_color_fill, R.string.color, Background.COLOR, cutout.background, model) }
        item {
            ToolButton(
                R.drawable.ic_photo_library,
                stringResource(R.string.photo),
                onPickBackground,
                selected = cutout.background == Background.PHOTO
            )
        }
    }
    if (cutout.background != Background.ORIGINAL) {
        ToolRow {
            item { MaskChip(R.string.brush_keep, MaskBrush.KEEP, brush, model) }
            item { MaskChip(R.string.brush_erase, MaskBrush.ERASE, brush, model) }
        }
    }
}

@Composable
private fun BackgroundButton(icon: Int, name: Int, background: Background, now: Background, model: EditorViewModel) =
    ToolButton(icon, stringResource(name), { model.background(background) }, selected = background == now)

@Composable
private fun MaskChip(name: Int, brush: MaskBrush, now: MaskBrush?, model: EditorViewModel) =
    AppChip(stringResource(name), brush == now, { model.tools { it.copy(maskBrush = if (brush == now) null else brush) } })

@Composable
fun FramePanel(frame: Frame, model: EditorViewModel) {
    if (frame.style != FrameStyle.NONE) {
        val change = { value: Int -> model.live { it.copy(frame = it.frame.copy(size = value)) } }
        ValueSlider(stringResource(R.string.size), frame.size, 0..100, change, model::done)
        ColorRow(frame.color) { color -> model.step { it.copy(frame = it.frame.copy(color = color)) } }
    }
    ToolRow {
        items(FrameStyle.entries) { style ->
            AppChip(stringResource(style.label), style == frame.style, { model.step { it.copy(frame = it.frame.copy(style = style)) } })
        }
    }
}
