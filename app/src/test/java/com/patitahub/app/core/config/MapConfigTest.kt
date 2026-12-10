package com.patitahub.app.core.config

import com.patitahub.app.core.geo.LatLng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapConfigTest {
    private val default = MapConfig.DEFAULT

    @Test
    fun `valores completos de app_config`() {
        val config = MapConfig.fromValues(
            mapOf(
                MapConfig.KEY_CENTER_LAT to -17.0,
                MapConfig.KEY_CENTER_LNG to -63.0,
                MapConfig.KEY_ZONE_RADIUS to 12.0,
                MapConfig.KEY_SEARCH_DEFAULT to 5.0,
                MapConfig.KEY_SEARCH_MIN to 2.0,
                MapConfig.KEY_SEARCH_MAX to 20.0,
            ),
        )
        assertEquals(MapConfig(LatLng(-17.0, -63.0), 12.0, 5, 2, 20), config)
    }

    @Test
    fun `sin valores usa los de la migracion`() {
        assertEquals(default, MapConfig.fromValues(emptyMap()))
    }

    @Test
    fun `valores invalidos caen al defecto`() {
        val config = MapConfig.fromValues(
            mapOf(
                MapConfig.KEY_CENTER_LAT to 200.0, // fuera de rango
                MapConfig.KEY_CENTER_LNG to -63.0,
                MapConfig.KEY_ZONE_RADIUS to -1.0,
                MapConfig.KEY_SEARCH_MIN to 10.0,
                MapConfig.KEY_SEARCH_MAX to 5.0, // max < min
                MapConfig.KEY_SEARCH_DEFAULT to 99.0,
            ),
        )
        assertEquals(default.zoneCenter, config.zoneCenter)
        assertEquals(default.zoneRadiusKm, config.zoneRadiusKm, 0.0)
        assertEquals(1, config.searchMinKm)
        assertEquals(15, config.searchMaxKm)
        assertEquals(15, config.searchDefaultKm) // recortado al máximo
    }

    @Test
    fun `clampRadius respeta 1 a 15`() {
        assertEquals(1, default.clampRadius(0))
        assertEquals(7, default.clampRadius(7))
        assertEquals(15, default.clampRadius(40))
    }

    @Test
    fun `zona de servicio de 9 km`() {
        assertTrue(default.isInZone(default.zoneCenter))
        assertTrue(default.isInZone(LatLng(-17.78357 - 0.08, -63.18214))) // ~8,9 km
        assertFalse(default.isInZone(LatLng(-17.78357 - 0.09, -63.18214))) // ~10 km
    }
}
