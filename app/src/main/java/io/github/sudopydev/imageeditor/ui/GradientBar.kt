package io.github.sudopydev.imageeditor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke as Line
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.Gradient
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space
import io.github.sudopydev.imageeditor.ui.theme.Stroke
import kotlin.math.abs

/** The gradient from its first to its last color. A touch chooses the nearest dot, and the finger moves it. */
@Composable
fun GradientBar(gradient: Gradient, chosen: Int, onChoose: (Int) -> Unit, onGradient: (Gradient) -> Unit, onDone: () -> Unit) =
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        val now by rememberUpdatedState(gradient)
        val choose by rememberUpdatedState(onChoose)
        val change by rememberUpdatedState(onGradient)
        val done by rememberUpdatedState(onDone)
        var held by remember { mutableIntStateOf(0) } // why: Compose state, the dot under the finger
        BoxWithConstraints(
            Modifier.fillMaxWidth().padding(horizontal = Space.l).height(Size.touchMin).pointerInput(Unit) {
                val edge = Size.touchMin.toPx() / 2
                fun placeOf(x: Float) = ((x - edge) / (size.width - 2 * edge)).coerceIn(0f, 1f)
                holdAndMove({ at ->
                    held = now.stops.indices.minBy { abs(now.stops[it].at - placeOf(at.x)) }
                    choose(held)
                }, { at -> change(now.with(held) { it.copy(at = placeOf(at.x)) }) }, { done() })
            },
            contentAlignment = Alignment.CenterStart
        ) {
            val flat = remember(gradient.stops) { Gradient(gradient.stops).brush() }
            Box(Modifier.fillMaxWidth().padding(horizontal = Space.m).height(Size.gradientBar).background(flat, ControlShape))
            val room = maxWidth - Size.touchMin
            gradient.stops.forEachIndexed { index, stop ->
                val on = index == chosen
                val name = stringResource(R.string.color_dot, index + 1, gradient.stops.size) + ", " + hexOf(stop.color)
                val accent = MaterialTheme.colorScheme.primary
                Canvas(
                    Modifier.offset(x = room * stop.at).size(Size.touchMin).zIndex(if (on) 1f else 0f).semantics {
                        contentDescription = name
                        selected = on
                        progressBarRangeInfo = ProgressBarRangeInfo(stop.at, 0f..1f)
                        setProgress { at ->
                            change(now.with(index) { it.copy(at = at.coerceIn(0f, 1f)) })
                            done()
                            true
                        }
                        onClick {
                            choose(index)
                            true
                        }
                    }
                ) {
                    knob(center, Color(stop.color))
                    if (on) drawCircle(accent, Size.thumb.toPx() / 2 + Stroke.thick.toPx(), style = Line(Stroke.thick.toPx()))
                }
            }
        }
    }
