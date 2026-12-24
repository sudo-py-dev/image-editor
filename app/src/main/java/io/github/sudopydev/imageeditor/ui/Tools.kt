package io.github.sudopydev.imageeditor.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import io.github.sudopydev.imageeditor.ui.theme.Fade
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space
import io.github.sudopydev.imageeditor.ui.theme.Stroke
import java.text.NumberFormat
import kotlin.math.roundToInt

/** A round button with its name. With [selected] it is one choice of several, without it an action. */
@Composable
fun ToolButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    changed: Boolean = false,
    enabled: Boolean = true
) {
    val on = selected == true
    val press = if (selected == null) {
        Modifier.clickable(enabled, role = Role.Button, onClick = onClick)
    } else {
        Modifier.selectable(selected, enabled, Role.Tab, onClick = onClick)
    }
    Column(
        modifier.widthIn(min = Size.toolWidth).clip(ControlShape).then(press).alpha(if (enabled) 1f else Fade.OFF)
            .padding(vertical = Space.xs, horizontal = Space.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.xs)
    ) {
        val colors = MaterialTheme.colorScheme
        Box(
            Modifier.size(Size.tool).background(if (on) colors.primary else colors.surfaceContainerHigh, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = if (on) colors.onPrimary else colors.onSurface)
            if (changed) {
                val dot = if (on) colors.onPrimary else colors.primary
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = Space.xs).size(Size.dot).background(dot, CircleShape))
            }
        }
        Text(
            label,
            color = if (on) colors.primary else colors.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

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

/** [onDone] comes when the finger leaves, so one move is one step for Undo. */
@Composable
fun ValueSlider(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val number = NumberFormat.getIntegerInstance().format(value)
    val state = remember(range) { SliderState(value.toFloat(), trackRange = range.first.toFloat()..range.last.toFloat()) }
    SideEffect { if (state.value.roundToInt() != value) state.value = value.toFloat() }
    Row(
        modifier.fillMaxWidth().heightIn(min = Size.touchMin).padding(horizontal = Space.xl),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Slider(
            state,
            { onChange(it.roundToInt()) },
            Modifier.weight(1f).semantics {
                contentDescription = label
                stateDescription = number
            },
            onValueChangeFinished = onDone,
            track = { if (range.first < 0) SliderDefaults.CenteredTrack(it) else SliderDefaults.Track(it) }
        )
        Text(number, Modifier.widthIn(min = Space.xxl), textAlign = TextAlign.End, style = MaterialTheme.typography.labelLarge)
    }
}

/** A slider with its name next to it, for when several are on the screen. */
@Composable
fun NamedSlider(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit, onDone: () -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically) {
        OneLine(label, Modifier.padding(start = Space.l).width(Size.toolWidth), style = MaterialTheme.typography.labelMedium)
        ValueSlider(label, value, range, onChange, onDone, Modifier.weight(1f))
    }

@Composable
fun Swatch(color: Color, name: String, selected: Boolean, onClick: () -> Unit) {
    val ring = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Box(
        Modifier.size(Size.touchMin).clip(CircleShape).selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(Size.swatch + Space.s).border(if (selected) Stroke.normal else Stroke.thin, ring, CircleShape))
        Box(Modifier.size(Size.swatch).background(color, CircleShape))
    }
}
