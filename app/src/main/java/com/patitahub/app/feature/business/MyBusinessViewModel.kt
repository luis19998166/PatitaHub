package com.patitahub.app.feature.business

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.business.BusinessRepository
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.Business
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MyBusinessUiState(
    /** Solo true mientras no hay nada que mostrar (al volver a la pantalla se recarga sin parpadeo). */
    val isLoading: Boolean = true,
    val loaded: Boolean = false,
    val business: Business? = null,
    val error: DataError? = null,
)

@HiltViewModel
class MyBusinessViewModel @Inject constructor(
    private val repository: BusinessRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(MyBusinessUiState())
    val state: StateFlow<MyBusinessUiState> = _state.asStateFlow()

    private var job: Job? = null

    /** Carga (o recarga) el negocio; la pantalla lo llama en cada ON_RESUME. */
    fun refresh() {
        job?.cancel()
        _state.update { it.copy(isLoading = !it.loaded, error = null) }
        job = viewModelScope.launch {
            when (val result = repository.myBusiness()) {
                is DataResult.Success ->
                    _state.value = MyBusinessUiState(isLoading = false, loaded = true, business = result.value)
                is DataResult.Failure ->
                    _state.update { it.copy(isLoading = false, error = result.error) }
            }
        }
    }
}
