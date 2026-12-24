package io.github.sudopydev.imageeditor.image

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.withSave
import androidx.core.graphics.withTranslation
import io.github.sudopydev.imageeditor.edit.DrawLayer
import io.github.sudopydev.imageeditor.edit.Layer
import io.github.sudopydev.imageeditor.edit.Pen
import io.github.sudopydev.imageeditor.edit.PhotoLayer
import io.github.sudopydev.imageeditor.edit.PlacedLayer
import io.github.sudopydev.imageeditor.edit.ShapeKind
import io.github.sudopydev.imageeditor.edit.ShapeLayer
import io.github.sudopydev.imageeditor.edit.StickerLayer
import io.github.sudopydev.imageeditor.edit.TextFont
import io.github.sudopydev.imageeditor.edit.TextLayer
import io.github.sudopydev.imageeditor.edit.TextLook
import kotlin.math.ceil

/** Draws text, stickers, shapes, photos and lines. The preview and the saved picture use this same code. */
class LayerPainter(private val photo: (String) -> Bitmap?) {
    fun draw(canvas: Canvas, layers: List<Layer>, width: Float, height: Float) = layers.forEach { layer ->
        when (layer) {
            is DrawLayer -> drawLine(canvas, layer, width, height)

            is PlacedLayer -> canvas.withSave {
                translate(layer.place.x * width, layer.place.y * height)
                rotate(layer.place.angle)
                drawPlaced(this, layer, minOf(width, height))
            }
        }
    }

    /** The box around 0, before the layer is moved and turned. */
    fun box(layer: PlacedLayer, shorter: Float): RectF {
        val size = layer.place.size * shorter
        return when (layer) {
            is TextLayer -> textLayout(layer.text, textPaint(layer, size)).let { centered(it.width + size * 0.6f, it.height + size * 0.3f) }
            is StickerLayer -> centered(size, size)
            is ShapeLayer -> shapeBox(layer.kind, size)
            is PhotoLayer -> photo(layer.file)?.let { centered(size * it.width / it.height, size) } ?: centered(size, size)
        }
    }

    private fun centered(width: Float, height: Float) = RectF(-width / 2, -height / 2, width / 2, height / 2)

    private fun drawPlaced(canvas: Canvas, layer: PlacedLayer, shorter: Float) {
        val size = layer.place.size * shorter
        when (layer) {
            is TextLayer -> drawText(canvas, layer, size, box(layer, shorter))

            is StickerLayer -> centerText(
                canvas,
                textLayout(
                    layer.emoji,
                    TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        textSize = size * 0.8f
                    }
                )
            )

            is ShapeLayer -> canvas.drawPath(shapePath(layer.kind, size), shapePaint(layer, size))

            is PhotoLayer -> photo(layer.file)?.let {
                canvas.drawBitmap(
                    it,
                    null,
                    box(layer, shorter),
                    Paint(Paint.FILTER_BITMAP_FLAG).apply {
                        alpha = layer.opacity * 255 / 100
                    }
                )
            }
        }
    }

    private fun shapePaint(layer: ShapeLayer, size: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        fillWith(layer.color, shapeBox(layer.kind, size))
        style = if (layer.filled && layer.kind != ShapeKind.LINE && layer.kind != ShapeKind.ARROW) Paint.Style.FILL else Paint.Style.STROKE
        strokeWidth = size * 0.045f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private fun drawText(canvas: Canvas, layer: TextLayer, size: Float, box: RectF) {
        val paint = textPaint(layer, size)
        val words = textLayout(layer.text, paint)
        paint.fillWith(layer.color, RectF(0f, 0f, words.width.toFloat(), words.height.toFloat()))
        val contrast = layer.color.contrast()
        when (layer.look) {
            TextLook.PLAIN -> Unit

            TextLook.SHADOW -> paint.setShadowLayer(size * 0.12f, 0f, size * 0.04f, ColorUtils.setAlphaComponent(Color.BLACK, 170))

            TextLook.BOX -> {
                canvas.drawRoundRect(box, size * 0.2f, size * 0.2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { fillWith(layer.color, box) })
                paint.shader = null
                paint.color = contrast
            }

            TextLook.OUTLINE -> {
                val line = textPaint(layer, size).apply {
                    color = contrast
                    style = Paint.Style.STROKE
                    strokeWidth = size * 0.14f
                    strokeJoin = Paint.Join.ROUND
                }
                centerText(canvas, textLayout(layer.text, line))
            }
        }
        centerText(canvas, words)
    }

    private fun textPaint(layer: TextLayer, size: Float) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        val family = when (layer.font) {
            TextFont.SANS -> "sans-serif"
            TextFont.SERIF -> "serif"
            TextFont.MONO -> "monospace"
            TextFont.CONDENSED -> "sans-serif-condensed"
            TextFont.SCRIPT -> "cursive"
        }
        val style = when {
            layer.bold && layer.italic -> Typeface.BOLD_ITALIC
            layer.bold -> Typeface.BOLD
            layer.italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        typeface = Typeface.create(family, style)
    }

    private fun textLayout(text: String, paint: TextPaint): StaticLayout {
        val width = ceil(text.split("\n").maxOf { Layout.getDesiredWidth(it, paint) }).toInt() + 1
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
    }

    private fun centerText(canvas: Canvas, layout: StaticLayout) =
        canvas.withTranslation(-layout.width / 2f, -layout.height / 2f) { layout.draw(this) }

    /** Also the line that the finger draws now. */
    fun drawLine(canvas: Canvas, layer: DrawLayer, width: Float, height: Float) {
        val path = linePath(layer.spots, width, height)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = layer.width * minOf(width, height)
        }
        val box = RectF().also { path.computeBounds(it, true) }.apply { inset(-paint.strokeWidth / 2, -paint.strokeWidth / 2) }
        paint.fillWith(layer.color, box)
        when (layer.pen) {
            Pen.PEN -> Unit

            Pen.MARKER -> paint.alpha = 110

            Pen.NEON -> {
                val glow = Paint(paint).apply { maskFilter = BlurMaskFilter(paint.strokeWidth * 1.2f, BlurMaskFilter.Blur.NORMAL) }
                glow.strokeWidth = paint.strokeWidth * 1.8f
                canvas.drawPath(path, glow)
                paint.fillWith(layer.color.recolored { ColorUtils.blendARGB(it, Color.WHITE, 0.75f) }, box)
            }
        }
        canvas.drawPath(path, paint)
    }
}
