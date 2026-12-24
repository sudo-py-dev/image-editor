package io.github.sudopydev.imageeditor

import android.content.Intent
import android.os.Looper
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.net.toUri
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Duration
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The whole app, from the first screen to the last. */
@Config(application = ImageEditorApp::class)
@RunWith(RobolectricTestRunner::class)
class AppTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<ImageEditorApp>()

    private fun share(name: String): Intent {
        val link = "content://photos/$name".toUri()
        shadowOf(app.contentResolver).registerInputStreamSupplier(link) { resource(name) }
        return Intent(app, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("image/*").putExtra(Intent.EXTRA_STREAM, link)
    }

    private fun waitFor(what: androidx.compose.ui.test.SemanticsMatcher) {
        val end = System.currentTimeMillis() + 30_000
        while (compose.onAllNodes(what).fetchSemanticsNodes().isEmpty()) {
            check(System.currentTimeMillis() < end) { "Not on the screen: ${what.description}" }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            Thread.sleep(20)
        }
    }

    private fun press(id: Int) = compose.onNodeWithText(app.getString(id)).performClick()

    private val ready get() = hasText(app.getString(R.string.save)) and isEnabled()

    @Test
    fun `a shared photo opens, stays after rotation, and waits on the first screen after Back`() {
        ActivityScenario.launch<MainActivity>(share("cat.jpg")).use { screen ->
            waitFor(ready)
            press(R.string.crop)
            press(R.string.mirror)
            waitFor(hasContentDescription(app.getString(R.string.undo)) and isEnabled())
            screen.recreate()
            waitFor(hasText(app.getString(R.string.done)))
            compose.onNodeWithText(app.getString(R.string.mirror)).assertExists("The open tool was lost")
            waitFor(hasContentDescription(app.getString(R.string.undo)) and isEnabled())
            screen.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitFor(ready)
            waitFor(hasContentDescription(app.getString(R.string.undo)) and isEnabled())
            screen.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitFor(hasText(app.getString(R.string.recent_edits)))
            waitFor(hasContentDescription(app.getString(R.string.edited_photo)))
        }
    }

    @Test
    fun `a deleted edit comes back with Undo`() {
        ActivityScenario.launch<MainActivity>(share("coffee.jpg")).use { screen ->
            waitFor(ready)
            screen.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitFor(hasContentDescription(app.getString(R.string.more)))
            compose.onNodeWithContentDescription(app.getString(R.string.more)).performClick()
            waitFor(hasText(app.getString(R.string.delete_edit)))
            press(R.string.delete_edit)
            waitFor(hasText(app.getString(R.string.undo)))
            press(R.string.undo)
            waitFor(hasContentDescription(app.getString(R.string.more)))
        }
    }

    @Test
    fun `X in a tool takes its changes away, and Undo in the message brings them back`() {
        val undo = hasContentDescription(app.getString(R.string.undo)) and isEnabled()
        ActivityScenario.launch<MainActivity>(share("cat.jpg")).use {
            waitFor(ready)
            press(R.string.crop)
            compose.onAllNodes(undo).assertCountEquals(0)
            press(R.string.mirror)
            waitFor(undo)
            compose.onNodeWithContentDescription(app.getString(R.string.cancel)).performClick()
            waitFor(hasText(app.getString(R.string.changes_removed)))
            compose.onAllNodes(undo).assertCountEquals(0)
            press(R.string.undo)
            waitFor(undo)
        }
    }

    @Test
    fun `a broken file says so and the app stays open`() {
        ActivityScenario.launch<MainActivity>(share("robolectric.properties")).use {
            waitFor(hasText(app.getString(R.string.not_a_photo)))
            press(R.string.collage)
            waitFor(hasText(app.getString(R.string.choose_photos)))
        }
    }

    @Test
    fun `settings and about open and Back goes one step each time`() {
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            compose.onNodeWithContentDescription(app.getString(R.string.settings)).performClick()
            compose.onNodeWithText(app.getString(R.string.about)).performScrollTo().performClick()
            waitFor(hasText(app.getString(R.string.source_code)))
            screen.recreate()
            waitFor(hasText(app.getString(R.string.source_code)))
            screen.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitFor(hasText(app.getString(R.string.phone_colors)))
            screen.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitFor(hasText(app.getString(R.string.open_photo)))
        }
    }

    private fun shareMany(vararg names: String): Intent {
        names.forEach(::share)
        val links = names.map { "content://photos/$it".toUri() }
        return Intent(app, MainActivity::class.java).setAction(Intent.ACTION_SEND_MULTIPLE).setType("image/*")
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(links))
    }

    @Test
    fun `several shared photos make a collage that rotation and Back do not lose`() {
        val ready = hasText(app.getString(R.string.next)) and isEnabled()
        ActivityScenario.launch<MainActivity>(shareMany("cat.jpg", "coffee.jpg")).use { screen ->
            waitFor(ready)
            screen.recreate()
            waitFor(ready)
            screen.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitFor(hasText(app.getString(R.string.collage_closed)))
            press(R.string.undo)
            waitFor(ready)
        }
    }

    @Test
    fun `a photo shared while the app is open is opened`() {
        val photo = share("cat.jpg")
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            waitFor(hasText(app.getString(R.string.open_photo)))
            screen.onActivity { InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, photo) }
            waitFor(ready)
        }
    }
}
