package io.github.sudopydev.imageeditor.collage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.ui.AppButton
import io.github.sudopydev.imageeditor.ui.AppChip
import io.github.sudopydev.imageeditor.ui.AppIconButton
import io.github.sudopydev.imageeditor.ui.ColorMixer
import io.github.sudopydev.imageeditor.ui.ColorRow
import io.github.sudopydev.imageeditor.ui.ControlShape
import io.github.sudopydev.imageeditor.ui.Message
import io.github.sudopydev.imageeditor.ui.Mixer
import io.github.sudopydev.imageeditor.ui.MixerEvents
import io.github.sudopydev.imageeditor.ui.OneLine
import io.github.sudopydev.imageeditor.ui.Segments
import io.github.sudopydev.imageeditor.ui.ToolRow
import io.github.sudopydev.imageeditor.ui.ValueSlider
import io.github.sudopydev.imageeditor.ui.holdAndMove
import io.github.sudopydev.imageeditor.ui.theme.Corner
import io.github.sudopydev.imageeditor.ui.theme.Part
import io.github.sudopydev.imageeditor.ui.theme.Size as Sizes
import io.github.sudopydev.imageeditor.ui.theme.Space
import io.github.sudopydev.imageeditor.ui.theme.Stroke as Lines

class CollageEvents(
    val onAdd: () -> Unit,
    val onRemove: () -> Unit,
    val onPress: (Int) -> Unit,
    val onChange: ((Collage) -> Collage) -> Unit,
    val onMixer: (Mixer?) -> Unit,
    val onMake: () -> Unit,
    val onBack: () -> Unit
)

@Composable
fun CollageScreen(state: CollageState, snackbar: SnackbarHostState, events: CollageEvents) = Surface(Modifier.fillMaxSize()) {
    BoxWithConstraints(Modifier.safeDrawingPadding()) {
        // The keyboard makes the space lower, but it does not turn the phone.
        val wide = LocalWindowInfo.current.containerSize.run { width > height }
        val sidePanel = minOf(Sizes.sidePanel, maxWidth / 2)
        val tall = maxHeight
        val enough = state.collage.photos.size >= FEWEST_PHOTOS
        val picture = @Composable { modifier: Modifier ->
            Box(modifier.padding(Space.l), contentAlignment = Alignment.Center) {
                when {
                    enough -> CollagePicture(state, events)

                    !state.busy -> Message(
                        R.drawable.ic_grid_view,
                        stringResource(R.string.collage_hint),
                        stringResource(R.string.choose_photos),
                        events.onAdd
                    )
                }
                if (state.busy) CircularProgressIndicator()
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
            }
        }
        if (wide) {
            Row {
                Column(Modifier.weight(1f)) {
                    CollageBar(state, events)
                    picture(Modifier.weight(1f).fillMaxWidth())
                }
                if (enough) CollagePanel(state, events, Modifier.width(sidePanel).fillMaxHeight(), tall)
            }
        } else {
            Column {
                CollageBar(state, events)
                picture(Modifier.weight(1f).fillMaxWidth())
                if (enough) CollagePanel(state, events, Modifier.fillMaxWidth(), tall * if (state.mixer == null) Part.PANEL else Part.MIXER)
            }
        }
    }
}

@Composable
private fun CollageBar(state: CollageState, events: CollageEvents) = Row(
    Modifier.fillMaxWidth().padding(Space.xs),
    verticalAlignment = Alignment.CenterVertically
) {
    AppIconButton(R.drawable.ic_arrow_back, stringResource(R.string.back), events.onBack)
    if (state.selected == null) {
        val title = Modifier.weight(1f).padding(start = Space.s).semantics { heading() }
        OneLine(stringResource(R.string.collage), title, MaterialTheme.typography.titleLarge)
    } else {
        Spacer(Modifier.weight(1f))
        AppIconButton(R.drawable.ic_delete, stringResource(R.string.remove_photo), events.onRemove)
    }
    val room = state.collage.photos.size < MOST_PHOTOS
    AppIconButton(R.drawable.ic_add, stringResource(R.string.add_photos), events.onAdd, enabled = room && !state.busy)
    val ready = state.collage.photos.size >= FEWEST_PHOTOS && !state.busy
    AppButton(stringResource(R.string.next), events.onMake, Modifier.padding(horizontal = Space.s), enabled = ready)
}

@Composable
private fun CollagePicture(state: CollageState, events: CollageEvents) {
    val collage = state.collage
    val now by rememberUpdatedState(collage)
    val send by rememberUpdatedState(events)
    val mixer by rememberUpdatedState(state.mixer)
    val picking = state.mixer?.picking == true
    val accent = MaterialTheme.colorScheme.primary
    val name = pluralName(collage.photos.size)
    fun at(place: Offset, size: IntSize) = now.cells.indexOfFirst { cell ->
        cell.contains(place.x / size.width, place.y / size.height)
    }.takeIf { it in now.photos.indices }
    Canvas(
        Modifier.aspectRatio(collage.shape.across.toFloat() / collage.shape.down).clip(RoundedCornerShape(Corner.small))
            .semantics { contentDescription = name }
            .pointerInput(picking) {
                if (!picking) return@pointerInput
                holdAndMove({}, { place ->
                    val color = now.colorAt(place.x, place.y, size.width.toFloat(), size.height.toFloat())
                    send.onChange { it.copy(color = mixer?.changed(it.color, color) ?: it.color) }
                }, { send.onMixer(mixer?.copy(picking = false)) })
            }
            .pointerInput(picking) { if (!picking) detectTapGestures { place -> at(place, size)?.let { send.onPress(it) } } }
            .pointerInput(picking) {
                if (!picking) {
                    detectDragGestures { change, by ->
                        val index = at(change.position, size) ?: return@detectDragGestures
                        val box = placeOf(now.cells[index], 0f, size.width.toFloat(), size.height.toFloat())
                        send.onChange {
                            it.copy(photos = it.photos.mapIndexed { i, photo -> if (i == index) photo.dragged(by.x, by.y, box) else photo })
                        }
                    }
                }
            }
    ) {
        drawIntoCanvas { drawCollage(it.nativeCanvas, collage, size.width, size.height) }
        state.selected?.let { collage.cells.getOrNull(it) }?.let { cell ->
            val topLeft = Offset(cell.left * size.width, cell.top * size.height)
            drawRect(accent, topLeft, Size(cell.width() * size.width, cell.height() * size.height), style = Stroke(Lines.thick.toPx()))
        }
    }
}

@Composable
private fun pluralName(count: Int) = pluralStringResource(R.plurals.collage_of, count, count)

@Composable
private fun CollagePanel(state: CollageState, events: CollageEvents, modifier: Modifier, most: Dp) = Surface(
    modifier.heightIn(max = most),
    RoundedCornerShape(topStart = Corner.sheet, topEnd = Corner.sheet),
    MaterialTheme.colorScheme.surfaceContainer
) {
    var part by rememberSaveable { mutableStateOf(CollagePart.LAYOUT) } // why: Compose state
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(vertical = Space.l).widthIn(max = Sizes.contentMax),
        verticalArrangement = Arrangement.spacedBy(Space.m, Alignment.Bottom)
    ) {
        if (state.mixer != null) {
            val mixing = MixerEvents(events.onMixer, { fill -> events.onChange { it.copy(color = fill) } }, {})
            return@Column ColorMixer(state.collage.color, state.mixer, mixing)
        }
        Text(
            stringResource(if (state.selected == null) R.string.collage_help else R.string.collage_swap),
            Modifier.padding(horizontal = Space.xl),
            style = MaterialTheme.typography.bodyMedium
        )
        CollageChoices(part, state.collage, events)
        Segments(CollagePart.entries, part, { stringResource(it.label) }) { part = it }
    }
}

/** One group is open at a time. */
private enum class CollagePart(val label: Int) {
    LAYOUT(R.string.layout),
    SHAPE(R.string.shape),
    BORDER(R.string.border),
    COLOR(R.string.color)
}

@Composable
private fun CollageChoices(part: CollagePart, collage: Collage, events: CollageEvents) = when (part) {
    CollagePart.LAYOUT -> ToolRow(collage.layout) {
        itemsIndexed(layoutsFor(collage.photos.size)) { index, cells ->
            val label = stringResource(R.string.layout_number, index + 1)
            LayoutButton(cells, label, index == collage.layout) { events.onChange { it.copy(layout = index) } }
        }
    }

    CollagePart.SHAPE -> ToolRow(collage.shape.ordinal) {
        items(CollageShape.entries) { shape ->
            val name = stringResource(R.string.shape_numbers, shape.across.toString(), shape.down.toString())
            AppChip(name, shape == collage.shape, { events.onChange { it.copy(shape = shape) } })
        }
    }

    CollagePart.BORDER -> Column {
        ValueSlider(stringResource(R.string.gap), collage.gap, 0..100, { gap -> events.onChange { it.copy(gap = gap) } }, {})
        ValueSlider(stringResource(R.string.corners), collage.corner, 0..100, { corner ->
            events.onChange { it.copy(corner = corner) }
        }, {})
    }

    CollagePart.COLOR -> ColorRow(collage.color, { events.onMixer(Mixer()) }) { color -> events.onChange { it.copy(color = color) } }
}

@Composable
private fun LayoutButton(cells: List<android.graphics.RectF>, name: String, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(
        Modifier.clip(ControlShape).selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name }.padding(Space.s).size(Sizes.swatch)
    ) {
        val gap = Lines.normal.toPx()
        cells.forEach { cell ->
            val box = placeOf(cell, gap, size.width, size.height)
            drawRect(color, Offset(box.left, box.top), Size(box.width(), box.height()))
        }
    }
}
