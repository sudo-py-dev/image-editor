package io.github.sudopydev.imageeditor.editor

import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.core.graphics.get
import androidx.test.core.app.ApplicationProvider
import io.github.sudopydev.imageeditor.MainThread
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.crash.CrashLog
import io.github.sudopydev.imageeditor.edit.Background
import io.github.sudopydev.imageeditor.edit.ColorStop
import io.github.sudopydev.imageeditor.edit.DrawLayer
import io.github.sudopydev.imageeditor.edit.Frame
import io.github.sudopydev.imageeditor.edit.FrameStyle
import io.github.sudopydev.imageeditor.edit.Gradient
import io.github.sudopydev.imageeditor.edit.PhotoLayer
import io.github.sudopydev.imageeditor.edit.Solid
import io.github.sudopydev.imageeditor.edit.Spot
import io.github.sudopydev.imageeditor.edit.TextLayer
import io.github.sudopydev.imageeditor.edit.Tone
import io.github.sudopydev.imageeditor.files.EditStore
import io.github.sudopydev.imageeditor.files.FileType
import io.github.sudopydev.imageeditor.finder
import io.github.sudopydev.imageeditor.person
import io.github.sudopydev.imageeditor.resource
import io.github.sudopydev.imageeditor.settings.Settings
import io.github.sudopydev.imageeditor.ui.Mixer
import java.io.File
import java.io.InputStream
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class EditorViewModelTest {
    @get:Rule val folder = TemporaryFolder()

    private val thread = StandardTestDispatcher()

    @get:Rule val main = MainThread(thread)
    private val scope = TestScope(thread)
    private val log by lazy { CrashLog(File(folder.root, "log")) }
    private val store by lazy { EditStore(folder.newFolder(), io = thread) }
    private var next: () -> InputStream? = { resource("cat.jpg") } // why: a test chooses what the next photo is

    private suspend fun editor(photo: String = "person.png", id: String? = null): EditorViewModel {
        val needs = EditorNeeds(store, log, ::finder, { next() }, CoroutineScope(thread), thread)
        return EditorViewModel(id ?: store.create { resource(photo) }, needs).also { scope.advanceUntilIdle() }
    }

    private fun test(block: suspend TestScope.() -> Unit) = scope.runTest(testBody = block)

    @Test
    fun `steps are kept without pressing Save, and undo is kept too`() = test {
        val id = store.create { resource("person.png") }
        val editor = editor(id = id)
        editor.step { it.with(Tone.WARMTH, 40) }
        editor.step { it.with(Tone.CONTRAST, 20) }
        editor.undo()
        advanceUntilIdle()
        val again = editor(id = id).state.value.edit
        assertEquals(40, again.tone(Tone.WARMTH))
        assertEquals(0, again.tone(Tone.CONTRAST))
    }

    @Test
    fun `an old save never wins over a new one`() = test {
        val id = store.create { resource("person.png") }
        val editor = editor(id = id)
        editor.saveNow()
        for (value in 1..20) editor.step { it.with(Tone.WARMTH, value) }
        editor.saveNow()
        advanceUntilIdle()
        assertEquals(20, store.load(id).tone(Tone.WARMTH))
    }

    @Test
    fun `leaving the editor while it saves does not lose the copy`() = test {
        val editor = editor()
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        editor.export(SaveChoice(FileType.PNG, null), share = true, Exporter(context, { Settings() }, io = thread))
        androidx.lifecycle.ViewModelStore().apply { put("editor", editor) }.clear()
        advanceUntilIdle()
        assertEquals(1, File(context.cacheDir, "shared").list()?.size)
    }

    @Test
    fun `a selected text that was undone is not selected any more`() = test {
        val editor = editor()
        editor.open(Tab.ADD)
        editor.addLayer { TextLayer(it, "Hi") }
        assertTrue(editor.state.value.tools.selected != null)
        editor.undo()
        assertEquals(null, editor.state.value.tools.selected)
    }

    @Test
    fun `a broken second photo gives a clear message and changes nothing`() = test {
        val editor = editor()
        next = { "no photo".byteInputStream() }
        editor.addPhoto(Uri.EMPTY, asBackground = false)
        assertEquals(EditorEvent.Message(R.string.not_a_photo), editor.events.first())
        next = { throw SecurityException("not allowed") }
        editor.addPhoto(Uri.EMPTY, asBackground = true)
        assertEquals(EditorEvent.Message(R.string.something_wrong), editor.events.first())
        assertFalse(editor.state.value.canUndo)
        assertTrue(log.last().orEmpty().contains("SecurityException"))
    }

    @Test
    fun `a second photo is a layer and comes back`() = test {
        val id = store.create { resource("person.png") }
        val editor = editor(id = id)
        editor.addPhoto(Uri.EMPTY, asBackground = false)
        advanceUntilIdle()
        val layer = editor(id = id).state.value.edit.layers.single() as PhotoLayer
        assertTrue(store.photo(id, layer.file).exists())
    }

    @Test
    fun `with no person the brush is given and the message says why`() = test {
        val editor = editor("rocket.jpg")
        editor.open(Tab.CUTOUT)
        editor.background(Background.NONE)
        assertEquals(EditorEvent.Message(R.string.no_person), editor.events.first())
        assertEquals(MaskBrush.KEEP, editor.state.value.tools.maskBrush)
        editor.paint(listOf(Spot(0.4f, 0.5f), Spot(0.6f, 0.5f)))
        advanceUntilIdle()
        val picture = requireNotNull(editor.state.value.picture)
        assertEquals(255, Color.alpha(picture[picture.width / 2, picture.height / 2]))
        assertEquals(0, Color.alpha(picture[3, 3]))
    }

    @Test
    fun `X takes away only what this tool did, and the message can bring it back`() = test {
        val id = store.create { resource("person.png") }
        val editor = editor(id = id)
        editor.step { it.with(Tone.WARMTH, 40) }
        editor.open(Tab.ADJUST)
        editor.step { it.with(Tone.CONTRAST, 20) }
        editor.live { it.with(Tone.TINT, 7) }
        assertTrue(editor.state.value.changed)
        editor.close(keep = false)
        assertEquals(40, editor.state.value.edit.tone(Tone.WARMTH))
        assertEquals(0, editor.state.value.edit.tone(Tone.CONTRAST))
        assertEquals(null, editor.state.value.tools.tab)
        val removed = (editor.events.first() as EditorEvent.Cancelled).removed
        editor.step { removed }
        advanceUntilIdle()
        val again = editor(id = id).state.value.edit
        assertEquals(listOf(40, 20, 7), listOf(Tone.WARMTH, Tone.CONTRAST, Tone.TINT).map(again::tone))
    }

    @Test
    fun `Done keeps the changes, also a slider that is still moving`() = test {
        val editor = editor()
        editor.open(Tab.ADJUST)
        editor.live { it.with(Tone.CONTRAST, 20) }
        editor.close(keep = true)
        assertEquals(20, editor.state.value.edit.tone(Tone.CONTRAST))
        editor.undo()
        assertEquals(0, editor.state.value.edit.tone(Tone.CONTRAST))
    }

    @Test
    fun `a touch on a text opens it from the first page, and does nothing in another tool`() = test {
        val editor = editor()
        editor.step { it.copy(layers = listOf(TextLayer(1, "Hi"))) }
        editor.open(Tab.FILTERS)
        editor.select(1)
        assertEquals(null, editor.state.value.tools.selected)
        editor.close(keep = true)
        editor.select(1)
        assertEquals(Tab.ADD to 1L, editor.state.value.tools.run { tab to selected })
    }

    @Test
    fun `an edit whose photo is gone says so`() = test { assertTrue(editor(id = "nothing").state.value.failed) }

    @Test
    fun `the saved copy has everything and the right type`() = test {
        val editor = editor()
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        val exporter = Exporter(context, { Settings() }, { LocalDateTime.of(2026, 1, 1, 1, 1, 1) }, thread)
        editor.background(Background.NONE)
        advanceUntilIdle()
        editor.export(SaveChoice(null, 128), share = true, exporter)
        val event = editor.events.first() as EditorEvent.Share
        assertEquals("see-through needs PNG", FileType.PNG, event.type)
        val saved = BitmapFactory.decodeFile(event.file.path)
        assertEquals(128 to 128, saved.width to saved.height)
        assertEquals(0, Color.alpha(saved[5, 5]))
        editor.background(Background.ORIGINAL)
        editor.export(SaveChoice(FileType.JPEG, null), share = false, exporter)
        assertEquals(EditorEvent.Message(R.string.saved_to_gallery), editor.events.first())
    }

    @Test
    fun `auto is one step and undo takes it back`() = test {
        val editor = editor("coffee.jpg")
        editor.auto()
        advanceUntilIdle()
        assertTrue(editor.state.value.edit.tones.isNotEmpty())
        editor.undo()
        assertTrue(editor.state.value.edit.tones.isEmpty())
    }

    @Test
    fun `leaving without a change does not save again, and leaving after one makes a new small picture`() = test {
        val id = store.create { resource("person.png") }
        val editor = editor(id = id)
        val saves = store.changes.value
        editor.saveNow()
        advanceUntilIdle()
        assertEquals(saves, store.changes.value)
        val before = store.thumbnail(id)
        editor.step { it.with(Tone.BRIGHTNESS, -80) }
        editor.saveNow()
        advanceUntilIdle()
        assertTrue(requireNotNull(before).getPixel(5, 5) != requireNotNull(store.thumbnail(id)).getPixel(5, 5))
    }

    @Test
    fun `the picture from the first screen is shown until the photo is ready`() = test {
        val first = person()
        val needs = EditorNeeds(store, log, ::finder, { next() }, CoroutineScope(thread), thread)
        val editor = EditorViewModel(store.create { resource("person.png") }, needs, first)
        assertSame(first, editor.state.value.first)
        advanceUntilIdle()
        assertNull(editor.state.value.first)
        assertNotNull(editor.state.value.picture)
    }

    @Test
    fun `a color goes to what the open tool works with, and moving a finger is one step`() = test {
        val editor = editor()
        editor.open(Tab.ADD)
        editor.addLayer { TextLayer(it, "Hello") }
        advanceUntilIdle()
        val before = editor.state.value.edit
        val gradient = Gradient(listOf(ColorStop(0f, Color.RED), ColorStop(1f, Color.BLUE)))
        for (angle in 0..90) editor.fillWith(gradient.copy(angle = angle))
        editor.done()
        assertEquals(gradient.copy(angle = 90), editor.state.value.fill)
        editor.undo()
        assertEquals(before, editor.state.value.edit)
        editor.tools { it.copy(selected = null, drawing = true) }
        editor.fillWith(gradient)
        editor.paint(listOf(Spot(0.1f, 0.1f), Spot(0.9f, 0.9f)))
        assertEquals(gradient, (editor.state.value.edit.layers.last() as DrawLayer).color)
        editor.open(Tab.CROP)
        assertNull(editor.state.value.fill)
    }

    @Test
    fun `a color from the photo goes to the open dot of a gradient, or is the whole color`() = test {
        val editor = editor()
        editor.open(Tab.FRAME)
        editor.step { it.copy(frame = Frame(FrameStyle.LINE)) }
        editor.tools { it.copy(mixer = Mixer(picking = true)) }
        editor.pick(Color.GREEN)
        assertEquals(Solid(Color.GREEN), editor.state.value.fill)
        editor.fillWith(Gradient(listOf(ColorStop(0f, Color.RED), ColorStop(1f, Color.BLUE))))
        editor.tools { it.copy(mixer = Mixer(dot = 1, dotOpen = true, picking = true)) }
        editor.pick(Color.GREEN)
        assertEquals(listOf(Color.RED, Color.GREEN), (editor.state.value.fill as Gradient).stops.map { it.color })
    }
}
