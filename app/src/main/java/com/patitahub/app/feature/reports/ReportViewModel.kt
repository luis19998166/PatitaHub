package com.patitahub.app.feature.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.ReportReason
import com.patitahub.app.core.model.ReportTarget
import com.patitahub.app.core.reports.ReportsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val REPORT_DETAIL_MAX = 300

/** Motivos que tienen sentido para cada tipo de contenido ("ya se resolvió" no aplica a un negocio). */
fun ReportTarget.reasons(): List<ReportReason> = when (this) {
    ReportTarget.BUSINESS -> ReportReason.entries - ReportReason.ALREADY_RESOLVED
    else -> ReportReason.entries
}

/** Cómo terminó el envío. */
enum class ReportOutcome { SENT, ALREADY_REPORTED }

data class ReportUiState(
    val isOpen: Boolean = false,
    val target: ReportTarget = ReportTarget.POST,
    val targetId: String = "",
    val reason: ReportReason? = null,
    val detail: String = "",
    val isSending: Boolean = false,
    val showErrors: Boolean = false,
    val error: DataError? = null,
    val outcome: ReportOutcome? = null,
) {
    val reasonMissing: Boolean get() = reason == null
    val detailTooLong: Boolean get() = detail.trim().length > REPORT_DETAIL_MAX
    val isValid: Boolean get() = !reasonMissing && !detailTooLong
}

/** Un diálogo de reporte por contenido (spec 5.6). El ocultado con 3 reportes lo decide la BD. */
@HiltViewModel
class ReportViewModel @Inject constructor(
    private val repository: ReportsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ReportUiState())
    val state: StateFlow<ReportUiState> = _state.asStateFlow()

    fun open(target: ReportTarget, targetId: String) {
        _state.value = ReportUiState(isOpen = true, target = target, targetId = targetId)
    }

    fun dismiss() {
        if (_state.value.isSending) return
        _state.update { it.copy(isOpen = false) }
    }

    fun selectReason(reason: ReportReason) = _state.update { it.copy(reason = reason, error = null) }

    fun onDetailChange(text: String) = _state.update { it.copy(detail = text, error = null) }

    fun send() {
        val current = _state.value
        if (current.isSending || current.outcome != null) return
        if (!current.isValid) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        _state.update { it.copy(isSending = true, error = null) }
        viewModelScope.launch {
            when (val result = repository.report(current.target, current.targetId, current.reason!!, current.detail)) {
                is DataResult.Success -> _state.update {
                    it.copy(
                        isSending = false,
                        outcome = if (result.value) ReportOutcome.SENT else ReportOutcome.ALREADY_REPORTED,
                    )
                }
                is DataResult.Failure -> _state.update { it.copy(isSending = false, error = result.error) }
            }
        }
    }
}
