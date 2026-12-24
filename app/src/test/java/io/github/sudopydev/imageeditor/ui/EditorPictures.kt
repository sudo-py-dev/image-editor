package io.github.sudopydev.imageeditor.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.sudopydev.imageeditor.crash.CrashLog
import io.github.sudopydev.imageeditor.editor.EditorNeeds
import io.github.sudopydev.imageeditor.editor.EditorScreen
import io.github.sudopydev.imageeditor.editor.EditorViewModel
import io.github.sudopydev.imageeditor.files.EditStore
import io.github.sudopydev.imageeditor.finder
import io.github.sudopydev.imageeditor.resource
import io.github.sudopydev.imageeditor.settings.Settings
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.robolectric.RuntimeEnvironment

abstract class EditorPictures(look: Look) : Pictures(look) {
    @get:Rule val folder = TemporaryFolder()

    protected fun text(id: Int) = RuntimeEnvironment.getApplication().getString(id)

    protected fun open(photo: String): EditorViewModel {
        val store = EditStore(folder.newFolder())
        val needs =
            EditorNeeds(store, CrashLog(File(folder.root, "log")), ::finder, { resource("cat.jpg") }, CoroutineScope(Dispatchers.IO))
        val id = runBlocking { store.create { resource(photo) } }
        val model = EditorViewModel(id, needs)
        show {
            val state by model.state.collectAsState()
            EditorScreen(state, model, Settings(), SnackbarHostState(), {}, { _, _ -> }, {})
        }
        ready(model)
        return model
    }

    protected fun ready(model: EditorViewModel) = until {
        model.state.value.run { picture != null && !working }
    }

    protected fun EditorViewModel.picture(name: String) {
        ready(this)
        save(name)
    }
}
