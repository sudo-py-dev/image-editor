package io.github.sudopydev.imageeditor.editor

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.Edit
import io.github.sudopydev.imageeditor.ui.ToolButton
import io.github.sudopydev.imageeditor.ui.theme.Space

private const val IN_A_ROW = 4

/** The first page of the editor: all tools at once. A dot says that a tool was used. */
@Composable
fun AllTools(edit: Edit, model: EditorViewModel) {
    val auto = @Composable { modifier: Modifier ->
        ToolButton(R.drawable.ic_auto_awesome, stringResource(R.string.auto), model::auto, modifier)
    }
    val tools = Tab.entries.map { tab ->
        @Composable { modifier: Modifier ->
            ToolButton(tab.label.icon, stringResource(tab.label.name), { model.open(tab) }, modifier, changed = edit.uses(tab))
        }
    }
    (listOf(auto) + tools).chunked(IN_A_ROW).forEach { row ->
        Row(Modifier.padding(horizontal = Space.s)) { row.forEach { it(Modifier.weight(1f)) } }
    }
}

private fun Edit.uses(tab: Tab): Boolean {
    val new = Edit()
    return when (tab) {
        Tab.CROP -> geometry != new.geometry
        Tab.ADJUST -> tones.isNotEmpty() || curves.isNotEmpty() || colors.isNotEmpty()
        Tab.FILTERS -> filter != new.filter
        Tab.RETOUCH -> retouch.isNotEmpty()
        Tab.CUTOUT -> cutout.background != new.cutout.background
        Tab.ADD -> layers.isNotEmpty()
        Tab.FRAME -> frame.style != new.frame.style
    }
}
