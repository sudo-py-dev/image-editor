package io.github.sudopydev.imageeditor.editor

import androidx.annotation.StringRes
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.PhotoLayer
import io.github.sudopydev.imageeditor.edit.ShapeLayer
import io.github.sudopydev.imageeditor.edit.StickerLayer
import io.github.sudopydev.imageeditor.edit.TextLayer
import io.github.sudopydev.imageeditor.ui.AppButton
import io.github.sudopydev.imageeditor.ui.AppIconButton
import io.github.sudopydev.imageeditor.ui.OneLine
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space

/** On the first page: undo, redo and Save. In a tool: its name, undo only when there is something to undo, and Done. */
@Composable
fun EditorBar(state: EditorState, model: EditorViewModel, onClose: () -> Unit, onSave: () -> Unit) {
    val tab = state.tools.tab
    if (tab == null) {
        Bar(R.string.close, onClose) {
            Spacer(Modifier.weight(1f))
            AppIconButton(R.drawable.ic_undo, stringResource(R.string.undo), model::undo, enabled = state.canUndo)
            AppIconButton(R.drawable.ic_redo, stringResource(R.string.redo), model::redo, enabled = state.canRedo)
            CompareButton(state.compared != null, model::compare)
            val ready = state.picture != null && !state.saving
            AppButton(stringResource(R.string.save), onSave, Modifier.padding(horizontal = Space.s), enabled = ready)
        }
    } else {
        Bar(R.string.cancel, { model.close(keep = false) }) {
            OneLine(
                stringResource(state.title(tab)),
                Modifier.weight(1f).padding(horizontal = Space.xs).semantics { heading() },
                MaterialTheme.typography.titleLarge
            )
            if (state.changed) {
                AppIconButton(R.drawable.ic_undo, stringResource(R.string.undo), model::undo)
                CompareButton(state.compared != null, model::compare)
            }
            AppButton(stringResource(R.string.done), { model.close(keep = true) }, Modifier.padding(horizontal = Space.s))
        }
    }
}

@Composable
private fun Bar(@StringRes closeName: Int, onClose: () -> Unit, content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth().padding(Space.xs), verticalAlignment = Alignment.CenterVertically) {
        AppIconButton(R.drawable.ic_close, stringResource(closeName), onClose)
        content()
    }

private fun EditorState.title(tab: Tab): Int = when (edit.layer(tools.selected)) {
    is TextLayer -> R.string.text
    is StickerLayer -> R.string.stickers
    is ShapeLayer -> R.string.shapes
    is PhotoLayer -> R.string.photo
    else -> if (tools.drawing) R.string.draw else tab.label.name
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
