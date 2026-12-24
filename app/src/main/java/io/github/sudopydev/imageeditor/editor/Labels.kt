package io.github.sudopydev.imageeditor.editor

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.edit.Channel
import io.github.sudopydev.imageeditor.edit.ColorRange
import io.github.sudopydev.imageeditor.edit.CropShape
import io.github.sudopydev.imageeditor.edit.FrameStyle
import io.github.sudopydev.imageeditor.edit.Pen
import io.github.sudopydev.imageeditor.edit.PhotoFilter
import io.github.sudopydev.imageeditor.edit.RetouchTool
import io.github.sudopydev.imageeditor.edit.ShapeKind
import io.github.sudopydev.imageeditor.edit.TextFont
import io.github.sudopydev.imageeditor.edit.TextLook
import io.github.sudopydev.imageeditor.edit.Tone

/** The name and the icon of each choice, in one place. */
data class Label(@param:StringRes val name: Int, @param:DrawableRes val icon: Int)

val Tab.label: Label
    get() = when (this) {
        Tab.CROP -> Label(R.string.crop, R.drawable.ic_crop)
        Tab.ADJUST -> Label(R.string.adjust, R.drawable.ic_tune)
        Tab.FILTERS -> Label(R.string.filters, R.drawable.ic_filters)
        Tab.RETOUCH -> Label(R.string.retouch, R.drawable.ic_healing)
        Tab.CUTOUT -> Label(R.string.cutout, R.drawable.ic_person_cancel)
        Tab.ADD -> Label(R.string.add, R.drawable.ic_title)
        Tab.FRAME -> Label(R.string.frame, R.drawable.ic_frame)
    }

val LayerPart.label: Int
    get() = when (this) {
        LayerPart.COLOR -> R.string.color
        LayerPart.STYLE -> R.string.style
        LayerPart.FONT -> R.string.font
        LayerPart.SIZE -> R.string.size
    }

val Tone.label: Label
    get() = when (this) {
        Tone.BRIGHTNESS -> Label(R.string.brightness, R.drawable.ic_brightness_6)
        Tone.EXPOSURE -> Label(R.string.exposure, R.drawable.ic_exposure)
        Tone.CONTRAST -> Label(R.string.contrast, R.drawable.ic_contrast)
        Tone.HIGHLIGHTS -> Label(R.string.highlights, R.drawable.ic_light_mode)
        Tone.SHADOWS -> Label(R.string.shadows, R.drawable.ic_dark_mode)
        Tone.WARMTH -> Label(R.string.warmth, R.drawable.ic_wb_sunny)
        Tone.TINT -> Label(R.string.tint, R.drawable.ic_tint)
        Tone.SATURATION -> Label(R.string.saturation, R.drawable.ic_invert_colors)
        Tone.VIBRANCE -> Label(R.string.vibrance, R.drawable.ic_vibrance)
        Tone.CLARITY -> Label(R.string.clarity, R.drawable.ic_details)
        Tone.SHARPNESS -> Label(R.string.sharpness, R.drawable.ic_sharpness)
        Tone.NOISE -> Label(R.string.noise, R.drawable.ic_noise)
        Tone.GRAIN -> Label(R.string.grain, R.drawable.ic_grain)
        Tone.VIGNETTE -> Label(R.string.vignette, R.drawable.ic_vignette)
    }

val Channel.label: Int
    get() = when (this) {
        Channel.ALL -> R.string.all_colors
        Channel.RED -> R.string.color_red
        Channel.GREEN -> R.string.color_green
        Channel.BLUE -> R.string.color_blue
    }

val ColorRange.label: Int
    get() = when (this) {
        ColorRange.RED -> R.string.color_red
        ColorRange.ORANGE -> R.string.color_orange
        ColorRange.YELLOW -> R.string.color_yellow
        ColorRange.GREEN -> R.string.color_green
        ColorRange.AQUA -> R.string.color_aqua
        ColorRange.BLUE -> R.string.color_blue
        ColorRange.PURPLE -> R.string.color_purple
        ColorRange.PINK -> R.string.color_pink
    }

/** Null for shapes that are shown as numbers, such as 4:3. */
val CropShape.label: Int?
    get() = when (this) {
        CropShape.FREE -> R.string.free
        CropShape.ORIGINAL -> R.string.original
        CropShape.SQUARE -> R.string.square
        else -> null
    }

val Angle.label: Label
    get() = when (this) {
        Angle.STRAIGHTEN -> Label(R.string.straighten, R.drawable.ic_straighten)
        Angle.ACROSS -> Label(R.string.tilt_across, R.drawable.ic_perspective)
        Angle.UP -> Label(R.string.tilt_up, R.drawable.ic_panorama_vertical)
    }

val RetouchTool.label: Label
    get() = when (this) {
        RetouchTool.HEAL -> Label(R.string.heal, R.drawable.ic_healing)
        RetouchTool.REMOVE -> Label(R.string.remove, R.drawable.ic_ink_eraser)
        RetouchTool.CLONE -> Label(R.string.clone, R.drawable.ic_approval)
        RetouchTool.BLUR -> Label(R.string.blur, R.drawable.ic_blur_on)
        RetouchTool.PIXELATE -> Label(R.string.pixelate, R.drawable.ic_grid_on)
    }

val PhotoFilter.label: Int
    get() = when (this) {
        PhotoFilter.NONE -> R.string.none
        PhotoFilter.VIVID -> R.string.filter_vivid
        PhotoFilter.POP -> R.string.filter_pop
        PhotoFilter.WARM -> R.string.filter_warm
        PhotoFilter.COOL -> R.string.filter_cool
        PhotoFilter.GOLDEN -> R.string.filter_golden
        PhotoFilter.FILM -> R.string.filter_film
        PhotoFilter.FADE -> R.string.filter_fade
        PhotoFilter.SOFT -> R.string.filter_soft
        PhotoFilter.PASTEL -> R.string.filter_pastel
        PhotoFilter.CINEMA -> R.string.filter_cinema
        PhotoFilter.TEAL -> R.string.filter_teal
        PhotoFilter.SUNSET -> R.string.filter_sunset
        PhotoFilter.FOREST -> R.string.filter_forest
        PhotoFilter.ROSE -> R.string.filter_rose
        PhotoFilter.NIGHT -> R.string.filter_night
        PhotoFilter.VINTAGE -> R.string.filter_vintage
        PhotoFilter.SEPIA -> R.string.filter_sepia
        PhotoFilter.MONO -> R.string.filter_mono
        PhotoFilter.NOIR -> R.string.filter_noir
        PhotoFilter.SILVER -> R.string.filter_silver
    }

val Pen.label: Label
    get() = when (this) {
        Pen.PEN -> Label(R.string.pen, R.drawable.ic_stylus)
        Pen.MARKER -> Label(R.string.marker, R.drawable.ic_ink_highlighter)
        Pen.NEON -> Label(R.string.neon, R.drawable.ic_lightbulb)
    }

val ShapeKind.label: Int
    get() = when (this) {
        ShapeKind.RECTANGLE -> R.string.rectangle
        ShapeKind.CIRCLE -> R.string.circle
        ShapeKind.LINE -> R.string.line
        ShapeKind.ARROW -> R.string.arrow
        ShapeKind.STAR -> R.string.star
        ShapeKind.HEART -> R.string.heart
    }

val TextFont.label: Int
    get() = when (this) {
        TextFont.SANS -> R.string.font_simple
        TextFont.SERIF -> R.string.font_book
        TextFont.MONO -> R.string.font_typewriter
        TextFont.CONDENSED -> R.string.font_narrow
        TextFont.SCRIPT -> R.string.font_script
    }

val TextLook.label: Int
    get() = when (this) {
        TextLook.PLAIN -> R.string.look_plain
        TextLook.OUTLINE -> R.string.look_outline
        TextLook.SHADOW -> R.string.look_shadow
        TextLook.BOX -> R.string.look_box
    }

val FrameStyle.label: Int
    get() = when (this) {
        FrameStyle.NONE -> R.string.none
        FrameStyle.LINE -> R.string.frame_line
        FrameStyle.ROUNDED -> R.string.frame_rounded
        FrameStyle.POLAROID -> R.string.frame_polaroid
        FrameStyle.FILM -> R.string.frame_film
        FrameStyle.DOUBLE -> R.string.frame_double
    }
