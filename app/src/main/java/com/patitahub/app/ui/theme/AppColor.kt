package com.patitahub.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.luminance
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Color principal que elige cada usuario en Opciones (D-039). Azul es el de la marca.
 * [hue] en grados; [saturation] multiplica la del azul, para que ninguno quede estridente.
 */
enum class AppColor(val hue: Float, val saturation: Float) {
    AZUL(BRAND_HUE, 1f),
    TURQUESA(178f, 1f),
    VERDE(142f, 0.72f),
    LILA(268f, 0.62f),
    ROSA(330f, 0.72f),
    NARANJA(24f, 0.95f),
}

private const val BRAND_HUE = 201f

/**
 * Lleva un color de la paleta azul al tono de [target] sin cambiar su luminancia: como el contraste
 * depende solo de la luminancia, los textos se leen igual de bien con cualquier color principal.
 */
internal fun Color.tintedTo(target: AppColor): Color {
    if (target == AppColor.AZUL) return this
    val max = maxOf(red, green, blue)
    val min = minOf(red, green, blue)
    if (max - min < 0.002f) return this // blanco, negro y grises
    val lightness = (max + min) / 2
    val saturation = ((max - min) / (1 - abs(2 * lightness - 1))).coerceIn(0f, 1f) * target.saturation
    val wanted = luminance()
    var low = 0f
    var high = 1f
    repeat(20) {
        val middle = (low + high) / 2
        if (Color.hsl(target.hue, saturation, middle).luminance() < wanted) low = middle else high = middle
    }
    return Color.hsl(target.hue, saturation, (low + high) / 2)
}

/** Todo el esquema menos los rojos de error, que significan lo mismo con cualquier color. */
internal fun ColorScheme.tintedTo(target: AppColor): ColorScheme {
    if (target == AppColor.AZUL) return this
    fun Color.t() = tintedTo(target)
    return copy(
        primary = primary.t(),
        onPrimary = onPrimary.t(),
        primaryContainer = primaryContainer.t(),
        onPrimaryContainer = onPrimaryContainer.t(),
        inversePrimary = inversePrimary.t(),
        secondary = secondary.t(),
        onSecondary = onSecondary.t(),
        secondaryContainer = secondaryContainer.t(),
        onSecondaryContainer = onSecondaryContainer.t(),
        tertiary = tertiary.t(),
        onTertiary = onTertiary.t(),
        tertiaryContainer = tertiaryContainer.t(),
        onTertiaryContainer = onTertiaryContainer.t(),
        background = background.t(),
        onBackground = onBackground.t(),
        surface = surface.t(),
        onSurface = onSurface.t(),
        surfaceVariant = surfaceVariant.t(),
        onSurfaceVariant = onSurfaceVariant.t(),
        surfaceTint = surfaceTint.t(),
        inverseSurface = inverseSurface.t(),
        inverseOnSurface = inverseOnSurface.t(),
        outline = outline.t(),
        outlineVariant = outlineVariant.t(),
        surfaceBright = surfaceBright.t(),
        surfaceDim = surfaceDim.t(),
        surfaceContainerLowest = surfaceContainerLowest.t(),
        surfaceContainerLow = surfaceContainerLow.t(),
        surfaceContainer = surfaceContainer.t(),
        surfaceContainerHigh = surfaceContainerHigh.t(),
        surfaceContainerHighest = surfaceContainerHighest.t(),
    )
}

/** Gira el tono del logo (azul) al color elegido; el blanco de la huella no cambia. Null = logo original. */
internal fun AppColor.logoFilter(): ColorFilter? {
    if (this == AppColor.AZUL) return null
    val angle = (hue - BRAND_HUE) * PI / 180
    val c = cos(angle).toFloat()
    val s = sin(angle).toFloat()
    // Rotación de tono que conserva la luminancia (la misma de `hue-rotate` en CSS).
    return ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0.213f + c * 0.787f - s * 0.213f, 0.715f - c * 0.715f - s * 0.715f, 0.072f - c * 0.072f + s * 0.928f, 0f, 0f,
                0.213f - c * 0.213f + s * 0.143f, 0.715f + c * 0.285f + s * 0.140f, 0.072f - c * 0.072f - s * 0.283f, 0f, 0f,
                0.213f - c * 0.213f - s * 0.787f, 0.715f - c * 0.715f + s * 0.715f, 0.072f + c * 0.928f + s * 0.072f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
}
