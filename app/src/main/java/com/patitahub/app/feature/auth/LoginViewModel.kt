package com.patitahub.app.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.auth.AuthError
import com.patitahub.app.core.auth.AuthRepository
import com.patitahub.app.core.auth.AuthResult
import com.patitahub.app.core.validation.PhoneNumber
import com.patitahub.app.core.validation.Pin
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val phoneDigits: String = "",
    val pin: String = "",
    val showErrors: Boolean = false,
    val isSubmitting: Boolean = false,
    val serverError: AuthError? = null,
) {
    val phoneError: Boolean get() = showErrors && PhoneNumber.parse(phoneDigits) == null
    val pinError: Boolean get() = showErrors && !Pin.isWellFormed(pin)
}

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun onPhoneChange(value: String) =
        _state.update { it.copy(phoneDigits = value.digitsOnly(PHONE_DIGITS), serverError = null) }

    fun onPinChange(value: String) =
        _state.update { it.copy(pin = value.digitsOnly(Pin.LENGTH), serverError = null) }

    fun submit() {
        val current = _state.value
        if (current.isSubmitting) return
        val phone = PhoneNumber.parse(current.phoneDigits)
        if (phone == null || !Pin.isWellFormed(current.pin)) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        _state.update { it.copy(showErrors = true, isSubmitting = true, serverError = null) }
        viewModelScope.launch {
            val result = authRepository.signIn(phone, current.pin)
            _state.update {
                it.copy(
                    isSubmitting = false,
                    serverError = (result as? AuthResult.Failure)?.error,
                    // Tras un PIN incorrecto se borra el PIN para reintentar.
                    pin = if (result is AuthResult.Failure) "" else it.pin,
                )
            }
        }
    }
}
