package com.patitahub.app.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.patitahub.app.R
import com.patitahub.app.core.auth.AuthError
import com.patitahub.app.core.auth.AuthRepository
import com.patitahub.app.core.auth.AuthState
import com.patitahub.app.core.model.AccountType
import com.patitahub.app.core.reminders.ReminderSync
import com.patitahub.app.ui.components.message
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@HiltViewModel
class MainViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val reminderSync: ReminderSync,
) : ViewModel() {
    val authState: StateFlow<AuthState> = authRepository.authState

    init {
        // Notificaciones de recordatorios: se programan al entrar y se borran al salir (D-028).
        viewModelScope.launch {
            authState
                .map { state ->
                    when (state) {
                        is AuthState.SignedIn -> state.profile.takeIf { it.accountType != AccountType.NEGOCIO }?.id
                        AuthState.SignedOut -> SIGNED_OUT
                        else -> null
                    }
                }
                .filterNotNull()
                .distinctUntilChanged()
                .collect { userId -> if (userId == SIGNED_OUT) reminderSync.clear() else reminderSync.sync() }
        }
    }

    fun retryProfile() {
        viewModelScope.launch { authRepository.retryProfile() }
    }

    fun signOut() {
        viewModelScope.launch { authRepository.signOut() }
    }

    private companion object {
        const val SIGNED_OUT = ""
    }
}

/** Raíz de la UI: decide qué mostrar según la sesión. */
@Composable
fun PatitaHubApp(viewModel: MainViewModel = hiltViewModel()) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    when (val state = authState) {
        AuthState.Loading -> LoadingScreen()
        is AuthState.ProfileError -> ProfileErrorScreen(
            error = state.error,
            onRetry = viewModel::retryProfile,
            onSignOut = viewModel::signOut,
        )
        AuthState.SignedOut, is AuthState.SignedIn -> PatitaHubNavHost(authState = state)
    }
}

@Composable
private fun LoadingScreen() {
    Surface(Modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator()
            Text(stringResource(R.string.session_loading))
        }
    }
}

@Composable
private fun ProfileErrorScreen(error: AuthError, onRetry: () -> Unit, onSignOut: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.session_profile_error_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                error.message(),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onRetry) { Text(stringResource(R.string.session_retry)) }
            TextButton(onClick = onSignOut) { Text(stringResource(R.string.account_sign_out)) }
        }
    }
}
