package com.patitahub.app.feature.lostpets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.config.AppConfigRepository
import com.patitahub.app.core.config.MapConfig
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.core.location.LocationProvider
import com.patitahub.app.core.model.OwnPost
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.core.model.PostPin
import com.patitahub.app.core.model.PostStatus
import com.patitahub.app.core.posts.PostsRepository
import com.patitahub.app.feature.business.PhotoUploader
import com.patitahub.app.feature.map.MapPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Clock
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LostTab { LOST, ADOPTION, MINE }

/** Estado de una lista: [isLoading] solo es true mientras no hay nada cargado (al volver se recarga sin parpadeo). */
data class PostListState<T>(
    val isLoading: Boolean = true,
    val loaded: Boolean = false,
    val items: List<T> = emptyList(),
    val error: DataError? = null,
)

/** Publicación propia con su estado ya calculado (vencida sale de `expires_at`). */
data class MyPostItem(val post: OwnPost, val status: PostStatus)

data class LostPetsUiState(
    val lost: PostListState<PostPin> = PostListState(),
    val adoption: PostListState<PostPin> = PostListState(),
    val mine: PostListState<MyPostItem> = PostListState(),
    val radiusKm: Int = MapConfig.DEFAULT.searchDefaultKm,
    /** true = no hay ubicación utilizable y se muestra cerca del centro de la zona. */
    val usingZoneCenter: Boolean = false,
)

private val KM_FORMAT = DecimalFormat("0.0", DecimalFormatSymbols(Locale.US).apply { decimalSeparator = ',' })

/** `1,2` (coma decimal) para "a 1,2 km". */
fun formatKm(km: Double): String = KM_FORMAT.format(km)

@HiltViewModel
class LostPetsViewModel @Inject constructor(
    private val repository: PostsRepository,
    private val configRepository: AppConfigRepository,
    private val locationProvider: LocationProvider,
    private val preferences: MapPreferences,
    private val photos: PhotoUploader,
    private val clock: Clock,
) : ViewModel() {

    private val _state = MutableStateFlow(LostPetsUiState())
    val state: StateFlow<LostPetsUiState> = _state.asStateFlow()

    private val jobs = mutableMapOf<LostTab, Job>()

    fun mediaUrl(key: String): String = photos.urlFor(key)

    /** Carga (o recarga) una pestaña; la pantalla lo llama en cada ON_RESUME y al cambiar de pestaña. */
    fun refresh(tab: LostTab) {
        jobs[tab]?.cancel()
        update(tab) { it.copy(isLoading = !it.loaded, error = null) }
        jobs[tab] = viewModelScope.launch {
            when (tab) {
                LostTab.LOST -> loadNearby(PostKind.LOST)
                LostTab.ADOPTION -> loadNearby(PostKind.ADOPTION)
                LostTab.MINE -> loadMine()
            }
        }
    }

    private suspend fun loadNearby(kind: PostKind) {
        val config = configRepository.mapConfig()
        val radius = config.clampRadius(preferences.searchRadiusKm() ?: config.searchDefaultKm)
        val (center, zoneCenter) = resolveCenter(config)
        _state.update { it.copy(radiusKm = radius, usingZoneCenter = zoneCenter) }
        val result = repository.nearby(center, radius, kind)
        val tab = if (kind == PostKind.LOST) LostTab.LOST else LostTab.ADOPTION
        update(tab) {
            when (result) {
                is DataResult.Success -> PostListState(isLoading = false, loaded = true, items = result.value)
                is DataResult.Failure -> it.copy(isLoading = false, error = result.error)
            }
        }
    }

    private suspend fun loadMine() {
        val result = repository.myPosts()
        val now = clock.instant()
        _state.update {
            it.copy(
                mine = when (result) {
                    is DataResult.Success -> PostListState(
                        isLoading = false,
                        loaded = true,
                        items = result.value.map { post -> MyPostItem(post, post.status(now)) },
                    )
                    is DataResult.Failure -> it.mine.copy(isLoading = false, error = result.error)
                },
            )
        }
    }

    /** Ubicación del usuario si hay permiso y cae en la zona; si no, el centro de la zona. */
    private suspend fun resolveCenter(config: MapConfig): Pair<LatLng, Boolean> {
        if (locationProvider.hasPermission()) {
            val location = locationProvider.currentLocation()
            if (location != null && config.isInZone(location)) return location to false
        }
        return config.zoneCenter to true
    }

    @Suppress("UNCHECKED_CAST")
    private fun update(tab: LostTab, transform: (PostListState<Any>) -> PostListState<Any>) {
        _state.update {
            when (tab) {
                LostTab.LOST -> it.copy(lost = transform(it.lost as PostListState<Any>) as PostListState<PostPin>)
                LostTab.ADOPTION -> it.copy(adoption = transform(it.adoption as PostListState<Any>) as PostListState<PostPin>)
                LostTab.MINE -> it.copy(mine = transform(it.mine as PostListState<Any>) as PostListState<MyPostItem>)
            }
        }
    }
}
