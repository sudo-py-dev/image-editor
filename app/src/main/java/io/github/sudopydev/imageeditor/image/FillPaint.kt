package io.github.sudopydev.imageeditor.image

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import io.github.sudopydev.imageeditor.edit.Fill
import io.github.sudopydev.imageeditor.edit.Gradient
import io.github.sudopydev.imageeditor.edit.Solid
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Paints with [fill]. A gradient goes from one end of [box] to the other. */
fun Paint.fillWith(fill: Fill, box: RectF) {
    when (fill) {
        is Solid -> color = fill.color

        is Gradient -> {
            color = android.graphics.Color.BLACK
            isDither = true
            shader = fill.shader(box)
        }
    }
}

fun Gradient.shader(box: RectF): Shader {
    val colors = sorted.map { it.color }.toIntArray()
    val places = sorted.map { it.at }.toFloatArray()
    if (round) {
        val reach = maxOf(1f, hypot(box.width(), box.height()) / 2)
        return RadialGradient(box.centerX(), box.centerY(), reach, colors, places, Shader.TileMode.CLAMP)
    }
    val turn = Math.toRadians(angle.toDouble())
    val x = cos(turn).toFloat()
    val y = sin(turn).toFloat()
    // Just far enough for the first and the last color to be in the corners.
    val half = maxOf(0.5f, (abs(x) * box.width() + abs(y) * box.height()) / 2)
    val (middleX, middleY) = box.centerX() to box.centerY()
    return LinearGradient(
        middleX - x * half,
        middleY - y * half,
        middleX + x * half,
        middleY + y * half,
        colors,
        places,
        Shader.TileMode.CLAMP
    )
}

fun Fill.recolored(change: (Int) -> Int): Fill = when (this) {
    is Solid -> Solid(change(color))
    is Gradient -> copy(stops = stops.map { it.copy(color = change(it.color)) })
}

/** Black or white, whichever is easier to read on or around this. */
fun Fill.contrast(): Int {
    val colors = if (this is Gradient) stops.map { it.color } else listOf(main)
    val light = colors.map(ColorUtils::calculateLuminance).average()
    return if (light > 0.4) android.graphics.Color.BLACK else android.graphics.Color.WHITE
}
