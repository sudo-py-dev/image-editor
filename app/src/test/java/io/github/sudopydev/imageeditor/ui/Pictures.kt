package io.github.sudopydev.imageeditor.ui

import android.graphics.Bitmap
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import io.github.sudopydev.imageeditor.ui.theme.AppTheme
import io.github.sudopydev.imageeditor.ui.theme.Appearance
import java.io.File
import java.time.Duration
import org.junit.Rule
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** One kind of phone or tablet, and how the person set it. */
data class Look(val name: String, val device: String, val dark: Boolean = false, val text: Float = 1f)

val LOOKS = listOf(
    Look("light", "en-w411dp-h891dp-xhdpi"),
    Look("dark", "en-w411dp-h891dp-xhdpi", dark = true),
    Look("hebrew", "iw-ldrtl-w411dp-h891dp-xhdpi"),
    Look("small", "en-w320dp-h568dp-xhdpi"),
    Look("sideways", "en-w891dp-h411dp-land-xhdpi"),
    Look("tablet", "en-w800dp-h1280dp-hdpi"),
    Look("big-text", "en-w411dp-h891dp-xhdpi", text = 2f),
    Look("small-big-text", "iw-ldrtl-w320dp-h568dp-xhdpi", dark = true, text = 2f)
)

/** Draws every screen into build/pictures, to be looked at. */
abstract class Pictures(private val look: Look) {
    @get:Rule val compose = createComposeRule()

    fun show(content: @Composable () -> Unit) {
        RuntimeEnvironment.setQualifiers(look.device)
        RuntimeEnvironment.setFontScale(look.text)
        compose.setContent { AppTheme(if (look.dark) Appearance.DARK else Appearance.LIGHT) { content() } }
    }

    /** Pictures are made on real threads, so this gives them real time. It must be ready for longer than the app waits before it shows that it works. */
    fun until(ready: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        var calm = 0 // why: counts the looks in a row that were ready
        while (calm < 10) {
            check(System.currentTimeMillis() < end) { "This took too long" }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            compose.waitForIdle()
            Thread.sleep(40)
            calm = if (ready()) calm + 1 else 0
        }
    }

    /** The newest window, so a dialog or a sheet is drawn too. */
    fun save(name: String) {
        compose.waitForIdle()
        val hasWindow = compose.onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty()
        val screen = if (hasWindow) compose.onNode(isDialog()) else compose.onRoot()
        val picture = screen.captureToImage().asAndroidBitmap()
        val file = File(checkNotNull(System.getProperty("pictures")), "${look.name}/$name.png").apply { parentFile?.mkdirs() }
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun looks() = LOOKS
    }
}
