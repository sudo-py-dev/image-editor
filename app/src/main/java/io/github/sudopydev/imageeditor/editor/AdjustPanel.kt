package io.github.sudopydev.imageeditor.editor

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.Channel
import io.github.sudopydev.imageeditor.edit.ColorRange
import io.github.sudopydev.imageeditor.edit.ColorShift
import io.github.sudopydev.imageeditor.edit.Tone
import io.github.sudopydev.imageeditor.ui.AppChip
import io.github.sudopydev.imageeditor.ui.AppIconButton
import io.github.sudopydev.imageeditor.ui.NamedSlider
import io.github.sudopydev.imageeditor.ui.Swatch
import io.github.sudopydev.imageeditor.ui.ToolButton
import io.github.sudopydev.imageeditor.ui.ToolRow
import io.github.sudopydev.imageeditor.ui.ValueSlider

@Composable
fun AdjustPanel(state: EditorState, model: EditorViewModel) {
    val tools = state.tools
    when (tools.part) {
        AdjustPart.TONE -> ValueSlider(
            stringResource(tools.tone.label.name),
            state.edit.tone(tools.tone),
            if (tools.tone.twoSided) -100..100 else 0..100,
            { value -> model.live { it.with(tools.tone, value) } },
            model::done
        )

        AdjustPart.CURVES -> Curves(state, model)

        AdjustPart.COLORS -> Colors(state, model)
    }
    val chosen = when (tools.part) {
        AdjustPart.TONE -> tools.tone.ordinal
        else -> Tone.entries.size
    }
    ToolRow(chosen + 1) {
        item { ToolButton(R.drawable.ic_auto_awesome, stringResource(R.string.auto), model::auto) }
        items(Tone.entries) { tone ->
            ToolButton(
                tone.label.icon,
                stringResource(tone.label.name),
                { model.tools { it.copy(part = AdjustPart.TONE, tone = tone) } },
                selected = tools.part == AdjustPart.TONE && tone == tools.tone,
                changed = state.edit.tone(tone) != 0
            )
        }
        item {
            ToolButton(
                R.drawable.ic_show_chart,
                stringResource(R.string.curves),
                { model.tools { it.copy(part = AdjustPart.CURVES) } },
                selected = tools.part == AdjustPart.CURVES,
                changed = state.edit.curves.isNotEmpty()
            )
        }
        item {
            ToolButton(
                R.drawable.ic_palette,
                stringResource(R.string.colors),
                { model.tools { it.copy(part = AdjustPart.COLORS) } },
                selected = tools.part == AdjustPart.COLORS,
                changed = state.edit.colors.isNotEmpty()
            )
        }
    }
}

@Composable
private fun Curves(state: EditorState, model: EditorViewModel) {
    val channel = state.tools.channel
    CurveEditor(
        state.edit.curves[channel].orEmpty(),
        channel,
        onChange = { points -> model.live { it.copy(curves = it.curves + (channel to points)) } },
        onDone = model::done
    )
    ToolRow {
        items(Channel.entries) { choice ->
            AppChip(stringResource(choice.label), choice == channel, { model.tools { it.copy(channel = choice) } })
        }
        item {
            AppIconButton(
                R.drawable.ic_restart_alt,
                stringResource(R.string.reset),
                { model.step { it.copy(curves = it.curves - channel) } },
                enabled = channel in state.edit.curves
            )
        }
    }
}

@Composable
private fun Colors(state: EditorState, model: EditorViewModel) {
    val range = state.tools.range
    val shift = state.edit.colors[range] ?: ColorShift()
    val change = { new: ColorShift ->
        model.live { it.copy(colors = if (new == ColorShift()) it.colors - range else it.colors + (range to new)) }
    }
    ToolRow {
        items(ColorRange.entries) { choice ->
            Swatch(Color.hsv(choice.hue, 0.75f, 0.9f), stringResource(choice.label), choice == range) {
                model.tools { it.copy(range = choice) }
            }
        }
    }
    NamedSlider(stringResource(R.string.hue), shift.hue, -100..100, { change(shift.copy(hue = it)) }, model::done)
    NamedSlider(stringResource(R.string.saturation), shift.saturation, -100..100, { change(shift.copy(saturation = it)) }, model::done)
    NamedSlider(stringResource(R.string.light), shift.light, -100..100, { change(shift.copy(light = it)) }, model::done)
}
