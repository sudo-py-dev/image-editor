package io.github.sudopydev.imageeditor

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.edit
import io.github.sudopydev.imageeditor.collage.CollageDraft
import io.github.sudopydev.imageeditor.crash.CrashActivity
import io.github.sudopydev.imageeditor.crash.CrashLog
import io.github.sudopydev.imageeditor.files.EditStore
import io.github.sudopydev.imageeditor.image.PersonFinder
import io.github.sudopydev.imageeditor.settings.Settings
import io.github.sudopydev.imageeditor.settings.SettingsStore
import io.github.sudopydev.imageeditor.ui.RecentFills
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

const val REPOSITORY = "https://github.com/sudo-py-dev/image-editor"

/** The few things that live as long as the app. */
class ImageEditorApp : Application() {
    val settings by lazy { SettingsStore(preferences(this)) }
    val recentFills by lazy { RecentFills(preferences(this)) }
    val store by lazy { EditStore(File(filesDir, "edits").apply { mkdirs() }) }
    val collageDraft by lazy { CollageDraft(File(filesDir, "collage")) }
    val crashLog by lazy { crashLogOf(this) }
    val personFinder by lazy { PersonFinder { assets.open("person.bin") } }

    /** For the last save of an edit, after its screen is closed. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun read(photo: Uri): InputStream? = contentResolver.openInputStream(photo)

    override fun onCreate() {
        super.onCreate()
        if (getProcessName(this).endsWith(":crash")) return
        val android = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            crashLog.record("crash", error)
            val opened = preferences(this).getLong(LAST_CRASH, 0)
            val now = System.currentTimeMillis()
            preferences(this).edit(commit = true) { putLong(LAST_CRASH, now) }
            // Twice in a row could be a loop, so the second time Android handles it alone.
            if (now - opened > LOOP_MS) startActivity(Intent(this, CrashActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            android?.uncaughtException(thread, error)
        }
    }

    companion object {
        private const val LAST_CRASH = "lastCrash"
        private const val LOOP_MS = 10_000L

        private fun preferences(context: Context) = context.getSharedPreferences("settings", MODE_PRIVATE)

        fun settingsOf(context: Context): Settings = SettingsStore(preferences(context)).settings.value

        fun crashLogOf(context: Context) = CrashLog(File(context.filesDir, "last-error.txt"))

        private fun getProcessName(context: Context): String = if (android.os.Build.VERSION.SDK_INT >= 28) {
            getProcessName()
        } else {
            val manager = context.getSystemService(android.app.ActivityManager::class.java)
            manager.runningAppProcesses.orEmpty().firstOrNull { it.pid == android.os.Process.myPid() }?.processName.orEmpty()
        }
    }
}
