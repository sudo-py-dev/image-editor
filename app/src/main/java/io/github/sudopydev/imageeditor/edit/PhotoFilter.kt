package io.github.sudopydev.imageeditor.edit

/**
 * One look. [fade] lifts black, [contrast], [saturation] and [warmth] are around 0, and [shadows] and [lights]
 * add red, green and blue to the dark and the bright parts.
 */
enum class PhotoFilter(
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val warmth: Float = 0f,
    val fade: Float = 0f,
    val shadows: Tint = Tint(),
    val lights: Tint = Tint()
) {
    NONE,
    VIVID(contrast = 0.12f, saturation = 0.35f),
    POP(contrast = 0.22f, saturation = 0.55f),
    WARM(saturation = 0.1f, warmth = 0.45f),
    COOL(saturation = 0.05f, warmth = -0.45f),
    GOLDEN(contrast = 0.08f, saturation = 0.12f, warmth = 0.35f, lights = Tint(0.08f, 0.04f, -0.06f)),
    FILM(contrast = -0.08f, saturation = -0.15f, fade = 0.08f, shadows = Tint(0.02f, 0.03f, 0.05f), lights = Tint(0.05f, 0.03f, -0.02f)),
    FADE(contrast = -0.15f, saturation = -0.25f, fade = 0.14f),
    SOFT(contrast = -0.12f, saturation = -0.05f, warmth = 0.12f, fade = 0.05f),
    PASTEL(contrast = -0.2f, saturation = -0.1f, fade = 0.16f, lights = Tint(0.05f, 0f, 0.05f)),
    CINEMA(contrast = 0.14f, saturation = -0.05f, shadows = Tint(-0.06f, 0.02f, 0.08f), lights = Tint(0.1f, 0.03f, -0.07f)),
    TEAL(contrast = 0.08f, shadows = Tint(-0.08f, 0.05f, 0.07f), lights = Tint(0.05f, 0.02f, -0.02f)),
    SUNSET(saturation = 0.18f, warmth = 0.25f, shadows = Tint(0.06f, -0.03f, 0.08f), lights = Tint(0.12f, 0.02f, -0.08f)),
    FOREST(contrast = 0.05f, saturation = -0.1f, shadows = Tint(-0.03f, 0.05f, -0.01f), lights = Tint(0.02f, 0.05f, -0.05f)),
    ROSE(contrast = -0.05f, warmth = 0.1f, fade = 0.05f, shadows = Tint(0.06f, 0f, 0.04f), lights = Tint(0.07f, -0.01f, 0.03f)),
    NIGHT(contrast = 0.18f, saturation = -0.2f, warmth = -0.25f, shadows = Tint(-0.03f, -0.01f, 0.07f)),
    VINTAGE(contrast = -0.06f, saturation = -0.35f, warmth = 0.35f, fade = 0.12f, shadows = Tint(0.05f, 0.02f, -0.01f)),
    SEPIA(saturation = -1f, fade = 0.04f, shadows = Tint(0.06f, 0.02f, -0.04f), lights = Tint(0.1f, 0.03f, -0.12f)),
    MONO(saturation = -1f),
    NOIR(contrast = 0.4f, saturation = -1f),
    SILVER(contrast = -0.1f, saturation = -1f, fade = 0.1f, lights = Tint(0.02f, 0.02f, 0.04f))
}

data class Tint(val red: Float = 0f, val green: Float = 0f, val blue: Float = 0f)
