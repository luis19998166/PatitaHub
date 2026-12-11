package com.patitahub.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val PatitaHubColorScheme = lightColorScheme(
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

/** Tema de PatitaHub: siempre claro, para que se vea celeste y blanco en cualquier celular (D-034). */
@Composable
fun PatitaHubTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PatitaHubColorScheme,
        typography = Typography,
        content = content,
    )
}
