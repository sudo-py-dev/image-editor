package io.github.sudopydev.imageeditor.home

import android.graphics.Color
import android.net.Uri
import io.github.sudopydev.imageeditor.MainThread
import io.github.sudopydev.imageeditor.crash.CrashLog
import io.github.sudopydev.imageeditor.edit.Edit
import io.github.sudopydev.imageeditor.files.EditStore
import io.github.sudopydev.imageeditor.picture
import io.github.sudopydev.imageeditor.resource
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class HomeViewModelTest {
    @get:Rule val folder = TemporaryFolder()
    private val thread = StandardTestDispatcher()

    @get:Rule val main = MainThread(thread)

    private val store by lazy { EditStore(folder.newFolder(), io = thread) }
    private val home by lazy { HomeViewModel(store, CrashLog(File(folder.root, "log")), { resource("cat.jpg") }) }

    @Test
    fun `a photo that is ready is not lost when an older one was just opened`() = runTest(thread) {
        home.open(Uri.EMPTY)
        advanceUntilIdle()
        home.opened("an older one")
        val ready = home.state.value.ready
        assertNotNull(ready)
        home.opened(ready.orEmpty())
        assertNull(home.state.value.ready)
    }

    private fun shown() = home.state.value.recent.orEmpty().map { it.picture }

    @Test
    fun `a save that ends after going back still shows its picture`() = runTest(thread) {
        val id = store.create { resource("cat.jpg") }
        val watching = launch { home.watch() }
        advanceUntilIdle()
        store.save(id, Edit(), picture(40, 40) { _, _ -> Color.RED })
        advanceUntilIdle()
        assertEquals(40, shown().single()?.width)
        watching.cancel()
    }

    @Test
    fun `an edit left before it was ready shows its photo`() = runTest(thread) {
        store.create { resource("cat.jpg") }
        val watching = launch { home.watch() }
        advanceUntilIdle()
        assertNotNull(shown().single())
        watching.cancel()
    }

    @Test
    fun `only the picture that changed is read again`() = runTest(thread) {
        val ids = List(2) { store.create { resource("cat.jpg") }.also { Thread.sleep(5) } }
        ids.forEach { store.save(it, Edit(), picture(40, 40) { _, _ -> Color.RED }) }
        val watching = launch { home.watch() }
        advanceUntilIdle()
        val before = home.state.value.recent.orEmpty().associate { it.id to it.picture }
        Thread.sleep(20)
        store.save(ids[0], Edit(), picture(50, 50) { _, _ -> Color.BLUE })
        advanceUntilIdle()
        val after = home.state.value.recent.orEmpty().associate { it.id to it.picture }
        assertEquals(50, after[ids[0]]?.width)
        assertSame(before[ids[1]], after[ids[1]])
        watching.cancel()
    }

    @Test
    fun `the welcome waits until the list was read`() = runTest(thread) {
        assertNull(home.state.value.recent)
        val watching = launch { home.watch() }
        advanceUntilIdle()
        assertEquals(emptyList<RecentEdit>(), home.state.value.recent)
        watching.cancel()
    }

    @Test
    fun `a deleted edit is back in the list after Undo`() = runTest(thread) {
        val id = store.create { resource("cat.jpg") }
        val watching = launch { home.watch() }
        advanceUntilIdle()
        home.delete(id)
        advanceUntilIdle()
        assertEquals(emptyList<RecentEdit>(), home.state.value.recent)
        home.undoDelete(id)
        advanceUntilIdle()
        assertEquals(listOf(id), home.state.value.recent.orEmpty().map { it.id })
        watching.cancel()
    }
}
