package com.patitahub.app.testing

import com.patitahub.app.core.auth.AuthRepository
import com.patitahub.app.core.auth.AuthResult
import com.patitahub.app.core.auth.AuthState
import com.patitahub.app.core.auth.SignUpRequest
import com.patitahub.app.core.model.Profile
import com.patitahub.app.core.validation.PhoneNumber
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

class FakeAuthRepository(initial: AuthState = AuthState.SignedOut) : AuthRepository {
    override val authState = MutableStateFlow(initial)

    /** Resultado que devuelven signUp / signIn. Si [gate] no es null, esperan a que se complete. */
    var result: AuthResult = AuthResult.Success
    var gate: CompletableDeferred<Unit>? = null

    val signUpRequests = mutableListOf<SignUpRequest>()
    val signInRequests = mutableListOf<Pair<PhoneNumber, String>>()
    var signOutCalls = 0

    override suspend fun signUp(request: SignUpRequest): AuthResult {
        signUpRequests += request
        gate?.await()
        return result
    }

    override suspend fun signIn(phone: PhoneNumber, pin: String): AuthResult {
        signInRequests += phone to pin
        gate?.await()
        return result
    }

    override suspend fun signOut() {
        signOutCalls++
        authState.value = AuthState.SignedOut
    }

    override suspend fun retryProfile() = Unit

    override suspend fun updateProfilePhoto(key: String?): AuthResult {
        gate?.await()
        val current = authState.value
        if (result == AuthResult.Success && current is AuthState.SignedIn) {
            authState.value = AuthState.SignedIn(current.profile.copy(photoKey = key))
        }
        return result
    }
}

fun testProfile(accountType: String = "usuario") = Profile(
    id = "00000000-0000-0000-0000-00000000000a",
    accountTypeDb = accountType,
    firstName = "Ana",
    lastName = "Pérez",
    phone = "+59171234567",
)
