package com.patitahub.app.feature.map

import android.content.Context
import com.patitahub.app.core.business.BusinessRepository
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.core.model.AccentColor
import com.patitahub.app.core.model.BusinessType
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.core.posts.PostsRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
    /** Negocio con plan Pro vigente: pin más grande, con su color y encima de los demás. */
    val isPro: Boolean = false,
    val accentArgb: Long? = null,
)

/** Fuente de los puntos del mapa. */
interface MapPointsRepository {
    suspend fun pointsNear(center: LatLng, radiusKm: Int): List<MapPoint>
}

/** Negocios verificados (Fase 6) y publicaciones vigentes: perdidas y adopción (Fase 8). */
@Singleton
class SupabaseMapPointsRepository @Inject constructor(
    private val businesses: BusinessRepository,
    private val posts: PostsRepository,
) : MapPointsRepository {
    override suspend fun pointsNear(center: LatLng, radiusKm: Int): List<MapPoint> = coroutineScope {
        val businessCall = async { businesses.nearby(center, radiusKm) }
        val postsCall = async { posts.nearby(center, radiusKm) }
        val businessPoints = when (val result = businessCall.await()) {
            is DataResult.Success -> result.value.map { pin ->
                MapPoint(
                    pin.id, MapLayer.BUSINESSES, pin.location, pin.name, pin.type,
                    isPro = pin.isPro, accentArgb = AccentColor.fromKey(pin.accentColorKey)?.argb,
                )
            }
            is DataResult.Failure -> error("No se pudieron cargar los negocios: ${result.error}")
        }
        val postPoints = when (val result = postsCall.await()) {
            is DataResult.Success -> result.value.map { pin ->
                val layer = if (pin.kind == PostKind.LOST) MapLayer.LOST else MapLayer.ADOPTION
                MapPoint(pin.id, layer, pin.location, pin.petName.orEmpty())
            }
            is DataResult.Failure -> error("No se pudieron cargar las publicaciones: ${result.error}")
        }
        businessPoints + postPoints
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
