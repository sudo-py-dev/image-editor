package io.github.sudopydev.imageeditor.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.graphics.get
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.CropBox
import io.github.sudopydev.imageeditor.edit.CropHandle
import io.github.sudopydev.imageeditor.edit.PlacedLayer
import io.github.sudopydev.imageeditor.edit.Spot
import io.github.sudopydev.imageeditor.edit.dragged
import io.github.sudopydev.imageeditor.image.LayerPainter
import io.github.sudopydev.imageeditor.ui.OPAQUE
import io.github.sudopydev.imageeditor.ui.knob
import io.github.sudopydev.imageeditor.ui.theme.Fade
import io.github.sudopydev.imageeditor.ui.theme.Space

/** What the stage tells the editor. */
class StageEvents(
    val onPaint: (List<Spot>) -> Unit,
    val onPick: (Int) -> Unit,
    val onPicked: () -> Unit,
    val onSelect: (Long?) -> Unit,
    val onDelete: (PlacedLayer) -> Unit,
    val onEditText: () -> Unit,
    val onLayer: (PlacedLayer) -> Unit,
    val onCrop: ((CropBox) -> CropBox) -> Unit,
    val onDone: () -> Unit
)

/** The photo, with everything on it, and all that fingers do there. */
@Composable
fun Stage(state: EditorState, painter: LayerPainter, events: StageEvents, modifier: Modifier = Modifier) {
    val view = remember { StageView() }
    val line = remember { emptyList<Spot>().toMutableStateList() }
    val picture = state.compared ?: state.picture
    val cropping = state.tools.tab == Tab.CROP
    LaunchedEffect(cropping) { view.reset() }
    if (picture != null) view.picture = Size(picture.width.toFloat(), picture.height.toFloat())

    val reach = with(LocalDensity.current) { Space.xl.toPx() }
    val hands = remember { StageHands(view, line, painter, reach) }
    hands.state = state
    hands.events = events

    val name = stringResource(R.string.photo)
    val accent = MaterialTheme.colorScheme.primary
    val shade = MaterialTheme.colorScheme.scrim.copy(alpha = Fade.SHADE)
    val selected = state.edit.layer(state.tools.selected) as? PlacedLayer
    Box(modifier.fillMaxSize().padding(horizontal = if (cropping) Space.l else Space.xs, vertical = Space.s)) {
        if (picture == null) state.first?.let { Image(it.asImageBitmap(), contentDescription = null, Modifier.fillMaxSize()) }
        Canvas(
            Modifier.fillMaxSize().onSizeChanged { view.room = Size(it.width.toFloat(), it.height.toFloat()) }
                .semantics { contentDescription = name }
                .pointerInput(Unit) { stageTouch { hands } }
        ) {
            if (picture == null) return@Canvas
            val box = view.box
            photo(picture, box)
            if (state.compared != null) return@Canvas
            if (cropping) return@Canvas cropOverlay(state.edit.geometry.crop, box, shade)
            layersAndFrame(state.edit, painter, box)
            if (!state.tools.picks) selected?.let { selection(it, painter, box, accent) }
            state.tools.cloneFrom?.takeIf { state.tools.tab == Tab.RETOUCH }?.let {
                val photo = state.photo ?: return@let
                cross(onPicture(it, state.edit, photo), box)
            }
            paintedLine(line, state.tools, accent.copy(alpha = Fade.BRUSH), painter, box)
            hands.pickedAt?.let { (at, color) -> knob(at - Offset(0f, 2 * reach), Color(color), reach) }
        }
        val free = state.compared == null && !state.tools.picks // The finger takes a color now, also where a button was.
        if (selected != null && picture != null && free) LayerHandles(selected, view, painter, events)
    }
}

private class StageHands(
    private val view: StageView,
    private val line: SnapshotStateList<Spot>,
    private val painter: LayerPainter,
    private val reach: Float
) : StageActions {
    var state = EditorState() // why: the newest state, set on each drawing
    var events: StageEvents? = null // why: the newest events, set on each drawing
    var pickedAt by mutableStateOf<Pair<Offset, Int>?>(null) // why: Compose state, the color under the finger
        private set
    private var handle = CropHandle.MOVE // why: which corner this finger holds

    private val selected get() = state.edit.layer(state.tools.selected) as? PlacedLayer
    private val placed get() = state.edit.layers.filterIsInstance<PlacedLayer>()

    override fun grab(at: Offset): Grab = when {
        state.tools.picks -> Grab.PICK

        state.tools.paints -> Grab.PAINT

        state.tools.tab == Tab.CROP -> handleAt(at, view.box, state.edit.geometry.crop, reach)?.let {
            handle = it
            Grab.CROP
        } ?: Grab.VIEW

        selected != null && layerAt(at, view.box, placed, painter, reach / 2)?.id == selected?.id -> Grab.LAYER

        else -> Grab.VIEW
    }

    override fun drag(grab: Grab, at: Offset, by: Offset) {
        val box = view.box
        when (grab) {
            Grab.PAINT -> line += view.toPicture(at)

            Grab.PICK -> state.picture?.let {
                val color = it.colorAt(view.toPicture(at))
                pickedAt = at to color
                events?.onPick(color)
            }

            Grab.CROP -> {
                val photo = state.photo ?: return
                val ratio = state.tools.shape.ratioIn(state.edit.geometry.turnedSize(photo))
                events?.onCrop { it.dragged(handle, by.x / box.width, by.y / box.height, ratio) }
            }

            Grab.LAYER -> selected?.let { events?.onLayer(it.at(it.place.moved(by.x / box.width, by.y / box.height))) }

            Grab.VIEW -> if (view.zoomed) view.move(by)
        }
    }

    override fun pinch(grab: Grab, center: Offset, by: Offset, zoom: Float, degrees: Float) {
        val layer = selected
        if (grab == Grab.LAYER && layer != null) {
            val moved = layer.place.moved(by.x / view.box.width, by.y / view.box.height)
            events?.onLayer(layer.at(moved.turned(zoom, degrees)))
        } else if (grab != Grab.CROP) {
            view.pinch(center, by, zoom)
        }
    }

    override fun tap(at: Offset) {
        if (state.tools.tab != Tab.CROP) events?.onSelect(layerAt(at, view.box, placed, painter, reach / 2)?.id)
    }

    override fun end(grab: Grab) {
        if (grab == Grab.PAINT) {
            events?.onPaint(line.toList())
            line.clear()
        } else if (grab == Grab.PICK) {
            pickedAt = null
            events?.onPicked()
        } else if (grab != Grab.VIEW) {
            events?.onDone()
        }
    }

    override fun cancelPaint() {
        line.clear()
        pickedAt = null
    }
}

private fun Bitmap.colorAt(spot: Spot) =
    this[(spot.x * width).toInt().coerceIn(0, width - 1), (spot.y * height).toInt().coerceIn(0, height - 1)] or OPAQUE
