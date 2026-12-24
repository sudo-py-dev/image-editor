package io.github.sudopydev.imageeditor.home

import android.net.Uri
import io.github.sudopydev.imageeditor.MainThread
import io.github.sudopydev.imageeditor.crash.CrashLog
import io.github.sudopydev.imageeditor.edit.Edit
import io.github.sudopydev.imageeditor.files.EditStore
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
    private val home by lazy { HomeViewModel(store, CrashLog(File(folder.root, "log")), { resource("cat.jpg") }, thread) }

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

    @Test
    fun `a save that ends after going back still shows its picture`() = runTest(thread) {
        val id = store.create { resource("cat.jpg") }
        val watching = launch { home.watch() }
        advanceUntilIdle()
        assertNull(home.state.value.recent.single().picture)
        store.save(id, Edit(), resource("cat.jpg").use(android.graphics.BitmapFactory::decodeStream))
        advanceUntilIdle()
        assertNotNull(home.state.value.recent.single().picture)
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
        assertEquals(listOf(id), home.state.value.recent.map { it.id })
        watching.cancel()
    }
}
