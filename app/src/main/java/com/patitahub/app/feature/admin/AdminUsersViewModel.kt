package com.patitahub.app.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.credits.AdminCreditsRepository
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.AccountType
import com.patitahub.app.core.model.AdminUser
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val CREDITS_ADJUST_MIN = 1
const val CREDITS_ADJUST_MAX = 100

/** Recarga mínima al sumar (D-037; la BD la valida igual). Quitar, para corregir, no tiene mínimo. */
const val CREDITS_TOPUP_MIN = 10
const val CREDITS_NOTE_MAX = 200
private const val SEARCH_DEBOUNCE_MS = 300L

sealed interface AdminUsersMessage {
    data class Updated(val name: String, val balance: Int) : AdminUsersMessage
    data class Failure(val error: DataError) : AdminUsersMessage
}

/** Diálogo de créditos abierto para [user]; [confirmAdd] != null = esperando confirmación. */
data class CreditsDialog(
    val user: AdminUser,
    val amount: String = "",
    val amountInvalid: Boolean = false,
    /** Quiso sumar menos de [CREDITS_TOPUP_MIN]. */
    val belowMinTopup: Boolean = false,
    val note: String = "",
    val confirmAdd: Boolean? = null,
)

data class AdminUsersState(
    val query: String = "",
    /** null = todas las cuentas. */
    val typeFilter: AccountType? = null,
    val users: List<AdminUser> = emptyList(),
    val isLoading: Boolean = true,
    val loadError: DataError? = null,
    val dialog: CreditsDialog? = null,
    val isActing: Boolean = false,
    val message: AdminUsersMessage? = null,
) {
    val visibleUsers: List<AdminUser> get() = users.filter { typeFilter == null || it.accountType == typeFilter }
    fun count(type: AccountType?): Int = if (type == null) users.size else users.count { it.accountType == type }
}

/** Pestaña Usuarios del panel (spec 5.7, D-033): todas las cuentas, buscador y créditos. */
@HiltViewModel
class AdminUsersViewModel @Inject constructor(
    private val repository: AdminCreditsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AdminUsersState())
    val state: StateFlow<AdminUsersState> = _state.asStateFlow()

    private var searchJob: Job? = null

    init {
        search()
    }

    /** Busca mientras se escribe, con una pausa corta para no consultar en cada letra. */
    fun onQueryChange(text: String) {
        if (text == _state.value.query) return
        _state.update { it.copy(query = text.take(60)) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            load()
        }
    }

    fun search() {
        searchJob?.cancel()
        searchJob = viewModelScope.launch { load() }
    }

    private suspend fun load() {
        _state.update { it.copy(isLoading = true, loadError = null) }
        when (val result = repository.listUsers(_state.value.query)) {
            is DataResult.Success -> _state.update { it.copy(isLoading = false, users = result.value) }
            is DataResult.Failure -> _state.update { it.copy(isLoading = false, loadError = result.error) }
        }
    }

    fun selectType(type: AccountType?) = _state.update { it.copy(typeFilter = type) }

    // ------------------------------------------------------------ créditos

    fun openCredits(user: AdminUser) = _state.update { it.copy(dialog = CreditsDialog(user)) }

    fun closeCredits() {
        if (!_state.value.isActing) _state.update { it.copy(dialog = null) }
    }

    fun onAmountChange(text: String) = updateDialog { it.copy(amount = text.filter(Char::isDigit).take(3), amountInvalid = false, belowMinTopup = false) }

    fun onNoteChange(text: String) {
        if (text.length <= CREDITS_NOTE_MAX) updateDialog { it.copy(note = text) }
    }

    /** Valida la cantidad y pide confirmación; con cantidad inválida no llama al repositorio. */
    fun requestAdjust(add: Boolean) {
        val dialog = _state.value.dialog ?: return
        val amount = dialog.amount.toIntOrNull()
        if (amount == null || amount !in CREDITS_ADJUST_MIN..CREDITS_ADJUST_MAX) {
            updateDialog { it.copy(amountInvalid = true) }
            return
        }
        if (add && amount < CREDITS_TOPUP_MIN) {
            updateDialog { it.copy(amountInvalid = true, belowMinTopup = true) }
            return
        }
        updateDialog { it.copy(confirmAdd = add) }
    }

    fun cancelConfirm() = updateDialog { it.copy(confirmAdd = null) }

    fun confirmAdjust() {
        val s = _state.value
        val dialog = s.dialog ?: return
        val add = dialog.confirmAdd ?: return
        if (s.isActing) return
        val amount = dialog.amount.toIntOrNull() ?: return
        _state.update { it.copy(isActing = true) }
        viewModelScope.launch {
            val signed = if (add) amount else -amount
            when (val result = repository.adjust(dialog.user.id, signed, dialog.note.trim().ifEmpty { null })) {
                is DataResult.Success -> _state.update { st ->
                    st.copy(
                        isActing = false,
                        dialog = null,
                        users = st.users.map { if (it.id == dialog.user.id) it.copy(credits = result.value) else it },
                        message = AdminUsersMessage.Updated(dialog.user.fullName, result.value),
                    )
                }
                is DataResult.Failure -> _state.update {
                    it.copy(isActing = false, dialog = it.dialog?.copy(confirmAdd = null), message = AdminUsersMessage.Failure(result.error))
                }
            }
        }
    }

    fun messageShown() = _state.update { it.copy(message = null) }

    private fun updateDialog(change: (CreditsDialog) -> CreditsDialog) =
        _state.update { st -> st.dialog?.let { st.copy(dialog = change(it)) } ?: st }
}
