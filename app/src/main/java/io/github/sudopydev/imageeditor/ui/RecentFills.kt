package io.github.sudopydev.imageeditor.ui

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.core.content.edit
import io.github.sudopydev.imageeditor.edit.Fill
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** The last own colors and gradients, the newest first. They are the same in the editor and in a collage. */
class RecentFills(private val saved: SharedPreferences?) {
    var fills by mutableStateOf(load()) // why: Compose state
        private set

    fun used(fill: Fill) {
        if (READY_COLORS.any { it.second == fill } || READY_GRADIENTS.any { it.second == fill }) return
        fills = (listOf(fill) + (fills - fill)).take(MOST)
        saved?.edit { putString(KEY, Json.encodeToString(fills)) }
    }

    private fun load(): List<Fill> = try {
        saved?.getString(KEY, null)?.let { Json.decodeFromString<List<Fill>>(it) }.orEmpty()
    } catch (_: SerializationException) {
        emptyList()
    }

    private companion object {
        const val MOST = 8
        const val KEY = "recentFills"
    }
}

val LocalRecentFills = staticCompositionLocalOf { RecentFills(saved = null) }
