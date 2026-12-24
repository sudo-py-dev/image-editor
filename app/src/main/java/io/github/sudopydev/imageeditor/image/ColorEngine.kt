package io.github.sudopydev.imageeditor.image

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import io.github.sudopydev.imageeditor.edit.Channel
import io.github.sudopydev.imageeditor.edit.Edit
import io.github.sudopydev.imageeditor.edit.PhotoFilter
import io.github.sudopydev.imageeditor.edit.Tone
import kotlin.math.pow
import kotlin.math.sqrt

/** Light, color, curves, filter, vignette and grain, in one walk over the pixels. The same for preview and saving. */
class ColorEngine(private val edit: Edit) {
    private val levels = lightTable(part(Tone.EXPOSURE), part(Tone.BRIGHTNESS), part(Tone.CONTRAST))
    private val warmth = part(Tone.WARMTH)
    private val tint = part(Tone.TINT)
    private val highlights = part(Tone.HIGHLIGHTS)
    private val shadows = part(Tone.SHADOWS)
    private val clarity = part(Tone.CLARITY)
    private val saturation = part(Tone.SATURATION).let { if (it > 0) 1 + it * 1.2f else 1 + it }
    private val vibrance = part(Tone.VIBRANCE)
    private val vignette = part(Tone.VIGNETTE)
    private val grain = part(Tone.GRAIN) * 0.22f
    private val needsMap = highlights != 0f || shadows != 0f || clarity != 0f
    private val colors = edit.colors.takeIf { it.isNotEmpty() }?.let(::ColorTable)
    private val look = edit.filter.takeIf { it != PhotoFilter.NONE && edit.filterStrength > 0 }
    private val lookContrast = ContrastTable(edit.filter.contrast)
    private val curves = edit.curves.takeIf { it.isNotEmpty() }?.let { curves ->
        val all = curveTable(curves[Channel.ALL].orEmpty())
        listOf(Channel.RED, Channel.GREEN, Channel.BLUE).map { channel ->
            val own = curveTable(curves[channel].orEmpty())
            FloatArray(256) { sample(own, 256, 1, all[it] * 255, 0f) }
        }
    }
    private val detail = Detail(sharpen = part(Tone.SHARPNESS), smooth = part(Tone.NOISE))

    val changesNothing = edit.tones.isEmpty() && colors == null && look == null && curves == null

    private fun part(tone: Tone) = edit.tone(tone) / 100f

    suspend fun apply(source: Bitmap): Bitmap {
        if (changesNothing) return source
        val out = createBitmap(source.width, source.height)
        val map = if (needsMap) LightMap.of(source) else null
        val width = source.width
        forBands(source.height) { top, rows ->
            val pixels = detail.read(source, top, rows)
            val pixel = Pixel()
            for (y in 0 until rows) {
                for (x in 0 until width) {
                    val at = y * width + x
                    val color = pixels[at]
                    if (alphaOf(color) != 0) pixels[at] = paint(pixel, color, x, top + y, source, map)
                }
            }
            out.setPixels(pixels, 0, width, 0, top, width, rows)
        }
        return out
    }

    private fun paint(pixel: Pixel, color: Int, x: Int, y: Int, source: Bitmap, map: LightMap?): Int {
        pixel.r = levels[redOf(color)]
        pixel.g = levels[greenOf(color)]
        pixel.b = levels[blueOf(color)]
        if (warmth != 0f || tint != 0f) pixel.warm(warmth, tint)
        val across = (x + 0.5f) / source.width
        val down = (y + 0.5f) / source.height
        if (map != null) local(pixel, map.at(across, down), color)
        if (saturation != 1f) pixel.saturate(saturation)
        if (vibrance != 0f) pixel.vibrance(vibrance)
        pixel.clamp()
        colors?.apply(pixel)
        look?.let { pixel.filter(it, lookContrast, edit.filterStrength / 100f) }
        curves?.let { (red, green, blue) ->
            pixel.r = sample(red, 256, 1, pixel.r * 255, 0f)
            pixel.g = sample(green, 256, 1, pixel.g * 255, 0f)
            pixel.b = sample(blue, 256, 1, pixel.b * 255, 0f)
        }
        if (vignette != 0f) shade(pixel, across - 0.5f, down - 0.5f)
        if (grain != 0f) speckle(pixel, x, y, minOf(source.width, source.height))
        return pixel.argb(alphaOf(color))
    }

    private fun local(pixel: Pixel, around: Float, color: Int) {
        val change = shadows * (1 - smooth(0f, 0.6f, around)) + highlights * smooth(0.4f, 1f, around)
        if (change != 0f) pixel.relight(2f.pow(change * 1.4f))
        if (clarity != 0f) {
            val here = luma(redOf(color) / 255f, greenOf(color) / 255f, blueOf(color) / 255f)
            val more = (here - around) * clarity * 0.7f * (1 - smooth(0.7f, 1f, here))
            pixel.add(more, more, more)
        }
    }

    /** Above 0 the corners get darker, below 0 brighter. */
    private fun shade(pixel: Pixel, dx: Float, dy: Float) {
        val far = smooth(0.35f, 1.05f, sqrt(dx * dx + dy * dy) * 1.414f) * vignette
        if (far > 0) pixel.scale(1 - far * 0.85f, 1 - far * 0.85f, 1 - far * 0.85f) else pixel.relight(1 - far * 1.5f)
    }

    private fun speckle(pixel: Pixel, x: Int, y: Int, shorter: Int) {
        val size = maxOf(1, shorter / 700)
        val hash = ((x / size) * 374761393 + (y / size) * 668265263).let { (it xor (it ushr 13)) * 1274126177 }
        val noise = (((hash xor (hash ushr 16)) and 1023) / 1023f - 0.5f) * grain
        pixel.add(noise, noise, noise)
    }
}
