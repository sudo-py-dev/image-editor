package io.github.sudopydev.imageeditor.ui.theme

import androidx.compose.ui.unit.dp

object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

object Corner {
    val small = 8.dp
    val control = 12.dp
    val card = 20.dp
    val sheet = 28.dp
}

object Size {
    val touchMin = 48.dp
    val rowMin = 56.dp
    val icon = 24.dp
    val contentMax = 640.dp
    val sidePanel = 360.dp
    val tool = 52.dp
    val toolMin = 60.dp
    val toolWidth = 76.dp
    val thumb = 24.dp
    val hero = 148.dp
    val heroIcon = 40.dp
    val swatch = 32.dp
    val thumbWidth = 72.dp
    val thumbHeight = 84.dp
    val card = 132.dp
    val curve = 168.dp
    val colorSquare = 156.dp
    val colorSquareLow = 88.dp
    val lowScreen = 640.dp
    val colorBar = 20.dp
    val gradientBar = 36.dp
    val logo = 96.dp
    val sticker = 56.dp
    val stickerSheet = 360.dp
    val dot = 6.dp
}

/** How much of the screen a panel may take. The photo has the rest. */
object Part {
    const val PANEL = 0.5f
    const val MIXER = 0.58f
}

object Stroke {
    val thin = 1.dp
    val normal = 2.dp
    val thick = 4.dp
}

object Fade {
    const val OFF = 0.38f
    const val SHADE = 0.6f
    const val GRID = 0.5f
    const val BRUSH = 0.45f
}
