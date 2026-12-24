package io.github.sudopydev.imageeditor.edit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class HistoryTest {
    private val bright = Edit().with(Tone.BRIGHTNESS, 20)
    private val warm = bright.with(Tone.WARMTH, 10)

    @Test
    fun `undo and redo walk through the steps`() {
        val history = History().done(bright).done(warm)
        assertEquals(bright, history.undo().now)
        assertEquals(warm, history.undo().redo().now)
        assertEquals(Edit(), history.undo().undo().now)
    }

    @Test
    fun `one move of a slider is one step`() {
        val history = (1..20).fold(History()) { now, value -> now.live(Edit().with(Tone.BRIGHTNESS, value)) }.done()
        assertEquals(20, history.now.tone(Tone.BRIGHTNESS))
        assertEquals(Edit(), history.undo().now)
        assertFalse(history.undo().canUndo)
    }

    @Test
    fun `a new step after undo forgets the old future`() = assertFalse(History().done(bright).undo().done(warm).canRedo)

    @Test
    fun `nothing changed is not a step`() = assertFalse(History().done(Edit()).canUndo)
}
