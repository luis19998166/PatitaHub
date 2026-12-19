package com.patitahub.app.feature.admin

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patitahub.app.R
import com.patitahub.app.core.model.AccountType
import com.patitahub.app.core.model.AdminUser
import com.patitahub.app.core.model.BusinessStatus
import com.patitahub.app.core.validation.PhoneNumber
import com.patitahub.app.ui.components.message

@Composable
fun UsersSection(snackbar: SnackbarHostState, viewModel: AdminUsersViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val message = state.message
    val messageText = when (message) {
        is AdminUsersMessage.Updated -> stringResource(R.string.admin_users_credits_done, message.name, message.balance)
        is AdminUsersMessage.Failure -> message.error.message()
        null -> null
    }
    LaunchedEffect(message) {
        if (messageText != null) {
            snackbar.showSnackbar(messageText)
            viewModel.messageShown()
        }
    }

    Column(Modifier.fillMaxSize()) {
        SearchField(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            placeholder = stringResource(R.string.admin_users_search),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                null to R.string.admin_users_filter_all,
                AccountType.USUARIO to R.string.admin_users_filter_owners,
                AccountType.NEGOCIO to R.string.admin_users_filter_businesses,
                AccountType.ADMIN to R.string.admin_users_filter_admins,
            ).forEach { (type, label) ->
                FilterChip(
                    selected = state.typeFilter == type,
                    onClick = { viewModel.selectType(type) },
                    label = { Text("${stringResource(label)} (${state.count(type)})") },
                )
            }
        }
        if (state.isLoading && state.users.isNotEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())

        Box(Modifier.fillMaxSize()) {
            when {
                state.isLoading && state.users.isEmpty() -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.loadError != null -> ErrorState(state.loadError!!, viewModel::search, Modifier.align(Alignment.Center))
                state.visibleUsers.isEmpty() ->
                    EmptyState(R.drawable.ic_profile, stringResource(R.string.admin_users_empty), Modifier.align(Alignment.Center))
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.visibleUsers, key = { it.id }) { user ->
                        UserCard(user, onCredits = { viewModel.openCredits(user) })
                    }
                }
            }
        }
    }

    state.dialog?.let { CreditsDialogHost(it, state.isActing, viewModel) }
}

@Composable
private fun UserCard(user: AdminUser, onCredits: () -> Unit) {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InitialsAvatar(user.fullName)
                Column(Modifier.weight(1f)) {
                    Text(user.fullName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        PhoneNumber.parse(user.phone)?.display ?: user.phone,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val (typeLabel, typeColor) = when (user.accountType) {
                    AccountType.USUARIO -> R.string.admin_users_type_owner to MaterialTheme.colorScheme.secondaryContainer
                    AccountType.NEGOCIO -> R.string.admin_users_type_business to MaterialTheme.colorScheme.tertiaryContainer
                    AccountType.ADMIN -> R.string.admin_users_type_admin to MaterialTheme.colorScheme.primaryContainer
                }
                Badge(stringResource(typeLabel), typeColor)
            }
            user.businessName?.let { name ->
                val status = when (user.businessStatus) {
                    BusinessStatus.VERIFIED -> R.string.admin_status_verified
                    BusinessStatus.REJECTED -> R.string.admin_status_rejected
                    else -> R.string.admin_status_pending
                }
                Text(
                    stringResource(R.string.admin_users_business, name, stringResource(status)),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            val activity = buildList {
                if (user.pets > 0) add(pluralStringResource(R.plurals.admin_users_pets, user.pets, user.pets))
                if (user.activePosts > 0) add(pluralStringResource(R.plurals.admin_users_posts, user.activePosts, user.activePosts))
                user.createdAt?.let { add(stringResource(R.string.admin_users_since, formatDate(it))) }
            }
            if (activity.isNotEmpty()) {
                Text(
                    activity.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    pluralStringResource(R.plurals.admin_users_credits, user.credits, user.credits),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { context.dial(user.phone) }) { Text(stringResource(R.string.admin_call)) }
                FilledTonalButton(onClick = onCredits) { Text(stringResource(R.string.admin_users_credits_button)) }
            }
        }
    }
}

@Composable
private fun CreditsDialogHost(dialog: CreditsDialog, isActing: Boolean, viewModel: AdminUsersViewModel) {
    val add = dialog.confirmAdd
    if (add != null) {
        val amount = dialog.amount.toIntOrNull() ?: 0
        AlertDialog(
            onDismissRequest = viewModel::cancelConfirm,
            text = {
                Text(
                    stringResource(
                        if (add) R.string.admin_credits_confirm_add else R.string.admin_credits_confirm_remove,
                        amount,
                        dialog.user.fullName,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmAdjust, enabled = !isActing) {
                    Text(stringResource(R.string.admin_credits_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelConfirm, enabled = !isActing) { Text(stringResource(R.string.admin_cancel)) }
            },
        )
        return
    }
    AlertDialog(
        onDismissRequest = viewModel::closeCredits,
        title = { Text(dialog.user.fullName) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.admin_credits_user_balance, dialog.user.credits))
                OutlinedTextField(
                    value = dialog.amount,
                    onValueChange = viewModel::onAmountChange,
                    label = { Text(stringResource(R.string.admin_credits_amount_label)) },
                    isError = dialog.amountInvalid,
                    supportingText = if (dialog.amountInvalid) {
                        {
                            Text(
                                if (dialog.belowMinTopup) {
                                    stringResource(R.string.admin_credits_below_min_topup, CREDITS_TOPUP_MIN)
                                } else {
                                    stringResource(R.string.admin_credits_amount_invalid)
                                },
                            )
                        }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = dialog.note,
                    onValueChange = viewModel::onNoteChange,
                    label = { Text(stringResource(R.string.admin_credits_note_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { viewModel.requestAdjust(add = false) }, enabled = !isActing) {
                    Text(stringResource(R.string.admin_credits_remove))
                }
                Button(onClick = { viewModel.requestAdjust(add = true) }, enabled = !isActing) {
                    Text(stringResource(R.string.admin_credits_add))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::closeCredits, enabled = !isActing) { Text(stringResource(R.string.admin_cancel)) }
        },
    )
}
