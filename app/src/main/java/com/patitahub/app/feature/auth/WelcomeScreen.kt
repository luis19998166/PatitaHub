package com.patitahub.app.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.patitahub.app.BuildConfig
import com.patitahub.app.R
import com.patitahub.app.core.model.AccountType
import com.patitahub.app.ui.theme.PatitaHubTheme

@Composable
fun WelcomeScreen(
    onRegister: (AccountType) -> Unit,
    onLogin: () -> Unit,
    onDevEnter: (AccountType) -> Unit,
    showDevShortcuts: Boolean = BuildConfig.DEBUG,
) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            Icon(
                imageVector = Icons.Filled.Pets,
                contentDescription = null,
                modifier = Modifier.size(88.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.welcome_tagline),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { onRegister(AccountType.USUARIO) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.welcome_register_user)) }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { onRegister(AccountType.NEGOCIO) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.welcome_register_business)) }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onLogin) { Text(stringResource(R.string.welcome_login)) }

            if (showDevShortcuts) {
                DevShortcuts(onDevEnter)
            }
        }
    }
}

/** Accesos solo en builds debug para ver las pantallas antes de tener login (Fase 3). */
@Composable
private fun DevShortcuts(onDevEnter: (AccountType) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        Text(
            text = stringResource(R.string.welcome_dev_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { onDevEnter(AccountType.USUARIO) }) {
                Text(stringResource(R.string.welcome_dev_user))
            }
            TextButton(onClick = { onDevEnter(AccountType.NEGOCIO) }) {
                Text(stringResource(R.string.welcome_dev_business))
            }
            TextButton(onClick = { onDevEnter(AccountType.ADMIN) }) {
                Text(stringResource(R.string.welcome_dev_admin))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun WelcomeScreenPreview() {
    PatitaHubTheme {
        WelcomeScreen(onRegister = {}, onLogin = {}, onDevEnter = {}, showDevShortcuts = true)
    }
}
