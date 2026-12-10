package com.patitahub.app.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.credits.AdminCreditsRepository
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.AdminUser
import com.patitahub.app.core.validation.PhoneNumber
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val CREDITS_ADJUST_MIN = 1
const val CREDITS_ADJUST_MAX = 100
const val CREDITS_NOTE_MAX = 200

/** Mensaje para el Snackbar. */
sealed interface AdminCreditsMessage {
    data class Updated(val balance: Int) : AdminCreditsMessage
    data class Failure(val error: DataError) : AdminCreditsMessage
}

/** Ajuste a la espera de confirmación en el diálogo. */
data class PendingAdjust(val add: Boolean, val amount: Int)

data class AdminCreditsState(
    val phone: String = "",
    val phoneInvalid: Boolean = false,
    val isSearching: Boolean = false,
    val user: AdminUser? = null,
    /** La última búsqueda fue válida pero no hay cuenta con ese celular. */
    val notFound: Boolean = false,
    val amount: String = "",
    val amountInvalid: Boolean = false,
    val note: String = "",
    val pending: PendingAdjust? = null,
    val isActing: Boolean = false,
    val message: AdminCreditsMessage? = null,
)

@HiltViewModel
class AdminCreditsViewModel @Inject constructor(
    private val repository: AdminCreditsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AdminCreditsState())
    val state: StateFlow<AdminCreditsState> = _state.asStateFlow()

    private var searchJob: Job? = null

    fun onPhoneChange(text: String) {
        if (text == _state.value.phone) return
        // El usuario mostrado ya no corresponde al número escrito: se descarta (y la búsqueda en curso).
        searchJob?.cancel()
        _state.update {
            it.copy(
                phone = text, phoneInvalid = false, isSearching = false, user = null, notFound = false,
                amount = "", amountInvalid = false, note = "", pending = null,
            )
        }
    }

    fun onAmountChange(text: String) {
        val digits = text.filter(Char::isDigit).take(3)
        _state.update { it.copy(amount = digits, amountInvalid = false) }
    }

    fun onNoteChange(text: String) {
        if (text.length <= CREDITS_NOTE_MAX) _state.update { it.copy(note = text) }
    }

    fun search() {
        val s = _state.value
        if (s.isSearching || s.isActing) return
        val phone = PhoneNumber.parse(s.phone)
        if (phone == null) {
            _state.update { it.copy(phoneInvalid = true, user = null, notFound = false) }
            return
        }
        _state.update { it.copy(phoneInvalid = false, isSearching = true, user = null, notFound = false) }
        searchJob = viewModelScope.launch {
            when (val result = repository.findUser(phone.e164)) {
                is DataResult.Success ->
                    _state.update { it.copy(isSearching = false, user = result.value, notFound = result.value == null) }
                is DataResult.Failure ->
                    _state.update { it.copy(isSearching = false, message = AdminCreditsMessage.Failure(result.error)) }
            }
        }
    }

    /** Valida la cantidad y, si está bien, pide confirmación. Con cantidad inválida no llama al repo. */
    fun requestAdjust(add: Boolean) {
        val s = _state.value
        if (s.isActing || s.user == null) return
        val amount = s.amount.toIntOrNull()
        if (amount == null || amount !in CREDITS_ADJUST_MIN..CREDITS_ADJUST_MAX) {
            _state.update { it.copy(amountInvalid = true) }
            return
        }
        _state.update { it.copy(pending = PendingAdjust(add, amount), amountInvalid = false) }
    }

    fun cancelAdjust() {
        _state.update { it.copy(pending = null) }
    }

    fun confirmAdjust() {
        val s = _state.value
        val pending = s.pending ?: return
        val user = s.user ?: return
        if (s.isActing) return
        _state.update { it.copy(isActing = true, pending = null) }
        val signed = if (pending.add) pending.amount else -pending.amount
        viewModelScope.launch {
            when (val result = repository.adjust(user.id, signed, s.note.trim().ifEmpty { null })) {
                is DataResult.Success -> _state.update {
                    it.copy(
                        isActing = false,
                        // Solo si sigue mostrándose el mismo usuario.
                        user = it.user?.takeIf { u -> u.id == user.id }?.copy(credits = result.value),
                        amount = "", note = "",
                        message = AdminCreditsMessage.Updated(result.value),
                    )
                }
                is DataResult.Failure ->
                    _state.update { it.copy(isActing = false, message = AdminCreditsMessage.Failure(result.error)) }
            }
        }
    }

    fun messageShown() {
        _state.update { it.copy(message = null) }
    }
}
