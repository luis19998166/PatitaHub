package com.patitahub.app.feature.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.auth.AuthRepository
import com.patitahub.app.core.auth.AuthState
import com.patitahub.app.core.model.Profile
import com.patitahub.app.core.theme.ThemeMode
import com.patitahub.app.core.theme.ThemeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AccountViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val themeRepository: ThemeRepository,
) : ViewModel() {

    val profile: StateFlow<Profile?> = authRepository.authState
        .map { it.profileOrNull() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = authRepository.authState.value.profileOrNull(),
        )

    val themeMode: StateFlow<ThemeMode> = themeRepository.mode

    fun setThemeMode(mode: ThemeMode) = themeRepository.setMode(mode)

    /** Al cerrar sesión, PatitaHubApp vuelve a la bienvenida. */
    fun signOut() {
        viewModelScope.launch { authRepository.signOut() }
    }

    private fun AuthState.profileOrNull(): Profile? = (this as? AuthState.SignedIn)?.profile
}
