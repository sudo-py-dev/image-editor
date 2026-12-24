package io.github.sudopydev.imageeditor.home

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.crash.CrashLog
import io.github.sudopydev.imageeditor.crash.guard
import io.github.sudopydev.imageeditor.files.EditStore
import io.github.sudopydev.imageeditor.files.NotAPhoto
import io.github.sudopydev.imageeditor.files.SavedEdit
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [drawn] tells which small picture this is, so one that did not change is not read again. */
data class RecentEdit(val id: String, val picture: Bitmap? = null, val drawn: Long = 0)

data class HomeState(
    /** Null until the list was read, so the welcome is not shown for a moment to people with edits. */
    val recent: List<RecentEdit>? = null,
    val busy: Boolean = false,
    val message: Int? = null,
    /** The last deleted edit, for as long as Undo is on the screen. */
    val deleted: String? = null,
    /** An edit that is ready to be opened. */
    val ready: String? = null
)

class HomeViewModel(private val store: EditStore, private val crashLog: CrashLog, private val open: (Uri) -> InputStream?) : ViewModel() {
    private val _state = MutableStateFlow(HomeState())
    val state = _state.asStateFlow()

    init {
        work("clean up") { store.emptyTrash() }
    }

    /** While the first screen is open. The last save of an edit can end after its screen is closed. */
    suspend fun watch(): Nothing = store.changes.collect {
        safely("list edits") {
            val edits = store.list()
            val before = _state.value.recent.orEmpty().associateBy { it.id }
            _state.update { state -> state.copy(recent = edits.map { before[it.id] ?: RecentEdit(it.id) }) }
            coroutineScope {
                edits.filter { before[it.id]?.picture == null || before[it.id]?.drawn != it.drawn }.forEach { launch { show(it) } }
            }
        }
    }

    /** Each picture comes in when it is ready, and none waits for the others. */
    private suspend fun show(edit: SavedEdit) {
        val new = RecentEdit(edit.id, store.thumbnail(edit.id), edit.drawn)
        _state.update { state -> state.copy(recent = state.recent?.map { if (it.id == new.id) new else it }) }
    }

    fun open(photo: Uri) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        work("open photo") {
            val id = store.create { this.open.invoke(photo) }
            _state.update { it.copy(ready = id) }
        }.invokeOnCompletion { _state.update { it.copy(busy = false) } }
    }

    /** Only for the edit that was opened, so one that became ready in the meantime is not lost. */
    fun opened(id: String) = _state.update { if (it.ready == id) it.copy(ready = null) else it }

    fun delete(id: String) = work("delete edit") {
        store.delete(id)
        _state.update { state -> state.copy(recent = state.recent?.filterNot { it.id == id }, deleted = id) }
    }

    fun undoDelete(id: String) = work("undo delete") {
        store.restore(id)
        _state.update { it.copy(deleted = null) }
    }

    fun deleteForGood() = work("empty trash") {
        _state.update { it.copy(deleted = null) }
        store.emptyTrash()
    }

    fun messageShown() = _state.update { it.copy(message = null) }

    fun tell(message: Int) = _state.update { it.copy(message = message) }

    private fun work(name: String, block: suspend () -> Unit) = viewModelScope.launch { safely(name, block) }

    private suspend fun safely(name: String, block: suspend () -> Unit) = crashLog.guard(name, { error ->
        tell(
            when (error) {
                is NotAPhoto -> R.string.not_a_photo
                is IOException, is SecurityException -> R.string.cannot_open
                is OutOfMemoryError -> R.string.too_big
                else -> R.string.something_wrong
            }
        )
    }, block)
}
