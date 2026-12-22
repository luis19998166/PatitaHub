package com.patitahub.app.feature.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patitahub.app.BuildConfig
import com.patitahub.app.R
import com.patitahub.app.core.model.AccountType
import com.patitahub.app.core.validation.PhoneNumber
import com.patitahub.app.feature.credits.CreditsCard
import com.patitahub.app.ui.components.ProfileAvatar

@Composable
fun AccountScreen(
    onOpenSettings: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenMediaTest: () -> Unit,
    onOpenCreditHistory: () -> Unit,
    viewModel: AccountViewModel = hiltViewModel(),
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val photoUrl = profile?.photoKey?.let(viewModel::photoUrl)
        if (photoUrl != null) {
            ProfileAvatar(photoUrl, 96.dp)
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_profile_filled),
                contentDescription = null,
                modifier = Modifier.size(72.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        profile?.let { p ->
            Text(p.fullName, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(
                PhoneNumber.parse(p.phone)?.display ?: p.phone,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AssistChip(onClick = {}, label = { Text(stringResource(p.accountType.labelRes())) })
            Spacer(Modifier.height(8.dp))
            CreditsCard(onOpenHistory = onOpenCreditHistory)
            Spacer(Modifier.height(8.dp))
            if (p.accountType == AccountType.ADMIN) {
                FilledTonalButton(onClick = onOpenAdmin) {
                    Text(stringResource(R.string.account_open_admin))
                }
            }
        }
        FilledTonalButton(onClick = onOpenSettings) {
            Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.account_open_settings), Modifier.padding(start = 8.dp))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = viewModel::signOut) {
            Text(stringResource(R.string.account_sign_out))
        }
        if (BuildConfig.DEBUG) {
            TextButton(onClick = onOpenMediaTest) {
                Text(stringResource(R.string.account_media_test))
            }
        }
    }
}

private fun AccountType.labelRes(): Int = when (this) {
    AccountType.USUARIO -> R.string.account_type_usuario
    AccountType.NEGOCIO -> R.string.account_type_negocio
    AccountType.ADMIN -> R.string.account_type_admin
}
