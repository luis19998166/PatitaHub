package com.patitahub.app.feature.map

import android.content.Context
import com.patitahub.app.core.geo.LatLng
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Capas del mapa (spec 5.1). */
enum class MapLayer { BUSINESSES, LOST, ADOPTION }

/** Tipo de negocio; `db` es el valor que tendrá la columna en la BD (Fase 6). */
enum class BusinessType(val db: String) { VET("veterinaria"), SHOP("tienda") }

/** Algo que se dibuja en el mapa: un negocio verificado, una mascota perdida o una en adopción. */
data class MapPoint(
    val id: String,
    val layer: MapLayer,
    val position: LatLng,
    val title: String,
    val businessType: BusinessType? = null,
)

/** Fuente de los puntos del mapa. */
interface MapPointsRepository {
    suspend fun pointsNear(center: LatLng, radiusKm: Int): List<MapPoint>
}

/**
 * Todavía no hay tablas de negocios (Fase 6) ni de publicaciones (Fase 8): el mapa queda vacío.
 * Esas fases reemplazan esta clase por una consulta a Supabase.
 */
@Singleton
class PendingMapPointsRepository @Inject constructor() : MapPointsRepository {
    override suspend fun pointsNear(center: LatLng, radiusKm: Int): List<MapPoint> = emptyList()
}

/** Preferencias del mapa que se recuerdan entre sesiones. */
interface MapPreferences {
    fun searchRadiusKm(): Int?
    fun setSearchRadiusKm(km: Int)
}

@Singleton
class SharedMapPreferences @Inject constructor(
    @param:ApplicationContext context: Context,
) : MapPreferences {
    private val prefs = context.getSharedPreferences("map", Context.MODE_PRIVATE)

    override fun searchRadiusKm(): Int? =
        prefs.getInt(KEY_RADIUS, -1).takeIf { it > 0 }

    override fun setSearchRadiusKm(km: Int) {
        prefs.edit().putInt(KEY_RADIUS, km).apply()
    }

    private companion object {
        const val KEY_RADIUS = "search_radius_km"
    }
}
