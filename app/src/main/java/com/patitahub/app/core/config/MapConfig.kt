package com.patitahub.app.core.config

import com.patitahub.app.core.geo.Geo
import com.patitahub.app.core.geo.LatLng

/**
 * Zona de servicio y radio de búsqueda (claves de `app_config`, D-007).
 * La app solo la usa para mostrar y centrar el mapa: el rechazo de puntos fuera de zona lo hace la BD.
 */
data class MapConfig(
    val zoneCenter: LatLng,
    val zoneRadiusKm: Double,
    val searchDefaultKm: Int,
    val searchMinKm: Int,
    val searchMaxKm: Int,
) {
    fun clampRadius(km: Int): Int = km.coerceIn(searchMinKm, searchMaxKm)

    fun isInZone(point: LatLng): Boolean = Geo.distanceKm(zoneCenter, point) <= zoneRadiusKm

    companion object {
        const val KEY_CENTER_LAT = "service_zone_center_lat"
        const val KEY_CENTER_LNG = "service_zone_center_lng"
        const val KEY_ZONE_RADIUS = "service_zone_radius_km"
        const val KEY_SEARCH_DEFAULT = "search_radius_default_km"
        const val KEY_SEARCH_MIN = "search_radius_min_km"
        const val KEY_SEARCH_MAX = "search_radius_max_km"

        val KEYS = listOf(
            KEY_CENTER_LAT, KEY_CENTER_LNG, KEY_ZONE_RADIUS,
            KEY_SEARCH_DEFAULT, KEY_SEARCH_MIN, KEY_SEARCH_MAX,
        )

        /** Valores de la migración 0001; se usan si no hay red o si un valor viene roto. */
        val DEFAULT = MapConfig(
            zoneCenter = LatLng(-17.78357, -63.18214), // Plaza 24 de Septiembre
            zoneRadiusKm = 9.0,
            searchDefaultKm = 3,
            searchMinKm = 1,
            searchMaxKm = 15,
        )

        /** Arma la config desde `app_config`, cayendo al valor por defecto si algo falta o es inválido. */
        fun fromValues(values: Map<String, Double?>): MapConfig {
            val d = DEFAULT
            val lat = values[KEY_CENTER_LAT]?.takeIf { it in -90.0..90.0 }
            val lng = values[KEY_CENTER_LNG]?.takeIf { it in -180.0..180.0 }
            val center = if (lat != null && lng != null) LatLng(lat, lng) else d.zoneCenter
            val zoneRadius = values[KEY_ZONE_RADIUS]?.takeIf { it > 0 } ?: d.zoneRadiusKm

            var min = values[KEY_SEARCH_MIN]?.toInt()?.takeIf { it >= 1 } ?: d.searchMinKm
            var max = values[KEY_SEARCH_MAX]?.toInt()?.takeIf { it >= 1 } ?: d.searchMaxKm
            if (max < min) {
                min = d.searchMinKm
                max = d.searchMaxKm
            }
            val default = (values[KEY_SEARCH_DEFAULT]?.toInt() ?: d.searchDefaultKm).coerceIn(min, max)
            return MapConfig(center, zoneRadius, default, min, max)
        }
    }
}
