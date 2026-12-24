package io.github.sudopydev.imageeditor.crash

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.core.net.toUri
import io.github.sudopydev.imageeditor.ImageEditorApp
import io.github.sudopydev.imageeditor.MainActivity
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.REPOSITORY
import io.github.sudopydev.imageeditor.settings.inLanguage
import io.github.sudopydev.imageeditor.ui.AppButton
import io.github.sudopydev.imageeditor.ui.SoftButton
import io.github.sudopydev.imageeditor.ui.theme.AppTheme
import io.github.sudopydev.imageeditor.ui.theme.Corner
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space

/** Shown after a crash, in its own process, so it works when the rest of the app does not. */
class CrashActivity : ComponentActivity() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.inLanguage(ImageEditorApp.settingsOf(base).language))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val report = ImageEditorApp.crashLogOf(this).last().orEmpty()
        val settings = ImageEditorApp.settingsOf(this)
        setContent {
            AppTheme(settings.appearance, settings.phoneColors) {
                CrashScreen(
                    report,
                    onOpen = {
                        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        finish()
                    },
                    onCopy = { copyReport(report) },
                    onReport = { openReport(report) }
                )
            }
        }
    }
}

@Composable
fun CrashScreen(report: String, onOpen: () -> Unit, onCopy: () -> Unit, onReport: () -> Unit) = Surface(Modifier.fillMaxSize()) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).safeDrawingPadding().padding(Space.xl).widthIn(max = Size.contentMax),
        verticalArrangement = Arrangement.spacedBy(Space.m)
    ) {
        Text(stringResource(R.string.crash_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.crash_text))
        AppButton(stringResource(R.string.open_again), onOpen, Modifier.fillMaxWidth())
        CrashReport(report, onCopy, onReport)
    }
}

/** The whole report is shown first, and the person decides. */
@Composable
fun CrashReport(report: String, onCopy: () -> Unit, onReport: () -> Unit) {
    SoftButton(stringResource(R.string.report_on_github), onReport, Modifier.fillMaxWidth(), R.drawable.ic_github)
    SoftButton(stringResource(R.string.copy_report), onCopy, Modifier.fillMaxWidth(), R.drawable.ic_content_copy)
    Surface(Modifier.fillMaxWidth(), RoundedCornerShape(Corner.card), MaterialTheme.colorScheme.surfaceContainerHigh) {
        Text(report, Modifier.padding(Space.l), style = MaterialTheme.typography.bodySmall)
    }
}

fun Context.copyReport(report: String) {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(getString(R.string.crash_reports), report))
    Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
}

fun Context.openReport(report: String) {
    val link = "$REPOSITORY/issues/new".toUri().buildUpon()
        .appendQueryParameter("template", "crash_report.yml")
        .appendQueryParameter("report", report)
        .build()
    // Only a browser: the GitHub app opens the form empty.
    val browser = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER).setData(link)
    try {
        startActivity(browser)
    } catch (_: ActivityNotFoundException) {
        copyReport(report)
    }
}

fun Context.openLink(link: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, link.toUri()))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, link, Toast.LENGTH_LONG).show()
    }
}
