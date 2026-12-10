package com.patitahub.app.feature.auth

import com.patitahub.app.core.auth.AuthError
import com.patitahub.app.core.auth.AuthResult
import com.patitahub.app.testing.FakeAuthRepository
import com.patitahub.app.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LoginViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repo = FakeAuthRepository()
    private val viewModel = LoginViewModel(repo)

    @Test
    fun `datos invalidos no llaman al repositorio`() {
        viewModel.onPhoneChange("5123")
        viewModel.onPinChange("12")
        viewModel.submit()
        assertTrue(viewModel.state.value.phoneError)
        assertTrue(viewModel.state.value.pinError)
        assertTrue(repo.signInRequests.isEmpty())
    }

    @Test
    fun `login valido envia celular normalizado`() {
        viewModel.onPhoneChange("71234567")
        viewModel.onPinChange("123456") // en el login no se juzga si el PIN es simple
        viewModel.submit()
        val (phone, pin) = repo.signInRequests.single()
        assertEquals("+59171234567", phone.e164)
        assertEquals("123456", pin)
        assertNull(viewModel.state.value.serverError)
        assertFalse(viewModel.state.value.isSubmitting)
    }

    @Test
    fun `credenciales incorrectas muestran error y borran el PIN`() {
        repo.result = AuthResult.Failure(AuthError.INVALID_CREDENTIALS)
        viewModel.onPhoneChange("71234567")
        viewModel.onPinChange("482915")
        viewModel.submit()
        assertEquals(AuthError.INVALID_CREDENTIALS, viewModel.state.value.serverError)
        assertEquals("", viewModel.state.value.pin)
        assertEquals("71234567", viewModel.state.value.phoneDigits)
    }
}
