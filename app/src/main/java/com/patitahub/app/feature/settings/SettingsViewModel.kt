package com.patitahub.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.auth.AuthError
import com.patitahub.app.core.auth.AuthRepository
import com.patitahub.app.core.auth.AuthResult
import com.patitahub.app.core.auth.AuthState
import com.patitahub.app.core.media.MediaError
import com.patitahub.app.core.media.MediaKind
import com.patitahub.app.core.media.MediaResult
import com.patitahub.app.core.model.AccountType
import com.patitahub.app.core.model.Profile
import com.patitahub.app.core.theme.ThemeMode
import com.patitahub.app.core.theme.ThemeRepository
import com.patitahub.app.feature.business.PhotoUploader
import com.patitahub.app.ui.theme.AppColor
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val name: String = "",
    /** Las cuentas de negocio no llevan foto de perfil: su imagen es el logo (D-039). */
    val canHavePhoto: Boolean = false,
    val photoUrl: String? = null,
    val isWorking: Boolean = false,
    val mediaError: MediaError? = null,
    val saveError: AuthError? = null,
)

/** Opciones: foto de perfil (se guarda en la cuenta), tema y color principal (se guardan en el celular). */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val theme: ThemeRepository,
    private val photos: PhotoUploader,
) : ViewModel() {
    private data class Work(val busy: Boolean = false, val mediaError: MediaError? = null, val saveError: AuthError? = null)

    private val work = MutableStateFlow(Work())

    val state: StateFlow<SettingsUiState> = combine(auth.authState, work, ::toUi)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), toUi(auth.authState.value, work.value))

    val mode: StateFlow<ThemeMode> = theme.mode
    val color: StateFlow<AppColor> = theme.color

    fun setMode(mode: ThemeMode) = theme.setMode(mode)
    fun setColor(color: AppColor) = theme.setColor(color)

    fun onPhotoPicked(uri: String) = launchWork {
        when (val uploaded = photos.upload(MediaKind.PROFILE, uri)) {
            is MediaResult.Failure -> Work(mediaError = uploaded.error)
            is MediaResult.Success -> replacePhoto(uploaded.value)
        }
    }

    fun removePhoto() = launchWork { replacePhoto(null) }

    /** Guarda la clave nueva y borra del Worker la que ya no se usa: la anterior o, si falló, la recién subida. */
    private suspend fun replacePhoto(key: String?): Work {
        val old = profile()?.photoKey
        return when (val saved = auth.updateProfilePhoto(key)) {
            AuthResult.Success -> {
                old?.let { photos.delete(it) }
                Work()
            }
            is AuthResult.Failure -> {
                key?.let { photos.delete(it) }
                Work(saveError = saved.error)
            }
        }
    }

    private fun launchWork(block: suspend () -> Work) {
        if (work.value.busy) return
        work.value = Work(busy = true)
        viewModelScope.launch {
            val result = block()
            work.update { result }
        }
    }

    private fun profile(): Profile? = (auth.authState.value as? AuthState.SignedIn)?.profile

    private fun toUi(state: AuthState, work: Work): SettingsUiState {
        val profile = (state as? AuthState.SignedIn)?.profile
        return SettingsUiState(
            name = profile?.fullName.orEmpty(),
            canHavePhoto = profile != null && profile.accountType != AccountType.NEGOCIO,
            photoUrl = profile?.photoKey?.let(photos::urlFor),
            isWorking = work.busy,
            mediaError = work.mediaError,
            saveError = work.saveError,
        )
    }
}
