package io.github.sudopydev.imageeditor.image

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.get
import io.github.sudopydev.imageeditor.edit.Edit
import io.github.sudopydev.imageeditor.edit.Retouch
import io.github.sudopydev.imageeditor.edit.RetouchTool
import io.github.sudopydev.imageeditor.edit.Spot
import io.github.sudopydev.imageeditor.finder
import io.github.sudopydev.imageeditor.grey
import io.github.sudopydev.imageeditor.picture
import kotlin.math.abs
import kotlin.math.hypot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RetouchTest {
    private val middle = listOf(Spot(0.5f, 0.5f))

    /** Stripes with a red dot in the middle. */
    private fun stripes(side: Int, dot: Boolean) = picture(side, side) { x, y ->
        val far = hypot(x - side / 2f, y - side / 2f) / side
        if (dot && far < 0.05f) {
            Color.RED
        } else if ((y * 20 / side) % 2 == 0) {
            grey(80)
        } else {
            grey(180)
        }
    }

    private suspend fun retouched(photo: Bitmap, retouch: Retouch) =
        Renderer(photo, finder(), { null }).preview(Edit(retouch = listOf(retouch)))

    @Test
    fun `remove fills the hole with the pattern around it`() = runTest {
        val clean = stripes(200, dot = false)
        val result = retouched(stripes(200, dot = true), Retouch(RetouchTool.REMOVE, middle, 0.07f))
        val wrong = (86..114).flatMap { x -> (86..114).map { y -> abs(Color.red(result[x, y]) - Color.red(clean[x, y])) } }
        assertTrue("average ${wrong.average()}", wrong.average() < 14)
    }

    @Test
    fun `heal takes the color of what is around`() = runTest {
        val photo = picture(200, 200) { x, y -> if (hypot(x - 100f, y - 100f) < 6) Color.BLACK else grey(100 + x / 4) }
        val result = retouched(photo, Retouch(RetouchTool.HEAL, middle, 0.05f))
        assertEquals(125f, Color.red(result[100, 100]).toFloat(), 6f)
        assertEquals("far away nothing changes", Color.red(photo[20, 20]), Color.red(result[20, 20]))
    }

    @Test
    fun `clone copies from the chosen place`() = runTest {
        val photo = picture(200, 200) { x, _ -> if (x < 100) Color.BLUE else Color.GREEN }
        val result = retouched(photo, Retouch(RetouchTool.CLONE, listOf(Spot(0.8f, 0.5f)), 0.05f, source = Spot(0.2f, 0.5f)))
        assertEquals(Color.BLUE, result[160, 100])
        assertEquals(Color.GREEN, result[185, 100])
    }

    @Test
    fun `blur and pixelate hide a number for good`() = runTest {
        val photo = picture(400, 400) { x, y -> if ((x / 4 + y / 4) % 2 == 0) Color.BLACK else Color.WHITE }
        for (tool in listOf(RetouchTool.BLUR, RetouchTool.PIXELATE)) {
            val result = retouched(photo, Retouch(tool, middle, 0.2f))
            val seen = (180..220).map { Color.red(result[it, 200]) }
            assertTrue("$tool ${seen.min()} ${seen.max()}", seen.max() - seen.min() < 60)
            assertEquals(photo[10, 10], result[10, 10])
        }
    }

    @Test
    fun `the saved photo has the same fill as the preview`() = runTest {
        val edit = Edit(retouch = listOf(Retouch(RetouchTool.REMOVE, middle, 0.07f)))
        val renderer = Renderer(stripes(200, dot = true), finder(), { null })
        val small = renderer.preview(edit)
        val big = renderer.export(stripes(800, dot = true), edit, longest = null)
        assertEquals(800, big.width)
        val wrong = (90..110).map { abs(Color.red(small[it, it]) - Color.red(big[it * 4 + 2, it * 4 + 2])) }
        assertTrue("average ${wrong.average()}", wrong.average() < 30)
        assertTrue((90..110).none { Color.red(big[it * 4, 400]) - Color.green(big[it * 4, 400]) > 60 })
    }

    @Test
    fun `a hole over the whole photo does not crash`() = runTest {
        val line = (0..10).map { Spot(it / 10f, 0.5f) }
        for (tool in RetouchTool.entries) retouched(stripes(60, dot = true), Retouch(tool, line, 0.9f, source = Spot(0f, 0f)))
        for (tool in RetouchTool.entries) {
            retouched(
                stripes(60, dot = true),
                Retouch(tool, listOf(Spot(-3f, 9f)), 0.1f, source = Spot(2f, 2f))
            )
        }
    }
}
