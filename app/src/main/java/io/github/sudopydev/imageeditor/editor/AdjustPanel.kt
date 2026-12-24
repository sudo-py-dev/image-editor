package io.github.sudopydev.imageeditor.editor

import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.Channel
import io.github.sudopydev.imageeditor.edit.ColorRange
import io.github.sudopydev.imageeditor.edit.ColorShift
import io.github.sudopydev.imageeditor.edit.Solid
import io.github.sudopydev.imageeditor.edit.Tone
import io.github.sudopydev.imageeditor.ui.AppChip
import io.github.sudopydev.imageeditor.ui.AppIconButton
import io.github.sudopydev.imageeditor.ui.EvenRow
import io.github.sudopydev.imageeditor.ui.Swatch
import io.github.sudopydev.imageeditor.ui.ToolButton
import io.github.sudopydev.imageeditor.ui.ToolRow
import io.github.sudopydev.imageeditor.ui.ValueSlider

private val MOST_USED = listOf(Tone.BRIGHTNESS, Tone.CONTRAST, Tone.WARMTH)
private val OTHERS = Tone.entries - MOST_USED

@Composable
fun AdjustPanel(state: EditorState, model: EditorViewModel) {
    val tools = state.tools
    var more by rememberSaveable { mutableStateOf(false) } // why: Compose state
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
    val auto = @Composable { modifier: Modifier ->
        ToolButton(R.drawable.ic_auto_awesome, stringResource(R.string.auto), model::auto, modifier)
    }
    val used = MOST_USED.map { tone -> @Composable { modifier: Modifier -> ToneButton(tone, state, model, modifier) } }
    val others = @Composable { modifier: Modifier ->
        val inside = tools.part != AdjustPart.TONE || tools.tone in OTHERS
        val changed = OTHERS.any { state.edit.tone(it) != 0 } || state.edit.run { curves.isNotEmpty() || colors.isNotEmpty() }
        ToolButton(R.drawable.ic_more, stringResource(R.string.more), { more = true }, modifier, inside, changed)
    }
    EvenRow(listOf(auto) + used + others)
    if (more) MoreTones(state, model) { more = false }
}

@Composable
private fun MoreTones(state: EditorState, model: EditorViewModel, onClose: () -> Unit) = ToolSheet(R.string.adjust, onClose) {
    items(OTHERS) { ToneButton(it, state, model, onChosen = onClose) }
    val parts = listOf(
        Triple(AdjustPart.CURVES, Label(R.string.curves, R.drawable.ic_show_chart), state.edit.curves.isNotEmpty()),
        Triple(AdjustPart.COLORS, Label(R.string.colors, R.drawable.ic_palette), state.edit.colors.isNotEmpty())
    )
    items(parts) { (part, label, changed) ->
        val open = {
            model.tools { it.copy(part = part) }
            onClose()
        }
        ToolButton(label.icon, stringResource(label.name), open, selected = state.tools.part == part, changed = changed)
    }
}

@Composable
private fun ToneButton(tone: Tone, state: EditorState, model: EditorViewModel, modifier: Modifier = Modifier, onChosen: () -> Unit = {}) {
    val choose = {
        model.tools { it.copy(part = AdjustPart.TONE, tone = tone) }
        onChosen()
    }
    val on = state.tools.part == AdjustPart.TONE && tone == state.tools.tone
    ToolButton(tone.label.icon, stringResource(tone.label.name), choose, modifier, on, state.edit.tone(tone) != 0)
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
            Swatch(Solid(Color.hsv(choice.hue, 0.75f, 0.9f).toArgb()), stringResource(choice.label), choice == range) {
                model.tools { it.copy(range = choice) }
            }
        }
    }
    ValueSlider(stringResource(R.string.hue), shift.hue, -100..100, { change(shift.copy(hue = it)) }, model::done)
    ValueSlider(stringResource(R.string.saturation), shift.saturation, -100..100, { change(shift.copy(saturation = it)) }, model::done)
    ValueSlider(stringResource(R.string.light), shift.light, -100..100, { change(shift.copy(light = it)) }, model::done)
}
