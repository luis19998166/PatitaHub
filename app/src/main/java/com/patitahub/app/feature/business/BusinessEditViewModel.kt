package com.patitahub.app.feature.business

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.business.BusinessRepository
import com.patitahub.app.core.config.AppConfigRepository
import com.patitahub.app.core.config.MapConfig
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.core.location.LocationProvider
import com.patitahub.app.core.model.Business
import com.patitahub.app.core.model.BusinessDraft
import com.patitahub.app.core.model.BusinessStatus
import com.patitahub.app.core.model.BusinessType
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val BUSINESS_NAME_MIN = 2
const val BUSINESS_NAME_MAX = 80

enum class LocationNotice { NO_PERMISSION, UNAVAILABLE }

data class BusinessEditUiState(
    val isLoading: Boolean = true,
    val loadError: DataError? = null,
    /** Negocio existente (null = se está creando). */
    val existing: Business? = null,
    val config: MapConfig = MapConfig.DEFAULT,
    val name: String = "",
    val type: BusinessType = BusinessType.VET,
    /** Punto elegido: el centro del mapa. */
    val center: LatLng = MapConfig.DEFAULT.zoneCenter,
    /** Sube cada vez que el mapa tiene que moverse a [center] (el resto del tiempo manda el usuario). */
    val recenterVersion: Int = 0,
    val showErrors: Boolean = false,
    val isSaving: Boolean = false,
    val saveError: DataError? = null,
    val isLocating: Boolean = false,
    val locationNotice: LocationNotice? = null,
    val saved: Boolean = false,
) {
    val trimmedName: String get() = name.trim()
    val nameValid: Boolean get() = trimmedName.length in BUSINESS_NAME_MIN..BUSINESS_NAME_MAX
    val inZone: Boolean get() = config.isInZone(center)
    val nameError: Boolean get() = showErrors && !nameValid
    val zoneError: Boolean get() = showErrors && !inZone

    /** Verificado o rechazado: tocar nombre, tipo o lugar lo manda de nuevo a revisión. */
    val showReviewWarning: Boolean
        get() = existing?.status.let { it == BusinessStatus.VERIFIED || it == BusinessStatus.REJECTED }
}

@HiltViewModel
class BusinessEditViewModel @Inject constructor(
    private val repository: BusinessRepository,
    private val configRepository: AppConfigRepository,
    private val locationProvider: LocationProvider,
) : ViewModel() {

    private val _state = MutableStateFlow(BusinessEditUiState())
    val state: StateFlow<BusinessEditUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            val config = configRepository.mapConfig()
            when (val result = repository.myBusiness()) {
                is DataResult.Failure -> _state.update { it.copy(isLoading = false, loadError = result.error) }
                is DataResult.Success -> {
                    val business = result.value
                    _state.update {
                        it.copy(
                            isLoading = false,
                            existing = business,
                            config = config,
                            name = business?.name.orEmpty(),
                            type = business?.type ?: BusinessType.VET,
                            center = business?.location ?: config.zoneCenter,
                            recenterVersion = it.recenterVersion + 1,
                        )
                    }
                    if (business == null) centerOnUserIfInZone(config)
                }
            }
        }
    }

    /** Negocio nuevo: arranca en la ubicación del usuario si hay permiso y está dentro de la zona. */
    private suspend fun centerOnUserIfInZone(config: MapConfig) {
        if (!locationProvider.hasPermission()) return
        val location = locationProvider.currentLocation() ?: return
        // Si el usuario ya movió el mapa o escribió algo mientras buscábamos, no le pisamos la elección.
        if (config.isInZone(location) && _state.value.center == config.zoneCenter) {
            _state.update { it.copy(center = location, recenterVersion = it.recenterVersion + 1) }
        }
    }

    fun onNameChange(value: String) =
        _state.update { it.copy(name = value.take(BUSINESS_NAME_MAX + 20), saveError = null) }

    fun onTypeChange(type: BusinessType) = _state.update { it.copy(type = type, saveError = null) }

    /** El usuario movió el mapa. */
    fun onCenterChange(center: LatLng) = _state.update { it.copy(center = center, saveError = null) }

    fun hasLocationPermission() = locationProvider.hasPermission()

    fun onLocationPermissionResult(granted: Boolean) {
        if (granted) useMyLocation() else _state.update { it.copy(locationNotice = LocationNotice.NO_PERMISSION) }
    }

    fun useMyLocation() {
        if (_state.value.isLocating) return
        if (!locationProvider.hasPermission()) {
            _state.update { it.copy(locationNotice = LocationNotice.NO_PERMISSION) }
            return
        }
        _state.update { it.copy(isLocating = true, locationNotice = null) }
        viewModelScope.launch {
            val location = locationProvider.currentLocation()
            _state.update {
                if (location == null) {
                    it.copy(isLocating = false, locationNotice = LocationNotice.UNAVAILABLE)
                } else {
                    it.copy(isLocating = false, center = location, recenterVersion = it.recenterVersion + 1)
                }
            }
        }
    }

    fun save() {
        val current = _state.value
        if (current.isSaving || current.isLoading || current.loadError != null) return
        if (!current.nameValid || !current.inZone) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        val draft = BusinessDraft(current.trimmedName, current.type, current.center)
        _state.update { it.copy(showErrors = true, isSaving = true, saveError = null) }
        viewModelScope.launch {
            val existing = current.existing
            val result = if (existing == null) repository.create(draft) else repository.update(existing.id, draft)
            _state.update {
                when (result) {
                    is DataResult.Success -> it.copy(isSaving = false, saved = true, existing = result.value)
                    is DataResult.Failure -> it.copy(isSaving = false, saveError = result.error)
                }
            }
        }
    }
}
