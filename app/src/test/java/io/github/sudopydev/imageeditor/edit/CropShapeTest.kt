package io.github.sudopydev.imageeditor.edit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CropShapeTest {
    private val photo = PixelSize(400, 200)

    private fun CropBox.shape() = width * photo.width / (height * photo.height)

    @Test
    fun `every shape has the right sides and stays in the photo`() {
        for (shape in CropShape.entries.filter { it.across > 0 }) {
            val box = CropBox(0.6f, 0f, 1f, 1f).shapedAs(shape.ratioIn(photo))
            assertEquals(shape.name, shape.across.toFloat() / shape.down, box.shape(), 0.01f)
            assertTrue(shape.name, box.left >= 0 && box.top >= 0 && box.right <= 1.0001f && box.bottom <= 1.0001f)
        }
    }

    @Test
    fun `a corner pulled far away keeps the shape and the photo's edge`() {
        val ratio = CropShape.SQUARE.ratioIn(photo)
        val start = CropBox().shapedAs(ratio)
        for (handle in CropHandle.entries - CropHandle.MOVE) {
            for ((dx, dy) in listOf(2f to 2f, -2f to -2f, 0.1f to -0.05f)) {
                val box = start.dragged(handle, dx, dy, ratio)
                assertEquals("$handle", 1f, box.shape(), 0.02f)
                assertTrue("$handle $box", box.left >= -0.001f && box.top >= -0.001f && box.right <= 1.001f && box.bottom <= 1.001f)
            }
        }
    }

    @Test
    fun `a free crop never closes`() {
        val box = CropBox().dragged(CropHandle.LEFT, 5f, 0f, null)
        assertTrue(box.width >= 0.049f)
    }

    @Test
    fun `moving the box keeps its size`() {
        val box = CropBox(0.2f, 0.2f, 0.6f, 0.6f).dragged(CropHandle.MOVE, 3f, -3f, null)
        assertEquals(
            CropBox(0.6f, 0f, 1f, 0.4f).toString(),
            box.let {
                CropBox(round(it.left), round(it.top), round(it.right), round(it.bottom))
            }.toString()
        )
    }

    private fun round(value: Float) = Math.round(value * 1000) / 1000f
}
