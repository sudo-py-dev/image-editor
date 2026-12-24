package io.github.sudopydev.imageeditor.settings

import android.app.LocaleManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import io.github.sudopydev.imageeditor.files.FileType
import io.github.sudopydev.imageeditor.ui.theme.Appearance
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet

/** The languages of the app. An empty tag means "same as phone". */
val LANGUAGES = listOf("en", "iw")

enum class Quality(val percent: Int) { HIGH(95), MEDIUM(85), SMALL(70) }

/** [fileType] is null for "same as the original". */
data class Settings(
    val appearance: Appearance = Appearance.SYSTEM,
    val language: String = "",
    val phoneColors: Boolean = false,
    val fileType: FileType? = null,
    val quality: Quality = Quality.HIGH,
    val removeLocation: Boolean = true
)

class SettingsStore(private val saved: SharedPreferences) {
    private val _settings = MutableStateFlow(
        Settings(
            appearance = saved.choice("appearance") ?: Appearance.SYSTEM,
            language = saved.getString("language", null).orEmpty(),
            phoneColors = saved.getBoolean("phoneColors", false),
            fileType = saved.choice<FileType>("fileType"),
            quality = saved.choice("quality") ?: Quality.HIGH,
            removeLocation = saved.getBoolean("removeLocation", true)
        )
    )
    val settings = _settings.asStateFlow()

    fun change(change: (Settings) -> Settings) {
        val now = _settings.updateAndGet(change)
        saved.edit {
            putString("appearance", now.appearance.name)
            putString("language", now.language)
            putBoolean("phoneColors", now.phoneColors)
            putString("fileType", now.fileType?.name)
            putString("quality", now.quality.name)
            putBoolean("removeLocation", now.removeLocation)
        }
    }
}

private inline fun <reified T : Enum<T>> SharedPreferences.choice(key: String): T? =
    getString(key, null)?.let { name -> enumValues<T>().firstOrNull { it.name == name } }

/** From Android 13 the phone keeps the language of each app, and it can also be changed in the phone's settings. */
fun languageNow(context: Context, settings: Settings): String {
    if (Build.VERSION.SDK_INT < 33) return settings.language
    val chosen = context.getSystemService(LocaleManager::class.java).applicationLocales
    return if (chosen.isEmpty) "" else LANGUAGES.firstOrNull { Locale.forLanguageTag(it).language == chosen[0].language }.orEmpty()
}

fun setPhoneLanguage(context: Context, language: String) {
    if (Build.VERSION.SDK_INT >= 33) {
        context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(language)
    }
}

/** Before Android 13 the app puts its own language on each screen. */
fun Context.inLanguage(language: String): Context {
    if (Build.VERSION.SDK_INT >= 33 || language.isEmpty()) return this
    val config = android.content.res.Configuration(resources.configuration)
    config.setLocales(LocaleList.forLanguageTags(language))
    return createConfigurationContext(config)
}
