package io.github.sudopydev.imageeditor.files

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.exifinterface.media.ExifInterface
import io.github.sudopydev.imageeditor.image.editableCopy
import java.io.File
import java.io.IOException
import kotlin.math.sqrt

/** Opens a photo the right way up. [mostPixels] keeps a huge photo from filling the memory. */
fun readPhoto(file: File, mostPixels: Long): Bitmap {
    val photo = if (Build.VERSION.SDK_INT >= 28) decode(file, mostPixels) else decodeOld(file, mostPixels)
    return if (photo.isMutable) photo else photo.editableCopy()
}

/** Is it a picture that this phone can open? Reads only its first bytes. */
fun isPhoto(file: File): Boolean {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, options)
    return options.outWidth > 0 && options.outHeight > 0
}

private fun zoomFor(width: Int, height: Int, mostPixels: Long) = minOf(1.0, sqrt(mostPixels.toDouble() / (width.toLong() * height)))

@RequiresApi(28)
private fun decode(file: File, mostPixels: Long): Bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
    val zoom = zoomFor(info.size.width, info.size.height, mostPixels)
    if (zoom < 1) {
        decoder.setTargetSize((info.size.width * zoom).toInt().coerceAtLeast(1), (info.size.height * zoom).toInt().coerceAtLeast(1))
    }
    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    decoder.isMutableRequired = true
    decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
}

private fun decodeOld(file: File, mostPixels: Long): Bitmap {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, options)
    val zoom = zoomFor(options.outWidth.coerceAtLeast(1), options.outHeight.coerceAtLeast(1), mostPixels)
    val step = generateSequence(1) { it * 2 }.first { it * 2 > 1 / zoom && it >= 1 / zoom }
    val picture = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = step })
        ?: throw IOException("Not a picture")
    val exif = ExifInterface(file)
    if (exif.rotationDegrees == 0 && !exif.isFlipped) return picture
    val turn = Matrix().apply {
        if (exif.isFlipped) postScale(-1f, 1f)
        postRotate(exif.rotationDegrees.toFloat())
    }
    return Bitmap.createBitmap(picture, 0, 0, picture.width, picture.height, turn, true)
}
