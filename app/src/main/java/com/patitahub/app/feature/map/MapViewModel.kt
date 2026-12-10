package com.patitahub.app.feature.map

import com.patitahub.app.core.model.BusinessType
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.config.AppConfigRepository
import com.patitahub.app.core.config.MapConfig
import com.patitahub.app.core.geo.Geo
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.core.location.LocationProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LocationStatus {
    /** Todavía no se pidió. */
    UNKNOWN,
    NO_PERMISSION,
    LOCATING,
    FOUND,
    /** Se obtuvo, pero está fuera de la zona de servicio: el mapa se centra en la plaza. */
    OUTSIDE_ZONE,
    /** Hay permiso pero no se pudo obtener (GPS apagado, sin señal). */
    UNAVAILABLE,
}

data class MapUiState(
    val config: MapConfig = MapConfig.DEFAULT,
    val center: LatLng = MapConfig.DEFAULT.zoneCenter,
    val userLocation: LatLng? = null,
    val radiusKm: Int = MapConfig.DEFAULT.searchDefaultKm,
    val locationStatus: LocationStatus = LocationStatus.UNKNOWN,
    val layers: Set<MapLayer> = MapLayer.entries.toSet(),
    val businessTypes: Set<BusinessType> = BusinessType.entries.toSet(),
    val points: List<MapPoint> = emptyList(),
    val selected: MapPoint? = null,
    /** Cambia cada vez que la cámara debe re-encuadrar el círculo de búsqueda. */
    val cameraVersion: Int = 0,
) {
    /** Puntos que se dibujan: capa activa, tipo de negocio activo y dentro del radio. */
    val visiblePoints: List<MapPoint>
        get() = points.filter { point ->
            point.layer in layers &&
                (point.businessType == null || point.businessType in businessTypes) &&
                Geo.distanceKm(center, point.position) <= radiusKm
        }
}

@HiltViewModel
class MapViewModel @Inject constructor(
    private val configRepository: AppConfigRepository,
    private val locationProvider: LocationProvider,
    private val preferences: MapPreferences,
    private val pointsRepository: MapPointsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(MapUiState())
    val state: StateFlow<MapUiState> = _state.asStateFlow()

    private val config = CompletableDeferred<MapConfig>()
    private var locateJob: Job? = null
    private var pointsJob: Job? = null

    init {
        viewModelScope.launch {
            val loaded = configRepository.mapConfig()
            val radius = loaded.clampRadius(preferences.searchRadiusKm() ?: loaded.searchDefaultKm)
            _state.update { current ->
                current.copy(
                    config = loaded,
                    center = loaded.zoneCenter, // locate() espera a la config, así que nunca la pisa
                    radiusKm = radius,
                    cameraVersion = current.cameraVersion + 1,
                )
            }
            config.complete(loaded)
            loadPoints()
        }
    }

    fun hasLocationPermission(): Boolean = locationProvider.hasPermission()

    fun onLocationPermissionResult(granted: Boolean) {
        if (granted) {
            locate()
        } else {
            _state.update { it.copy(locationStatus = LocationStatus.NO_PERMISSION) }
        }
    }

    /** Busca la ubicación y centra el mapa: en el usuario si está en la zona, si no en la plaza. */
    fun locate() {
        if (!locationProvider.hasPermission()) {
            _state.update { it.copy(locationStatus = LocationStatus.NO_PERMISSION) }
            return
        }
        locateJob?.cancel()
        locateJob = viewModelScope.launch {
            _state.update { it.copy(locationStatus = LocationStatus.LOCATING) }
            val config = config.await()
            val location = locationProvider.currentLocation()
            _state.update { current ->
                val (status, center) = when {
                    location == null -> LocationStatus.UNAVAILABLE to config.zoneCenter
                    config.isInZone(location) -> LocationStatus.FOUND to location
                    else -> LocationStatus.OUTSIDE_ZONE to config.zoneCenter
                }
                current.copy(
                    locationStatus = status,
                    userLocation = location,
                    center = center,
                    cameraVersion = current.cameraVersion + 1,
                )
            }
            loadPoints()
        }
    }

    /** Mientras se arrastra el control. */
    fun onRadiusChange(km: Int) {
        _state.update { it.copy(radiusKm = it.config.clampRadius(km)) }
    }

    /** Al soltar el control: se guarda, se re-encuadra y se recargan los puntos. */
    fun onRadiusChangeFinished() {
        preferences.setSearchRadiusKm(_state.value.radiusKm)
        _state.update { it.copy(cameraVersion = it.cameraVersion + 1) }
        loadPoints()
    }

    /** Al volver a la pantalla: recarga los puntos (p. ej. una publicación recién creada). */
    fun refreshPoints() {
        if (config.isCompleted) loadPoints()
    }

    fun toggleLayer(layer: MapLayer) {
        _state.update { it.copy(layers = it.layers.toggle(layer), selected = null) }
    }

    fun toggleBusinessType(type: BusinessType) {
        _state.update { it.copy(businessTypes = it.businessTypes.toggle(type), selected = null) }
    }

    fun select(point: MapPoint?) {
        _state.update { it.copy(selected = point) }
    }

    private fun loadPoints() {
        pointsJob?.cancel()
        pointsJob = viewModelScope.launch {
            val current = _state.value
            try {
                val points = pointsRepository.pointsNear(current.center, current.radiusKm)
                _state.update { it.copy(points = points) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Sin red: se conservan los puntos que ya había.
            }
        }
    }

    private fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item
}
