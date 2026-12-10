package com.patitahub.app.feature.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patitahub.app.R
import com.patitahub.app.core.model.AccountType
import com.patitahub.app.core.validation.PhoneNumber
import com.patitahub.app.ui.components.message

@Composable
fun CreditsSection(snackbar: SnackbarHostState, viewModel: AdminCreditsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val message = state.message
    val messageText = when (message) {
        is AdminCreditsMessage.Updated -> stringResource(R.string.admin_credits_done, message.balance)
        is AdminCreditsMessage.Failure -> message.error.message()
        null -> null
    }
    LaunchedEffect(message) {
        if (messageText != null) {
            snackbar.showSnackbar(messageText)
            viewModel.messageShown()
        }
    }

    val user = state.user
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = state.phone,
            onValueChange = viewModel::onPhoneChange,
            label = { Text(stringResource(R.string.admin_credits_phone_label)) },
            isError = state.phoneInvalid,
            supportingText = if (state.phoneInvalid) {
                { Text(stringResource(R.string.admin_credits_phone_invalid)) }
            } else {
                null
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = viewModel::search,
            enabled = !state.isSearching && !state.isActing && state.phone.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.admin_credits_search)) }

        if (state.notFound) {
            Text(
                stringResource(R.string.admin_credits_not_found),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (user != null) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(user.fullName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        PhoneNumber.parse(user.phone)?.display ?: user.phone,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        stringResource(
                            when (user.accountType) {
                                AccountType.USUARIO -> R.string.account_type_usuario
                                AccountType.NEGOCIO -> R.string.account_type_negocio
                                AccountType.ADMIN -> R.string.account_type_admin
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(R.string.admin_credits_user_balance, user.credits),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            OutlinedTextField(
                value = state.amount,
                onValueChange = viewModel::onAmountChange,
                label = { Text(stringResource(R.string.admin_credits_amount_label)) },
                isError = state.amountInvalid,
                supportingText = if (state.amountInvalid) {
                    { Text(stringResource(R.string.admin_credits_amount_invalid)) }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.note,
                onValueChange = viewModel::onNoteChange,
                label = { Text(stringResource(R.string.admin_credits_note_label)) },
                supportingText = { Text("${state.note.length}/$CREDITS_NOTE_MAX") },
                modifier = Modifier.fillMaxWidth(),
            )
            val amount = state.amount.toIntOrNull()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { viewModel.requestAdjust(add = true) },
                    enabled = !state.isActing,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.admin_credits_add)) }
                OutlinedButton(
                    onClick = { viewModel.requestAdjust(add = false) },
                    enabled = !state.isActing && (amount == null || amount <= user.credits),
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.admin_credits_remove)) }
            }
        }
    }

    val pending = state.pending
    if (pending != null && user != null) {
        AlertDialog(
            onDismissRequest = viewModel::cancelAdjust,
            text = {
                Text(
                    stringResource(
                        if (pending.add) R.string.admin_credits_confirm_add else R.string.admin_credits_confirm_remove,
                        pending.amount,
                        user.fullName,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmAdjust) { Text(stringResource(R.string.admin_credits_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelAdjust) { Text(stringResource(R.string.admin_cancel)) }
            },
        )
    }
}
