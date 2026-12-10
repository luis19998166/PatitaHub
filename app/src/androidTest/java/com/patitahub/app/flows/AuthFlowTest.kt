package com.patitahub.app.flows

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.patitahub.app.R
import com.patitahub.app.core.model.AccountType
import com.patitahub.app.feature.auth.LoginScreen
import com.patitahub.app.feature.auth.LoginViewModel
import com.patitahub.app.feature.auth.RegisterScreen
import com.patitahub.app.feature.auth.RegisterViewModel
import com.patitahub.app.testing.FakeAuthRepository
import com.patitahub.app.ui.theme.PatitaHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Flujos críticos de la spec (sección 7): registro y login, con el repositorio falso. */
@RunWith(AndroidJUnit4::class)
class AuthFlowTest {
    @get:Rule val compose = createComposeRule()

    private val auth = FakeAuthRepository()

    @Test
    fun registro_valida_y_despues_envia_los_datos_normalizados() {
        val vm = RegisterViewModel(auth)
        compose.setContent { PatitaHubTheme { RegisterScreen(AccountType.USUARIO, onBack = {}, viewModel = vm) } }
        val submit = compose.button(str(R.string.register_submit))

        // Vacío: muestra errores y no llama al servidor.
        submit.performScrollTo().performClick()
        compose.onNodeWithTextOnce(str(R.string.error_phone_invalid)).assertIsDisplayed()
        assertTrue(auth.signUpRequests.isEmpty())

        compose.field(str(R.string.register_first_name)).performTextInput("Ana")
        compose.field(str(R.string.register_last_name)).performTextInput("Pérez")
        compose.field(str(R.string.field_phone)).performTextInput("712 34 567")
        compose.field(str(R.string.field_pin)).performScrollTo().performTextInput("482915")
        compose.field(str(R.string.register_pin_confirm)).performScrollTo().performTextInput("482915")
        submit.performScrollTo().performClick()
        compose.waitUntil(5_000) { auth.signUpRequests.isNotEmpty() }

        val request = auth.signUpRequests.single()
        assertEquals("Ana", request.firstName)
        assertEquals("Pérez", request.lastName)
        assertEquals("+59171234567", request.phone.e164)
        assertEquals(AccountType.USUARIO, request.accountType)
    }

    @Test
    fun login_con_pin_corto_no_envia_y_con_datos_validos_si() {
        val vm = LoginViewModel(auth)
        compose.setContent { PatitaHubTheme { LoginScreen(onBack = {}, viewModel = vm) } }

        compose.field(str(R.string.field_phone)).performTextInput("71234567")
        compose.field(str(R.string.field_pin)).performTextInput("123")
        compose.button(str(R.string.login_submit)).performClick()
        compose.onNodeWithTextOnce(str(R.string.error_pin_length)).assertIsDisplayed()
        assertTrue(auth.signInRequests.isEmpty())

        compose.field(str(R.string.field_pin)).performTextInput("456")
        compose.button(str(R.string.login_submit)).performClick()
        compose.waitUntil(5_000) { auth.signInRequests.isNotEmpty() }
        assertEquals("+59171234567" to "123456", auth.signInRequests.single().let { it.first.e164 to it.second })
    }
}
