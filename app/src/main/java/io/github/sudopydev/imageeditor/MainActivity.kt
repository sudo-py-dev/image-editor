package io.github.sudopydev.imageeditor

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sudopydev.imageeditor.settings.inLanguage
import io.github.sudopydev.imageeditor.ui.LocalRecentFills
import io.github.sudopydev.imageeditor.ui.theme.AppTheme

class MainActivity : ComponentActivity() {
    private var shared by mutableStateOf<List<Uri>>(emptyList()) // why: Compose state, photos from another app

    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.inLanguage(ImageEditorApp.settingsOf(base).language))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) shared = photosIn(intent)
        val app = application as ImageEditorApp
        setContent {
            val settings by app.settings.settings.collectAsStateWithLifecycle()
            AppTheme(settings.appearance, settings.phoneColors) {
                CompositionLocalProvider(LocalRecentFills provides app.recentFills) {
                    AppScreens(app, settings, shared, onSharedOpened = { shared = emptyList() })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        shared = photosIn(intent)
    }

    /** Only links from other apps. One to our own private files could be a trick. */
    private fun photosIn(intent: Intent): List<Uri> {
        val links = when (intent.action) {
            Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))

            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()

            Intent.ACTION_VIEW, Intent.ACTION_EDIT -> listOfNotNull(intent.data)

            else -> emptyList()
        }
        return links.filter { isFromOutside(it, "$packageName.files") }
    }
}

/** `host` and not `authority`, which can hide our name behind "0@". */
fun isFromOutside(uri: Uri, ownProvider: String) = uri.scheme == "content" && uri.host != ownProvider
