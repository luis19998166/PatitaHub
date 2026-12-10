package com.patitahub.app.core.geo

import org.junit.Assert.assertEquals
import org.junit.Test

class GeoTest {
    private val plaza = LatLng(-17.78357, -63.18214)

    @Test
    fun `distancia a si mismo es cero`() {
        assertEquals(0.0, Geo.distanceKm(plaza, plaza), 1e-9)
    }

    @Test
    fun `un grado de latitud mide unos 111 km`() {
        assertEquals(111.195, Geo.distanceKm(LatLng(0.0, 0.0), LatLng(1.0, 0.0)), 0.01)
    }

    @Test
    fun `es simetrica`() {
        val other = LatLng(-17.75, -63.10)
        assertEquals(Geo.distanceKm(plaza, other), Geo.distanceKm(other, plaza), 1e-9)
    }

    @Test
    fun `coincide con el test SQL de distance_km`() {
        // 0001_nucleo_test.sql: ~0.09 grados de latitud desde la plaza = ~10 km (fuera de zona)
        val tenKmSouth = LatLng(-17.78357 - 0.09, -63.18214)
        assertEquals(10.007, Geo.distanceKm(plaza, tenKmSouth), 0.01)
    }
}
