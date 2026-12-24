package io.github.sudopydev.imageeditor.ui

import android.graphics.BitmapFactory
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.collage.Collage
import io.github.sudopydev.imageeditor.collage.CollageEvents
import io.github.sudopydev.imageeditor.collage.CollagePhoto
import io.github.sudopydev.imageeditor.collage.CollageScreen
import io.github.sudopydev.imageeditor.collage.CollageState
import io.github.sudopydev.imageeditor.crash.CrashScreen
import io.github.sudopydev.imageeditor.crash.report
import io.github.sudopydev.imageeditor.editor.TextSheet
import io.github.sudopydev.imageeditor.home.HomeEvents
import io.github.sudopydev.imageeditor.home.HomeScreen
import io.github.sudopydev.imageeditor.home.HomeState
import io.github.sudopydev.imageeditor.home.RecentEdit
import io.github.sudopydev.imageeditor.resource
import io.github.sudopydev.imageeditor.settings.AboutScreen
import io.github.sudopydev.imageeditor.settings.Settings
import io.github.sudopydev.imageeditor.settings.SettingsScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(ParameterizedRobolectricTestRunner::class)
class OtherPicturesTest(look: Look) : Pictures(look) {
    private val photos = listOf("cat", "coffee", "rocket", "astronaut").map { name ->
        resource("$name.jpg").use { BitmapFactory.decodeStream(it) }
    }
    private val homeEvents = HomeEvents({}, {}, {}, {}, {}, {})

    @Test
    fun welcome() {
        show { HomeScreen(HomeState(emptyList()), SnackbarHostState(), homeEvents) }
        save("home-empty")
    }

    @Test
    fun home() {
        val recent = (photos + photos).mapIndexed { at, photo -> RecentEdit("$at", photo) }
        show { HomeScreen(HomeState(recent), SnackbarHostState(), homeEvents) }
        save("home")
    }

    @Test
    fun homeLoading() {
        val recent = photos.mapIndexed { at, photo -> RecentEdit("$at", photo.takeIf { at < 2 }) }
        show { HomeScreen(HomeState(recent), SnackbarHostState(), homeEvents) }
        save("home-loading")
    }

    private val collageEvents = CollageEvents({}, {}, {}, {}, {}, {}, {})

    @Test
    fun emptyCollage() {
        show { CollageScreen(CollageState(), SnackbarHostState(), collageEvents) }
        save("collage-empty")
    }

    @Test
    fun collage() {
        show { CollageScreen(CollageState(Collage(photos.map(::CollagePhoto)), selected = 1), SnackbarHostState(), collageEvents) }
        save("collage")
    }

    @Test
    fun collageGradient() {
        val collage = Collage(photos.map(::CollagePhoto), gap = 60, color = READY_GRADIENTS[5].second)
        show { CollageScreen(CollageState(collage, mixer = Mixer()), SnackbarHostState(), collageEvents) }
        save("collage-gradient")
    }

    @Test
    fun settings() {
        show { SettingsScreen(Settings(), "", {}, {}, {}, {}, {}) }
        save("settings")
        compose.onNodeWithText(RuntimeEnvironment.getApplication().getString(R.string.language)).performScrollTo().performClick()
        save("language")
    }

    @Test
    fun text() {
        show { TextSheet("Hello") {} }
        save("text")
    }

    @Test
    fun about() {
        show { AboutScreen(null, {}, {}, {}, {}) }
        save("about")
    }

    @Test
    fun crash() {
        show { CrashScreen(report("draw", IllegalStateException()), {}, {}, {}) }
        save("crash")
    }
}
