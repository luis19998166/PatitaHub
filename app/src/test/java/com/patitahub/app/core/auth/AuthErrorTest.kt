package com.patitahub.app.core.auth

import io.github.jan.supabase.auth.exception.AuthErrorCode
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test

class AuthErrorTest {

    @Test
    fun `codigos de Supabase a errores de la app`() {
        assertEquals(AuthError.PHONE_TAKEN, AuthErrorCode.UserAlreadyExists.toAuthError())
        assertEquals(AuthError.PHONE_TAKEN, AuthErrorCode.EmailExists.toAuthError())
        assertEquals(AuthError.INVALID_CREDENTIALS, AuthErrorCode.InvalidCredentials.toAuthError())
        assertEquals(AuthError.WEAK_PIN, AuthErrorCode.WeakPassword.toAuthError())
        assertEquals(AuthError.RATE_LIMITED, AuthErrorCode.OverRequestRateLimit.toAuthError())
        assertEquals(AuthError.EMAIL_CONFIRMATION_REQUIRED, AuthErrorCode.EmailNotConfirmed.toAuthError())
        assertEquals(AuthError.SIGNUP_DISABLED, AuthErrorCode.SignupDisabled.toAuthError())
        assertEquals(AuthError.UNKNOWN, AuthErrorCode.UnexpectedFailure.toAuthError())
        assertEquals(AuthError.UNKNOWN, (null as AuthErrorCode?).toAuthError())
    }

    @Test
    fun `sin red es NETWORK y lo demas UNKNOWN`() {
        assertEquals(AuthError.NETWORK, IOException("timeout").toAuthError())
        assertEquals(AuthError.UNKNOWN, IllegalStateException("x").toAuthError())
    }
}
