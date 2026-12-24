package io.github.sudopydev.imageeditor.editor

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange

/** What a finger took hold of. */
enum class Grab { PAINT, PICK, LAYER, CROP, VIEW }

interface StageActions {
    fun grab(at: Offset): Grab

    fun drag(grab: Grab, at: Offset, by: Offset)

    /** Two fingers: move, zoom and turn together. */
    fun pinch(grab: Grab, center: Offset, by: Offset, zoom: Float, degrees: Float)

    fun tap(at: Offset)

    fun end(grab: Grab)

    /** A second finger came down, so the line that was started is not wanted. */
    fun cancelPaint()
}

suspend fun PointerInputScope.stageTouch(actions: () -> StageActions) = awaitEachGesture {
    val down = awaitFirstDown()
    val grab = actions().grab(down.position)
    val atOnce = grab == Grab.PAINT || grab == Grab.PICK
    if (atOnce) actions().drag(grab, down.position, Offset.Zero)
    var travelled = Offset.Zero // why: adds up while the finger moves
    var moving = atOnce // why: turns on once the finger really moves
    var pinched = false // why: turns on with the second finger
    while (true) {
        val event = awaitPointerEvent()
        val pressed = event.changes.filter { it.pressed }
        if (pressed.isEmpty()) break
        if (pressed.size > 1) {
            if (!pinched && atOnce) actions().cancelPaint()
            pinched = true
            actions().pinch(grab, event.calculateCentroid(), event.calculatePan(), event.calculateZoom(), event.calculateRotation())
        } else if (!pinched) {
            val change = pressed.first()
            travelled += change.positionChange()
            val ready = moving || travelled.getDistance() > viewConfiguration.touchSlop
            if (ready) actions().drag(grab, change.position, if (moving) change.positionChange() else travelled)
            moving = ready
        }
        event.changes.forEach { it.consume() }
    }
    when {
        !pinched && !moving -> actions().tap(down.position)
        pinched && atOnce -> Unit
        else -> actions().end(grab)
    }
}
