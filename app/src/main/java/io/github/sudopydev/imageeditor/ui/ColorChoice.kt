package io.github.sudopydev.imageeditor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.ui.theme.Size
import java.util.Locale
import kotlin.math.roundToInt

/** The colors people use most. Any other one comes from the "more colors" dialog. */
private val READY_COLORS = listOf(
    R.string.color_white to 0xFFFFFFFF,
    R.string.color_black to 0xFF000000,
    R.string.color_grey to 0xFF8E9399,
    R.string.color_red to 0xFFE53935,
    R.string.color_orange to 0xFFFB8C00,
    R.string.color_yellow to 0xFFFDD835,
    R.string.color_green to 0xFF43A047,
    R.string.color_aqua to 0xFF00ACC1,
    R.string.color_blue to 0xFF1E6FE0,
    R.string.color_purple to 0xFF8E24AA,
    R.string.color_pink to 0xFFEC407A,
    R.string.color_brown to 0xFF795548
).map { (name, color) -> name to color.toInt() }

@Composable
fun ColorRow(color: Int, onColor: (Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) } // why: Compose state
    val own = READY_COLORS.none { it.second == color }
    ToolRow {
        item { AppIconButton(R.drawable.ic_palette, stringResource(R.string.more_colors), { open = true }) }
        if (own) item { Swatch(Color(color), hexOf(color), selected = true) { open = true } }
        items(READY_COLORS) { (name, value) -> Swatch(Color(value), stringResource(name), value == color) { onColor(value) } }
    }
    if (open) {
        ColorDialog(
            color,
            onDismiss = { open = false },
            onColor = {
                open = false
                onColor(it)
            }
        )
    }
}

private fun hexOf(color: Int) = String.format(Locale.ROOT, "#%06X", color and 0xFFFFFF)

@Composable
private fun ColorDialog(color: Int, onDismiss: () -> Unit, onColor: (Int) -> Unit) {
    val start = FloatArray(3).also { android.graphics.Color.colorToHSV(color, it) }
    var hue by rememberSaveable { mutableIntStateOf(start[0].roundToInt()) } // why: Compose state
    var strength by rememberSaveable { mutableIntStateOf((start[1] * 100).roundToInt()) } // why: Compose state
    var light by rememberSaveable { mutableIntStateOf((start[2] * 100).roundToInt()) } // why: Compose state
    val now = Color.hsv(hue.toFloat(), strength / 100f, light / 100f)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.more_colors)) },
        text = {
            Column {
                Box(Modifier.fillMaxWidth().height(Size.rowMin).background(now, ControlShape))
                ValueSlider(stringResource(R.string.hue), hue, 0..360, { hue = it }, {})
                ValueSlider(stringResource(R.string.saturation), strength, 0..100, { strength = it }, {})
                ValueSlider(stringResource(R.string.light), light, 0..100, { light = it }, {})
            }
        },
        confirmButton = { LinkButton(stringResource(R.string.use_color), { onColor(now.toArgb()) }) },
        dismissButton = { LinkButton(stringResource(R.string.cancel), onDismiss) }
    )
}
