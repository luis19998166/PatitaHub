package com.patitahub.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

private val ClaroColorScheme = lightColorScheme(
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

private val OscuroColorScheme = darkColorScheme(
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

/** Tema de PatitaHub: celeste y blanco (D-034), o azul de noche en modo oscuro (D-038). */
@Composable
fun PatitaHubTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) OscuroColorScheme else ClaroColorScheme,
            typography = Typography,
            content = content,
        )
    }
}
