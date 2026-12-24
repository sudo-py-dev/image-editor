package io.github.sudopydev.imageeditor.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.Background
import io.github.sudopydev.imageeditor.edit.Edit
import io.github.sudopydev.imageeditor.files.FileType
import io.github.sudopydev.imageeditor.files.addToGallery
import io.github.sudopydev.imageeditor.files.pictureName
import io.github.sudopydev.imageeditor.files.readPhoto
import io.github.sudopydev.imageeditor.files.writePhoto
import io.github.sudopydev.imageeditor.image.Renderer
import io.github.sudopydev.imageeditor.settings.Settings
import java.io.File
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Makes the full picture and puts it in the gallery, or in the folder for sharing. */
class Exporter(
    private val context: Context,
    private val settings: () -> Settings,
    private val now: () -> LocalDateTime = LocalDateTime::now,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    suspend fun export(original: File, renderer: Renderer, edit: Edit, choice: SaveChoice, share: Boolean): EditorEvent = withContext(io) {
        val type = choice.type ?: sameAs(original, seeThrough = edit.cutout.background == Background.NONE)
        val name = pictureName(now(), type)
        val folder = File(context.cacheDir, "shared").apply {
            deleteRecursively()
            mkdirs()
        }
        val file = File(folder, name)
        val picture = render(original, renderer, edit, choice.longest)
        val settings = settings()
        writePhoto(picture, type, settings.quality.percent, original, settings.removeLocation, file)
        when {
            share -> EditorEvent.Share(file, type)

            Build.VERSION.SDK_INT >= 29 -> {
                addToGallery(context, file, name, type)
                EditorEvent.Message(R.string.saved_to_gallery)
            }

            else -> EditorEvent.ChoosePlace(file, name, type)
        }
    }

    /** A huge photo on a small phone is tried again smaller, instead of failing. */
    private suspend fun render(original: File, renderer: Renderer, edit: Edit, longest: Int?): Bitmap = try {
        renderer.export(readPhoto(original, MOST_PIXELS), edit, longest)
    } catch (_: OutOfMemoryError) {
        renderer.export(readPhoto(original, MOST_PIXELS / 4), edit, longest)
    }

    private fun sameAs(original: File, seeThrough: Boolean): FileType {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(original.path, options)
        val type = FileType.entries.firstOrNull { it.mime == options.outMimeType } ?: FileType.JPEG
        return if (seeThrough && type == FileType.JPEG) FileType.PNG else type
    }

    companion object {
        const val MOST_PIXELS = 50_000_000L
    }
}
