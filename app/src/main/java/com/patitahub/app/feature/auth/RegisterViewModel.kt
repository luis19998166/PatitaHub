package com.patitahub.app.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.auth.AuthError
import com.patitahub.app.core.auth.AuthRepository
import com.patitahub.app.core.auth.AuthResult
import com.patitahub.app.core.auth.SignUpRequest
import com.patitahub.app.core.model.AccountType
import com.patitahub.app.core.validation.PersonName
import com.patitahub.app.core.validation.PhoneNumber
import com.patitahub.app.core.validation.Pin
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val PHONE_DIGITS = 8

data class RegisterForm(
    val accountType: AccountType = AccountType.USUARIO,
    val firstName: String = "",
    val lastName: String = "",
    val phoneDigits: String = "",
    val pin: String = "",
    val pinConfirm: String = "",
)

data class RegisterErrors(
    val firstName: Boolean = false,
    val lastName: Boolean = false,
    val phone: Boolean = false,
    val pin: Pin.Problem? = null,
    val pinMismatch: Boolean = false,
) {
    val hasAny: Boolean get() = firstName || lastName || phone || pin != null || pinMismatch
}

fun RegisterForm.validate() = RegisterErrors(
    firstName = PersonName.parse(firstName) == null,
    lastName = PersonName.parse(lastName) == null,
    phone = PhoneNumber.parse(phoneDigits) == null,
    pin = Pin.checkNew(pin),
    pinMismatch = Pin.checkNew(pin) == null && pin != pinConfirm,
)

data class RegisterUiState(
    val form: RegisterForm = RegisterForm(),
    /** Los errores de campo se muestran recién después del primer intento de enviar. */
    val showErrors: Boolean = false,
    val isSubmitting: Boolean = false,
    val serverError: AuthError? = null,
) {
    val errors: RegisterErrors get() = if (showErrors) form.validate() else RegisterErrors()
}

@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(RegisterUiState())
    val state: StateFlow<RegisterUiState> = _state.asStateFlow()

    private var accountTypeInitialized = false

    /** Tipo elegido en la bienvenida; solo se aplica una vez (no pisa el cambio del usuario). */
    fun setInitialAccountType(type: AccountType) {
        if (accountTypeInitialized) return
        accountTypeInitialized = true
        if (type != AccountType.ADMIN) updateForm { copy(accountType = type) }
    }

    fun onAccountTypeChange(type: AccountType) {
        if (type != AccountType.ADMIN) updateForm { copy(accountType = type) }
    }

    fun onFirstNameChange(value: String) = updateForm { copy(firstName = value.take(PersonName.MAX_LENGTH + 10)) }
    fun onLastNameChange(value: String) = updateForm { copy(lastName = value.take(PersonName.MAX_LENGTH + 10)) }
    fun onPhoneChange(value: String) = updateForm { copy(phoneDigits = value.digitsOnly(PHONE_DIGITS)) }
    fun onPinChange(value: String) = updateForm { copy(pin = value.digitsOnly(Pin.LENGTH)) }
    fun onPinConfirmChange(value: String) = updateForm { copy(pinConfirm = value.digitsOnly(Pin.LENGTH)) }

    fun submit() {
        val current = _state.value
        if (current.isSubmitting) return
        val form = current.form
        if (form.validate().hasAny) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        val request = SignUpRequest(
            firstName = PersonName.parse(form.firstName)!!,
            lastName = PersonName.parse(form.lastName)!!,
            phone = PhoneNumber.parse(form.phoneDigits)!!,
            pin = form.pin,
            accountType = form.accountType,
        )
        _state.update { it.copy(showErrors = true, isSubmitting = true, serverError = null) }
        viewModelScope.launch {
            val result = authRepository.signUp(request)
            // Si salió bien, la navegación a Home la hace PatitaHubApp al cambiar la sesión.
            _state.update {
                it.copy(isSubmitting = false, serverError = (result as? AuthResult.Failure)?.error)
            }
        }
    }

    private fun updateForm(change: RegisterForm.() -> RegisterForm) {
        _state.update { it.copy(form = it.form.change(), serverError = null) }
    }
}

internal fun String.digitsOnly(max: Int): String = filter { it in '0'..'9' }.take(max)
