package com.patitahub.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppColorTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test
    fun `los textos se leen con cualquier color principal, en blanco y en negro`() {
        for (color in AppColor.entries) for (base in listOf(ClaroColorScheme, OscuroColorScheme)) {
            val s = base.tintedTo(color)
            val pairs = listOf(
                s.onPrimary to s.primary, s.onPrimaryContainer to s.primaryContainer, s.primary to s.surface,
                s.primary to s.surfaceContainerHighest, s.onSurface to s.surface,
                s.onSurfaceVariant to s.surfaceContainerHighest, s.error to s.surface,
            )
            pairs.forEachIndexed { i, (text, back) ->
                assertTrue("$color par $i: ${contrast(text, back)}", contrast(text, back) >= 4.2f)
            }
        }
    }

    @Test
    fun `el azul es la paleta de la marca y el blanco no se tine`() {
        assertEquals(CelesteMedio, CelesteMedio.tintedTo(AppColor.AZUL))
        for (color in AppColor.entries) assertEquals(Blanco, Blanco.tintedTo(color))
    }
}
