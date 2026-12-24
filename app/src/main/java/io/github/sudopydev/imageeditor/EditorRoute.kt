package io.github.sudopydev.imageeditor

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.sudopydev.imageeditor.editor.EditorEvent
import io.github.sudopydev.imageeditor.editor.EditorNeeds
import io.github.sudopydev.imageeditor.editor.EditorScreen
import io.github.sudopydev.imageeditor.editor.EditorViewModel
import io.github.sudopydev.imageeditor.editor.Exporter
import io.github.sudopydev.imageeditor.files.FileType
import io.github.sudopydev.imageeditor.files.copyTo
import io.github.sudopydev.imageeditor.settings.Settings
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun EditorRoute(app: ImageEditorApp, id: String, settings: Settings, first: Bitmap?, onClose: () -> Unit) = OwnModels {
    val model = viewModel<EditorViewModel>(
        factory = viewModelFactory {
            initializer { EditorViewModel(id, EditorNeeds(app.store, app.crashLog, { app.personFinder }, app::read, app.scope), first) }
        }
    )
    val state by model.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val resources = LocalResources.current
    val haptic = LocalHapticFeedback.current
    val exporter = remember { Exporter(app, { app.settings.settings.value }) }
    var asBackground by rememberSaveable { mutableStateOf(false) } // why: Compose state
    var waiting by rememberSaveable { mutableStateOf<String?>(null) } // why: Compose state, the file that needs a place
    val pick = rememberPhotoPicker { model.addPhoto(it, asBackground) }
    val place = rememberLauncherForActivityResult(CreateDocument("image/*")) { target ->
        val file = waiting?.let(::File)
        if (target != null && file != null) {
            model.act("save to file") {
                withContext(Dispatchers.IO) { copyTo(context, file, target) }
                model.tell(R.string.saved)
            }
        }
    }
    LaunchedEffect(model) {
        model.events.collect { event ->
            when (event) {
                is EditorEvent.Message -> {
                    if (event.text == R.string.saved_to_gallery || event.text == R.string.saved) {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    }
                    launch {
                        snackbar.currentSnackbarData?.dismiss()
                        snackbar.showSnackbar(resources.getString(event.text))
                    }
                }

                is EditorEvent.Cancelled -> launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val (text, undo) = resources.run { getString(R.string.changes_removed) to getString(R.string.undo) }
                    val answer = snackbar.showSnackbar(text, undo, duration = SnackbarDuration.Long)
                    if (answer == SnackbarResult.ActionPerformed) model.step { event.removed }
                }

                is EditorEvent.Share -> context.share(event.file, event.type)

                is EditorEvent.ChoosePlace -> {
                    waiting = event.file.path
                    place.launch(event.name)
                }
            }
        }
    }
    // The offer to undo is only for what was left last.
    LaunchedEffect(state.tools.tab) { if (state.tools.tab != null) snackbar.currentSnackbarData?.dismiss() }
    // Also when the app is closed from the list of recent apps.
    LifecycleStartEffect(model) { onStopOrDispose { model.saveNow() } }
    EditorScreen(
        state,
        model,
        settings,
        snackbar,
        onPickPhoto = {
            asBackground = it
            pick()
        },
        onExport = { choice, share -> model.export(choice, share, exporter) },
        onClose = onClose
    )
}

private fun Context.share(file: File, type: FileType) {
    val link = FileProvider.getUriForFile(this, "$packageName.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType(type.mime)
        .putExtra(Intent.EXTRA_STREAM, link)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, link)
    startActivity(Intent.createChooser(send, null))
}

/** Android's own picker, so no permission is needed. */
@Composable
fun rememberPhotoPicker(onPhoto: (Uri) -> Unit): () -> Unit {
    val pick = rememberLauncherForActivityResult(PickVisualMedia()) { it?.let(onPhoto) }
    return { pick.launch(PickVisualMediaRequest(ImageOnly)) }
}

/** The phone's camera app takes the photo, so no permission is needed. Its address stays while our app waits. */
@Composable
fun rememberCamera(onPhoto: (Uri) -> Unit, onNoCamera: () -> Unit): () -> Unit {
    val context = LocalContext.current
    var target by rememberSaveable { mutableStateOf<String?>(null) } // why: Compose state
    val take = rememberLauncherForActivityResult(TakePicture()) { taken ->
        val link = target
        if (taken && link != null) onPhoto(link.toUri())
    }
    return {
        val file = File(File(context.cacheDir, "camera").apply { mkdirs() }, "photo.jpg")
        file.delete()
        val link = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        target = link.toString()
        try {
            take.launch(link)
        } catch (_: ActivityNotFoundException) {
            onNoCamera()
        }
    }
}
