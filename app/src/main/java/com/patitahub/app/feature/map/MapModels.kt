package com.patitahub.app.feature.map

import android.content.Context
import com.patitahub.app.core.business.BusinessRepository
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.core.model.BusinessType
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Capas del mapa (spec 5.1). */
enum class MapLayer { BUSINESSES, LOST, ADOPTION }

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

/** Negocios verificados (Fase 6). Perdidas y adopción se suman en la Fase 8. */
@Singleton
class SupabaseMapPointsRepository @Inject constructor(
    private val businesses: BusinessRepository,
) : MapPointsRepository {
    override suspend fun pointsNear(center: LatLng, radiusKm: Int): List<MapPoint> =
        when (val result = businesses.nearby(center, radiusKm)) {
            is DataResult.Success -> result.value.map { pin ->
                MapPoint(pin.id, MapLayer.BUSINESSES, pin.location, pin.name, pin.type)
            }
            is DataResult.Failure -> error("No se pudieron cargar los negocios: ${result.error}")
        }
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
