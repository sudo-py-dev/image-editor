package io.github.sudopydev.imageeditor.settings

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import io.github.sudopydev.imageeditor.BuildConfig
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.REPOSITORY
import io.github.sudopydev.imageeditor.crash.CrashReport
import io.github.sudopydev.imageeditor.files.FileType
import io.github.sudopydev.imageeditor.ui.LinkButton
import io.github.sudopydev.imageeditor.ui.theme.Appearance
import io.github.sudopydev.imageeditor.ui.theme.Corner
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: Settings,
    language: String,
    onChange: ((Settings) -> Settings) -> Unit,
    onLanguage: (String) -> Unit,
    onLink: (String) -> Unit,
    onAbout: () -> Unit,
    onBack: () -> Unit
) = Page(stringResource(R.string.settings), onBack) {
    var choosingLanguage by rememberSaveable { mutableStateOf(false) } // why: Compose state
    SettingsGroup(stringResource(R.string.appearance)) {
        val themes = listOf(
            Appearance.SYSTEM to stringResource(R.string.same_as_phone),
            Appearance.LIGHT to stringResource(R.string.theme_light),
            Appearance.DARK to stringResource(R.string.theme_dark)
        )
        SettingsChoice(R.drawable.ic_contrast, stringResource(R.string.theme), settings.appearance, themes) { choice ->
            onChange { it.copy(appearance = choice) }
        }
        SettingsRow(R.drawable.ic_language, stringResource(R.string.language), languageName(language)) { choosingLanguage = true }
        if (Build.VERSION.SDK_INT >= 31) {
            SettingsSwitch(
                R.drawable.ic_palette,
                stringResource(R.string.phone_colors),
                stringResource(R.string.phone_colors_more),
                settings.phoneColors
            ) { on -> onChange { it.copy(phoneColors = on) } }
        }
    }
    SettingsGroup(stringResource(R.string.saving)) {
        val types = listOf(null to stringResource(R.string.same_type)) + FileType.entries.map { it to it.name }
        SettingsChoice(R.drawable.ic_image, stringResource(R.string.file_type), settings.fileType, types) { choice ->
            onChange { it.copy(fileType = choice) }
        }
        val qualities = listOf(
            Quality.HIGH to stringResource(R.string.quality_high),
            Quality.MEDIUM to stringResource(R.string.quality_medium),
            Quality.SMALL to stringResource(R.string.quality_small)
        )
        SettingsChoice(R.drawable.ic_high_quality, stringResource(R.string.quality), settings.quality, qualities) { choice ->
            onChange { it.copy(quality = choice) }
        }
        SettingsSwitch(
            R.drawable.ic_location_off,
            stringResource(R.string.remove_location),
            stringResource(R.string.remove_location_more),
            settings.removeLocation
        ) { on -> onChange { it.copy(removeLocation = on) } }
    }
    SettingsGroup(stringResource(R.string.support)) {
        SettingsRow(R.drawable.ic_feedback, stringResource(R.string.feedback), end = R.drawable.ic_open_in_new) {
            onLink("$REPOSITORY/issues/new/choose")
        }
        SettingsRow(R.drawable.ic_info, stringResource(R.string.about), BuildConfig.VERSION_NAME, onClick = onAbout)
    }
    if (choosingLanguage) {
        LanguageDialog(language, { choosingLanguage = false }) {
            choosingLanguage = false
            onLanguage(it)
        }
    }
}

/** Each language in its own words. */
@Composable
private fun languageName(tag: String): String {
    if (tag.isEmpty()) return stringResource(R.string.same_as_phone)
    val locale = Locale.forLanguageTag(tag)
    return locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
}

@Composable
private fun LanguageDialog(now: String, onDismiss: () -> Unit, onLanguage: (String) -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.language)) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            (listOf("") + LANGUAGES).forEach { tag ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = Size.touchMin).selectable(tag == now, role = Role.RadioButton) {
                        onLanguage(tag)
                    },
                    horizontalArrangement = Arrangement.spacedBy(Space.m),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(tag == now, onClick = null)
                    Text(languageName(tag), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    },
    confirmButton = { LinkButton(stringResource(R.string.cancel), onDismiss) }
)

@Composable
fun AboutScreen(report: String?, onLink: (String) -> Unit, onCopy: (String) -> Unit, onReport: (String) -> Unit, onBack: () -> Unit) =
    Page(stringResource(R.string.about), onBack) {
        var showReport by rememberSaveable { mutableStateOf(false) } // why: Compose state
        Column(
            Modifier.fillMaxWidth().padding(vertical = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.s),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painterResource(R.drawable.logo),
                contentDescription = null,
                Modifier.size(Size.logo).clip(RoundedCornerShape(Corner.card))
            )
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
            Text(BuildConfig.VERSION_NAME, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.about_text), textAlign = TextAlign.Center)
        }
        SettingsGroup(title = null) {
            val leaves = R.drawable.ic_open_in_new
            SettingsRow(R.drawable.ic_github, stringResource(R.string.source_code), end = leaves) { onLink(REPOSITORY) }
            SettingsRow(R.drawable.ic_privacy_tip, stringResource(R.string.privacy), stringResource(R.string.privacy_short), leaves) {
                onLink("$REPOSITORY#privacy")
            }
            SettingsRow(R.drawable.ic_gavel, stringResource(R.string.license), "MIT", leaves) { onLink("$REPOSITORY/blob/main/LICENSE") }
            val text = stringResource(if (report == null) R.string.no_crash else R.string.crash_short)
            SettingsRow(R.drawable.ic_bug_report, stringResource(R.string.crash_reports), text) { showReport = report != null }
        }
        if (showReport && report != null) {
            Column(Modifier.padding(top = Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                CrashReport(report, { onCopy(report) }, { onReport(report) })
            }
        }
    }
