package io.github.sudopydev.imageeditor.collage

import android.net.Uri
import android.util.AtomicFile
import io.github.sudopydev.imageeditor.edit.Fill
import io.github.sudopydev.imageeditor.files.NotAPhoto
import io.github.sudopydev.imageeditor.files.isPhoto
import io.github.sudopydev.imageeditor.files.readPhoto
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Keeps the collage that is not finished yet, so Back or closing the app loses nothing. */
class CollageDraft(private val folder: File, private val io: CoroutineDispatcher = Dispatchers.IO) {
    @Serializable
    private data class Photo(val file: String, val focusX: Float, val focusY: Float)

    @Serializable
    private data class Saved(
        val photos: List<Photo>,
        val layout: Int,
        val shape: CollageShape,
        val gap: Int,
        val corner: Int,
        val color: Fill
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val steps = File(folder, "collage.json")

    suspend fun exists() = withContext(io) { steps.exists() }

    /** A copy, because the permission to read the photo ends soon. Null when it cannot be read. */
    suspend fun add(uri: Uri, open: (Uri) -> InputStream?): CollagePhoto? = withContext(io) {
        folder.mkdirs()
        val file = File.createTempFile("photo", null, folder)
        try {
            val input = open(uri) ?: throw IOException("Cannot open the picture")
            input.use { from -> file.outputStream().use { from.copyTo(it) } }
            if (!isPhoto(file)) throw NotAPhoto()
            CollagePhoto(readPhoto(file, PHOTO_PIXELS), file.name)
        } catch (_: IOException) {
            file.delete()
            null
        }
    }

    suspend fun save(collage: Collage) = withContext(io) {
        if (collage.photos.isEmpty()) return@withContext clear()
        val photos = collage.photos.map { Photo(it.file, it.focusX, it.focusY) }
        val saved = collage.run { Saved(photos, layout, shape, gap, corner, color) }
        val safe = AtomicFile(steps)
        val out = safe.startWrite()
        try {
            out.write(json.encodeToString(saved).toByteArray())
            safe.finishWrite(out)
        } catch (e: IOException) {
            safe.failWrite(out)
            throw e
        }
    }

    /** Photos that are gone or broken are left out. */
    suspend fun load(): Collage = withContext(io) {
        val saved = try {
            json.decodeFromString<Saved>(AtomicFile(steps).readFully().decodeToString())
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        }
        val used = saved?.photos.orEmpty().map { it.file }
        folder.listFiles().orEmpty().filter { it != steps && it.name !in used }.forEach { it.delete() }
        if (saved == null) return@withContext Collage()
        Collage(saved.photos.mapNotNull(::read), saved.layout, saved.shape, saved.gap, saved.corner, saved.color)
    }

    private fun read(photo: Photo): CollagePhoto? = try {
        CollagePhoto(readPhoto(File(folder, File(photo.file).name), PHOTO_PIXELS), photo.file, photo.focusX, photo.focusY)
    } catch (_: IOException) {
        null
    }

    suspend fun clear() = withContext(io) {
        folder.deleteRecursively()
        Unit
    }

    private companion object {
        const val PHOTO_PIXELS = 3_000_000L
    }
}
