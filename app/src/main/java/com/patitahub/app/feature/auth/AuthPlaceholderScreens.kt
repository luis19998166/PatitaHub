package com.patitahub.app.feature.auth

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.patitahub.app.R
import com.patitahub.app.core.model.AccountType
import com.patitahub.app.ui.components.BackTopAppBar
import com.patitahub.app.ui.components.PlaceholderContent

private const val AUTH_PHASE = 3

@Composable
fun RegisterScreen(accountType: AccountType, onBack: () -> Unit) {
    val isBusiness = accountType == AccountType.NEGOCIO
    val title = stringResource(
        if (isBusiness) R.string.register_business_title else R.string.register_user_title,
    )
    Scaffold(topBar = { BackTopAppBar(title, onBack) }) { padding ->
        PlaceholderContent(
            title = title,
            icon = if (isBusiness) Icons.Filled.Storefront else Icons.Filled.PersonAdd,
            phase = AUTH_PHASE,
            modifier = Modifier.padding(padding),
        )
    }
}

@Composable
fun LoginScreen(onBack: () -> Unit) {
    val title = stringResource(R.string.login_title)
    Scaffold(topBar = { BackTopAppBar(title, onBack) }) { padding ->
        PlaceholderContent(
            title = title,
            icon = Icons.Filled.Lock,
            phase = AUTH_PHASE,
            modifier = Modifier.padding(padding),
        )
    }
}
