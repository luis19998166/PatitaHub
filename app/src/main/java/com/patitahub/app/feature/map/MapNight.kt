package com.patitahub.app.feature.map

import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay

/**
 * Oscurece las calles en modo oscuro (D-038): invierte la luz y gira los tonos 180°, así el agua sigue
 * azul y los parques verdes. Los puntos y círculos no cambian: se dibujan aparte.
 */
fun MapView.setNightMode(night: Boolean, copyright: CopyrightOverlay) {
    overlayManager.tilesOverlay.setColorFilter(if (night) NIGHT_FILTER else null)
    copyright.setTextColor(if (night) Color.LTGRAY else Color.BLACK)
}

private val NIGHT_FILTER = ColorMatrixColorFilter(
    ColorMatrix(
        // Inversión de luminosidad = invertir + rotar el tono 180°; después se baja un poco el blanco.
        floatArrayOf(
            0.574f, -1.430f, -0.144f, 0f, 255f,
            -0.426f, -0.430f, -0.144f, 0f, 255f,
            -0.426f, -1.430f, 0.856f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ).apply { postConcat(ColorMatrix().apply { setScale(0.82f, 0.88f, 0.95f, 1f) }) },
)
