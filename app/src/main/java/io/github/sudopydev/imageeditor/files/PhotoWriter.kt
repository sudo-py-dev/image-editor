package io.github.sudopydev.imageeditor.files

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.graphics.createBitmap
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class FileType(val mime: String, val extension: String) {
    JPEG("image/jpeg", "jpg"),
    PNG("image/png", "png"),
    WEBP("image/webp", "webp")
}

/** Writes the picture, and the date and camera of the original. The place is left out when [removeLocation] is on. */
fun writePhoto(picture: Bitmap, type: FileType, quality: Int, original: File, removeLocation: Boolean, target: File) {
    val ready = if (type == FileType.JPEG && picture.hasAlpha()) onWhite(picture) else picture
    val written = target.outputStream().use { ready.compress(compression(type), quality, it) }
    if (!written) throw IOException("Could not write the picture")
    copyDetails(original, target, removeLocation)
}

private fun onWhite(picture: Bitmap) = createBitmap(picture.width, picture.height).also {
    Canvas(it).apply {
        drawColor(Color.WHITE)
        drawBitmap(picture, 0f, 0f, null)
    }
}

@Suppress("DEPRECATION") // why: the old WEBP name is the only one before Android 11
fun compression(type: FileType) = when (type) {
    FileType.JPEG -> Bitmap.CompressFormat.JPEG
    FileType.PNG -> Bitmap.CompressFormat.PNG
    FileType.WEBP -> if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
}

private val DETAILS = listOf(
    ExifInterface.TAG_DATETIME,
    ExifInterface.TAG_DATETIME_ORIGINAL,
    ExifInterface.TAG_DATETIME_DIGITIZED,
    ExifInterface.TAG_OFFSET_TIME,
    ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
    ExifInterface.TAG_MAKE,
    ExifInterface.TAG_MODEL,
    ExifInterface.TAG_F_NUMBER,
    ExifInterface.TAG_EXPOSURE_TIME,
    ExifInterface.TAG_FOCAL_LENGTH,
    ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY
)

private val PLACE = listOf(
    ExifInterface.TAG_GPS_LATITUDE,
    ExifInterface.TAG_GPS_LATITUDE_REF,
    ExifInterface.TAG_GPS_LONGITUDE,
    ExifInterface.TAG_GPS_LONGITUDE_REF,
    ExifInterface.TAG_GPS_ALTITUDE,
    ExifInterface.TAG_GPS_ALTITUDE_REF
)

private fun copyDetails(original: File, target: File, removeLocation: Boolean) {
    val from = try {
        ExifInterface(original)
    } catch (_: IOException) {
        return // The original has no details that can be read, and the picture itself is fine.
    }
    val found = (if (removeLocation) DETAILS else DETAILS + PLACE).mapNotNull { tag -> from.getAttribute(tag)?.let { tag to it } }
    if (found.isEmpty()) return
    val to = ExifInterface(target)
    found.forEach { (tag, value) -> to.setAttribute(tag, value) }
    to.saveAttributes()
}

fun pictureName(now: LocalDateTime, type: FileType): String =
    "Edited ${DateTimeFormatter.ofPattern("yyyy-MM-dd HH.mm.ss", Locale.ROOT).format(now)}.${type.extension}"

/** Puts the file in the gallery. No permission is needed from Android 10. */
@RequiresApi(29)
fun addToGallery(context: Context, file: File, name: String, type: FileType): Uri {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, name)
        put(MediaStore.Images.Media.MIME_TYPE, type.mime)
        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Image Editor")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
        ?: throw IOException("The gallery did not take the picture")
    try {
        copyTo(context, file, uri)
        resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
    } catch (e: IOException) {
        resolver.delete(uri, null, null)
        throw e
    }
    return uri
}

fun copyTo(context: Context, file: File, target: Uri) {
    val output = context.contentResolver.openOutputStream(target, "wt") ?: throw IOException("Cannot write there")
    output.use { out -> file.inputStream().use { it.copyTo(out) } }
}
