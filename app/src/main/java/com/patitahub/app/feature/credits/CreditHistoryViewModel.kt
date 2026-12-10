package com.patitahub.app.feature.credits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.credits.CreditsRepository
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.CreditTransaction
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CreditHistoryState(
    val balance: Int? = null,
    val transactions: List<CreditTransaction> = emptyList(),
    val isLoading: Boolean = true,
    val error: DataError? = null,
)

private val DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

/** `10/12/2026 10:30` en la zona indicada (por defecto la del teléfono). */
fun formatDateTime(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
    DATE_TIME_FORMAT.format(instant.atZone(zone))

/** `+5` / `−2` (con el signo menos tipográfico); el cero va sin signo. */
fun formatSignedAmount(amount: Int): String = when {
    amount > 0 -> "+$amount"
    amount < 0 -> "−${-amount}"
    else -> "0"
}

/**
 * Historial de la cuenta. El saldo se pide aparte con balance() (no se deduce del último movimiento)
 * porque una cuenta puede tener saldo inicial sin ningún movimiento y el historial está limitado a N filas.
 */
@HiltViewModel
class CreditHistoryViewModel @Inject constructor(
    private val repository: CreditsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(CreditHistoryState())
    val state: StateFlow<CreditHistoryState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val balance = repository.balance()
            val history = repository.history()
            when {
                balance is DataResult.Failure -> fail(balance.error)
                history is DataResult.Failure -> fail(history.error)
                balance is DataResult.Success && history is DataResult.Success ->
                    _state.value = CreditHistoryState(
                        balance = balance.value,
                        transactions = history.value,
                        isLoading = false,
                    )
            }
        }
    }

    private fun fail(error: DataError) {
        _state.update { it.copy(isLoading = false, error = error) }
    }
}
