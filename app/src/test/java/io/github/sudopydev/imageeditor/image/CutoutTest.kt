package io.github.sudopydev.imageeditor.image

import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.core.graphics.get
import io.github.sudopydev.imageeditor.edit.Background
import io.github.sudopydev.imageeditor.edit.Cutout
import io.github.sudopydev.imageeditor.edit.Edit
import io.github.sudopydev.imageeditor.edit.MaskStroke
import io.github.sudopydev.imageeditor.edit.Solid
import io.github.sudopydev.imageeditor.edit.Spot
import io.github.sudopydev.imageeditor.finder
import io.github.sudopydev.imageeditor.grey
import io.github.sudopydev.imageeditor.person
import io.github.sudopydev.imageeditor.picture
import io.github.sudopydev.imageeditor.resource
import kotlin.math.abs
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CutoutTest {
    /** The mask in the test folder was made by Google's own MediaPipe library with the same photo. */
    @Test
    fun `the person finder gives the same answer as Google's library`() = runTest {
        val expected = resource("person_mask.png").use { BitmapFactory.decodeStream(it) }
        val found = finder().find(person())
        val wrong = found.indices.map { abs(found[it] - Color.red(expected[it % 256, it / 256]) / 255f) }
        assertTrue("average ${wrong.average()}", wrong.average() < 0.01)
    }

    @Test
    fun `no background keeps the person and leaves the rest empty`() = runTest {
        val renderer = Renderer(person(), finder(), { null })
        val result = renderer.preview(Edit(cutout = Cutout(Background.NONE)))
        assertEquals(255, Color.alpha(result[115, 60]))
        assertEquals(0, Color.alpha(result[30, 60]))
    }

    /** A JPEG has no see-through pixels, and Android remembers that in the picture itself. */
    @Test
    fun `no background also works for a JPEG`() = runTest {
        val photo = resource("astronaut.jpg").use { BitmapFactory.decodeStream(it) }
        val result = Renderer(photo, finder(), { null }).preview(Edit(cutout = Cutout(Background.NONE)))
        assertTrue(result.hasAlpha())
        assertEquals(0, Color.alpha(result[60, 120]))
    }

    @Test
    fun `a photo with no person says so, and a painted part stays`() = runTest {
        val renderer = Renderer(picture(200, 200) { x, _ -> grey(x) }, finder(), { null })
        val edit = Edit(cutout = Cutout(Background.COLOR, Solid(Color.RED)))
        assertFalse(renderer.hasSubject(edit))
        val painted = edit.copy(cutout = edit.cutout.copy(strokes = listOf(MaskStroke(listOf(Spot(0.5f, 0.5f)), 0.2f, keep = true))))
        val result = renderer.preview(painted)
        assertEquals(grey(100), result[100, 100])
        assertEquals(Color.RED, result[10, 10])
    }
}
