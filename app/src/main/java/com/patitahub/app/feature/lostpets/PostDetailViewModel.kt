package com.patitahub.app.feature.lostpets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.PostDetail
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.core.model.PostStatus
import com.patitahub.app.core.model.Sighting
import com.patitahub.app.core.posts.PostsRepository
import com.patitahub.app.feature.business.PhotoUploader
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PostDetailUiState(
    /** Solo true mientras no hay nada que mostrar (al volver a la pantalla se recarga sin parpadeo). */
    val isLoading: Boolean = true,
    val loaded: Boolean = false,
    val error: DataError? = null,
    /** Cargó bien pero la publicación no existe o no se puede ver. */
    val unavailable: Boolean = false,
    val post: PostDetail? = null,
    /** Estado efectivo: una activa con `expires_at` pasado cuenta como vencida. */
    val status: PostStatus = PostStatus.ACTIVE,
    /** Dueño: todos los avistamientos. Otros: solo los propios ("Tus avisos"). */
    val sightings: List<Sighting> = emptyList(),
    val isResolving: Boolean = false,
    /** Eventos de un solo uso para el Snackbar. */
    val resolvedKind: PostKind? = null,
    val resolveError: DataError? = null,
) {
    val canResolve: Boolean
        get() = post?.isMine == true && (status == PostStatus.ACTIVE || status == PostStatus.EXPIRED)
    val canContact: Boolean get() = post?.isMine == false && status == PostStatus.ACTIVE
    val canReportSighting: Boolean
        get() = post?.kind == PostKind.LOST && post.isMine.not() && status == PostStatus.ACTIVE
}

@HiltViewModel
class PostDetailViewModel @Inject constructor(
    private val repository: PostsRepository,
    private val photos: PhotoUploader,
    private val clock: Clock,
) : ViewModel() {

    private val _state = MutableStateFlow(PostDetailUiState())
    val state: StateFlow<PostDetailUiState> = _state.asStateFlow()

    private var postId: String? = null
    private var job: Job? = null

    val zone get() = clock.zone

    fun mediaUrl(key: String): String = photos.urlFor(key)

    /** Fija la publicación y carga. Seguro de llamar varias veces (la pantalla lo hace en cada ON_RESUME). */
    fun start(id: String) {
        postId = id
        refresh()
    }

    fun refresh() {
        val id = postId ?: return
        job?.cancel()
        _state.update { it.copy(isLoading = !it.loaded, error = null) }
        job = viewModelScope.launch { load(id) }
    }

    private suspend fun load(id: String) {
        val post = when (val result = repository.detail(id)) {
            is DataResult.Failure -> return fail(result.error)
            is DataResult.Success -> result.value
        }
        if (post == null) {
            _state.update {
                it.copy(isLoading = false, loaded = true, unavailable = true, post = null, sightings = emptyList())
            }
            return
        }
        val sightings = if (post.kind == PostKind.LOST) {
            when (val result = repository.sightings(id)) {
                is DataResult.Failure -> return fail(result.error)
                is DataResult.Success -> if (post.isMine) result.value else result.value.filter { it.isMine }
            }
        } else {
            emptyList()
        }
        val expires = post.expiresAt
        val status = if (post.status == PostStatus.ACTIVE && expires != null && !expires.isAfter(clock.instant())) {
            PostStatus.EXPIRED
        } else {
            post.status
        }
        _state.update {
            it.copy(
                isLoading = false, loaded = true, error = null, unavailable = false,
                post = post, status = status, sightings = sightings,
            )
        }
    }

    /** Con contenido ya mostrado, un fallo al refrescar no lo tapa. */
    private fun fail(error: DataError) {
        _state.update { it.copy(isLoading = false, error = if (it.loaded) null else error) }
    }

    /** Marca encontrada / adoptada. Un segundo toque mientras corre se ignora. */
    fun resolve() {
        val current = _state.value
        val post = current.post ?: return
        if (current.isResolving || !current.canResolve) return
        _state.update { it.copy(isResolving = true, resolveError = null) }
        viewModelScope.launch {
            when (val result = repository.resolve(post.id)) {
                is DataResult.Success -> {
                    load(post.id)
                    _state.update { it.copy(isResolving = false, resolvedKind = post.kind) }
                }
                is DataResult.Failure -> {
                    // Si estaba cerrada, recargamos para mostrar el estado real.
                    if (result.error == DataError.POST_CLOSED) load(post.id)
                    _state.update { it.copy(isResolving = false, resolveError = result.error) }
                }
            }
        }
    }

    fun consumeResolved() = _state.update { it.copy(resolvedKind = null) }
    fun consumeResolveError() = _state.update { it.copy(resolveError = null) }
}
