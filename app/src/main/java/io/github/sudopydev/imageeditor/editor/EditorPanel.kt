package io.github.sudopydev.imageeditor.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import io.github.sudopydev.imageeditor.ui.ControlShape
import io.github.sudopydev.imageeditor.ui.theme.Corner
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space

/** The tools of the open tab, and the tabs under them, close to the thumb. It scrolls when text is very large. */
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
    Column(Modifier.padding(top = Space.m, bottom = Space.s), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.weight(1f, fill = atSide).widthIn(max = Size.contentMax).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Space.s)
        ) {
            when (state.tools.tab) {
                Tab.CROP -> CropPanel(state, model)
                Tab.ADJUST -> AdjustPanel(state, model)
                Tab.FILTERS -> FilterPanel(state, model)
                Tab.RETOUCH -> RetouchPanel(state.tools, model)
                Tab.CUTOUT -> CutoutPanel(state, model) { onPickPhoto(true) }
                Tab.ADD -> AddPanel(state, model) { onPickPhoto(false) }
                Tab.FRAME -> FramePanel(state.edit.frame, model)
            }
        }
        Tabs(state.tools.tab) { tab -> model.tools { it.copy(tab = tab, selected = null, drawing = false) } }
    }
}

@Composable
private fun Tabs(selected: Tab, onTab: (Tab) -> Unit) {
    val list = rememberLazyListState(maxOf(0, selected.ordinal - 1))
    LaunchedEffect(selected) { list.animateScrollToItem(maxOf(0, selected.ordinal - 1)) }
    LazyRow(
        Modifier.padding(top = Space.s),
        list,
        contentPadding = PaddingValues(horizontal = Space.m)
    ) {
        items(Tab.entries) { tab ->
            val on = tab == selected
            val colors = MaterialTheme.colorScheme
            Surface(
                Modifier.selectable(on, role = Role.Tab) { onTab(tab) },
                ControlShape,
                if (on) colors.primaryContainer else colors.surfaceContainer
            ) {
                Text(
                    stringResource(tab.label),
                    Modifier.heightIn(min = Size.touchMin).padding(horizontal = Space.l, vertical = Space.m),
                    color = if (on) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }
        }
    }
}
