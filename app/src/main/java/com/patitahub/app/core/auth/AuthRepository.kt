package com.patitahub.app.core.auth

import com.patitahub.app.core.model.AccountType
import com.patitahub.app.core.model.Profile
import com.patitahub.app.core.validation.PhoneNumber
import kotlinx.coroutines.flow.StateFlow

/** Estado de la sesión. La navegación raíz reacciona a esto (ver PatitaHubApp). */
sealed interface AuthState {
    /** Leyendo la sesión guardada o el perfil. */
    data object Loading : AuthState
    data object SignedOut : AuthState
    data class SignedIn(val profile: Profile) : AuthState
    /** Hay sesión pero no se pudo leer el perfil (p. ej. sin internet). */
    data class ProfileError(val error: AuthError) : AuthState
}

sealed interface AuthResult {
    data object Success : AuthResult
    data class Failure(val error: AuthError) : AuthResult
}

/** Datos ya validados para crear la cuenta. */
data class SignUpRequest(
    val firstName: String,
    val lastName: String,
    val phone: PhoneNumber,
    val pin: String,
    val accountType: AccountType,
) {
    init {
        require(accountType != AccountType.ADMIN) { "admin no se elige al registrarse" }
    }
}

interface AuthRepository {
    val authState: StateFlow<AuthState>

    /** Crea la cuenta (y su perfil, en la BD) e inicia sesión. */
    suspend fun signUp(request: SignUpRequest): AuthResult

    suspend fun signIn(phone: PhoneNumber, pin: String): AuthResult

    /** Cierra la sesión; si no hay internet, igual la borra del teléfono. */
    suspend fun signOut()

    /** Vuelve a leer el perfil tras un [AuthState.ProfileError]. */
    suspend fun retryProfile()

    /** Guarda la clave de la foto de perfil (null = sin foto) y actualiza [authState]. */
    suspend fun updateProfilePhoto(key: String?): AuthResult
}
