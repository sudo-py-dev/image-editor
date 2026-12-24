package io.github.sudopydev.imageeditor.collage

import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.core.graphics.createBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.crash.CrashLog
import io.github.sudopydev.imageeditor.crash.guard
import io.github.sudopydev.imageeditor.edit.PixelSize
import io.github.sudopydev.imageeditor.files.EditStore
import io.github.sudopydev.imageeditor.ui.Mixer
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CollageState(
    val collage: Collage = Collage(),
    val selected: Int? = null,
    val busy: Boolean = false,
    val message: Int? = null,
    /** Null when the ready colors are enough. */
    val mixer: Mixer? = null,
    /** The finished collage as a new edit, to be opened in the editor. */
    val made: String? = null
)

class CollageViewModel(
    private val store: EditStore,
    private val crashLog: CrashLog,
    private val draft: CollageDraft,
    private val cache: File,
    private val open: (Uri) -> InputStream?,
    private val worker: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {
    private val _state = MutableStateFlow(CollageState())
    val state = _state.asStateFlow()

    private val loading = viewModelScope.launch {
        crashLog.guard("open collage", ::failed) {
            val before = draft.load()
            _state.update { it.copy(collage = before) }
        }
    }

    init {
        viewModelScope.launch {
            loading.join()
            _state.map { it.collage }.distinctUntilChanged().drop(1).conflate().collect { collage ->
                crashLog.guard("keep collage", ::failed) { draft.save(collage) }
            }
        }
    }

    /** Photos that cannot be read are left out, and the person is told. */
    fun add(photos: List<Uri>) = work("add to collage") {
        val room = MOST_PHOTOS - _state.value.collage.photos.size
        val read = photos.take(room).map { draft.add(it, open) }
        change { it.copy(photos = (it.photos + read.filterNotNull()).take(MOST_PHOTOS), layout = 0) }
        if (null in read) _state.update { it.copy(message = R.string.photo_missing) }
    }

    fun change(change: (Collage) -> Collage) = _state.update { it.copy(collage = change(it.collage)) }

    fun mix(mixer: Mixer?) = _state.update { it.copy(mixer = mixer) }

    /** The first press chooses a photo, a press on another one swaps the two. */
    fun press(at: Int) = _state.update {
        when (it.selected) {
            null -> it.copy(selected = at)
            at -> it.copy(selected = null)
            else -> it.copy(collage = it.collage.swapped(it.selected, at), selected = null)
        }
    }

    fun removeSelected() = _state.update { state ->
        val at = state.selected ?: return@update state
        state.copy(
            collage = state.collage.copy(
                photos = state.collage.photos.filterIndexed { i, _ ->
                    i != at
                },
                layout = 0
            ),
            selected = null
        )
    }

    fun make() = work("make collage") {
        val collage = _state.value.collage
        val id = withContext(worker) {
            val shape = collage.shape
            val size = PixelSize(shape.across * LONGEST, shape.down * LONGEST).fitted(LONGEST)
            val picture = createBitmap(size.width, size.height)
            drawCollage(Canvas(picture), collage, size.width.toFloat(), size.height.toFloat())
            val file = File.createTempFile("collage", null, cache)
            try {
                val written = file.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 97, it) }
                if (!written) throw IOException("Could not write the collage")
                store.create { file.inputStream() }
            } finally {
                file.delete()
            }
        }
        draft.clear()
        _state.update { it.copy(made = id) }
    }

    fun messageShown() = _state.update { it.copy(message = null) }

    private fun work(name: String, block: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            loading.join()
            crashLog.guard(name, ::failed, block)
            _state.update { it.copy(busy = false) }
        }
    }

    private fun failed(error: Throwable) {
        val text = if (error is OutOfMemoryError) R.string.too_big else R.string.something_wrong
        _state.update { it.copy(message = text) }
    }

    private companion object {
        const val LONGEST = 3000
    }
}
