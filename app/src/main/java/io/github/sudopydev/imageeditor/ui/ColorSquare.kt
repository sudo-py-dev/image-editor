package io.github.sudopydev.imageeditor.ui

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as Line
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.LayoutDirection
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space
import io.github.sudopydev.imageeditor.ui.theme.Stroke

/** Hue, strength and light. Grey and black have no hue of their own, so the last one is kept for them. */
private data class Hsv(val hue: Float, val strength: Float, val light: Float) {
    val color get() = AndroidColor.HSVToColor(floatArrayOf(hue, strength, light))

    fun of(now: Int): Hsv {
        if (now == color) return this
        val (h, s, v) = FloatArray(3).also { AndroidColor.colorToHSV(now, it) }
        return Hsv(if (s == 0f) hue else h, s, v)
    }
}

/** To the right is stronger, up is lighter, and the bar under it has all hues. Not turned around in Hebrew, like the photo. */
@Composable
fun ColorSquare(color: Int, onColor: (Int) -> Unit, onDone: () -> Unit) = CompositionLocalProvider(
    LocalLayoutDirection provides LayoutDirection.Ltr
) {
    var last by remember { mutableStateOf(Hsv(0f, 0f, 0f)) } // why: Compose state
    val now = last.of(color)
    val change by rememberUpdatedState { new: Hsv ->
        last = new
        onColor(new.color)
    }
    val seen by rememberUpdatedState(now)
    val done by rememberUpdatedState(onDone)
    val name = stringResource(R.string.color_square)
    val steps = listOf(
        stringResource(R.string.stronger) to { it: Hsv -> it.copy(strength = minOf(1f, it.strength + STEP)) },
        stringResource(R.string.weaker) to { it: Hsv -> it.copy(strength = maxOf(0f, it.strength - STEP)) },
        stringResource(R.string.lighter) to { it: Hsv -> it.copy(light = minOf(1f, it.light + STEP)) },
        stringResource(R.string.darker) to { it: Hsv -> it.copy(light = maxOf(0f, it.light - STEP)) }
    )
    val low = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < Size.lowScreen
    Canvas(
        Modifier.fillMaxWidth().padding(horizontal = Space.l).height(if (low) Size.colorSquareLow else Size.colorSquare).clip(ControlShape)
            .semantics {
                contentDescription = name
                stateDescription = hexOf(color)
                customActions = steps.map { (label, step) ->
                    CustomAccessibilityAction(label) {
                        change(step(seen))
                        done()
                        true
                    }
                }
            }
            .pointerInput(Unit) {
                holdAndMove({}, {
                    val strength = (it.x / size.width).coerceIn(0f, 1f)
                    change(seen.copy(strength = strength, light = 1 - (it.y / size.height).coerceIn(0f, 1f)))
                }, { done() })
            }
    ) {
        drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(now.hue.coerceIn(0f, 360f), 1f, 1f))))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        val edge = Size.thumb.toPx() / 2 + Stroke.normal.toPx()
        val x = (now.strength * size.width).coerceIn(edge, size.width - edge)
        knob(Offset(x, ((1 - now.light) * size.height).coerceIn(edge, size.height - edge)), Color(color))
    }
    HueBar(now.hue, { change(seen.copy(hue = it)) }, { done() })
}

/** A color under the finger, with a ring that is seen on every color. */
fun DrawScope.knob(at: Offset, color: Color, radius: Float = Size.thumb.toPx() / 2) {
    drawCircle(color, radius, at)
    drawCircle(Color.Black, radius + Stroke.normal.toPx(), at, style = Line(Stroke.thin.toPx()))
    drawCircle(Color.White, radius, at, style = Line(Stroke.normal.toPx() + Stroke.thin.toPx()))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HueBar(hue: Float, onHue: (Float) -> Unit, onDone: () -> Unit) {
    val state = remember { SliderState(hue, trackRange = 0f..LAST_HUE) }
    SideEffect { if (state.value != hue) state.value = hue }
    val name = stringResource(R.string.hue)
    val all = Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f % 360, 1f, 1f) })
    Slider(
        state,
        onHue,
        Modifier.padding(horizontal = Space.l).semantics { contentDescription = name },
        onValueChangeFinished = onDone,
        thumb = { Canvas(Modifier.size(Size.thumb)) { knob(center, Color.hsv(hue.coerceIn(0f, 360f), 1f, 1f)) } },
        track = { Box(Modifier.fillMaxWidth().height(Size.colorBar).background(all, CircleShape)) }
    )
}

/** The color as people write it in design apps and web pages. */
@Composable
fun ColorCode(color: Int, modifier: Modifier, onColor: (Int) -> Unit) = CompositionLocalProvider(
    LocalLayoutDirection provides LayoutDirection.Ltr
) {
    var typed by rememberSaveable { mutableStateOf<String?>(null) } // why: Compose state, null when nobody types
    val focus = LocalFocusManager.current
    OutlinedTextField(
        typed ?: hexOf(color),
        { new ->
            typed = new.take(7)
            colorOf(new)?.let(onColor)
        },
        modifier.onFocusChanged { if (!it.isFocused) typed = null },
        label = { Text(stringResource(R.string.color_code)) },
        isError = typed?.let(::colorOf) == null && typed != null,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        textStyle = MaterialTheme.typography.bodyMedium,
        singleLine = true,
        shape = ControlShape
    )
}

/** The finger works from the first touch, and the list around it does not scroll. */
suspend fun PointerInputScope.holdAndMove(onStart: (Offset) -> Unit, onMove: (Offset) -> Unit, onEnd: () -> Unit) = awaitEachGesture {
    val down = awaitFirstDown()
    down.consume()
    onStart(down.position)
    onMove(down.position)
    drag(down.id) {
        it.consume()
        onMove(it.position)
    }
    onEnd()
}

private const val STEP = 0.1f
private const val LAST_HUE = 359f
