package io.github.sudopydev.imageeditor.files

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import io.github.sudopydev.imageeditor.edit.ColorStop
import io.github.sudopydev.imageeditor.edit.Edit
import io.github.sudopydev.imageeditor.edit.Frame
import io.github.sudopydev.imageeditor.edit.FrameStyle
import io.github.sudopydev.imageeditor.edit.Gradient
import io.github.sudopydev.imageeditor.edit.Solid
import io.github.sudopydev.imageeditor.edit.TextLayer
import io.github.sudopydev.imageeditor.edit.Tone
import io.github.sudopydev.imageeditor.editor.Exporter
import io.github.sudopydev.imageeditor.grey
import io.github.sudopydev.imageeditor.photo
import io.github.sudopydev.imageeditor.picture
import io.github.sudopydev.imageeditor.resource
import java.io.ByteArrayInputStream
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EditStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val clock = object : Clock() {
        private var now = 1_000L // why: each question for the time is one step later

        override fun instant(): Instant = Instant.ofEpochMilli(now++)

        override fun getZone() = ZoneOffset.UTC

        override fun withZone(zone: java.time.ZoneId) = this
    }
    private val store by lazy { EditStore(folder.root, clock) }

    private suspend fun create() = store.create { resource("person.png") }

    @Test
    fun `an edit comes back the same after the app was closed`() = runTest {
        val id = create()
        val edit = Edit(layers = listOf(TextLayer(1, "שלום \"world\"\n:)"))).with(Tone.WARMTH, -30)
        store.save(id, edit, thumbnail = null)
        assertEquals(edit, EditStore(folder.root).load(id))
    }

    @Test
    fun `gradients come back, and colors from before gradients still open`() = runTest {
        val id = create()
        val gradient = Gradient(listOf(ColorStop(0f, -1), ColorStop(1f, -65536)), angle = 45, round = true)
        val edit = Edit(frame = Frame(FrameStyle.LINE, gradient), layers = listOf(TextLayer(1, "a", Solid(-65536))))
        store.save(id, edit, thumbnail = null)
        assertEquals(edit, store.load(id))
        File(folder.root, "$id/edit.json").writeText("""{"frame":{"style":"LINE","color":-65536}}""")
        assertEquals(Edit(frame = Frame(FrameStyle.LINE, Solid(-65536))), store.load(id))
        for (broken in listOf("\"red\"", "{}", """{"stops":[]}""", "null", "[1]")) {
            File(folder.root, "$id/edit.json").writeText("""{"frame":{"style":"LINE","color":$broken}}""")
            assertEquals(broken, Edit(), store.load(id))
        }
    }

    @Test
    fun `broken steps open as a clean photo`() = runTest {
        val id = create()
        for (broken in listOf("", "{", "[]", """{"tones":{"NOPE":1}}""", "\u0000\u0000")) {
            File(folder.root, "$id/edit.json").writeText(broken)
            assertEquals(broken, Edit(), store.load(id))
        }
    }

    @Test
    fun `empty, broken and missing files are not photos and leave nothing behind`() {
        val inputs = listOf(ByteArray(0), "hello".toByteArray(), resource("person.png").readBytes().copyOf(20))
        for (input in inputs) assertThrows(NotAPhoto::class.java) { runTest { store.create { ByteArrayInputStream(input) } } }
        assertThrows(java.io.IOException::class.java) { runTest { store.create { null } } }
        assertEquals(0, folder.root.list()?.size)
    }

    @Test
    fun `a photo cut off in the middle does not crash`() {
        val file = folder.newFile().apply { writeBytes(resource("cat.jpg").readBytes().copyOf(9_000)) }
        try {
            readPhoto(file, 1_000_000)
        } catch (_: java.io.IOException) {
            // A clear error is fine too.
        }
    }

    @Test
    fun `a big photo is read smaller`() {
        val photo = readPhoto(folder.newFile().photo(picture(1000, 500) { _, _ -> grey(9) }), 50_000)
        assertTrue("${photo.width} x ${photo.height}", photo.width * photo.height <= 51_000 && photo.width in 300..320)
    }

    @Test
    fun `a huge photo is read as big as the phone can hold`() {
        val file = folder.newFile()
        val huge = createBitmap(9000, 7000, Bitmap.Config.RGB_565)
        file.outputStream().use { huge.compress(Bitmap.CompressFormat.JPEG, 50, it) }
        huge.recycle()
        val photo = readPhoto(file, Exporter.MOST_PIXELS)
        assertTrue("${photo.width} x ${photo.height}", photo.width.toLong() * photo.height in 45_000_000L..Exporter.MOST_PIXELS)
    }

    @Test
    fun `undo brings a deleted edit back, until the trash is emptied`() = runTest {
        val id = create()
        store.delete(id)
        assertTrue(store.list().isEmpty())
        store.restore(id)
        assertEquals(listOf(id), store.list().map { it.id })
        store.delete(id)
        store.emptyTrash()
        store.restore(id)
        assertTrue(store.list().isEmpty())
    }

    @Test
    fun `only the last ten edits are kept, and the newest is one of them`() = runTest {
        repeat(10) { n -> File(folder.root, "${create()}/original").setLastModified(Duration.ofDays(n + 1L).toMillis()) }
        val newest = create()
        val ids = store.list().map { it.id }
        assertEquals(10, ids.size)
        assertEquals(newest, ids.first())
        assertFalse("1000" in ids)
    }

    @Test
    fun `saving to a deleted edit does not bring it back`() = runTest {
        val id = create()
        store.delete(id)
        store.save(id, Edit(), null)
        assertTrue(store.list().isEmpty())
    }
}
