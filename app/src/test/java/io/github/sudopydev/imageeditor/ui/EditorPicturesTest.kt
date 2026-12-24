package io.github.sudopydev.imageeditor.ui

import android.net.Uri
import io.github.sudopydev.imageeditor.edit.Background
import io.github.sudopydev.imageeditor.edit.ColorRange
import io.github.sudopydev.imageeditor.edit.CropShape
import io.github.sudopydev.imageeditor.edit.PhotoFilter
import io.github.sudopydev.imageeditor.edit.Tone
import io.github.sudopydev.imageeditor.edit.shapedAs
import io.github.sudopydev.imageeditor.editor.AdjustPart
import io.github.sudopydev.imageeditor.editor.Tab
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner

@RunWith(ParameterizedRobolectricTestRunner::class)
class EditorPicturesTest(look: Look) : EditorPictures(look) {
    @Test
    fun adjust() = with(open("astronaut.jpg")) {
        step { it.with(Tone.BRIGHTNESS, 18).with(Tone.WARMTH, 12) }
        picture("adjust")
        tools { it.copy(part = AdjustPart.CURVES) }
        picture("curves")
        tools { it.copy(part = AdjustPart.COLORS, range = ColorRange.ORANGE) }
        picture("colors")
    }

    @Test
    fun crop() = with(open("rocket.jpg")) {
        tools { it.copy(tab = Tab.CROP, shape = CropShape.SQUARE) }
        val photo = checkNotNull(state.value.photo)
        geometry(finished = true) { it.copy(straighten = 4f, crop = it.crop.shapedAs(CropShape.SQUARE.ratioIn(photo))) }
        picture("crop")
    }

    @Test
    fun filters() = with(open("coffee.jpg")) {
        tools { it.copy(tab = Tab.FILTERS) }
        step { it.copy(filter = PhotoFilter.CINEMA) }
        until { state.value.filters.isNotEmpty() }
        picture("filters")
    }

    @Test
    fun retouch() = with(open("cat.jpg")) {
        tools { it.copy(tab = Tab.RETOUCH) }
        picture("retouch")
    }

    @Test
    fun cutout() = with(open("astronaut.jpg")) {
        tools { it.copy(tab = Tab.CUTOUT) }
        background(Background.NONE)
        picture("cutout")
        addPhoto(Uri.EMPTY, asBackground = true)
        until { state.value.edit.cutout.photo != null }
        picture("cutout-photo")
        background(Background.BLUR)
        picture("cutout-blur")
    }
}
