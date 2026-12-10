package com.patitahub.app.feature.lostpets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.config.AppConfigRepository
import com.patitahub.app.core.config.MapConfig
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.core.location.LocationProvider
import com.patitahub.app.core.media.MediaError
import com.patitahub.app.core.media.MediaKind
import com.patitahub.app.core.media.MediaResult
import com.patitahub.app.core.model.PostDetail
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.core.model.PostStatus
import com.patitahub.app.core.model.SightingDraft
import com.patitahub.app.core.posts.PostsRepository
import com.patitahub.app.feature.business.LocationNotice
import com.patitahub.app.feature.business.PhotoUploader
import com.patitahub.app.feature.business.blankToNull
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val SIGHTING_COMMENT_MAX = 300

/** Une el día elegido en el DatePicker (medianoche UTC en ms) con la hora elegida, en la zona del teléfono. */
fun combineDateTime(dateUtcMillis: Long, hour: Int, minute: Int, zone: ZoneId): Instant =
    Instant.ofEpochMilli(dateUtcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        .atTime(hour, minute).atZone(zone).toInstant()

data class SightingCreateUiState(
    val isLoading: Boolean = true,
    val loadError: DataError? = null,
    val post: PostDetail? = null,
    /** Estado efectivo (activa con fecha vencida = vencida). */
    val status: PostStatus = PostStatus.ACTIVE,
    val config: MapConfig = MapConfig.DEFAULT,
    val center: LatLng = MapConfig.DEFAULT.zoneCenter,
    val recenterVersion: Int = 0,
    val photoKey: String? = null,
    val isUploading: Boolean = false,
    val photoError: MediaError? = null,
    val seenAt: Instant = Instant.EPOCH,
    val comment: String = "",
    val showErrors: Boolean = false,
    val dateError: Boolean = false,
    val isSending: Boolean = false,
    val sendError: DataError? = null,
    val isLocating: Boolean = false,
    val locationNotice: LocationNotice? = null,
    val done: Boolean = false,
) {
    /** Solo se avistan perdidas vigentes. */
    val canSight: Boolean get() = post != null && post.kind == PostKind.LOST && status == PostStatus.ACTIVE
    val inZone: Boolean get() = config.isInZone(center)
    val photoMissing: Boolean get() = showErrors && photoKey == null
    val zoneError: Boolean get() = showErrors && !inZone
    val canSend: Boolean get() = !isSending && !isUploading
}

@HiltViewModel
class SightingCreateViewModel @Inject constructor(
    private val repository: PostsRepository,
    private val photos: PhotoUploader,
    private val configRepository: AppConfigRepository,
    private val locationProvider: LocationProvider,
    private val clock: Clock,
) : ViewModel() {

    private val _state = MutableStateFlow(SightingCreateUiState(seenAt = clock.instant()))
    val state: StateFlow<SightingCreateUiState> = _state.asStateFlow()

    private var postId: String? = null

    val zone: ZoneId get() = clock.zone

    fun mediaUrl(key: String): String = photos.urlFor(key)

    fun start(id: String) {
        if (postId == id) return
        postId = id
        load()
    }

    fun load() {
        val id = postId ?: return
        _state.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            val config = configRepository.mapConfig()
            when (val result = repository.detail(id)) {
                is DataResult.Failure -> _state.update { it.copy(isLoading = false, loadError = result.error) }
                is DataResult.Success -> {
                    val post = result.value
                    val expires = post?.expiresAt
                    val status = when {
                        post == null -> PostStatus.HIDDEN
                        post.status == PostStatus.ACTIVE && expires != null && !expires.isAfter(clock.instant()) ->
                            PostStatus.EXPIRED
                        else -> post.status
                    }
                    _state.update {
                        it.copy(
                            isLoading = false,
                            post = post,
                            status = status,
                            config = config,
                            center = post?.location?.takeIf { p -> config.isInZone(p) } ?: config.zoneCenter,
                            recenterVersion = it.recenterVersion + 1,
                        )
                    }
                }
            }
        }
    }

    fun onPhotoPicked(uri: String) {
        val current = _state.value
        if (current.isUploading || current.isSending || !current.canSight) return
        _state.update { it.copy(isUploading = true, photoError = null) }
        viewModelScope.launch {
            when (val result = photos.upload(MediaKind.SIGHTING, uri)) {
                is MediaResult.Success ->
                    _state.update { it.copy(isUploading = false, photoKey = result.value, sendError = null) }
                is MediaResult.Failure ->
                    _state.update { it.copy(isUploading = false, photoError = result.error) }
            }
        }
    }

    fun removePhoto() = _state.update { it.copy(photoKey = null) }

    fun onCommentChange(value: String) = _state.update { it.copy(comment = value.take(SIGHTING_COMMENT_MAX), sendError = null) }

    fun onSeenAtChange(value: Instant) = _state.update { it.copy(seenAt = value, dateError = false, sendError = null) }

    fun onCenterChange(center: LatLng) = _state.update { it.copy(center = center, sendError = null) }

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

    fun send() {
        val current = _state.value
        val post = current.post ?: return
        if (!current.canSight || !current.canSend || current.isLoading || current.done) return
        val future = current.seenAt.isAfter(clock.instant())
        if (current.photoKey == null || future || !current.inZone) {
            _state.update { it.copy(showErrors = true, dateError = future) }
            return
        }
        val draft = SightingDraft(
            postId = post.id,
            photoKey = current.photoKey,
            location = current.center,
            seenAt = current.seenAt,
            comment = current.comment.blankToNull(),
        )
        _state.update { it.copy(showErrors = true, isSending = true, sendError = null, dateError = false) }
        viewModelScope.launch {
            when (val result = repository.createSighting(draft)) {
                is DataResult.Success -> _state.update { it.copy(isSending = false, done = true) }
                is DataResult.Failure -> _state.update { it.copy(isSending = false, sendError = result.error) }
            }
        }
    }
}
