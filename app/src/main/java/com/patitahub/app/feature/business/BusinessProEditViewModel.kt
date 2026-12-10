package com.patitahub.app.feature.business

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.business.BusinessRepository
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.media.MediaError
import com.patitahub.app.core.media.MediaKind
import com.patitahub.app.core.media.MediaResult
import com.patitahub.app.core.model.AccentColor
import com.patitahub.app.core.model.Business
import com.patitahub.app.core.model.ProDetails
import com.patitahub.app.core.validation.PhoneNumber
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val DESCRIPTION_MAX = 500
const val HOURS_MAX = 200

private val FACEBOOK_URL = Regex("""^https://(www\.|m\.|web\.)?facebook\.com/[^ ]+$""")
private val INSTAGRAM_URL = Regex("""^https://(www\.)?instagram\.com/[^ ]+$""")

data class ProForm(
    val phone: String = "",
    val description: String = "",
    val hours: String = "",
    val accent: AccentColor? = null,
    val facebook: String = "",
    val instagram: String = "",
    val logoKey: String? = null,
    val coverKey: String? = null,
)

data class ProErrors(
    val phone: Boolean = false,
    val description: Boolean = false,
    val hours: Boolean = false,
    val facebook: Boolean = false,
    val instagram: Boolean = false,
) {
    val hasAny: Boolean get() = phone || description || hours || facebook || instagram
}

fun ProForm.validate() = ProErrors(
    phone = phone.isNotBlank() && PhoneNumber.parse(phone) == null,
    description = description.trim().length > DESCRIPTION_MAX,
    hours = hours.trim().length > HOURS_MAX,
    facebook = facebook.isNotBlank() && !FACEBOOK_URL.matches(facebook.trim()),
    instagram = instagram.isNotBlank() && !INSTAGRAM_URL.matches(instagram.trim()),
)

/** Arma lo que se guarda: vacío = null y el teléfono normalizado (`+5917...`). */
fun ProForm.toDetails() = ProDetails(
    contactPhone = phone.blankToNull()?.let { PhoneNumber.parse(it)?.e164 ?: it },
    description = description.blankToNull(),
    openingHours = hours.blankToNull(),
    accentColor = accent,
    facebookUrl = facebook.blankToNull(),
    instagramUrl = instagram.blankToNull(),
    logoKey = logoKey,
    coverKey = coverKey,
)

data class ProEditUiState(
    val isLoading: Boolean = true,
    val loadError: DataError? = null,
    val business: Business? = null,
    val hasPro: Boolean = false,
    val form: ProForm = ProForm(),
    val showErrors: Boolean = false,
    val isSaving: Boolean = false,
    val saveError: DataError? = null,
    /** Foto que se está subiendo ahora (LOGO o COVER). */
    val uploading: MediaKind? = null,
    val photoError: MediaError? = null,
    val saved: Boolean = false,
) {
    val errors: ProErrors get() = if (showErrors) form.validate() else ProErrors()
}

@HiltViewModel
class BusinessProEditViewModel @Inject constructor(
    private val repository: BusinessRepository,
    private val photos: PhotoUploader,
) : ViewModel() {

    private val _state = MutableStateFlow(ProEditUiState())
    val state: StateFlow<ProEditUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            when (val result = repository.myBusiness()) {
                is DataResult.Failure -> _state.update { it.copy(isLoading = false, loadError = result.error) }
                is DataResult.Success -> {
                    val business = result.value
                    _state.update {
                        it.copy(
                            isLoading = false,
                            business = business,
                            hasPro = business?.isPro() == true,
                            form = business?.pro?.toForm() ?: ProForm(),
                        )
                    }
                }
            }
        }
    }

    fun mediaUrl(key: String): String = photos.urlFor(key)

    fun onPhoneChange(value: String) = updateForm { copy(phone = value.take(30)) }
    fun onDescriptionChange(value: String) = updateForm { copy(description = value.take(DESCRIPTION_MAX + 50)) }
    fun onHoursChange(value: String) = updateForm { copy(hours = value.take(HOURS_MAX + 50)) }
    fun onAccentChange(value: AccentColor?) = updateForm { copy(accent = value) }
    fun onFacebookChange(value: String) = updateForm { copy(facebook = value.take(300)) }
    fun onInstagramChange(value: String) = updateForm { copy(instagram = value.take(300)) }

    fun removePhoto(kind: MediaKind) = updateForm {
        when (kind) {
            MediaKind.LOGO -> copy(logoKey = null)
            MediaKind.COVER -> copy(coverKey = null)
            else -> this
        }
    }

    /** [kind] es LOGO o COVER; [uri] es la Uri elegida en el Photo Picker, como texto. */
    fun onPhotoPicked(kind: MediaKind, uri: String) {
        val current = _state.value
        if (!current.hasPro || current.uploading != null || current.isSaving) return
        _state.update { it.copy(uploading = kind, photoError = null) }
        viewModelScope.launch {
            when (val result = photos.upload(kind, uri)) {
                is MediaResult.Success -> _state.update {
                    val form = if (kind == MediaKind.LOGO) it.form.copy(logoKey = result.value) else it.form.copy(coverKey = result.value)
                    it.copy(uploading = null, form = form)
                }
                is MediaResult.Failure -> _state.update { it.copy(uploading = null, photoError = result.error) }
            }
        }
    }

    fun save() {
        val current = _state.value
        val business = current.business ?: return
        if (!current.hasPro || current.isSaving || current.uploading != null) return
        if (current.form.validate().hasAny) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        _state.update { it.copy(showErrors = true, isSaving = true, saveError = null) }
        viewModelScope.launch {
            val result = repository.updatePro(business.id, current.form.toDetails())
            _state.update {
                when (result) {
                    is DataResult.Success -> it.copy(isSaving = false, saved = true)
                    is DataResult.Failure -> it.copy(isSaving = false, saveError = result.error)
                }
            }
        }
    }

    private fun updateForm(change: ProForm.() -> ProForm) {
        _state.update { it.copy(form = it.form.change(), saveError = null) }
    }
}

private fun ProDetails.toForm() = ProForm(
    phone = contactPhone.orEmpty(),
    description = description.orEmpty(),
    hours = openingHours.orEmpty(),
    accent = accentColor,
    facebook = facebookUrl.orEmpty(),
    instagram = instagramUrl.orEmpty(),
    logoKey = logoKey,
    coverKey = coverKey,
)
