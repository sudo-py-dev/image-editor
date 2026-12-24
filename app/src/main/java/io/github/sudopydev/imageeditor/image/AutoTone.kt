package io.github.sudopydev.imageeditor.image

import android.graphics.Bitmap
import io.github.sudopydev.imageeditor.edit.PixelSize
import io.github.sudopydev.imageeditor.edit.Tone
import kotlin.math.ln
import kotlin.math.roundToInt

/** Looks at the photo once and sets normal sliders, so the person sees what changed and can fine tune it. */
fun autoTones(bitmap: Bitmap): Map<Tone, Int> {
    val size = PixelSize(bitmap.width, bitmap.height).fitted(200)
    val pixels = IntArray(size.width * size.height)
    bitmap.shrunk(size.width, size.height).getPixels(pixels, 0, size.width, 0, 0, size.width, size.height)
    val seen = pixels.filter { alphaOf(it) > 128 }
    if (seen.isEmpty()) return emptyMap()

    val light = seen.map { luma(redOf(it) / 255f, greenOf(it) / 255f, blueOf(it) / 255f) }.sorted()
    fun level(part: Float) = light[(part * light.lastIndex).roundToInt()]
    val middle = level(0.5f).coerceIn(0.05f, 0.95f)
    val range = level(0.98f) - level(0.02f)
    val color = seen.map { maxOf(redOf(it), greenOf(it), blueOf(it)) - minOf(redOf(it), greenOf(it), blueOf(it)) }.average() / 255
    val cast = seen.map { redOf(it) - blueOf(it) }.average() / 255

    val brightness = (ln(ln(middle) / ln(0.46f)) / ln(2f) * 55).coerceIn(-35f, 45f)
    return mapOf(
        Tone.BRIGHTNESS to brightness,
        Tone.CONTRAST to ((0.92f - range) * 60).coerceIn(0f, 30f),
        Tone.SHADOWS to ((0.12f - level(0.15f)) * 200).coerceIn(0f, 25f),
        Tone.HIGHLIGHTS to ((level(0.9f) - 0.88f) * -250).coerceIn(-30f, 0f),
        Tone.VIBRANCE to ((0.32 - color) * 90).toFloat().coerceIn(0f, 25f),
        Tone.WARMTH to (-cast * 40).toFloat().coerceIn(-12f, 12f)
    ).mapValues { it.value.roundToInt() }.filterValues { it != 0 }
}
