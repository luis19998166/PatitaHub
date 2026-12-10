package com.patitahub.app.feature.credits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.credits.CreditsRepository
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CreditsBalanceState(
    val balance: Int? = null,
    val isLoading: Boolean = false,
    val error: DataError? = null,
)

/** Saldo para la tarjeta de la pestaña Cuenta. Se refresca en cada ON_RESUME. */
@HiltViewModel
class CreditsBalanceViewModel @Inject constructor(
    private val repository: CreditsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(CreditsBalanceState())
    val state: StateFlow<CreditsBalanceState> = _state.asStateFlow()

    fun refresh() {
        if (_state.value.isLoading) return
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            when (val result = repository.balance()) {
                is DataResult.Success -> _state.update { CreditsBalanceState(balance = result.value) }
                // Si ya había un saldo, se conserva y se muestra el error igual.
                is DataResult.Failure -> _state.update { it.copy(isLoading = false, error = result.error) }
            }
        }
    }
}
