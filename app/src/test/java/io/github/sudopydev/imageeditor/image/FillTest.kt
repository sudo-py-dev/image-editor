package io.github.sudopydev.imageeditor.image

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import io.github.sudopydev.imageeditor.collage.Collage
import io.github.sudopydev.imageeditor.collage.drawCollage
import io.github.sudopydev.imageeditor.edit.Background
import io.github.sudopydev.imageeditor.edit.ColorStop
import io.github.sudopydev.imageeditor.edit.Cutout
import io.github.sudopydev.imageeditor.edit.DrawLayer
import io.github.sudopydev.imageeditor.edit.Edit
import io.github.sudopydev.imageeditor.edit.Frame
import io.github.sudopydev.imageeditor.edit.FrameStyle
import io.github.sudopydev.imageeditor.edit.Gradient
import io.github.sudopydev.imageeditor.edit.Layer
import io.github.sudopydev.imageeditor.edit.Pen
import io.github.sudopydev.imageeditor.edit.Place
import io.github.sudopydev.imageeditor.edit.ShapeKind
import io.github.sudopydev.imageeditor.edit.ShapeLayer
import io.github.sudopydev.imageeditor.edit.Solid
import io.github.sudopydev.imageeditor.edit.Spot
import io.github.sudopydev.imageeditor.edit.TextLayer
import io.github.sudopydev.imageeditor.edit.TextLook
import io.github.sudopydev.imageeditor.finder
import io.github.sudopydev.imageeditor.person
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FillTest {
    private val redToBlue = Gradient(listOf(ColorStop(0f, Color.RED), ColorStop(1f, Color.BLUE)))

    private fun drawn(draw: (Canvas) -> Unit): Bitmap = createBitmap(400, 400).also { draw(Canvas(it)) }

    private fun drawn(layer: Layer) = drawn { LayerPainter { null }.draw(it, listOf(layer), 400f, 400f) }

    private fun assertRed(picture: Bitmap, x: Int, y: Int) = assertTrue(picture[x, y].let { Color.red(it) > Color.blue(it) + 90 })

    private fun assertBlue(picture: Bitmap, x: Int, y: Int) = assertTrue(picture[x, y].let { Color.blue(it) > Color.red(it) + 90 })

    /** The first and the last solid pixel in the middle row. */
    private fun assertRedToBlue(picture: Bitmap) {
        val solid = (0 until picture.width).filter { Color.alpha(picture[it, 200]) == 255 }
        assertRed(picture, solid.first() + 2, 200)
        assertBlue(picture, solid.last() - 2, 200)
    }

    @Test
    fun `a gradient goes over the whole text, shape and line`() {
        val place = Place(size = 0.3f)
        assertRedToBlue(drawn(TextLayer(1, "HHHH", redToBlue, look = TextLook.PLAIN, place = place)))
        assertRedToBlue(drawn(TextLayer(1, "  ", redToBlue, look = TextLook.BOX, place = place)))
        assertRedToBlue(drawn(ShapeLayer(1, ShapeKind.RECTANGLE, redToBlue, filled = true, place = place)))
        assertRedToBlue(drawn(DrawLayer(1, Pen.PEN, redToBlue, 0.05f, listOf(Spot(0.2f, 0.5f), Spot(0.8f, 0.5f)))))
    }

    @Test
    fun `text in a box is still one color that can be read`() {
        val dark = Gradient(listOf(ColorStop(0f, Color.BLACK), ColorStop(1f, Color.BLUE)))
        val picture = drawn(TextLayer(1, "HHHH", dark, look = TextLook.BOX, place = Place(size = 0.3f)))
        assertTrue((0 until 400).any { picture[it, 200] == Color.WHITE })
    }

    @Test
    fun `a gradient fills frames, collages and the background of a person`() = runTest {
        val frame = drawn { drawFrame(it, Frame(FrameStyle.LINE, redToBlue), 400f, 400f) }
        assertRed(frame, 2, 200)
        assertBlue(frame, 397, 200)
        val collage = drawn { drawCollage(it, Collage(color = redToBlue), 400f, 400f) }
        assertRed(collage, 2, 200)
        assertBlue(collage, 397, 200)
        val behind = Renderer(person(), finder(), { null }).preview(Edit(cutout = Cutout(Background.COLOR, redToBlue)))
        assertRed(behind, 2, 60)
        assertBlue(behind, behind.width - 3, 4)
    }

    @Test
    fun `the angle turns a gradient, and a round one starts in the middle`() {
        fun picture(gradient: Gradient) = drawn { drawCollage(it, Collage(color = gradient), 400f, 400f) }
        val down = picture(redToBlue.copy(angle = 90))
        assertRed(down, 200, 2)
        assertBlue(down, 200, 397)
        val round = picture(redToBlue.copy(round = true))
        assertRed(round, 200, 200)
        assertBlue(round, 2, 2)
        assertBlue(round, 397, 397)
    }

    @Test
    fun `a dot and a gradient with all colors in one place are drawn`() {
        val dot = drawn(DrawLayer(1, Pen.NEON, redToBlue.copy(angle = 90), 0.05f, listOf(Spot(0.5f, 0.5f))))
        assertEquals(255, Color.alpha(dot[200, 200]))
        val same = Gradient(List(3) { ColorStop(0.5f, Color.GREEN) })
        assertEquals(Color.GREEN, drawn { drawCollage(it, Collage(color = same), 400f, 400f) }[200, 200])
    }

    @Test
    fun `a new color does not change how a gradient looks, and two always stay`() {
        val three = redToBlue.more()
        assertEquals(ColorStop(0.5f, Color.rgb(127, 0, 127)), three.stops.last())
        assertEquals(redToBlue, three.without(2))
        assertEquals(redToBlue, redToBlue.without(0))
        assertEquals(listOf(Color.BLUE, Color.RED), redToBlue.turnedOver().sorted.map { it.color })
    }

    @Test
    fun `black or white is chosen by all colors`() {
        assertEquals(Color.BLACK, Solid(Color.YELLOW).contrast())
        assertEquals(Color.WHITE, redToBlue.contrast())
    }
}
