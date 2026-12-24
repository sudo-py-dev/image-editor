package io.github.sudopydev.imageeditor.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.Place
import io.github.sudopydev.imageeditor.edit.StickerLayer
import io.github.sudopydev.imageeditor.editor.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner

/** The buttons on the corners of a selected thing, in both directions of reading and on all screens. */
@RunWith(ParameterizedRobolectricTestRunner::class)
class HandlesTest(look: Look) : EditorPictures(look) {
    @Test
    fun `the corner makes it bigger and the bin deletes it`() = with(open("astronaut.jpg")) {
        open(Tab.ADD)
        addLayer { StickerLayer(it, "⭐", Place(0.5f, 0.5f, 0.4f)) }
        ready(this)
        compose.waitForIdle()
        // The photo is a square in the middle of its room, and the sticker is in the middle of the photo.
        val room = compose.onNodeWithContentDescription(text(R.string.photo)).fetchSemanticsNode().boundsInRoot
        val half = minOf(room.width, room.height) * 0.2f
        compose.onRoot().performTouchInput {
            swipe(room.center + Offset(half, half), room.center + Offset(half, half) * 1.6f)
        }
        compose.waitForIdle()
        val place = (state.value.edit.layers.single() as StickerLayer).place
        assertTrue("size ${place.size}", place.size in 0.45f..0.75f)
        assertEquals(0f, place.angle, 6f)
        assertEquals("only the size changes", 0.5f, place.x, 0.01f)
        compose.onNodeWithContentDescription(text(R.string.delete)).performClick()
        assertEquals(0, state.value.edit.layers.size)
        undo()
        assertEquals(place, (state.value.edit.layers.single() as StickerLayer).place)
    }
}
