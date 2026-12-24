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
    fun `leaving a tool goes back to where it was opened, and redo brings its steps`() {
        val history = History().done(bright).done(warm).done(warm.with(Tone.TINT, 5)).live(Edit())
        val back = history.backTo(bright)
        assertEquals(bright, back.now)
        assertEquals(warm, back.redo().now)
        assertEquals(Edit(), back.undo().now)
    }

    @Test
    fun `leaving a tool works after more steps than are kept`() {
        val history = (1..150).fold(History().done(bright)) { now, value -> now.done(bright.with(Tone.TINT, value % 100 + 1)) }
        assertEquals(bright, history.backTo(bright).now)
    }

    @Test
    fun `nothing changed is not a step`() = assertFalse(History().done(Edit()).canUndo)
}
