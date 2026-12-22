package com.patitahub.app.feature.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import com.patitahub.app.core.theme.ThemeMode
import com.patitahub.app.core.validation.PhoneNumber
import com.patitahub.app.feature.credits.CreditsCard

@Composable
fun AccountScreen(
    onOpenAdmin: () -> Unit,
    onOpenMediaTest: () -> Unit,
    onOpenCreditHistory: () -> Unit,
    viewModel: AccountViewModel = hiltViewModel(),
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_profile_filled),
            contentDescription = null,
            modifier = Modifier.size(72.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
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
        ThemeSelector(themeMode, viewModel::setThemeMode)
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

@Composable
private fun ThemeSelector(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.theme_title), style = MaterialTheme.typography.titleMedium)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = mode == selected,
                        onClick = { onSelect(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                        icon = {},
                        label = { Text(stringResource(mode.labelRes()), maxLines = 1) },
                    )
                }
            }
        }
    }
}

private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

private fun AccountType.labelRes(): Int = when (this) {
    AccountType.USUARIO -> R.string.account_type_usuario
    AccountType.NEGOCIO -> R.string.account_type_negocio
    AccountType.ADMIN -> R.string.account_type_admin
}
