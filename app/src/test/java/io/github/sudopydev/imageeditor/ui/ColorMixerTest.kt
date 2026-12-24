package io.github.sudopydev.imageeditor.ui

import android.content.Context
import android.graphics.Color
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.ColorStop
import io.github.sudopydev.imageeditor.edit.Fill
import io.github.sudopydev.imageeditor.edit.Gradient
import io.github.sudopydev.imageeditor.edit.Solid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ColorMixerTest {
    @get:Rule val compose = createComposeRule()
    private val app = ApplicationProvider.getApplicationContext<Context>()
    private val store = app.getSharedPreferences("test", Context.MODE_PRIVATE)
    private val recent = RecentFills(store)
    private var fill by mutableStateOf<Fill>(Solid(Color.RED)) // why: Compose state
    private var mixer by mutableStateOf<Mixer?>(Mixer()) // why: Compose state
    private var steps = 0 // why: counts the steps for Undo

    private fun text(id: Int, vararg parts: Any) = app.getString(id, *parts)

    private fun press(id: Int) = compose.onNodeWithText(text(id)).performClick()

    private fun show() = compose.setContent {
        CompositionLocalProvider(LocalRecentFills provides recent) {
            Column { mixer?.let { ColorMixer(fill, it, MixerEvents({ new -> mixer = new }, { new -> fill = new }, { steps++ })) } }
        }
    }

    @Test
    fun `the square changes strength and light, and one move is one step`() {
        show()
        compose.onNodeWithContentDescription(text(R.string.color_square)).performTouchInput {
            down(center)
            moveTo(Offset(width - 1f, height - 1f))
            moveTo(Offset(width / 2f, height / 2f))
            up()
        }
        val (red, green, blue) = Color.valueOf(fill.main).components
        assertEquals(0.5f, red, 0.02f)
        assertEquals(0.25f, green, 0.02f)
        assertEquals(green, blue)
        assertEquals(1, steps)
    }

    @Test
    fun `the hue can be chosen for grey, and is seen when it gets stronger`() {
        fill = Solid(Color.WHITE)
        show()
        compose.onNodeWithContentDescription(text(R.string.hue)).performSemanticsAction(SemanticsActions.SetProgress) {
            assertTrue(it(240f))
        }
        assertEquals(Solid(Color.WHITE), fill)
        compose.onNodeWithContentDescription(text(R.string.color_square)).performTouchInput {
            down(center)
            moveTo(Offset(width - 1f, 0f))
            up()
        }
        assertTrue(hexOf(fill.main), Color.blue(fill.main) > 250 && Color.red(fill.main) < 5)
    }

    @Test
    fun `a typed code is the color, and a broken one changes nothing`() {
        show()
        compose.onNode(hasSetTextAction()).performTextReplacement("#1F8A70")
        assertEquals(Solid(0xFF1F8A70.toInt()), fill)
        for (broken in listOf("", "#", "12345", "GGGGGG", "+12345", "#1234567890")) {
            compose.onNode(hasSetTextAction()).performTextReplacement(broken)
            assertEquals(broken, Solid(0xFF1F8A70.toInt()), fill)
        }
    }

    @Test
    fun `looking at gradients and back does not lose the color`() {
        show()
        press(R.string.gradient)
        assertEquals(READY_GRADIENTS.first().second, fill)
        compose.onAllNodesWithText(text(R.string.color))[0].performClick()
        assertEquals(Solid(Color.RED), fill)
    }

    @Test
    fun `a dot can be moved, added, colored and removed`() {
        fill = Gradient(listOf(ColorStop(0f, Color.RED), ColorStop(1f, Color.BLUE)))
        show()
        compose.onNodeWithText(text(R.string.remove)).assertIsNotEnabled()
        press(R.string.add)
        val middle = text(R.string.color_dot, 3, 3) + ", #7F007F"
        compose.onNodeWithContentDescription(middle).performTouchInput {
            down(center)
            moveBy(Offset(-width.toFloat(), 0f))
            up()
        }
        assertTrue((fill as Gradient).stops[2].at in 0.2f..0.45f)
        compose.onAllNodesWithText(text(R.string.color))[1].performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("00FF00")
        assertEquals(Color.GREEN, (fill as Gradient).stops[2].color)
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        press(R.string.remove)
        assertEquals(listOf(Color.RED, Color.BLUE), (fill as Gradient).stops.map { it.color })
    }

    @Test
    fun `an own color is there the next time, also after the app was closed`() {
        show()
        compose.onNode(hasSetTextAction()).performTextReplacement("1F8A70")
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.waitForIdle()
        assertNull(mixer)
        assertEquals(listOf(Solid(0xFF1F8A70.toInt())), RecentFills(store).fills)
        store.edit().putString("recentFills", "[broken").commit()
        assertEquals(emptyList<Fill>(), RecentFills(store).fills)
    }
}
