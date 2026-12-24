package io.github.sudopydev.imageeditor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space

/** [chosen] is the place of the chosen tool, so it is seen when the row opens. */
@Composable
fun ToolRow(chosen: Int = 0, content: LazyListScope.() -> Unit) = LazyRow(
    Modifier.fillMaxWidth(),
    rememberLazyListState(maxOf(0, chosen - 1)),
    contentPadding = PaddingValues(horizontal = Space.m),
    horizontalArrangement = Arrangement.spacedBy(Space.xs),
    verticalAlignment = Alignment.CenterVertically,
    content = content
)

/** A few tools next to each other, all of them seen. With large text they take more rows. */
@Composable
fun EvenRow(tools: List<@Composable (Modifier) -> Unit>) = BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = Space.s)) {
    val fit = (maxWidth / (Size.toolMin * maxOf(1f, LocalDensity.current.fontScale))).toInt()
    val inRow = if (fit >= tools.size) tools.size else fit.coerceIn(FEWEST_IN_ROW, tools.size)
    Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
        tools.chunked(inRow).forEach { row ->
            Row {
                row.forEach { it(Modifier.weight(1f)) }
                if (row.size < inRow) Spacer(Modifier.weight((inRow - row.size).toFloat()))
            }
        }
    }
}

private const val FEWEST_IN_ROW = 3

/** Groups of choices. Only one group is open, so the panel stays small. */
@Composable
fun <T> Segments(choices: List<T>, selected: T, name: @Composable (T) -> String, onChoose: (T) -> Unit) = Row(
    Modifier.fillMaxWidth().padding(horizontal = Space.l).background(MaterialTheme.colorScheme.surfaceContainerHigh, ControlShape)
        .padding(Space.xs)
) {
    val colors = MaterialTheme.colorScheme
    choices.forEach { choice ->
        val on = choice == selected
        Box(
            Modifier.weight(1f).heightIn(min = Size.touchMin).clip(SmallShape)
                .background(if (on) colors.primaryContainer else colors.surfaceContainerHigh)
                .selectable(on, role = Role.Tab) { onChoose(choice) }.padding(horizontal = Space.xs),
            contentAlignment = Alignment.Center
        ) {
            val color = if (on) colors.onPrimaryContainer else colors.onSurfaceVariant
            OneLine(name(choice), style = MaterialTheme.typography.labelLarge.copy(color = color))
        }
    }
}
