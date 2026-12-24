package io.github.sudopydev.imageeditor.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import io.github.sudopydev.imageeditor.ui.theme.Corner
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space

/** All tools, or the choices of the open one, close to the thumb. It scrolls when text is very large. */
@Composable
fun EditorPanel(
    state: EditorState,
    model: EditorViewModel,
    onPickPhoto: (Boolean) -> Unit,
    most: Dp,
    atSide: Boolean,
    modifier: Modifier = Modifier
) = Surface(
    modifier.heightIn(max = most),
    RoundedCornerShape(topStart = Corner.sheet, topEnd = Corner.sheet),
    MaterialTheme.colorScheme.surfaceContainer
) {
    Column(Modifier.padding(vertical = Space.l), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.weight(1f, fill = atSide).widthIn(max = Size.contentMax).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Space.m, Alignment.Bottom)
        ) {
            when (state.tools.tab) {
                null -> AllTools(state.edit, model)
                Tab.CROP -> CropPanel(state, model)
                Tab.ADJUST -> AdjustPanel(state, model)
                Tab.FILTERS -> FilterPanel(state, model)
                Tab.RETOUCH -> RetouchPanel(state.tools, model)
                Tab.CUTOUT -> CutoutPanel(state, model) { onPickPhoto(true) }
                Tab.ADD -> AddPanel(state, model) { onPickPhoto(false) }
                Tab.FRAME -> FramePanel(state.edit.frame, model)
            }
        }
    }
}
