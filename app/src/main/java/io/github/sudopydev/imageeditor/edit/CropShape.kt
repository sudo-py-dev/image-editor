package io.github.sudopydev.imageeditor.edit

/** Width to height. `null` is free, and [ORIGINAL] follows the photo. */
enum class CropShape(val across: Int, val down: Int) {
    FREE(0, 0),
    ORIGINAL(0, 0),
    SQUARE(1, 1),
    PORTRAIT_4_5(4, 5),
    PORTRAIT_3_4(3, 4),
    PORTRAIT_2_3(2, 3),
    STORY(9, 16),
    LANDSCAPE_4_3(4, 3),
    LANDSCAPE_3_2(3, 2),
    WIDE(16, 9),
    CINEMA(21, 9)
    ;

    /** The shape as a part of the turned photo: 1 means "the same shape as the photo". */
    fun ratioIn(turned: PixelSize): Float? = when (this) {
        FREE -> null
        ORIGINAL -> 1f
        else -> across.toFloat() / down * turned.height / turned.width
    }
}

enum class CropHandle(val left: Boolean, val top: Boolean, val right: Boolean, val bottom: Boolean) {
    TOP_LEFT(true, true, false, false),
    TOP_RIGHT(false, true, true, false),
    BOTTOM_LEFT(true, false, false, true),
    BOTTOM_RIGHT(false, false, true, true),
    LEFT(true, false, false, false),
    TOP(false, true, false, false),
    RIGHT(false, false, true, false),
    BOTTOM(false, false, false, true),
    MOVE(true, true, true, true)
}

/** The biggest box of this shape around the middle of the old one. */
fun CropBox.shapedAs(ratio: Float?): CropBox {
    if (ratio == null) return this
    val w = minOf(1f, ratio)
    val h = w / ratio
    val left = ((left + right - w) / 2).coerceIn(0f, 1 - w)
    val top = ((top + bottom - h) / 2).coerceIn(0f, 1 - h)
    return CropBox(left, top, left + w, top + h)
}

/** Moves one side, one corner or the whole box. It never leaves the photo and never gets too small. */
fun CropBox.dragged(handle: CropHandle, dx: Float, dy: Float, ratio: Float?): CropBox {
    if (handle == CropHandle.MOVE) {
        val x = dx.coerceIn(-left, 1 - right)
        val y = dy.coerceIn(-top, 1 - bottom)
        return CropBox(left + x, top + y, right + x, bottom + y)
    }
    val free = CropBox(
        if (handle.left) (left + dx).coerceIn(0f, right - MIN_CROP) else left,
        if (handle.top) (top + dy).coerceIn(0f, bottom - MIN_CROP) else top,
        if (handle.right) (right + dx).coerceIn(left + MIN_CROP, 1f) else right,
        if (handle.bottom) (bottom + dy).coerceIn(top + MIN_CROP, 1f) else bottom
    )
    return if (ratio == null) free else free.keeping(ratio, handle)
}

private fun CropBox.keeping(ratio: Float, handle: CropHandle): CropBox {
    val room = if (handle.top) bottom else 1 - top
    val roomAcross = if (handle.left) right else 1 - left
    val wanted = if (handle.left || handle.right) width else height * ratio
    val w = wanted.coerceAtMost(minOf(roomAcross, room * ratio)).coerceAtLeast(MIN_CROP * minOf(1f, ratio))
    val h = w / ratio
    val newLeft = if (handle.left) right - w else left
    val newTop = if (handle.top) bottom - h else top
    return CropBox(newLeft, newTop, newLeft + w, newTop + h)
}

private const val MIN_CROP = 0.05f
