package io.github.sudopydev.imageeditor.ui

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.Fill
import io.github.sudopydev.imageeditor.edit.Gradient
import io.github.sudopydev.imageeditor.edit.Solid

/** What the color mixer shows now. */
data class Mixer(
    /** The chosen color of a gradient. */
    val dot: Int = 0,
    /** Is the color of this dot open? */
    val dotOpen: Boolean = false,
    /** Does a touch on the photo take its color? */
    val picking: Boolean = false,
    /** The color from before the gradient, or the other way around, so looking at both loses nothing. */
    val other: Fill? = null
) {
    /** [fill] with a new color, or with a new color for the open dot. */
    fun changed(fill: Fill, color: Int): Fill = if (fill is Gradient && dotOpen) fill.with(dot) { it.copy(color = color) } else Solid(color)
}

/** Ready colors and gradients, one press each. The first button makes any other one. */
@Composable
fun ColorRow(fill: Fill, onMore: () -> Unit, onFill: (Fill) -> Unit) {
    val ready = READY_COLORS + READY_GRADIENTS
    val chosen = ready.indexOfFirst { it.second == fill }
    ToolRow(chosen + 1) {
        item { AppIconButton(R.drawable.ic_palette, stringResource(R.string.more_colors), onMore) }
        if (chosen < 0) item { Swatch(fill, nameOf(fill), selected = true, onMore) }
        items(ready) { (name, value) -> Swatch(value, stringResource(name), value == fill) { onFill(value) } }
    }
}

@Composable
fun nameOf(fill: Fill): String {
    val ready = (READY_COLORS + READY_GRADIENTS).firstOrNull { it.second == fill }
    return when {
        ready != null -> stringResource(ready.first)
        fill is Gradient -> stringResource(R.string.gradient) + fill.sorted.joinToString(", ", " ") { hexOf(it.color) }
        else -> hexOf(fill.main)
    }
}
