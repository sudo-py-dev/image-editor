package io.github.sudopydev.imageeditor.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.settings.Settings
import io.github.sudopydev.imageeditor.ui.AppButton
import io.github.sudopydev.imageeditor.ui.AppIconButton
import io.github.sudopydev.imageeditor.ui.Message
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space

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
    BackHandler(state.tools.selected != null || state.tools.drawing) {
        model.tools { it.copy(selected = null, drawing = false) }
    }
    Surface(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.safeDrawingPadding()) {
            val wide = maxWidth > maxHeight
            val sidePanel = minOf(Size.sidePanel, maxWidth / 2)
            val tall = maxHeight
            if (state.failed) {
                Message(R.drawable.ic_error, stringResource(R.string.cannot_open), stringResource(R.string.back), onClose)
                return@BoxWithConstraints
            }
            val stage = @Composable { modifier: Modifier ->
                Box(modifier) {
                    Stage(state, model.painter, stageEvents(model))
                    if (state.picture == null || state.working || state.saving) CircularProgressIndicator(Modifier.align(Alignment.Center))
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
                    panel(Modifier.fillMaxWidth(), tall / 2)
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
}

private fun stageEvents(model: EditorViewModel) = StageEvents(
    onPaint = model::paint,
    onSelect = { id -> model.tools { it.copy(selected = id, tab = if (id != null) Tab.ADD else it.tab) } },
    onLayer = { layer -> model.live { it.withLayer(layer) } },
    onCrop = { change -> model.geometry(finished = false) { it.copy(crop = change(it.crop)) } },
    onDone = model::done
)

@Composable
private fun EditorBar(state: EditorState, model: EditorViewModel, onClose: () -> Unit, onSave: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(horizontal = Space.xs, vertical = Space.xs),
    horizontalArrangement = Arrangement.End,
    verticalAlignment = Alignment.CenterVertically
) {
    AppIconButton(R.drawable.ic_close, stringResource(R.string.close), onClose)
    Spacer(Modifier.weight(1f))
    AppIconButton(R.drawable.ic_undo, stringResource(R.string.undo), model::undo, enabled = state.canUndo)
    AppIconButton(R.drawable.ic_redo, stringResource(R.string.redo), model::redo, enabled = state.canRedo)
    CompareButton(state.compared != null, model::compare)
    val ready = state.picture != null && !state.saving
    AppButton(stringResource(R.string.save), onSave, Modifier.padding(horizontal = Space.s), enabled = ready)
}

/** Shows the original while it is held. TalkBack turns it on and off with a normal press. */
@Composable
private fun CompareButton(on: Boolean, onCompare: (Boolean) -> Unit) = Box(
    Modifier.size(Size.touchMin)
        .semantics {
            onClick {
                onCompare(!on)
                true
            }
        }
        .pointerInput(Unit) {
            detectTapGestures(onPress = {
                onCompare(true)
                tryAwaitRelease()
                onCompare(false)
            })
        },
    contentAlignment = Alignment.Center
) {
    val color = if (on) MaterialTheme.colorScheme.primary else LocalContentColor.current
    Icon(painterResource(R.drawable.ic_compare), stringResource(R.string.compare), tint = color)
}
