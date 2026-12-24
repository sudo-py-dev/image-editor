package io.github.sudopydev.imageeditor.image

import android.graphics.Color
import androidx.core.graphics.get
import io.github.sudopydev.imageeditor.edit.Channel
import io.github.sudopydev.imageeditor.edit.ColorRange
import io.github.sudopydev.imageeditor.edit.ColorShift
import io.github.sudopydev.imageeditor.edit.CurvePoint
import io.github.sudopydev.imageeditor.edit.Edit
import io.github.sudopydev.imageeditor.edit.PhotoFilter
import io.github.sudopydev.imageeditor.edit.Tone
import io.github.sudopydev.imageeditor.grey
import io.github.sudopydev.imageeditor.picture
import kotlin.math.abs
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ColorEngineTest {
    private fun Int.light() = Color.red(this) + Color.green(this) + Color.blue(this)

    private suspend fun one(color: Int, edit: Edit) = ColorEngine(edit).apply(picture(40, 40) { _, _ -> color })[20, 20]

    @Test
    fun `no change gives back the same picture`() = runTest {
        val photo = picture(4, 4) { _, _ -> Color.RED }
        assertSame(photo, ColorEngine(Edit()).apply(photo))
    }

    @Test
    fun `each light slider goes the right way`() = runTest {
        for (tone in listOf(Tone.BRIGHTNESS, Tone.EXPOSURE)) {
            assertTrue(tone.name, one(grey(100), Edit().with(tone, 50)).light() > 330)
            assertTrue(tone.name, one(grey(100), Edit().with(tone, -50)).light() < 270)
        }
        assertTrue(one(grey(60), Edit().with(Tone.SHADOWS, 80)).light() > 200)
        assertTrue(one(grey(220), Edit().with(Tone.HIGHLIGHTS, -80)).light() < 600)
        val warm = one(grey(128), Edit().with(Tone.WARMTH, 60))
        assertTrue(Color.red(warm) > Color.blue(warm) + 20)
    }

    @Test
    fun `saturation at the lowest is black and white`() = runTest {
        val color = one(Color.rgb(200, 80, 40), Edit().with(Tone.SATURATION, -100))
        assertTrue(abs(Color.red(color) - Color.blue(color)) <= 1)
    }

    @Test
    fun `a color slider changes only its own color`() = runTest {
        val edit = Edit(colors = mapOf(ColorRange.BLUE to ColorShift(saturation = -100)))
        val red = one(Color.rgb(200, 40, 40), edit)
        assertEquals(200f, Color.red(red).toFloat(), 2f)
        assertEquals(40f, Color.blue(red).toFloat(), 2f)
        val blue = one(Color.rgb(40, 80, 200), edit)
        assertTrue(Color.blue(blue) - Color.red(blue) < 60)
    }

    @Test
    fun `a filter at zero strength changes nothing and every filter works`() = runTest {
        val color = Color.rgb(180, 120, 90)
        assertEquals(color, one(color, Edit(filter = PhotoFilter.NOIR, filterStrength = 0)))
        for (filter in PhotoFilter.entries - PhotoFilter.NONE) assertTrue(filter.name, one(color, Edit(filter = filter)) != color)
    }

    @Test
    fun `a curve turned over makes a negative`() = runTest {
        val edit = Edit(curves = mapOf(Channel.ALL to listOf(CurvePoint(0f, 1f), CurvePoint(1f, 0f))))
        assertEquals(255f - 50, Color.red(one(grey(50), edit)).toFloat(), 2f)
    }

    @Test
    fun `see-through pixels stay see-through`() = runTest {
        assertEquals(0, Color.alpha(one(Color.TRANSPARENT, Edit().with(Tone.BRIGHTNESS, 90))))
    }

    @Test
    fun `sharpness makes an edge stronger and noise reduction makes grain weaker`() = runTest {
        val edge = picture(40, 40) { x, _ -> grey(if (x < 20) 100 else 150) }
        val sharp = ColorEngine(Edit().with(Tone.SHARPNESS, 100)).apply(edge)
        assertTrue(Color.red(sharp[19, 20]) < 95 && Color.red(sharp[20, 20]) > 155)
        val noisy = picture(40, 40) { x, y -> grey(if ((x + y) % 2 == 0) 120 else 130) }
        val calm = ColorEngine(Edit().with(Tone.NOISE, 100)).apply(noisy)
        assertTrue(abs(Color.red(calm[20, 20]) - Color.red(calm[21, 20])) < 5)
    }

    @Test
    fun `a big and a small copy get the same look`() = runTest {
        val edit = Edit().with(Tone.VIGNETTE, 80).with(Tone.CLARITY, 60).with(Tone.SHADOWS, 50)
        fun photo(side: Int) = picture(side, side) { x, y -> grey(60 + 130 * x / side + 40 * y / side) }
        val small = ColorEngine(edit).apply(photo(200))
        val big = ColorEngine(edit).apply(photo(800))
        for (at in listOf(0.1f, 0.5f, 0.85f)) {
            val a = Color.red(small[(at * 200).toInt(), (at * 200).toInt()]).toFloat()
            assertEquals(a, Color.red(big[(at * 800).toInt(), (at * 800).toInt()]).toFloat(), 4f)
        }
    }

    @Test
    fun `auto makes a dark photo brighter and leaves a good one almost alone`() {
        assertTrue(autoTones(picture(60, 60) { x, _ -> grey(10 + x) }).getValue(Tone.BRIGHTNESS) > 20)
        val good = autoTones(picture(256, 60) { x, _ -> grey(x) })
        assertTrue("$good", abs(good[Tone.BRIGHTNESS] ?: 0) < 12)
    }
}
