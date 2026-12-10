package com.patitahub.app.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patitahub.app.R
import com.patitahub.app.core.model.AccountType
import com.patitahub.app.core.validation.Pin
import com.patitahub.app.ui.components.BackTopAppBar
import com.patitahub.app.ui.components.NameField
import com.patitahub.app.ui.components.PhoneField
import com.patitahub.app.ui.components.PinField
import com.patitahub.app.ui.components.message
import com.patitahub.app.ui.theme.PatitaHubTheme

@Composable
fun RegisterScreen(
    initialAccountType: AccountType,
    onBack: () -> Unit,
    viewModel: RegisterViewModel = hiltViewModel(),
) {
    LaunchedEffect(initialAccountType) { viewModel.setInitialAccountType(initialAccountType) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    RegisterContent(
        state = state,
        onBack = onBack,
        onAccountTypeChange = viewModel::onAccountTypeChange,
        onFirstNameChange = viewModel::onFirstNameChange,
        onLastNameChange = viewModel::onLastNameChange,
        onPhoneChange = viewModel::onPhoneChange,
        onPinChange = viewModel::onPinChange,
        onPinConfirmChange = viewModel::onPinConfirmChange,
        onSubmit = viewModel::submit,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RegisterContent(
    state: RegisterUiState,
    onBack: () -> Unit,
    onAccountTypeChange: (AccountType) -> Unit,
    onFirstNameChange: (String) -> Unit,
    onLastNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onPinChange: (String) -> Unit,
    onPinConfirmChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val form = state.form
    val errors = state.errors
    val nameError = stringResource(R.string.error_name_length)

    Scaffold(topBar = { BackTopAppBar(stringResource(R.string.register_title), onBack) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val types = listOf(
                AccountType.USUARIO to R.string.register_type_user,
                AccountType.NEGOCIO to R.string.register_type_business,
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                types.forEachIndexed { index, (type, label) ->
                    SegmentedButton(
                        selected = form.accountType == type,
                        onClick = { onAccountTypeChange(type) },
                        shape = SegmentedButtonDefaults.itemShape(index, types.size),
                        enabled = !state.isSubmitting,
                    ) { Text(stringResource(label)) }
                }
            }
            if (form.accountType == AccountType.NEGOCIO) {
                Text(
                    stringResource(R.string.register_business_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            NameField(
                value = form.firstName,
                onValueChange = onFirstNameChange,
                label = stringResource(R.string.register_first_name),
                error = nameError.takeIf { errors.firstName },
            )
            NameField(
                value = form.lastName,
                onValueChange = onLastNameChange,
                label = stringResource(R.string.register_last_name),
                error = nameError.takeIf { errors.lastName },
            )
            PhoneField(
                value = form.phoneDigits,
                onValueChange = onPhoneChange,
                error = stringResource(R.string.error_phone_invalid).takeIf { errors.phone },
            )
            PinField(
                value = form.pin,
                onValueChange = onPinChange,
                label = stringResource(R.string.field_pin),
                hint = stringResource(R.string.register_pin_hint),
                error = when (errors.pin) {
                    Pin.Problem.WRONG_LENGTH -> stringResource(R.string.error_pin_length)
                    Pin.Problem.TOO_SIMPLE -> stringResource(R.string.error_pin_too_simple)
                    null -> null
                },
            )
            PinField(
                value = form.pinConfirm,
                onValueChange = onPinConfirmChange,
                label = stringResource(R.string.register_pin_confirm),
                error = stringResource(R.string.error_pin_mismatch).takeIf { errors.pinMismatch },
                imeAction = ImeAction.Done,
            )

            state.serverError?.let {
                Text(it.message(), color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = onSubmit,
                enabled = !state.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                if (state.isSubmitting) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.register_submit))
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RegisterPreview() {
    PatitaHubTheme {
        RegisterContent(
            state = RegisterUiState(form = RegisterForm(accountType = AccountType.NEGOCIO)),
            onBack = {}, onAccountTypeChange = {}, onFirstNameChange = {}, onLastNameChange = {},
            onPhoneChange = {}, onPinChange = {}, onPinConfirmChange = {}, onSubmit = {},
        )
    }
}
