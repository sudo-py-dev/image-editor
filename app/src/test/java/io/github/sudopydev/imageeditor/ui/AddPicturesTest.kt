package io.github.sudopydev.imageeditor.ui

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.Background
import io.github.sudopydev.imageeditor.edit.Frame
import io.github.sudopydev.imageeditor.edit.FrameStyle
import io.github.sudopydev.imageeditor.edit.PhotoFilter
import io.github.sudopydev.imageeditor.edit.Place
import io.github.sudopydev.imageeditor.edit.ShapeKind
import io.github.sudopydev.imageeditor.edit.ShapeLayer
import io.github.sudopydev.imageeditor.edit.Solid
import io.github.sudopydev.imageeditor.edit.Spot
import io.github.sudopydev.imageeditor.edit.StickerLayer
import io.github.sudopydev.imageeditor.edit.TextLayer
import io.github.sudopydev.imageeditor.edit.TextLook
import io.github.sudopydev.imageeditor.editor.LayerPart
import io.github.sudopydev.imageeditor.editor.Tab
import io.github.sudopydev.imageeditor.editor.fill
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner

@RunWith(ParameterizedRobolectricTestRunner::class)
class AddPicturesTest(look: Look) : EditorPictures(look) {
    @Test
    fun add() = with(open("coffee.jpg")) {
        open(Tab.ADD)
        picture("add")
        addLayer { StickerLayer(it, "❤️", Place(0.22f, 0.24f, 0.12f, -12f)) }
        addLayer { ShapeLayer(it, ShapeKind.ARROW, Solid(0xFFE53935.toInt()), place = Place(0.75f, 0.7f, 0.2f, 200f)) }
        addLayer { TextLayer(it, "Good morning", look = TextLook.SHADOW, place = Place(0.5f, 0.85f, 0.1f)) }
        picture("add-text")
        tools { it.copy(layerPart = LayerPart.SIZE) }
        picture("add-text-size")
        tools { it.copy(layerPart = LayerPart.STYLE) }
        picture("add-text-style")
        tools { it.copy(selected = 1) }
        picture("add-sticker")
        tools { it.copy(selected = null, drawing = true) }
        paint((0..20).map { Spot(0.2f + it * 0.03f, 0.12f + 0.03f * kotlin.math.sin(it.toFloat())) })
        picture("draw")
    }

    @Test
    fun colors() = with(open("coffee.jpg")) {
        open(Tab.ADD)
        addLayer { TextLayer(it, "Good morning", READY_GRADIENTS[0].second, place = Place(0.5f, 0.7f, 0.18f)) }
        picture("color-row")
        tools { it.copy(mixer = Mixer()) }
        picture("gradient")
        step { it.withLayer(TextLayer(1, "Good morning", Solid(0xFF1F8A70.toInt()), place = Place(0.5f, 0.7f, 0.18f))) }
        picture("color")
        val at = compose.onNodeWithContentDescription(text(R.string.photo))
        compose.onNodeWithText(text(R.string.from_photo)).performScrollTo().performClick()
        at.performTouchInput { down(center) }
        picture("color-from-photo")
        assertNotEquals(Solid(0xFF1F8A70.toInt()), state.value.fill)
        at.performTouchInput { up() }
        ready(this)
        assertFalse(state.value.tools.picks)
    }

    @Test
    fun gradientBehind() = with(open("astronaut.jpg")) {
        open(Tab.CUTOUT)
        step { it.copy(cutout = it.cutout.copy(color = READY_GRADIENTS[4].second)) }
        background(Background.COLOR)
        picture("cutout-gradient")
    }

    @Test
    fun frame() = with(open("rocket.jpg")) {
        open(Tab.FRAME)
        step { it.copy(frame = Frame(FrameStyle.POLAROID)) }
        picture("frame")
    }

    @Test
    fun saveSheet() = with(open("cat.jpg")) {
        compose.onNodeWithText(text(R.string.save)).performClick()
        picture("save")
    }

    @Test
    fun stickers() = with(open("cat.jpg")) {
        open(Tab.ADD)
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.stickers)).performClick()
        picture("stickers")
    }

    @Test
    fun compare() = with(open("cat.jpg")) {
        step { it.copy(filter = PhotoFilter.MONO) }
        ready(this)
        compare(true)
        until { state.value.compared != null }
        compose.onNodeWithContentDescription(text(R.string.compare)).assertExists()
        picture("compare")
    }
}
