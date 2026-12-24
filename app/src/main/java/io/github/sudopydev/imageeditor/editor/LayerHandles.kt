package io.github.sudopydev.imageeditor.editor

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.round
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.PlacedLayer
import io.github.sudopydev.imageeditor.edit.TextLayer
import io.github.sudopydev.imageeditor.image.LayerPainter
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space
import io.github.sudopydev.imageeditor.ui.theme.Stroke
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Delete, change the text, and size with angle, on the corners of the thing that is selected. */
@Composable
fun LayerHandles(layer: PlacedLayer, view: StageView, painter: LayerPainter, events: StageEvents) =
    Box(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
        val density = LocalDensity.current
        val now by rememberUpdatedState(layer)
        val send by rememberUpdatedState(events)
        val corner = { right: Int, down: Int -> density.cornerOf(now, view, painter, right, down) }
        Handle(
            R.drawable.ic_delete,
            stringResource(R.string.delete),
            view,
            { corner(-1, -1) },
            Modifier.clickable(role = Role.Button) {
                send.onDelete(now)
            }
        )
        if (layer is TextLayer) {
            Handle(
                R.drawable.ic_edit,
                stringResource(R.string.edit_text),
                view,
                { corner(1, -1) },
                Modifier.clickable(role = Role.Button) {
                    send.onEditText()
                }
            )
        }
        // It has no name for TalkBack, because size and angle are also sliders.
        Handle(
            R.drawable.ic_resize,
            null,
            view,
            { corner(1, 1) },
            Modifier.pointerInput(Unit) {
                detectDragGestures(onDragEnd = { send.onDone() }, onDragCancel = { send.onDone() }) { change, by ->
                    change.consume()
                    val before = corner(1, 1) - centerOf(now, view)
                    val after = before + by
                    send.onLayer(now.at(now.place.turned(after.getDistance() / before.getDistance(), degreesOf(after) - degreesOf(before))))
                }
            }
        )
    }

@Composable
private fun Handle(@DrawableRes icon: Int, name: String?, view: StageView, at: () -> Offset, modifier: Modifier) = Box(
    Modifier.absoluteOffset {
        val half = Size.touchMin.toPx() / 2
        val seen = at().run { Offset(x.within(half, view.room.width), y.within(half, view.room.height)) }
        (seen - Offset(half, half)).round()
    }.size(Size.touchMin).clip(CircleShape).then(modifier),
    contentAlignment = Alignment.Center
) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(Size.swatch).shadow(Stroke.normal, CircleShape).background(colors.surface, CircleShape)
            .padding(Space.s - Stroke.normal)
    ) { Icon(painterResource(icon), name, tint = colors.onSurface) }
}

/** Handles never leave the screen, also when the thing is bigger than it. */
private fun Float.within(half: Float, room: Float) = coerceIn(half, maxOf(half, room - half))

private fun centerOf(layer: PlacedLayer, view: StageView) = view.box.run {
    Offset(left + layer.place.x * width, top + layer.place.y * height)
}

/** Around small things the handles stand further away, so a finger can still move the thing itself. */
private fun Density.cornerOf(layer: PlacedLayer, view: StageView, painter: LayerPainter, right: Int, down: Int): Offset {
    val size = painter.box(layer, view.box.minDimension)
    val x = right * maxOf(size.width() / 2 + Space.xs.toPx(), Size.touchMin.toPx())
    val y = down * maxOf(size.height() / 2 + Space.xs.toPx(), Space.xl.toPx())
    val angle = layer.place.angle * PI.toFloat() / 180
    return centerOf(layer, view) + Offset(x * cos(angle) - y * sin(angle), x * sin(angle) + y * cos(angle))
}

private fun degreesOf(offset: Offset) = atan2(offset.y, offset.x) * 180 / PI.toFloat()
