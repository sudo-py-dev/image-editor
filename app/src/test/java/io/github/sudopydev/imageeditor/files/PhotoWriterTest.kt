package io.github.sudopydev.imageeditor.files

import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.core.graphics.get
import androidx.exifinterface.media.ExifInterface
import io.github.sudopydev.imageeditor.grey
import io.github.sudopydev.imageeditor.picture
import io.github.sudopydev.imageeditor.resource
import java.io.File
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PhotoWriterTest {
    @get:Rule val folder = TemporaryFolder()

    private val original by lazy {
        folder.newFile("original.jpg").apply {
            writeBytes(resource("cat.jpg").readBytes())
            ExifInterface(this).apply {
                setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, "2026:01:02 03:04:05")
                setAttribute(ExifInterface.TAG_ORIENTATION, "6")
                setLatLong(32.1, 34.8)
                saveAttributes()
            }
        }
    }

    private fun written(type: FileType, removeLocation: Boolean = true): File =
        folder.newFile().also { writePhoto(picture(80, 60) { x, _ -> grey(x) }, type, 90, original, removeLocation, it) }

    @Test
    fun `the place is removed and the date stays, in every file type`() {
        for (type in FileType.entries) {
            val details = ExifInterface(written(type))
            assertNull(type.name, details.latLong)
            assertEquals(type.name, "2026:01:02 03:04:05", details.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))
        }
    }

    @Test
    fun `the place stays when the person wants it`() {
        val place = requireNotNull(ExifInterface(written(FileType.JPEG, removeLocation = false)).latLong)
        assertEquals(32.1, place[0], 0.001)
    }

    /** The picture is already turned, so turning it again would be wrong. */
    @Test
    fun `the saved photo is not turned twice`() {
        for (type in FileType.entries) assertTrue(ExifInterface(written(type)).rotationDegrees == 0)
    }

    @Test
    fun `each type is really that type`() {
        for (type in FileType.entries) {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(written(type).path, options)
            assertEquals(type.mime, options.outMimeType)
            assertEquals(80 to 60, options.outWidth to options.outHeight)
        }
    }

    @Test
    fun `empty parts are white in a JPEG and not black`() {
        val file = folder.newFile()
        writePhoto(picture(20, 20) { _, _ -> Color.TRANSPARENT }, FileType.JPEG, 90, original, true, file)
        assertTrue(Color.red(BitmapFactory.decodeFile(file.path)[10, 10]) > 250)
    }

    @Test
    fun `the name has the time`() =
        assertEquals("Edited 2026-12-24 01.02.03.png", pictureName(LocalDateTime.of(2026, 12, 24, 1, 2, 3), FileType.PNG))
}
