package com.patitahub.app.core.geo

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Punto geográfico (grados decimales, WGS84). */
data class LatLng(val lat: Double, val lng: Double)

object Geo {
    /** Mismo radio que `public.distance_km` en SQL (0001), para que app y BD midan igual. */
    const val EARTH_RADIUS_KM = 6371.0088

    /** Distancia en km por haversine (espejo de `public.distance_km`). */
    fun distanceKm(a: LatLng, b: LatLng): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLng / 2).pow(2)
        return 2 * EARTH_RADIUS_KM * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }
}
