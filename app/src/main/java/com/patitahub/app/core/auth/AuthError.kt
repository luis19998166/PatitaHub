package com.patitahub.app.core.auth

import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.exceptions.HttpRequestException
import java.io.IOException

/** Errores de autenticación que la app sabe explicar al usuario. */
enum class AuthError {
    PHONE_TAKEN,
    INVALID_CREDENTIALS,
    WEAK_PIN,
    RATE_LIMITED,
    NETWORK,
    /** "Confirm email" está activado en Supabase (debe estar apagado, ver 01_GUIA_SETUP.md). */
    EMAIL_CONFIRMATION_REQUIRED,
    SIGNUP_DISABLED,
    UNKNOWN,
}

fun Throwable.toAuthError(): AuthError = when (this) {
    is AuthRestException -> errorCode.toAuthError()
    is HttpRequestException, is IOException -> AuthError.NETWORK
    else -> AuthError.UNKNOWN
}

fun AuthErrorCode?.toAuthError(): AuthError = when (this) {
    AuthErrorCode.UserAlreadyExists, AuthErrorCode.EmailExists -> AuthError.PHONE_TAKEN
    AuthErrorCode.InvalidCredentials -> AuthError.INVALID_CREDENTIALS
    AuthErrorCode.WeakPassword -> AuthError.WEAK_PIN
    AuthErrorCode.OverRequestRateLimit -> AuthError.RATE_LIMITED
    AuthErrorCode.EmailNotConfirmed -> AuthError.EMAIL_CONFIRMATION_REQUIRED
    AuthErrorCode.SignupDisabled, AuthErrorCode.EmailProviderDisabled -> AuthError.SIGNUP_DISABLED
    else -> AuthError.UNKNOWN
}
