package com.patitahub.app.feature.auth

import com.patitahub.app.core.auth.AuthError
import com.patitahub.app.core.auth.AuthResult
import com.patitahub.app.core.model.AccountType
import com.patitahub.app.core.validation.Pin
import com.patitahub.app.testing.FakeAuthRepository
import com.patitahub.app.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RegisterViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repo = FakeAuthRepository()
    private val viewModel = RegisterViewModel(repo)

    private fun fillValidForm() = with(viewModel) {
        onFirstNameChange("  Ana ")
        onLastNameChange("Pérez")
        onPhoneChange("7123 4567")
        onPinChange("482915")
        onPinConfirmChange("482915")
    }

    @Test
    fun `no muestra errores antes de enviar`() {
        assertFalse(viewModel.state.value.errors.hasAny)
    }

    @Test
    fun `formulario vacio no llama al repositorio y muestra errores`() {
        viewModel.submit()
        val errors = viewModel.state.value.errors
        assertTrue(errors.firstName && errors.lastName && errors.phone)
        assertEquals(Pin.Problem.WRONG_LENGTH, errors.pin)
        assertTrue(repo.signUpRequests.isEmpty())
    }

    @Test
    fun `PIN que no coincide`() {
        fillValidForm()
        viewModel.onPinConfirmChange("482916")
        viewModel.submit()
        assertTrue(viewModel.state.value.errors.pinMismatch)
        assertTrue(repo.signUpRequests.isEmpty())
    }

    @Test
    fun `PIN trivial`() {
        fillValidForm()
        viewModel.onPinChange("123456")
        viewModel.onPinConfirmChange("123456")
        viewModel.submit()
        assertEquals(Pin.Problem.TOO_SIMPLE, viewModel.state.value.errors.pin)
        assertTrue(repo.signUpRequests.isEmpty())
    }

    @Test
    fun `los campos numericos solo aceptan digitos y el largo maximo`() {
        viewModel.onPhoneChange("+591 7123-45678")
        viewModel.onPinChange("12a34567")
        assertEquals("59171234", viewModel.state.value.form.phoneDigits)
        assertEquals("123456", viewModel.state.value.form.pin)
    }

    @Test
    fun `formulario valido envia datos normalizados`() {
        viewModel.setInitialAccountType(AccountType.NEGOCIO)
        fillValidForm()
        viewModel.submit()

        val request = repo.signUpRequests.single()
        assertEquals("Ana", request.firstName)
        assertEquals("+59171234567", request.phone.e164)
        assertEquals("482915", request.pin)
        assertEquals(AccountType.NEGOCIO, request.accountType)
        assertFalse(viewModel.state.value.isSubmitting)
        assertNull(viewModel.state.value.serverError)
    }

    @Test
    fun `el tipo inicial no pisa el que eligio el usuario`() {
        viewModel.setInitialAccountType(AccountType.NEGOCIO)
        viewModel.onAccountTypeChange(AccountType.USUARIO)
        viewModel.setInitialAccountType(AccountType.NEGOCIO) // p. ej. al rotar la pantalla
        assertEquals(AccountType.USUARIO, viewModel.state.value.form.accountType)
    }

    @Test
    fun `nunca se puede elegir admin`() {
        viewModel.onAccountTypeChange(AccountType.ADMIN)
        assertEquals(AccountType.USUARIO, viewModel.state.value.form.accountType)
    }

    @Test
    fun `muestra cargando mientras espera y no envia dos veces`() {
        repo.gate = CompletableDeferred()
        fillValidForm()
        viewModel.submit()
        assertTrue(viewModel.state.value.isSubmitting)
        viewModel.submit()
        assertEquals(1, repo.signUpRequests.size)
        repo.gate!!.complete(Unit)
        assertFalse(viewModel.state.value.isSubmitting)
    }

    @Test
    fun `error del servidor se muestra y se limpia al editar`() {
        repo.result = AuthResult.Failure(AuthError.PHONE_TAKEN)
        fillValidForm()
        viewModel.submit()
        assertEquals(AuthError.PHONE_TAKEN, viewModel.state.value.serverError)

        viewModel.onPhoneChange("71234568")
        assertNull(viewModel.state.value.serverError)
    }
}
