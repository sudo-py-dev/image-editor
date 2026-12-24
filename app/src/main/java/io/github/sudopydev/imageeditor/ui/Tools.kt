package io.github.sudopydev.imageeditor.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import io.github.sudopydev.imageeditor.edit.Fill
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
        OneLine(label, style = MaterialTheme.typography.labelMedium.copy(color = if (on) colors.primary else colors.onSurfaceVariant))
    }
}

/** The name and the number are over the slider. [onDone] comes when the finger leaves, so one move is one step for Undo. */
@Composable
fun ValueSlider(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit, onDone: () -> Unit) =
    Column(Modifier.padding(horizontal = Space.xl)) {
        // TalkBack reads both from the slider itself.
        Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Text(NumberFormat.getIntegerInstance().format(value), style = MaterialTheme.typography.labelLarge)
        }
        PlainSlider(label, value, range, onChange, onDone)
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlainSlider(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit, onDone: () -> Unit) {
    val number = NumberFormat.getIntegerInstance().format(value)
    val state = remember(range) { SliderState(value.toFloat(), trackRange = range.first.toFloat()..range.last.toFloat()) }
    SideEffect { if (state.value.roundToInt() != value) state.value = value.toFloat() }
    val touches = remember { MutableInteractionSource() }
    val line = Modifier.height(Space.m)
    Slider(
        state,
        { onChange(it.roundToInt()) },
        Modifier.semantics {
            contentDescription = label
            stateDescription = number
        },
        onValueChangeFinished = onDone,
        interactionSource = touches,
        thumb = { SliderDefaults.Thumb(touches, thumbSize = DpSize(Size.thumb, Size.thumb)) },
        track = {
            if (range.first < 0) {
                SliderDefaults.CenteredTrack(it, line, drawStopIndicator = null, thumbTrackGapSize = Dp.Hairline)
            } else {
                SliderDefaults.Track(it, line, drawStopIndicator = null, thumbTrackGapSize = Dp.Hairline)
            }
        }
    )
}

@Composable
fun Swatch(fill: Fill, name: String, selected: Boolean, onClick: () -> Unit) {
    val ring = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Box(
        Modifier.size(Size.touchMin).clip(CircleShape).selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(Size.swatch + Space.s).border(if (selected) Stroke.normal else Stroke.thin, ring, CircleShape))
        Box(Modifier.size(Size.swatch).background(remember(fill) { fill.brush() }, CircleShape))
    }
}
