package io.github.sudopydev.imageeditor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.core.graphics.createBitmap
import androidx.core.graphics.set
import io.github.sudopydev.imageeditor.image.PersonFinder
import java.io.File
import java.io.FileInputStream

fun resource(name: String) = requireNotNull(object {}.javaClass.getResourceAsStream("/$name")) { "No $name" }

fun person(): Bitmap = resource("person.png").use { BitmapFactory.decodeStream(it) }

fun finder() = PersonFinder { FileInputStream(File("src/main/assets/person.bin")) }

fun picture(width: Int, height: Int, color: (Int, Int) -> Int): Bitmap = createBitmap(width, height).also {
    for (y in 0 until height) for (x in 0 until width) it[x, y] = color(x, y)
}

fun grey(level: Int) = Color.rgb(level, level, level)

fun File.photo(picture: Bitmap): File = apply { outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) } }
