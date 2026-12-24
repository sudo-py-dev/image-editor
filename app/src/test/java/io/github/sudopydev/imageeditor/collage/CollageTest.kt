package io.github.sudopydev.imageeditor.collage

import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import io.github.sudopydev.imageeditor.MainThread
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.crash.CrashLog
import io.github.sudopydev.imageeditor.files.EditStore
import io.github.sudopydev.imageeditor.files.readPhoto
import io.github.sudopydev.imageeditor.picture
import io.github.sudopydev.imageeditor.resource
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CollageTest {
    @get:Rule val folder = TemporaryFolder()
    private val thread = StandardTestDispatcher()

    @get:Rule val main = MainThread(thread)

    @Test
    fun `every layout has a place for each photo and leaves no hole`() {
        for (count in FEWEST_PHOTOS..MOST_PHOTOS) {
            assertTrue(layoutsFor(count).size >= 2)
            assertEquals("two that look the same", layoutsFor(count).size, layoutsFor(count).map { it.toSet() }.distinct().size)
            for (cells in layoutsFor(count)) {
                assertEquals(count, cells.size)
                assertEquals(1f, cells.map { it.width() * it.height() }.sum(), 0.001f)
            }
        }
    }

    @Test
    fun `photos fill their places and the gap has its color`() {
        val colors = listOf(Color.RED, Color.BLUE)
        val photos = colors.map { color -> CollagePhoto(picture(30, 90) { _, _ -> color }) }
        val result = createBitmap(200, 200).also { drawCollage(Canvas(it), Collage(photos, gap = 50, corner = 0), 200f, 200f) }
        assertEquals(listOf(Color.RED, Color.WHITE, Color.BLUE), listOf(50, 100, 150).map { result[it, 100] })
        val swapped = createBitmap(200, 200).also { drawCollage(Canvas(it), Collage(photos).swapped(0, 1), 200f, 200f) }
        assertEquals(Color.BLUE, swapped[50, 100])
    }

    @Test
    fun `a color can be taken from any place of a collage`() {
        val collage = Collage(listOf(Color.RED, Color.BLUE).map { color -> CollagePhoto(picture(30, 90) { _, _ -> color }) }, gap = 50)
        val seen = listOf(50f, 100f, 150f, 900f).map { collage.colorAt(it, 100f, 200f, 200f) }
        assertEquals(listOf(Color.RED, Color.WHITE, Color.BLUE, Color.WHITE), seen)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `broken photos are left out, and the finished collage is a new edit`() {
        runTest(thread) {
            val store = EditStore(folder.newFolder(), io = thread)
            val names = mapOf("a" to "cat.jpg", "b" to "robolectric.properties", "c" to "coffee.jpg")
            val model =
                CollageViewModel(
                    store,
                    CrashLog(
                        File(folder.root, "log")
                    ),
                    CollageDraft(folder.newFolder(), thread),
                    folder.newFolder(),
                    { uri ->
                        names[uri.host]?.let(::resource)
                    },
                    thread
                )
            model.add(listOf("a", "b", "c", "gone").map { Uri.parse("content://$it/1") })
            advanceUntilIdle()
            assertEquals(2, model.state.value.collage.photos.size)
            assertEquals(R.string.photo_missing, model.state.value.message)
            model.change { it.copy(shape = CollageShape.STORY) }
            model.make()
            advanceUntilIdle()
            val made = readPhoto(store.original(requireNotNull(model.state.value.made)), 10_000_000)
            assertEquals(9f / 16, made.width.toFloat() / made.height, 0.01f)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `an unfinished collage is still there after the app was closed, and a finished one is not`() = runTest(thread) {
        val draft = CollageDraft(folder.newFolder(), thread)
        val store = EditStore(folder.newFolder(), io = thread)
        val cache = folder.newFolder()
        fun open() = CollageViewModel(store, CrashLog(File(folder.root, "log")), draft, cache, { resource("cat.jpg") }, thread)
        val first = open()
        first.add(List(3) { Uri.parse("content://photos/$it") })
        advanceUntilIdle()
        first.change { it.copy(gap = 70, photos = it.photos.map { photo -> photo.copy(focusX = 0.2f) }) }
        advanceUntilIdle()

        val again = open()
        advanceUntilIdle()
        assertEquals(3, again.state.value.collage.photos.size)
        assertEquals(70, again.state.value.collage.gap)
        assertEquals(0.2f, again.state.value.collage.photos.first().focusX)
        again.make()
        advanceUntilIdle()
        assertFalse(draft.exists())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `a broken draft opens as an empty collage`() = runTest(thread) {
        val place = folder.newFolder().also { File(it, "collage.json").writeText("{broken") }
        assertEquals(Collage(), CollageDraft(place, thread).load())
    }
}
