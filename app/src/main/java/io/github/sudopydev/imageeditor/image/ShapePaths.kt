package io.github.sudopydev.imageeditor.image

import android.graphics.Path
import android.graphics.RectF
import io.github.sudopydev.imageeditor.edit.ShapeKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The box of a shape around 0, when it is [size] tall. */
fun shapeBox(kind: ShapeKind, size: Float): RectF = when (kind) {
    ShapeKind.RECTANGLE -> RectF(-size * 0.7f, -size / 2, size * 0.7f, size / 2)
    ShapeKind.LINE, ShapeKind.ARROW -> RectF(-size * 0.75f, -size * 0.2f, size * 0.75f, size * 0.2f)
    else -> RectF(-size / 2, -size / 2, size / 2, size / 2)
}

fun shapePath(kind: ShapeKind, size: Float): Path = Path().apply {
    val box = shapeBox(kind, size)
    when (kind) {
        ShapeKind.RECTANGLE -> addRoundRect(box, size * 0.04f, size * 0.04f, Path.Direction.CW)

        ShapeKind.CIRCLE -> addOval(box, Path.Direction.CW)

        ShapeKind.LINE -> line(box)

        ShapeKind.ARROW -> {
            line(box)
            val head = size * 0.2f
            moveTo(box.right - head, -head)
            lineTo(box.right, 0f)
            lineTo(box.right - head, head)
        }

        ShapeKind.STAR -> star(size / 2)

        ShapeKind.HEART -> heart(size / 2)
    }
}

private fun Path.line(box: RectF) {
    moveTo(box.left, 0f)
    lineTo(box.right, 0f)
}

private fun Path.star(radius: Float) {
    for (corner in 0 until 10) {
        val reach = if (corner % 2 == 0) radius else radius * 0.45f
        val angle = corner * PI.toFloat() / 5 - PI.toFloat() / 2
        if (corner == 0) moveTo(cos(angle) * reach, sin(angle) * reach) else lineTo(cos(angle) * reach, sin(angle) * reach)
    }
    close()
}

private fun Path.heart(r: Float) {
    moveTo(0f, r * 0.9f)
    cubicTo(-r * 1.6f, -r * 0.1f, -r * 0.9f, -r * 1.25f, 0f, -r * 0.45f)
    cubicTo(r * 0.9f, -r * 1.25f, r * 1.6f, -r * 0.1f, 0f, r * 0.9f)
    close()
}
