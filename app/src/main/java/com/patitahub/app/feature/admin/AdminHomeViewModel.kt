package com.patitahub.app.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.admin.AdminDashboard
import com.patitahub.app.core.admin.AdminDashboardRepository
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminHomeState(
    val data: AdminDashboard? = null,
    val isLoading: Boolean = true,
    val loadError: DataError? = null,
)

/** Portada del panel (D-036). También alimenta los avisos de la barra inferior. */
@HiltViewModel
class AdminHomeViewModel @Inject constructor(
    private val repository: AdminDashboardRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AdminHomeState())
    val state: StateFlow<AdminHomeState> = _state.asStateFlow()

    private var job: Job? = null

    /** Si falla, conserva los datos que ya había (los avisos de la barra siguen). */
    fun refresh() {
        job?.cancel()
        _state.update { it.copy(isLoading = true, loadError = null) }
        job = viewModelScope.launch {
            when (val result = repository.load()) {
                is DataResult.Success -> _state.value = AdminHomeState(data = result.value, isLoading = false)
                is DataResult.Failure -> _state.update { it.copy(isLoading = false, loadError = result.error) }
            }
        }
    }
}
