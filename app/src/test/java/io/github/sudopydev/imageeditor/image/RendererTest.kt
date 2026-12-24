package io.github.sudopydev.imageeditor.image

import androidx.core.graphics.get
import io.github.sudopydev.imageeditor.edit.Edit
import io.github.sudopydev.imageeditor.edit.PhotoFilter
import io.github.sudopydev.imageeditor.edit.Tone
import io.github.sudopydev.imageeditor.finder
import io.github.sudopydev.imageeditor.grey
import io.github.sudopydev.imageeditor.person
import io.github.sudopydev.imageeditor.picture
import kotlin.math.abs
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RendererTest {
    private val renderer by lazy { Renderer(person(), finder(), { null }) }

    @Test
    fun `the same edit is not drawn twice, and a new one is`() = runTest {
        val edit = Edit().with(Tone.NOISE, 40)
        val first = renderer.preview(edit)
        assertSame(first, renderer.preview(edit))
        assertNotSame(first, renderer.preview(edit.with(Tone.WARMTH, 60)))
        assertNotSame(first, renderer.preview(edit.with(Tone.NOISE, 80)))
    }

    @Test
    fun `kept steps look the same as drawing everything at once`() = runTest {
        val edit = Edit(filter = PhotoFilter.CINEMA).with(Tone.NOISE, 40).with(Tone.SHARPNESS, 50).with(Tone.CLARITY, 40)
        renderer.preview(edit.with(Tone.CLARITY, 10))
        val kept = renderer.preview(edit)
        val whole = ColorEngine(edit).apply(person())
        for (y in 0 until whole.height step 7) {
            for (x in 0 until whole.width step 7) {
                assertTrue("at $x, $y", listOf(0, 8, 16).all { abs((kept[x, y] shr it and 255) - (whole[x, y] shr it and 255)) <= 3 })
            }
        }
    }

    @Test
    fun `the small picture of a wide photo is still sharp in a square card`() = runTest {
        val wide = Renderer(picture(1200, 600) { x, _ -> grey(x % 256) }, finder(), { null })
        assertEquals(480, wide.thumbnail(Edit()).height)
    }
}
