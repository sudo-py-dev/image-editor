package io.github.sudopydev.imageeditor.editor

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.crash.CrashLog
import io.github.sudopydev.imageeditor.crash.guard
import io.github.sudopydev.imageeditor.edit.Background
import io.github.sudopydev.imageeditor.edit.Edit
import io.github.sudopydev.imageeditor.edit.Geometry
import io.github.sudopydev.imageeditor.edit.History
import io.github.sudopydev.imageeditor.edit.Layer
import io.github.sudopydev.imageeditor.edit.PhotoLayer
import io.github.sudopydev.imageeditor.edit.PixelSize
import io.github.sudopydev.imageeditor.edit.Spot
import io.github.sudopydev.imageeditor.edit.withGeometry
import io.github.sudopydev.imageeditor.files.EditStore
import io.github.sudopydev.imageeditor.files.NotAPhoto
import io.github.sudopydev.imageeditor.files.readPhoto
import io.github.sudopydev.imageeditor.image.LayerPainter
import io.github.sudopydev.imageeditor.image.PersonFinder
import io.github.sudopydev.imageeditor.image.Renderer
import io.github.sudopydev.imageeditor.image.autoTones
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** What the editor needs from outside, so a test can bring its own. [app] outlives the screen, for the last save. */
class EditorNeeds(
    val store: EditStore,
    val crashLog: CrashLog,
    val finder: () -> PersonFinder,
    val open: (Uri) -> InputStream?,
    val app: CoroutineScope,
    val worker: CoroutineDispatcher = Dispatchers.Default,
    val previewPixels: Long = 1_600_000
)

class EditorViewModel(private val id: String, private val needs: EditorNeeds, first: Bitmap? = null) : ViewModel() {
    private val photos = ConcurrentHashMap<String, Bitmap>()
    private val history = MutableStateFlow(History())
    private val renderer = CompletableDeferred<Renderer>()
    private val _state = MutableStateFlow(EditorState(first = first))
    private val _events = Channel<EditorEvent>(Channel.BUFFERED)

    private val keeping = Mutex()
    private var drawn: Edit? = null // why: what the small picture shows now, changed only inside [keeping]

    val painter = LayerPainter(photos::get)
    val state = _state.asStateFlow()
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            needs.crashLog.guard("open edit", { _state.update { it.copy(failed = true) } }) { whenSlow { load() } }
        }
    }

    private suspend fun load() {
        val edit = needs.store.load(id)
        val small = withContext(needs.worker) { readPhoto(needs.store.original(id), needs.previewPixels) }
        (edit.layers.filterIsInstance<PhotoLayer>().map { it.file } + listOfNotNull(edit.cutout.photo)).forEach { loadPhoto(it) }
        renderer.complete(Renderer(small, needs.finder(), photos::get, needs.worker))
        _state.update { it.copy(photo = PixelSize(small.width, small.height)) }
        change { History(saved = edit) }
        saveNow()
        viewModelScope.launch { draw() }
    }

    private suspend fun loadPhoto(name: String) = withContext(needs.worker) {
        try {
            photos[name] = readPhoto(needs.store.photo(id, name), LAYER_PIXELS)
        } catch (_: IOException) {
            tell(R.string.photo_missing)
        }
    }

    /** Only the newest state is drawn, so a fast slider never waits for old pictures. */
    private suspend fun draw() = _state
        .map { it.edit.copy(layers = emptyList(), frame = Edit().frame) to (it.tools.tab == Tab.CROP) }
        .distinctUntilChanged()
        .conflate()
        .collect { (edit, whole) ->
            needs.crashLog.guard("draw", { fail(it) }) {
                whenSlow {
                    val picture = renderer.await().preview(edit, whole)
                    _state.update { it.copy(picture = picture, first = null) }
                }
            }
        }

    /** Shows that the app is working, but not for work that is done at once. */
    private suspend fun whenSlow(work: suspend () -> Unit) {
        val slow = viewModelScope.launch {
            delay(SHOW_WORK_AFTER_MS)
            _state.update { it.copy(working = true) }
        }
        try {
            work()
        } finally {
            slow.cancel()
            _state.update { it.copy(working = false) }
        }
    }

    private fun change(change: (History) -> History) {
        history.update(change)
        val now = history.value
        _state.update { state ->
            val selected = state.tools.selected?.takeIf { now.now.layer(it) != null }
            state.copy(
                edit = now.now,
                canUndo = now.canUndo,
                canRedo = now.canRedo,
                tools = state.tools.copy(selected = selected)
            )
        }
    }

    /** While a finger moves. [done] makes it one step. */
    fun live(edit: (Edit) -> Edit) = change { it.live(edit(it.now)) }

    fun done() = step { it }

    fun step(edit: (Edit) -> Edit) {
        change { it.done(edit(it.now)) }
        save()
    }

    fun undo() {
        change(History::undo)
        save()
    }

    fun redo() {
        change(History::redo)
        save()
    }

    fun geometry(finished: Boolean, change: (Geometry) -> Geometry) {
        val size = readyRenderer()?.size ?: return
        val edit = { edit: Edit -> edit.withGeometry(change(edit.geometry), size) }
        if (finished) step(edit) else live(edit)
    }

    fun tools(change: (Tools) -> Tools) = _state.update { it.copy(tools = change(it.tools)) }

    fun open(tab: Tab, selected: Long? = null) {
        _state.update { it.copy(start = it.edit, tools = it.tools.copy(tab = tab, selected = selected, mixer = null)) }
        if (tab == Tab.FILTERS) act("filters") { showFilters() }
    }

    /** Back to all tools. Without [keep] the photo is as it was before this tool, and a message offers to undo that. */
    fun close(keep: Boolean) {
        val start = _state.value.start ?: return
        done()
        val made = history.value.now
        if (!keep && made != start) {
            change { it.backTo(start) }
            save()
            _events.trySend(EditorEvent.Cancelled(made))
        }
        _state.update {
            val now = it.tools
            val calm = now.copy(
                tab = null,
                selected = null,
                drawing = false,
                erasing = false,
                maskBrush = null,
                cloneFrom = null,
                mixer = null
            )
            it.copy(start = null, tools = calm)
        }
    }

    /** A touch on something in the photo opens its choices, also from the first page. */
    fun select(id: Long?) {
        when (_state.value.tools.tab) {
            null -> if (id != null) open(Tab.ADD, id)
            Tab.ADD -> tools { it.copy(selected = id, mixer = null) }
            else -> Unit
        }
    }

    private suspend fun showFilters() {
        val edit = history.value.now
        val pictures = renderer.await().filterPictures(edit)
        _state.update { it.copy(filters = pictures) }
    }

    fun auto() = act("auto") {
        val plain = renderer.await().preview(history.value.now.copy(tones = emptyMap(), filter = Edit().filter))
        val tones = withContext(needs.worker) { autoTones(plain) }
        if (tones.isEmpty()) tell(R.string.auto_nothing) else step { it.copy(tones = tones) }
    }

    fun compare(on: Boolean) = act("compare") {
        val picture = if (on) renderer.await().preview(Edit(geometry = history.value.now.geometry)) else null
        _state.update { it.copy(compared = picture) }
    }

    fun paint(stroke: List<Spot>) {
        val size = readyRenderer()?.size ?: return
        val result = paintStroke(_state.value.edit, _state.value.tools, stroke, size)
        if (result.edit != _state.value.edit) step { result.edit }
        _state.update { it.copy(tools = result.tools) }
    }

    /** Looks for a person the first time. When there is none, the person paints what stays. */
    fun background(background: Background) = act("cutout") {
        val first = history.value.now.cutout.background == Background.ORIGINAL
        step { it.copy(cutout = it.cutout.copy(background = background)) }
        if (background == Background.ORIGINAL) {
            tools { it.copy(maskBrush = null) }
        } else if (first && !renderer.await().hasSubject(history.value.now)) {
            tools { it.copy(maskBrush = MaskBrush.KEEP) }
            tell(R.string.no_person)
        }
    }

    fun addPhoto(uri: Uri, asBackground: Boolean) = act("add photo") {
        val name = needs.store.addPhoto(id) { needs.open(uri) }
        loadPhoto(name)
        if (asBackground) {
            step { it.copy(cutout = it.cutout.copy(photo = name)) }
            background(Background.PHOTO)
        } else {
            addLayer { PhotoLayer(it, name) }
        }
    }

    fun addLayer(layer: (Long) -> Layer) {
        val id = history.value.now.nextLayerId()
        step { it.copy(layers = it.layers + layer(id)) }
        tools { it.copy(selected = id.takeIf { _ -> it.tab == Tab.ADD }, drawing = false) }
    }

    /** It goes on when the person leaves the editor, so the copy is never lost. */
    fun export(choice: SaveChoice, share: Boolean, export: Exporter) {
        if (_state.value.saving) return
        _state.update { it.copy(saving = true) }
        needs.app.launch {
            needs.crashLog.guard("save", { fail(it, R.string.save_failed) }) {
                val edit = history.value.now
                _events.send(export.export(needs.store.original(id), renderer.await(), edit, choice, share))
            }
            _state.update { it.copy(saving = false) }
        }
    }

    fun act(name: String, block: suspend () -> Unit) {
        viewModelScope.launch { needs.crashLog.guard(name, { fail(it) }, block) }
    }

    fun tell(text: Int) {
        _events.trySend(EditorEvent.Message(text))
    }

    private fun fail(error: Throwable, other: Int = R.string.something_wrong) = tell(
        when (error) {
            is NotAPhoto -> R.string.not_a_photo
            is OutOfMemoryError -> R.string.too_big
            else -> other
        }
    )

    private fun save() = keep { needs.store.save(id, it, thumbnail = null) }

    /** With a new small picture for the first screen, if something changed since the last one. */
    fun saveNow() {
        val ready = readyRenderer() ?: return
        keep {
            if (it != drawn) needs.store.save(id, it, ready.thumbnail(it))
            drawn = it
        }
    }

    /** One after the other, and always the newest steps, so an old save can never win. */
    private fun keep(save: suspend (Edit) -> Unit) = needs.app.launch {
        needs.crashLog.guard("keep edit", { tell(R.string.cannot_keep) }) {
            keeping.withLock { save(history.value.now) }
        }
    }

    private fun readyRenderer(): Renderer? = if (renderer.isCompleted) renderer.getCompletedOrNull() else null

    private companion object {
        const val LAYER_PIXELS = 4_000_000L
        const val SHOW_WORK_AFTER_MS = 300L
    }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
private fun <T> CompletableDeferred<T>.getCompletedOrNull(): T? = if (getCompletionExceptionOrNull() == null) getCompleted() else null
