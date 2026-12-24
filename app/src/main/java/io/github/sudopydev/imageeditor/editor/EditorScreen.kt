package io.github.sudopydev.imageeditor.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.TextLayer
import io.github.sudopydev.imageeditor.settings.Settings
import io.github.sudopydev.imageeditor.ui.Message
import io.github.sudopydev.imageeditor.ui.theme.Part
import io.github.sudopydev.imageeditor.ui.theme.Size

@Composable
fun EditorScreen(
    state: EditorState,
    model: EditorViewModel,
    settings: Settings,
    snackbar: SnackbarHostState,
    onPickPhoto: (asBackground: Boolean) -> Unit,
    onExport: (SaveChoice, share: Boolean) -> Unit,
    onClose: () -> Unit
) {
    var saving by rememberSaveable { mutableStateOf(false) } // why: Compose state
    var writing by rememberSaveable { mutableStateOf(false) } // why: Compose state
    BackHandler(state.tools.tab != null) { model.close(keep = true) }
    Surface(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.safeDrawingPadding()) {
            // The keyboard makes the space lower, but it does not turn the phone.
            val wide = LocalWindowInfo.current.containerSize.run { width > height }
            val sidePanel = minOf(Size.sidePanel, maxWidth / 2)
            val tall = maxHeight
            if (state.failed) {
                Message(R.drawable.ic_error, stringResource(R.string.cannot_open), stringResource(R.string.back), onClose)
                return@BoxWithConstraints
            }
            val stage = @Composable { modifier: Modifier ->
                Box(modifier) {
                    Stage(state, model.painter, stageEvents(model) { writing = true })
                    val opening = state.picture == null && state.first == null
                    if (opening || state.working || state.saving) {
                        CircularProgressIndicator(Modifier.align(Alignment.Center))
                    }
                    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
                }
            }
            val bar = @Composable { EditorBar(state, model, onClose) { saving = true } }
            val panel = @Composable { modifier: Modifier, most: Dp ->
                EditorPanel(state, model, onPickPhoto, most, wide, modifier)
            }
            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.weight(1f)) {
                        bar()
                        stage(Modifier.weight(1f))
                    }
                    panel(Modifier.width(sidePanel).fillMaxHeight(), tall)
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    bar()
                    stage(Modifier.weight(1f))
                    panel(Modifier.fillMaxWidth(), tall * if (state.tools.mixer == null) Part.PANEL else Part.MIXER)
                }
            }
        }
    }
    if (saving) {
        SaveSheet(settings, onDismiss = { saving = false }) { choice, share ->
            saving = false
            onExport(choice, share)
        }
    }
    val text = state.edit.layer(state.tools.selected) as? TextLayer
    if (writing && text != null) {
        TextSheet(text.text) { new ->
            writing = false
            if (new.isNotEmpty() && new != text.text) model.step { it.withLayer(text.copy(text = new)) }
        }
    }
}

private fun stageEvents(model: EditorViewModel, onEditText: () -> Unit) = StageEvents(
    onPaint = model::paint,
    onPick = model::pick,
    onPicked = {
        model.done()
        model.tools { it.copy(mixer = it.mixer?.copy(picking = false)) }
    },
    onSelect = model::select,
    onDelete = { layer -> model.step { it.copy(layers = it.layers.filter { other -> other.id != layer.id }) } },
    onEditText = onEditText,
    onLayer = { layer -> model.live { it.withLayer(layer) } },
    onCrop = { change -> model.geometry(finished = false) { it.copy(crop = change(it.crop)) } },
    onDone = model::done
)
