package com.patitahub.app.core.auth

import com.patitahub.app.core.di.ApplicationScope
import com.patitahub.app.core.model.Profile
import com.patitahub.app.core.validation.PhoneNumber
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Auth con Supabase (D-004): email técnico derivado del celular + PIN como contraseña.
 * supabase-kt guarda y renueva la sesión en el teléfono; aquí se traduce a [AuthState].
 */
@Singleton
class SupabaseAuthRepository @Inject constructor(
    private val client: SupabaseClient,
    @ApplicationScope scope: CoroutineScope,
) : AuthRepository {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val profileMutex = Mutex()

    init {
        scope.launch {
            client.auth.sessionStatus.collect { status ->
                when (status) {
                    is SessionStatus.Initializing -> _authState.value = AuthState.Loading
                    is SessionStatus.NotAuthenticated -> _authState.value = AuthState.SignedOut
                    is SessionStatus.Authenticated ->
                        status.session.user?.id?.let { loadProfile(it) }
                    is SessionStatus.RefreshFailure -> {
                        // Sin internet al renovar el token: si ya había perfil se sigue usando.
                        if (_authState.value !is AuthState.SignedIn) {
                            _authState.value = AuthState.ProfileError(AuthError.NETWORK)
                        }
                    }
                }
            }
        }
    }

    override suspend fun signUp(request: SignUpRequest): AuthResult = authCall {
        client.auth.signUpWith(Email) {
            email = request.phone.authEmail
            password = request.pin
            // La BD crea el perfil con esto (trigger handle_new_user, migración 0001).
            data = buildJsonObject {
                put("first_name", request.firstName)
                put("last_name", request.lastName)
                put("phone", request.phone.e164)
                put("account_type", request.accountType.dbValue)
            }
        }
        // Sin sesión tras el registro = "Confirm email" está activado en Supabase.
        val userId = client.auth.currentUserOrNull()?.id
            ?: return@authCall AuthResult.Failure(AuthError.EMAIL_CONFIRMATION_REQUIRED)
        loadProfile(userId).toResult()
    }

    override suspend fun signIn(phone: PhoneNumber, pin: String): AuthResult = authCall {
        client.auth.signInWith(Email) {
            email = phone.authEmail
            password = pin
        }
        val userId = client.auth.currentUserOrNull()?.id
            ?: return@authCall AuthResult.Failure(AuthError.UNKNOWN)
        loadProfile(userId).toResult()
    }

    override suspend fun signOut() {
        try {
            client.auth.signOut()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            client.auth.clearSession()
        }
        _authState.value = AuthState.SignedOut
    }

    override suspend fun retryProfile() {
        val userId = client.auth.currentUserOrNull()?.id
        if (userId == null) {
            _authState.value = AuthState.SignedOut
            return
        }
        _authState.value = AuthState.Loading
        loadProfile(userId, force = true)
    }

    override suspend fun updateProfilePhoto(key: String?): AuthResult = authCall {
        profileMutex.withLock {
            val profile = (_authState.value as? AuthState.SignedIn)?.profile
                ?: return@authCall AuthResult.Failure(AuthError.UNKNOWN)
            client.from("profiles").update({ set("photo_key", key) }) { filter { eq("id", profile.id) } }
            _authState.value = AuthState.SignedIn(profile.copy(photoKey = key))
        }
        AuthResult.Success
    }

    /** Lee el perfil y actualiza el estado. No repite la lectura si ya está cargado. */
    private suspend fun loadProfile(userId: String, force: Boolean = false): AuthState =
        profileMutex.withLock {
            val current = _authState.value
            if (!force && current is AuthState.SignedIn && current.profile.id == userId) {
                return@withLock current
            }
            val newState = try {
                val profile = client.from("profiles")
                    .select(Columns.list(*Profile.COLUMNS.toTypedArray())) { filter { eq("id", userId) } }
                    .decodeSingle<Profile>()
                AuthState.SignedIn(profile)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AuthState.ProfileError(e.toAuthError())
            }
            _authState.value = newState
            newState
        }

    private fun AuthState.toResult(): AuthResult = when (this) {
        is AuthState.SignedIn -> AuthResult.Success
        is AuthState.ProfileError -> AuthResult.Failure(error)
        else -> AuthResult.Failure(AuthError.UNKNOWN)
    }

    private inline fun authCall(block: () -> AuthResult): AuthResult = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AuthResult.Failure(e.toAuthError())
    }
}
