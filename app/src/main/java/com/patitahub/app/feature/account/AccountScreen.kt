package com.patitahub.app.feature.account

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.patitahub.app.R
import com.patitahub.app.core.model.AccountType
import com.patitahub.app.ui.components.PlaceholderContent

@Composable
fun AccountScreen(
    accountType: AccountType,
    onOpenAdmin: () -> Unit,
    onSignOut: () -> Unit,
    viewModel: AccountViewModel = hiltViewModel(),
) {
    PlaceholderContent(
        title = stringResource(R.string.screen_account),
        icon = Icons.Filled.AccountCircle,
        phase = 3,
    ) {
        Text(
            text = stringResource(R.string.account_type_label, stringResource(accountType.labelRes())),
            style = MaterialTheme.typography.bodyLarge,
        )
        SupabaseStatusText(viewModel.supabaseStatus)
        Spacer(Modifier.height(8.dp))
        if (accountType == AccountType.ADMIN) {
            FilledTonalButton(onClick = onOpenAdmin) {
                Text(stringResource(R.string.account_open_admin))
            }
        }
        OutlinedButton(onClick = onSignOut) {
            Text(stringResource(R.string.account_sign_out))
        }
    }
}

@Composable
private fun SupabaseStatusText(status: SupabaseStatus) {
    val (text, color) = when (status) {
        is SupabaseStatus.Ready ->
            stringResource(R.string.account_supabase_ready, status.host) to MaterialTheme.colorScheme.secondary
        SupabaseStatus.MissingConfig ->
            stringResource(R.string.account_supabase_missing) to MaterialTheme.colorScheme.error
        SupabaseStatus.Error ->
            stringResource(R.string.account_supabase_error) to MaterialTheme.colorScheme.error
    }
    Text(text = text, color = color, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
}

private fun AccountType.labelRes(): Int = when (this) {
    AccountType.USUARIO -> R.string.account_type_usuario
    AccountType.NEGOCIO -> R.string.account_type_negocio
    AccountType.ADMIN -> R.string.account_type_admin
}
