package io.github.sudopydev.imageeditor.ui

import android.graphics.RectF
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.ColorStop
import io.github.sudopydev.imageeditor.edit.Fill
import io.github.sudopydev.imageeditor.edit.Gradient
import io.github.sudopydev.imageeditor.edit.Solid
import io.github.sudopydev.imageeditor.image.shader
import java.util.Locale

/** The colors people use most, each with its name. */
val READY_COLORS = listOf(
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
).map { (name, color) -> name to Solid(color.toInt()) }

val READY_GRADIENTS = listOf(
    ready(R.string.gradient_sunset, 0xFFFF8A00, 0xFFE52E71),
    ready(R.string.gradient_peach, 0xFFFDD835, 0xFFFF5F6D),
    ready(R.string.gradient_rose, 0xFFFF7A9A, 0xFFFAD0C4),
    ready(R.string.gradient_fire, 0xFFF9D423, 0xFFE5261F),
    ready(R.string.gradient_violet, 0xFFB44DF0, 0xFF4A00E0),
    ready(R.string.gradient_candy, 0xFFF857A6, 0xFF12C2E9),
    ready(R.string.gradient_sky, 0xFF7FE3F5, 0xFF1E6FE0),
    ready(R.string.gradient_mint, 0xFF43E97B, 0xFF38F9D7),
    ready(R.string.gradient_forest, 0xFFA8E063, 0xFF0B7A4B),
    ready(R.string.gradient_night, 0xFF5B7FAE, 0xFF141E30),
    ready(R.string.gradient_silver, 0xFFF2F3F5, 0xFF8E9399),
    ready(R.string.gradient_gold, 0xFFFFE9A0, 0xFFA66B00)
)

private fun ready(name: Int, from: Long, to: Long) =
    name to Gradient(listOf(ColorStop(0f, from.toInt()), ColorStop(1f, to.toInt())), angle = 45)

/** The same drawing as on the photo, for buttons. */
fun Fill.brush(): Brush = when (this) {
    is Solid -> SolidColor(Color(color))

    is Gradient -> object : ShaderBrush() {
        override fun createShader(size: Size): Shader = shader(RectF(0f, 0f, size.width, size.height))
    }
}

fun hexOf(color: Int) = String.format(Locale.ROOT, "#%06X", color and 0xFFFFFF)

/** Null until six letters are there. */
fun colorOf(hex: String): Int? = hex.trim().removePrefix("#").takeIf { it.length == 6 && it.all { c -> c.digitToIntOrNull(16) != null } }
    ?.let { it.toInt(16) or OPAQUE }

const val OPAQUE = 0xFF000000.toInt()
