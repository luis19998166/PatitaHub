package com.patitahub.app.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.ReportedItem
import com.patitahub.app.core.reports.ReportsRepository
import com.patitahub.app.feature.business.PhotoUploader
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Acción a la espera de confirmación. */
data class PendingResolution(val item: ReportedItem, val hide: Boolean)

sealed interface AdminReportsMessage {
    data class Resolved(val hidden: Boolean) : AdminReportsMessage
    data class Failure(val error: DataError) : AdminReportsMessage
}

data class AdminReportsState(
    val isLoading: Boolean = true,
    val loadError: DataError? = null,
    val items: List<ReportedItem> = emptyList(),
    val pending: PendingResolution? = null,
    val isActing: Boolean = false,
    val message: AdminReportsMessage? = null,
)

/** Bandeja de moderación (spec 5.7): restaurar u ocultar lo reportado (D-029). */
@HiltViewModel
class AdminReportsViewModel @Inject constructor(
    private val repository: ReportsRepository,
    private val photos: PhotoUploader,
) : ViewModel() {

    fun mediaUrl(key: String): String = photos.urlFor(key)

    private val _state = MutableStateFlow(AdminReportsState())
    val state: StateFlow<AdminReportsState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _state.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            when (val result = repository.pending()) {
                is DataResult.Success -> _state.update { it.copy(isLoading = false, items = result.value) }
                is DataResult.Failure -> _state.update { it.copy(isLoading = false, loadError = result.error) }
            }
        }
    }

    fun ask(item: ReportedItem, hide: Boolean) = _state.update { it.copy(pending = PendingResolution(item, hide)) }

    fun cancel() {
        if (!_state.value.isActing) _state.update { it.copy(pending = null) }
    }

    fun confirm() {
        val pending = _state.value.pending ?: return
        if (_state.value.isActing) return
        _state.update { it.copy(isActing = true) }
        viewModelScope.launch {
            when (val result = repository.resolve(pending.item.target, pending.item.targetId, pending.hide)) {
                is DataResult.Success -> {
                    _state.update {
                        it.copy(
                            isActing = false,
                            pending = null,
                            items = it.items.filterNot { item ->
                                item.target == pending.item.target && item.targetId == pending.item.targetId
                            },
                            message = AdminReportsMessage.Resolved(pending.hide),
                        )
                    }
                }
                is DataResult.Failure -> _state.update {
                    it.copy(isActing = false, pending = null, message = AdminReportsMessage.Failure(result.error))
                }
            }
        }
    }

    fun messageShown() = _state.update { it.copy(message = null) }
}
