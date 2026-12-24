package io.github.sudopydev.imageeditor.crash

import androidx.core.net.toUri
import io.github.sudopydev.imageeditor.isFromOutside
import java.io.File
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CrashLogTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun `the report never has the message, because it can hold a private file name`() {
        val report = report("open photo", IllegalStateException("x", IOException("/sdcard/me and my secret.jpg")))
        assertFalse(report, "secret" in report)
        assertTrue(report, "java.io.IOException" in report && "Action: open photo" in report)
    }

    @Test
    fun `even full memory is caught, told and written down`() = runTest {
        val log = CrashLog(File(folder.root, "log"))
        val told = mutableListOf<Throwable>()
        log.guard("draw", { told += it }) { throw OutOfMemoryError() }
        assertTrue(told.single() is OutOfMemoryError && "OutOfMemoryError" in log.last().orEmpty())
    }

    @Test
    fun `another app cannot make us open our own private files`() {
        assertTrue(isFromOutside("content://media/external/1".toUri(), "app.files"))
        for (link in listOf("content://app.files/shared/a", "content://0@app.files/shared/a", "file:///data/a", "https://a.b/c")) {
            assertFalse(link, isFromOutside(link.toUri(), "app.files"))
        }
    }
}
