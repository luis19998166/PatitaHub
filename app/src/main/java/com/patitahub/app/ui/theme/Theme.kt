package com.patitahub.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

internal val ClaroColorScheme = lightColorScheme(
    primary = CelesteMedio,
    onPrimary = Blanco,
    primaryContainer = Celeste,
    onPrimaryContainer = SobreCeleste,
    inversePrimary = Celeste,
    secondary = CelesteMedio,
    onSecondary = Blanco,
    secondaryContainer = Celeste,
    onSecondaryContainer = SobreCeleste,
    tertiary = CelesteMedio,
    onTertiary = Blanco,
    tertiaryContainer = CelesteSuave,
    onTertiaryContainer = SobreCeleste,
    error = Error,
    onError = Blanco,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer,
    background = Blanco,
    onBackground = Texto,
    surface = Blanco,
    onSurface = Texto,
    surfaceVariant = CelesteClaro,
    onSurfaceVariant = TextoSuave,
    surfaceTint = CelesteMedio,
    inverseSurface = Texto,
    inverseOnSurface = CelesteMuyClaro,
    outline = Borde,
    outlineVariant = BordeSuave,
    surfaceBright = Blanco,
    surfaceDim = CelesteSuave,
    surfaceContainerLowest = Blanco,
    surfaceContainerLow = CelesteMuyClaro,
    surfaceContainer = CelesteMuyClaro,
    surfaceContainerHigh = CelesteMuyClaro,
    surfaceContainerHighest = CelesteClaro,
)

internal val OscuroColorScheme = darkColorScheme(
    primary = CelesteNoche,
    onPrimary = SobreCelesteNoche,
    primaryContainer = AzulContenedor,
    onPrimaryContainer = SobreAzulContenedor,
    inversePrimary = CelesteMedio,
    secondary = CelesteNoche,
    onSecondary = SobreCelesteNoche,
    secondaryContainer = AzulContenedor,
    onSecondaryContainer = SobreAzulContenedor,
    tertiary = CelesteNoche,
    onTertiary = SobreCelesteNoche,
    tertiaryContainer = AzulContenedorSuave,
    onTertiaryContainer = SobreAzulContenedor,
    error = ErrorNoche,
    onError = SobreErrorNoche,
    errorContainer = ErrorContainerNoche,
    onErrorContainer = ErrorContainer,
    background = Noche,
    onBackground = TextoNoche,
    surface = Noche,
    onSurface = TextoNoche,
    surfaceVariant = NocheAlta,
    onSurfaceVariant = TextoSuaveNoche,
    surfaceTint = CelesteNoche,
    inverseSurface = TextoNoche,
    inverseOnSurface = Noche,
    outline = BordeNoche,
    outlineVariant = BordeSuaveNoche,
    surfaceBright = NocheMasAlta,
    surfaceDim = Noche,
    surfaceContainerLowest = NocheProfunda,
    surfaceContainerLow = NocheBaja,
    surfaceContainer = NocheMedia,
    surfaceContainerHigh = NocheAlta,
    surfaceContainerHighest = NocheMasAlta,
)

/** ¿El tema actual es oscuro? Para lo que no sale de los colores del tema, como el mapa. */
val LocalDarkTheme = staticCompositionLocalOf { false }

/** Color principal elegido (D-039). */
val LocalAppColor = staticCompositionLocalOf { AppColor.AZUL }

/** Colores de los marcadores del mapa: siguen al color principal y son iguales en claro y en oscuro. */
data class MarkerColors(val strong: Color, val soft: Color)

val LocalMarkerColors = staticCompositionLocalOf { MarkerColors(CelesteMedio, Celeste) }

/** Tema de PatitaHub: blanco (D-034) o negro (D-038), con el color principal que elija cada uno (D-039). */
@Composable
fun PatitaHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    color: AppColor = AppColor.AZUL,
    content: @Composable () -> Unit,
) {
    val scheme = remember(darkTheme, color) { (if (darkTheme) OscuroColorScheme else ClaroColorScheme).tintedTo(color) }
    val markers = remember(color) { MarkerColors(CelesteMedio.tintedTo(color), Celeste.tintedTo(color)) }
    CompositionLocalProvider(
        LocalDarkTheme provides darkTheme,
        LocalAppColor provides color,
        LocalMarkerColors provides markers,
    ) {
        MaterialTheme(colorScheme = scheme, typography = Typography, content = content)
    }
}
