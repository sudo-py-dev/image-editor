package io.github.sudopydev.imageeditor.files

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AtomicFile
import io.github.sudopydev.imageeditor.edit.Edit
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.time.Clock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

class NotAPhoto : IOException("Not a picture")

/** One photo the person works on. [changed] is the time of the last step, and [drawn] the time of its small picture. */
data class SavedEdit(val id: String, val changed: Long, val drawn: Long)

/**
 * Keeps the last edits in the app's own folder: the untouched photo, the steps, and a small picture.
 * So closing the app, a crash or an empty battery loses nothing.
 */
class EditStore(
    private val folder: File,
    private val clock: Clock = Clock.systemUTC(),
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val _changes = MutableStateFlow(0)

    /** Another number after each save, delete and undo, so a list on the screen knows it is old. */
    val changes = _changes.asStateFlow()

    fun original(id: String) = File(home(id), "original")

    fun photo(id: String, name: String) = File(home(id), File(name).name)

    /** Copies the photo here, because the permission to read a shared one ends soon. */
    suspend fun create(open: () -> InputStream?): String = withContext(io) {
        val id = clock.millis().toString()
        try {
            copy(open, File(home(id).apply { mkdirs() }, "original"))
        } catch (e: IOException) {
            home(id).deleteRecursively()
            throw e
        }
        all().drop(MOST).forEach { home(it.id).deleteRecursively() }
        id
    }

    /** Adds a second photo, for a layer or a background, and returns its name. */
    suspend fun addPhoto(id: String, open: () -> InputStream?): String = withContext(io) {
        val name = "photo-${clock.millis()}"
        copy(open, File(home(id), name))
        name
    }

    suspend fun save(id: String, edit: Edit, thumbnail: Bitmap?) = withContext(io) {
        if (!home(id).isDirectory) return@withContext
        write(File(home(id), STEPS), json.encodeToString(edit).toByteArray())
        if (thumbnail != null) {
            val bytes = ByteArrayOutputStream().also { thumbnail.compress(compression(FileType.WEBP), THUMBNAIL_QUALITY, it) }
            write(File(home(id), THUMBNAIL), bytes.toByteArray())
        }
        _changes.update { it + 1 }
    }

    /** A photo that was opened and never changed has no steps yet. */
    suspend fun load(id: String): Edit = withContext(io) {
        val file = File(home(id), STEPS)
        if (!file.exists()) return@withContext Edit()
        try {
            json.decodeFromString<Edit>(AtomicFile(file).readFully().decodeToString())
        } catch (_: SerializationException) {
            Edit() // The steps are broken, but the photo is still here to start again.
        }
    }

    suspend fun list(): List<SavedEdit> = withContext(io) { all() }

    /** The small picture. Before the first one is made, the edit still looks like its photo. */
    suspend fun thumbnail(id: String): Bitmap? = withContext(io) {
        BitmapFactory.decodeFile(File(home(id), THUMBNAIL).path) ?: try {
            readPhoto(original(id), THUMBNAIL_PIXELS)
        } catch (_: IOException) {
            null
        }
    }

    /** Hidden at once, and really deleted by [emptyTrash], so Undo can bring it back. */
    suspend fun delete(id: String) = withContext(io) {
        home(id).renameTo(File(folder, TRASH + id))
        _changes.update { it + 1 }
    }

    suspend fun restore(id: String) = withContext(io) {
        File(folder, TRASH + id).renameTo(home(id))
        _changes.update { it + 1 }
    }

    suspend fun emptyTrash() = withContext(io) {
        folder.listFiles().orEmpty().filter { it.name.startsWith(TRASH) }.forEach { it.deleteRecursively() }
    }

    private fun home(id: String) = File(folder, File(id).name)

    private fun all(): List<SavedEdit> = folder.listFiles().orEmpty()
        .filter { it.isDirectory && !it.name.startsWith(TRASH) && File(it, "original").exists() }
        .map {
            SavedEdit(
                it.name,
                maxOf(File(it, STEPS).lastModified(), File(it, "original").lastModified()),
                File(it, THUMBNAIL).lastModified()
            )
        }
        .sortedByDescending { it.changed }

    private fun copy(open: () -> InputStream?, target: File) {
        val input = open() ?: throw IOException("Cannot open the picture")
        input.use { from -> target.outputStream().use { from.copyTo(it) } }
        if (!isPhoto(target)) {
            target.delete()
            throw NotAPhoto()
        }
    }

    private fun write(file: File, bytes: ByteArray) {
        val safe = AtomicFile(file)
        val out = safe.startWrite()
        try {
            out.write(bytes)
            safe.finishWrite(out)
        } catch (e: IOException) {
            safe.failWrite(out)
            throw e
        }
    }

    private companion object {
        const val MOST = 10
        const val STEPS = "edit.json"
        const val THUMBNAIL = "small.png" // why: the old name, so edits from the first test builds keep their picture. It is WebP now
        const val THUMBNAIL_QUALITY = 85
        const val THUMBNAIL_PIXELS = 400_000L
        const val TRASH = "deleted-"
    }
}
