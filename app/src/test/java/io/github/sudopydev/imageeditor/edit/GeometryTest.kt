package io.github.sudopydev.imageeditor.edit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GeometryTest {
    private val photo = PixelSize(400, 200)

    private fun Geometry.map(x: Float, y: Float) = floatArrayOf(x, y).also(matrix(photo)::mapPoints).toList()

    private fun assertAt(x: Float, y: Float, real: List<Float>) {
        assertEquals(x, real[0], 0.5f)
        assertEquals(y, real[1], 0.5f)
    }

    @Test
    fun `turning left moves the top right corner to the top left`() {
        val turned = Geometry().turnedLeft()
        assertEquals(PixelSize(200, 400), turned.outputSize(photo))
        assertAt(0f, 0f, turned.map(400f, 0f))
        assertAt(0f, 400f, turned.map(0f, 0f))
    }

    @Test
    fun `four turns give the same photo`() {
        val start = Geometry(mirrored = true, straighten = 5f, tiltUp = 30, tiltAcross = -10, crop = CropBox(0.1f, 0.2f, 0.7f, 0.9f))
        val turned = (1..4).fold(start) { now, _ -> now.turnedLeft() }
        assertAt(start.map(50f, 60f)[0], start.map(50f, 60f)[1], turned.map(50f, 60f))
    }

    /** The picture after a turn must be the picture before it, only turned. */
    @Test
    fun `a turn keeps mirror, tilt and crop on the same part of the photo`() {
        val start = Geometry(mirrored = true, straighten = 8f, tiltUp = 40, crop = CropBox(0.1f, 0.2f, 0.7f, 0.9f))
        val before = start.map(150f, 90f)
        val after = start.turnedLeft().map(150f, 90f)
        assertAt(before[1], start.outputSize(photo).width - before[0], after)
    }

    @Test
    fun `mirror after straighten only mirrors what is seen`() {
        val start = Geometry(straighten = 10f, tiltAcross = 30, crop = CropBox(0.2f, 0f, 0.9f, 1f))
        val before = start.map(120f, 80f)
        assertAt(start.outputSize(photo).width - before[0], before[1], start.mirror().map(120f, 80f))
    }

    @Test
    fun `straighten and tilt never show an empty corner`() {
        for (geometry in listOf(
            Geometry(straighten = 45f),
            Geometry(straighten = -20f, tiltUp = 100),
            Geometry(tiltAcross = -100, straighten = 7f)
        )) {
            val back = android.graphics.Matrix().also { geometry.matrix(photo).invert(it) }
            for ((x, y) in listOf(0f to 0f, 400f to 0f, 0f to 200f, 400f to 200f)) {
                val source = floatArrayOf(x, y).also(back::mapPoints)
                assertTrue("$geometry $x $y", source[0] in -0.5f..400.5f && source[1] in -0.5f..200.5f)
            }
        }
    }

    @Test
    fun `text stays on the same part of the photo after a crop`() {
        val edit = Edit(layers = listOf(TextLayer(1, "Hi", place = Place(0.75f, 0.5f, 0.2f))))
        val cropped = edit.withGeometry(Geometry(crop = CropBox(0.5f, 0f, 1f, 1f)), photo)
        val place = (cropped.layers.single() as TextLayer).place
        assertEquals(0.5f, place.x, 0.01f)
        assertEquals(0.5f, place.y, 0.01f)
        assertEquals(0.2f, place.size, 0.01f)
    }

    @Test
    fun `mirroring moves text to the other side but does not turn it around`() {
        val edit = Edit(layers = listOf(TextLayer(1, "Hi", place = Place(0.25f, 0.5f))))
        val place = (edit.withGeometry(Geometry().mirror(), photo).layers.single() as TextLayer).place
        assertEquals(0.75f, place.x, 0.01f)
        assertEquals(0f, place.angle, 0.1f)
    }

    @Test
    fun `turning the photo turns the text with it`() {
        val edit = Edit(layers = listOf(TextLayer(1, "Hi", place = Place(0.25f, 0.5f))))
        val place = (edit.withGeometry(Geometry().turnedLeft(), photo).layers.single() as TextLayer).place
        assertEquals(-90f, place.angle, 0.1f)
        assertEquals(0.75f, place.y, 0.01f)
    }
}
