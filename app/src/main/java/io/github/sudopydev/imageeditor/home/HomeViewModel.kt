package io.github.sudopydev.imageeditor.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.crash.CrashLog
import io.github.sudopydev.imageeditor.crash.guard
import io.github.sudopydev.imageeditor.files.EditStore
import io.github.sudopydev.imageeditor.files.NotAPhoto
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RecentEdit(val id: String, val picture: Bitmap?)

data class HomeState(
    val recent: List<RecentEdit> = emptyList(),
    val busy: Boolean = false,
    val message: Int? = null,
    /** The last deleted edit, for as long as Undo is on the screen. */
    val deleted: String? = null,
    /** An edit that is ready to be opened. */
    val ready: String? = null
)

class HomeViewModel(
    private val store: EditStore,
    private val crashLog: CrashLog,
    private val open: (Uri) -> InputStream?,
    private val io: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {
    private val _state = MutableStateFlow(HomeState())
    val state = _state.asStateFlow()

    init {
        work("clean up") { store.emptyTrash() }
        refresh()
    }

    fun refresh() = work("list edits") {
        val recent = withContext(io) {
            store.list().map { RecentEdit(it.id, if (it.thumbnail.exists()) BitmapFactory.decodeFile(it.thumbnail.path) else null) }
        }
        _state.update { it.copy(recent = recent) }
    }

    fun open(photo: Uri) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        work("open photo") {
            val id = store.create { this.open.invoke(photo) }
            _state.update { it.copy(ready = id) }
        }.invokeOnCompletion { _state.update { it.copy(busy = false) } }
    }

    fun opened() = _state.update { it.copy(ready = null) }

    fun delete(id: String) = work("delete edit") {
        store.delete(id)
        _state.update { state -> state.copy(recent = state.recent.filterNot { it.id == id }, deleted = id) }
    }

    fun undoDelete(id: String) = work("undo delete") {
        store.restore(id)
        _state.update { it.copy(deleted = null) }
        refresh()
    }

    fun deleteForGood() = work("empty trash") {
        _state.update { it.copy(deleted = null) }
        store.emptyTrash()
    }

    fun messageShown() = _state.update { it.copy(message = null) }

    fun tell(message: Int) = _state.update { it.copy(message = message) }

    private fun work(name: String, block: suspend () -> Unit) = viewModelScope.launch {
        crashLog.guard(name, { error ->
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
}
