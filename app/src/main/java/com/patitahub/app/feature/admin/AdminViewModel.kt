package com.patitahub.app.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.model.ReportTarget
import com.patitahub.app.core.reports.ReportsRepository
import com.patitahub.app.core.business.AdminBusinessRepository
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.AdminBusiness
import com.patitahub.app.core.model.BusinessStatus
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.Instant
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Resultado de una acción del admin, para el Snackbar. */
sealed interface AdminMessage {
    enum class Done { VERIFIED, REJECTED, PRO_SET, PRO_REMOVED, SHOWN }

    data class Success(val what: Done) : AdminMessage
    data class Failure(val error: DataError) : AdminMessage
}

data class AdminUiState(
    /** null = todos. */
    val filter: BusinessStatus? = null,
    val query: String = "",
    /** Todos los negocios; la lista visible sale de filtrar y ordenar estos. */
    val all: List<AdminBusiness> = emptyList(),
    val isLoading: Boolean = true,
    /** Error al cargar la lista (se muestra con "Reintentar"). */
    val loadError: DataError? = null,
    /** Hay una acción en curso: se bloquean los botones para evitar doble toque. */
    val isActing: Boolean = false,
    val message: AdminMessage? = null,
) {
    /** Pendientes primero (son los que hay que revisar), después verificados y rechazados; por nombre. */
    val businesses: List<AdminBusiness>
        get() = all
            .filter { filter == null || it.status == filter }
            .filter { matchesQuery(it, query) }
            .sortedWith(compareBy({ STATUS_ORDER.indexOf(it.status) }, { !it.hidden }, { it.name.lowercase() }))

    fun count(status: BusinessStatus?): Int = if (status == null) all.size else all.count { it.status == status }
}

private val STATUS_ORDER = listOf(BusinessStatus.PENDING, BusinessStatus.VERIFIED, BusinessStatus.REJECTED)

/** Busca por nombre del negocio, del dueño o por celular (ignora mayúsculas y acentos). */
fun matchesQuery(business: AdminBusiness, query: String): Boolean {
    val q = query.trim().normalizedForSearch()
    if (q.isEmpty()) return true
    val owner = business.owner
    val digits = q.filter(Char::isDigit)
    return business.name.normalizedForSearch().contains(q) ||
        owner?.fullName?.normalizedForSearch()?.contains(q) == true ||
        (digits.length >= 3 && owner?.phone?.contains(digits) == true)
}

fun String.normalizedForSearch(): String =
    java.text.Normalizer.normalize(lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

/** Meses que se pueden dar de Pro desde el panel. */
val PRO_MONTH_OPTIONS = listOf(1, 3, 6, 12)

const val REJECT_REASON_MIN = 3
const val REJECT_REASON_MAX = 200

fun isValidRejectReason(reason: String): Boolean = reason.trim().length in REJECT_REASON_MIN..REJECT_REASON_MAX

/**
 * Nuevo vencimiento del Pro: [months] meses desde hoy o, si ya hay Pro vigente, desde su vencimiento.
 * Los meses se suman en la zona horaria del reloj (la del teléfono).
 */
fun computeProUntil(clock: Clock, current: Instant?, months: Int): Instant {
    val now = clock.instant()
    val base = if (current != null && current.isAfter(now)) current else now
    return ZonedDateTime.ofInstant(base, clock.zone).plusMonths(months.toLong()).toInstant()
}

@HiltViewModel
class AdminViewModel @Inject constructor(
    private val repository: AdminBusinessRepository,
    private val reports: ReportsRepository,
    private val clock: Clock,
) : ViewModel() {

    private val _state = MutableStateFlow(AdminUiState())
    val state: StateFlow<AdminUiState> = _state.asStateFlow()

    init {
        reload()
    }

    fun selectFilter(status: BusinessStatus?) = _state.update { it.copy(filter = status) }

    fun onQueryChange(text: String) = _state.update { it.copy(query = text.take(60)) }

    fun reload() {
        _state.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch { fetch() }
    }

    private suspend fun fetch() {
        when (val result = repository.list()) {
            is DataResult.Success ->
                _state.update { it.copy(all = result.value, isLoading = false, loadError = null) }
            is DataResult.Failure ->
                _state.update { it.copy(isLoading = false, loadError = result.error) }
        }
    }

    fun verify(id: String) = act(AdminMessage.Done.VERIFIED) { repository.verify(id) }

    /** Con motivo inválido no llama al repositorio. Devuelve si lo aceptó. */
    fun reject(id: String, reason: String): Boolean {
        if (!isValidRejectReason(reason)) return false
        act(AdminMessage.Done.REJECTED) { repository.reject(id, reason.trim()) }
        return true
    }

    fun grantPro(business: AdminBusiness, months: Int) {
        val until = computeProUntil(clock, business.proUntil, months)
        act(AdminMessage.Done.PRO_SET) { repository.setPro(business.id, until) }
    }

    fun removePro(id: String) = act(AdminMessage.Done.PRO_REMOVED) { repository.setPro(id, null) }

    /** Vuelve a mostrar un negocio oculto por moderación (también cierra reportes pendientes, D-029). */
    fun show(id: String) = act(AdminMessage.Done.SHOWN) { reports.resolve(ReportTarget.BUSINESS, id, hide = false) }

    fun messageShown() {
        _state.update { it.copy(message = null) }
    }

    private fun act(done: AdminMessage.Done, call: suspend () -> DataResult<Unit>) {
        if (_state.value.isActing) return
        _state.update { it.copy(isActing = true) }
        viewModelScope.launch {
            val message = when (val result = call()) {
                is DataResult.Success -> AdminMessage.Success(done)
                is DataResult.Failure -> AdminMessage.Failure(result.error)
            }
            if (message is AdminMessage.Success) fetch()
            _state.update { it.copy(isActing = false, message = message) }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object ClockModule {
    @Provides
    fun provideClock(): Clock = Clock.systemDefaultZone()
}
