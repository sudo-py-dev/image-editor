package io.github.sudopydev.imageeditor.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.Fill
import io.github.sudopydev.imageeditor.edit.Gradient
import io.github.sudopydev.imageeditor.edit.Solid
import io.github.sudopydev.imageeditor.ui.theme.Space

/** [onFill] comes for every move of the finger, and [onDone] when it leaves, so one move is one step for Undo. */
class MixerEvents(val onMixer: (Mixer?) -> Unit, val onFill: (Fill) -> Unit, val onDone: () -> Unit) {
    fun set(fill: Fill) {
        onFill(fill)
        onDone()
    }
}

/** Any color, or a gradient. It takes the place of the panel and not of the photo, so every change is seen at once. */
@Composable
fun ColorMixer(fill: Fill, mixer: Mixer, events: MixerEvents) {
    val gradient = fill as? Gradient
    val dot = mixer.dot.coerceAtMost(gradient?.stops?.lastIndex ?: 0)
    val inDot = gradient != null && mixer.dotOpen
    val back = { events.onMixer(if (inDot) mixer.copy(dotOpen = false, picking = false) else null) }
    BackHandler(onBack = back)
    KeepRecent(fill)
    Row(Modifier.padding(start = Space.xs), verticalAlignment = Alignment.CenterVertically) {
        AppIconButton(R.drawable.ic_arrow_back, stringResource(R.string.back), back)
        if (inDot) {
            val title = stringResource(R.string.color_dot, dot + 1, gradient.stops.size)
            Text(title, Modifier.padding(start = Space.s).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        } else {
            Segments(listOf(false, true), gradient != null, { stringResource(if (it) R.string.gradient else R.string.color) }) { wanted ->
                if (wanted != (gradient != null)) {
                    val other = mixer.other ?: if (wanted) READY_GRADIENTS.first().second else Solid(fill.main)
                    events.onMixer(Mixer(other = fill))
                    events.set(other)
                }
            }
        }
    }
    if (gradient != null && !inDot) {
        GradientMixer(gradient, dot, mixer, events)
    } else {
        ColorPicker(gradient?.stops?.get(dot)?.color ?: fill.main, mixer, events) { color ->
            events.onFill(mixer.copy(dot = dot).changed(fill, color))
        }
    }
}

/** What was mixed is there the next time too. */
@Composable
private fun KeepRecent(fill: Fill) {
    val recent = LocalRecentFills.current
    val last by rememberUpdatedState(fill)
    DisposableEffect(recent) {
        val first = last
        onDispose { if (last != first) recent.used(last) }
    }
}

@Composable
private fun ColorPicker(color: Int, mixer: Mixer, events: MixerEvents, onColor: (Int) -> Unit) {
    ColorSquare(color, onColor, events.onDone)
    Row(
        Modifier.padding(horizontal = Space.l),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ColorCode(color, Modifier.weight(CODE_PART)) {
            onColor(it)
            events.onDone()
        }
        val pick = { events.onMixer(mixer.copy(picking = !mixer.picking)) }
        val name = stringResource(R.string.from_photo)
        if (mixer.picking) {
            AppButton(name, pick, Modifier.weight(1f), R.drawable.ic_colorize)
        } else {
            SoftButton(name, pick, Modifier.weight(1f), R.drawable.ic_colorize)
        }
    }
    if (mixer.picking) {
        Text(
            stringResource(R.string.hint_from_photo),
            Modifier.padding(horizontal = Space.xl),
            style = MaterialTheme.typography.bodyMedium
        )
        return
    }
    val last = LocalRecentFills.current.fills.filterIsInstance<Solid>()
    if (last.isNotEmpty()) {
        ToolRow {
            items(last) {
                Swatch(it, hexOf(it.color), it.color == color) {
                    onColor(it.color)
                    events.onDone()
                }
            }
        }
    }
}

/** The code needs a little more room than the button next to it. */
private const val CODE_PART = 1.2f

@Composable
private fun GradientMixer(gradient: Gradient, dot: Int, mixer: Mixer, events: MixerEvents) {
    val ready = LocalRecentFills.current.fills.filterIsInstance<Gradient>() + READY_GRADIENTS.map { it.second }
    ToolRow { items(ready) { Swatch(it, nameOf(it), it == gradient) { events.set(it) } } }
    GradientBar(gradient, dot, { events.onMixer(mixer.copy(dot = it)) }, events.onFill, events.onDone)
    val more = {
        events.onMixer(mixer.copy(dot = gradient.stops.size))
        events.set(gradient.more())
    }
    val less = {
        events.onMixer(mixer.copy(dot = 0))
        events.set(gradient.without(dot))
    }
    EvenRow(
        listOf(
            {
                val open = { events.onMixer(mixer.copy(dot = dot, dotOpen = true)) }
                ToolButton(R.drawable.ic_palette, stringResource(R.string.color), open, it)
            },
            { ToolButton(R.drawable.ic_add, stringResource(R.string.add), more, it, enabled = gradient.stops.size < Gradient.MOST) },
            {
                val enough = gradient.stops.size > Gradient.FEWEST
                ToolButton(R.drawable.ic_delete, stringResource(R.string.remove), less, it, enabled = enough)
            },
            { ToolButton(R.drawable.ic_swap_horiz, stringResource(R.string.turn_over), { events.set(gradient.turnedOver()) }, it) }
        )
    )
    Segments(listOf(false, true), gradient.round, { stringResource(if (it) R.string.round else R.string.straight) }) {
        events.set(gradient.copy(round = it))
    }
    if (!gradient.round) {
        val turn = { angle: Int -> events.onFill(gradient.copy(angle = angle)) }
        ValueSlider(stringResource(R.string.angle), gradient.angle, 0..360, turn, events.onDone)
    }
}
