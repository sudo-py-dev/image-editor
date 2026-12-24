package io.github.sudopydev.imageeditor.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.crash.CrashLog
import io.github.sudopydev.imageeditor.edit.Background
import io.github.sudopydev.imageeditor.edit.ColorRange
import io.github.sudopydev.imageeditor.edit.CropShape
import io.github.sudopydev.imageeditor.edit.PhotoFilter
import io.github.sudopydev.imageeditor.edit.Tone
import io.github.sudopydev.imageeditor.edit.shapedAs
import io.github.sudopydev.imageeditor.editor.AdjustPart
import io.github.sudopydev.imageeditor.editor.EditorNeeds
import io.github.sudopydev.imageeditor.editor.EditorScreen
import io.github.sudopydev.imageeditor.editor.EditorState
import io.github.sudopydev.imageeditor.editor.EditorViewModel
import io.github.sudopydev.imageeditor.editor.Tab
import io.github.sudopydev.imageeditor.files.EditStore
import io.github.sudopydev.imageeditor.finder
import io.github.sudopydev.imageeditor.resource
import io.github.sudopydev.imageeditor.settings.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner

@RunWith(ParameterizedRobolectricTestRunner::class)
class EditorPicturesTest(look: Look) : EditorPictures(look) {
    @Test
    fun opening() {
        val small = resource("coffee.jpg").use(BitmapFactory::decodeStream)
        val needs = EditorNeeds(EditStore(folder.root), CrashLog(folder.newFile()), ::finder, { null }, CoroutineScope(Dispatchers.IO))
        val model = EditorViewModel("not read here", needs, small)
        show { EditorScreen(EditorState(first = small), model, Settings(), SnackbarHostState(), {}, { _, _ -> }, {}) }
        save("opening")
    }

    @Test
    fun adjust() = with(open("astronaut.jpg")) {
        picture("tools")
        open(Tab.ADJUST)
        step { it.with(Tone.BRIGHTNESS, 18).with(Tone.WARMTH, 12) }
        picture("adjust")
        tools { it.copy(part = AdjustPart.CURVES) }
        picture("curves")
        tools { it.copy(part = AdjustPart.COLORS, range = ColorRange.ORANGE) }
        picture("colors")
        compose.onNodeWithText(text(R.string.more)).performScrollTo().performClick()
        picture("adjust-more")
    }

    @Test
    fun crop() = with(open("rocket.jpg")) {
        open(Tab.CROP)
        tools { it.copy(shape = CropShape.SQUARE) }
        val photo = checkNotNull(state.value.photo)
        geometry(finished = true) { it.copy(straighten = 4f, crop = it.crop.shapedAs(CropShape.SQUARE.ratioIn(photo))) }
        picture("crop")
    }

    @Test
    fun filters() = with(open("coffee.jpg")) {
        open(Tab.FILTERS)
        step { it.copy(filter = PhotoFilter.CINEMA) }
        until { state.value.filters.isNotEmpty() }
        picture("filters")
    }

    @Test
    fun retouch() = with(open("cat.jpg")) {
        open(Tab.RETOUCH)
        picture("retouch")
    }

    @Test
    fun cutout() = with(open("astronaut.jpg")) {
        open(Tab.CUTOUT)
        background(Background.NONE)
        picture("cutout")
        addPhoto(Uri.EMPTY, asBackground = true)
        until { state.value.edit.cutout.photo != null }
        picture("cutout-photo")
        background(Background.BLUR)
        picture("cutout-blur")
    }
}
