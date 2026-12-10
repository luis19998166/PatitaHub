package com.patitahub.app.feature.lostpets

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.config.AppConfigRepository
import com.patitahub.app.core.config.MapConfig
import com.patitahub.app.core.credits.CreditsRepository
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.data.getOrNull
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.core.location.LocationProvider
import com.patitahub.app.core.media.MediaError
import com.patitahub.app.core.media.MediaKind
import com.patitahub.app.core.media.MediaResult
import com.patitahub.app.core.model.PostDraft
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.core.model.Species
import com.patitahub.app.core.posts.PostsRepository
import com.patitahub.app.feature.business.LocationNotice
import com.patitahub.app.feature.business.PhotoUploader
import com.patitahub.app.feature.business.blankToNull
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val POST_NAME_MAX = 40
const val POST_REASON_MIN = 3
const val POST_REASON_MAX = 300
const val POST_AGE_MAX = 30
const val POST_DESCRIPTION_MAX = 500

data class PostCreateUiState(
    val kind: PostKind = PostKind.LOST,
    val zone: ZoneId = ZoneId.systemDefault(),
    val isLoading: Boolean = true,
    val config: MapConfig = MapConfig.DEFAULT,
    val photoKey: String? = null,
    val isUploading: Boolean = false,
    val photoError: MediaError? = null,
    val species: Species? = null,
    val name: String = "",
    val reason: String = "",
    val approxAge: String = "",
    val description: String = "",
    val lostAt: Instant = Instant.now(),
    val center: LatLng = MapConfig.DEFAULT.zoneCenter,
    val recenterVersion: Int = 0,
    val isLocating: Boolean = false,
    val locationNotice: LocationNotice? = null,
    /** Costo y saldo; null si no se pudieron cargar (la BD decide igual al publicar). */
    val cost: Int? = null,
    val balance: Int? = null,
    val costError: DataError? = null,
    val showErrors: Boolean = false,
    val isPublishing: Boolean = false,
    val publishError: DataError? = null,
    val publishedId: String? = null,
    /** Solo para validar "no puede ser futura". */
    val now: Instant = Instant.now(),
) {
    val isLost: Boolean get() = kind == PostKind.LOST
    val trimmedName: String get() = name.trim()
    val trimmedReason: String get() = reason.trim()
    val inZone: Boolean get() = config.isInZone(center)

    val photoMissing: Boolean get() = photoKey == null
    val speciesMissing: Boolean get() = species == null
    val nameValid: Boolean
        get() = if (isLost) trimmedName.length in 1..POST_NAME_MAX else trimmedName.length <= POST_NAME_MAX
    val reasonValid: Boolean get() = isLost || trimmedReason.length in POST_REASON_MIN..POST_REASON_MAX
    val ageValid: Boolean get() = isLost || approxAge.trim().length <= POST_AGE_MAX
    val descriptionValid: Boolean get() = description.trim().length <= POST_DESCRIPTION_MAX
    val lostAtInFuture: Boolean get() = isLost && lostAt.isAfter(now)

    val isValid: Boolean
        get() = !photoMissing && !speciesMissing && nameValid && reasonValid && ageValid &&
            descriptionValid && !lostAtInFuture && inZone

    /** Se sabe que el saldo no alcanza (si no se pudo cargar, se deja intentar). */
    val insufficientCredits: Boolean get() = cost != null && balance != null && balance < cost
    val canPublish: Boolean get() = !isLoading && !isUploading && !isPublishing && !insufficientCredits
}

@HiltViewModel
class PostCreateViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: PostsRepository,
    private val credits: CreditsRepository,
    private val configRepository: AppConfigRepository,
    private val locationProvider: LocationProvider,
    private val photos: PhotoUploader,
    private val clock: Clock,
) : ViewModel() {

    private val kind = PostKind.fromDb(savedStateHandle.get<String>("kind") ?: PostKind.LOST.db)

    private val _state = MutableStateFlow(
        PostCreateUiState(kind = kind, zone = clock.zone, lostAt = clock.instant(), now = clock.instant()),
    )
    val state: StateFlow<PostCreateUiState> = _state.asStateFlow()

    init {
        loadCostAndBalance()
        loadConfig()
    }

    fun mediaUrl(key: String): String = photos.urlFor(key)

    private fun loadConfig() {
        viewModelScope.launch {
            val config = configRepository.mapConfig()
            _state.update {
                it.copy(isLoading = false, config = config, center = config.zoneCenter, recenterVersion = it.recenterVersion + 1)
            }
            if (locationProvider.hasPermission()) {
                val location = locationProvider.currentLocation() ?: return@launch
                // Si el usuario ya movió el mapa mientras buscábamos, no le pisamos la elección.
                if (config.isInZone(location) && _state.value.center == config.zoneCenter) {
                    _state.update { it.copy(center = location, recenterVersion = it.recenterVersion + 1) }
                }
            }
        }
    }

    private fun loadCostAndBalance() {
        viewModelScope.launch {
            val cost = repository.cost(kind)
            val balance = credits.balance()
            _state.update {
                it.copy(
                    cost = cost.getOrNull(),
                    balance = balance.getOrNull(),
                    costError = (cost as? DataResult.Failure)?.error ?: (balance as? DataResult.Failure)?.error,
                )
            }
        }
    }

    // --- Campos ---

    fun onSpeciesChange(species: Species) = edit { copy(species = species) }
    fun onNameChange(value: String) = edit { copy(name = value.take(POST_NAME_MAX)) }
    fun onReasonChange(value: String) = edit { copy(reason = value.take(POST_REASON_MAX)) }
    fun onApproxAgeChange(value: String) = edit { copy(approxAge = value.take(POST_AGE_MAX)) }
    fun onDescriptionChange(value: String) = edit { copy(description = value.take(POST_DESCRIPTION_MAX)) }
    fun onCenterChange(center: LatLng) = edit { copy(center = center) }

    fun onLostDateChange(date: LocalDate) = edit {
        val time = lostAt.atZone(zone).toLocalTime()
        copy(lostAt = date.atTime(time).atZone(zone).toInstant())
    }

    fun onLostTimeChange(hour: Int, minute: Int) = edit {
        val date = lostAt.atZone(zone).toLocalDate()
        copy(lostAt = date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant())
    }

    private inline fun edit(transform: PostCreateUiState.() -> PostCreateUiState) =
        _state.update { it.transform().copy(publishError = null, now = clock.instant()) }

    // --- Foto ---

    fun removePhoto() = edit { copy(photoKey = null) }

    fun onPhotoPicked(uri: String) {
        val current = _state.value
        if (current.isUploading || current.isPublishing) return
        _state.update { it.copy(isUploading = true, photoError = null) }
        viewModelScope.launch {
            val mediaKind = if (kind == PostKind.LOST) MediaKind.LOST else MediaKind.ADOPTION
            when (val result = photos.upload(mediaKind, uri)) {
                is MediaResult.Success ->
                    _state.update { it.copy(isUploading = false, photoKey = result.value, publishError = null) }
                is MediaResult.Failure -> _state.update { it.copy(isUploading = false, photoError = result.error) }
            }
        }
    }

    // --- Ubicación ---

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

    // --- Publicar ---

    fun publish() {
        val current = _state.value
        if (current.isPublishing || current.isUploading || current.isLoading) return
        // "now" se refresca para que una fecha que se volvió futura se detecte.
        val validated = current.copy(now = clock.instant(), showErrors = true)
        if (!validated.isValid) {
            _state.value = validated
            return
        }
        val draft = PostDraft(
            kind = kind,
            species = validated.species!!,
            photoKey = validated.photoKey!!,
            location = validated.center,
            petName = validated.name.blankToNull(),
            description = validated.description.blankToNull(),
            lostAt = if (kind == PostKind.LOST) validated.lostAt else null,
            reason = if (kind == PostKind.ADOPTION) validated.reason.blankToNull() else null,
            approxAge = if (kind == PostKind.ADOPTION) validated.approxAge.blankToNull() else null,
        )
        _state.value = validated.copy(isPublishing = true, publishError = null)
        viewModelScope.launch {
            val result = repository.create(draft)
            _state.update {
                when (result) {
                    is DataResult.Success -> it.copy(isPublishing = false, publishedId = result.value)
                    is DataResult.Failure -> it.copy(isPublishing = false, publishError = result.error)
                }
            }
        }
    }
}
