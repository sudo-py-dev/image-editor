package io.github.sudopydev.imageeditor.editor

import android.graphics.Bitmap
import androidx.annotation.StringRes
import io.github.sudopydev.imageeditor.edit.Channel
import io.github.sudopydev.imageeditor.edit.ColorRange
import io.github.sudopydev.imageeditor.edit.CropShape
import io.github.sudopydev.imageeditor.edit.Edit
import io.github.sudopydev.imageeditor.edit.Fill
import io.github.sudopydev.imageeditor.edit.Pen
import io.github.sudopydev.imageeditor.edit.PhotoFilter
import io.github.sudopydev.imageeditor.edit.PixelSize
import io.github.sudopydev.imageeditor.edit.RetouchTool
import io.github.sudopydev.imageeditor.edit.Solid
import io.github.sudopydev.imageeditor.edit.Spot
import io.github.sudopydev.imageeditor.edit.Tone
import io.github.sudopydev.imageeditor.files.FileType
import io.github.sudopydev.imageeditor.ui.Mixer
import java.io.File

enum class Tab { CROP, ADJUST, FILTERS, RETOUCH, CUTOUT, ADD, FRAME }

enum class AdjustPart { TONE, CURVES, COLORS }

enum class Angle { STRAIGHTEN, ACROSS, UP }

enum class MaskBrush { KEEP, ERASE }

/** The groups of choices for something on the photo. One is open at a time. */
enum class LayerPart { COLOR, STYLE, FONT, SIZE }

/** Which tool is in the hand. It is not a part of the edit, so Undo does not change it. */
data class Tools(
    /** Null on the first page of the editor, where all tools are shown. */
    val tab: Tab? = null,
    val part: AdjustPart = AdjustPart.TONE,
    val tone: Tone = Tone.BRIGHTNESS,
    val channel: Channel = Channel.ALL,
    val range: ColorRange = ColorRange.RED,
    val angle: Angle = Angle.STRAIGHTEN,
    val shape: CropShape = CropShape.FREE,
    val retouch: RetouchTool = RetouchTool.HEAL,
    val cloneFrom: Spot? = null,
    val brush: Int = 25,
    val maskBrush: MaskBrush? = null,
    val drawing: Boolean = false,
    val erasing: Boolean = false,
    val pen: Pen = Pen.PEN,
    val penWidth: Int = 15,
    val penColor: Fill = Solid(0xFFE53935.toInt()),
    val selected: Long? = null,
    val layerPart: LayerPart = LayerPart.COLOR,
    /** Null when the ready colors are enough. */
    val mixer: Mixer? = null
) {
    /** Part of the shorter side of the picture. */
    val brushRadius get() = 0.004f + brush / 100f * 0.12f
    val penLine get() = 0.002f + penWidth / 100f * 0.08f

    /** Does a touch on the photo take its color now? */
    val picks get() = mixer?.picking == true

    /** Does one finger paint now, instead of moving things? */
    val paints
        get() = when (tab) {
            Tab.RETOUCH -> true
            Tab.CUTOUT -> maskBrush != null
            Tab.ADD -> drawing
            else -> false
        }
}

data class EditorState(
    val edit: Edit = Edit(),
    /** The edit as it was when the open tool was opened. */
    val start: Edit? = null,
    val tools: Tools = Tools(),
    val photo: PixelSize? = null,
    /** The small picture from the first screen, until [picture] is ready. */
    val first: Bitmap? = null,
    val picture: Bitmap? = null,
    val compared: Bitmap? = null,
    val filters: Map<PhotoFilter, Bitmap> = emptyMap(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val working: Boolean = false,
    val saving: Boolean = false,
    val failed: Boolean = false
) {
    /** Did the open tool change anything? */
    val changed get() = start != null && edit != start
}

/** [type] is null for "same as the original", [longest] is null for the full size. */
data class SaveChoice(val type: FileType?, val longest: Int?)

sealed interface EditorEvent {
    data class Message(@param:StringRes val text: Int) : EditorEvent

    /** The person left a tool with X. [removed] can still come back. */
    data class Cancelled(val removed: Edit) : EditorEvent

    data class Share(val file: File, val type: FileType) : EditorEvent

    /** Before Android 10 the person chooses the folder, so no permission is needed. */
    data class ChoosePlace(val file: File, val name: String, val type: FileType) : EditorEvent
}
