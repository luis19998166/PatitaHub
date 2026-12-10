package com.patitahub.app.feature.mediatest

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.media.ImageCompressor
import com.patitahub.app.core.media.MediaError
import com.patitahub.app.core.media.MediaKind
import com.patitahub.app.core.media.MediaRepository
import com.patitahub.app.core.media.MediaResult
import com.patitahub.app.core.media.UploadedMedia
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MediaTestUiState(
    val isWorking: Boolean = false,
    val uploaded: UploadedMedia? = null,
    val compressedBytes: Int? = null,
    val error: MediaError? = null,
)

/** Pantalla de diagnóstico (solo debug): elegir foto → comprimir → subir al Worker → ver → borrar. */
@HiltViewModel
class MediaTestViewModel @Inject constructor(
    private val compressor: ImageCompressor,
    private val mediaRepository: MediaRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(MediaTestUiState())
    val state: StateFlow<MediaTestUiState> = _state.asStateFlow()

    fun onPhotoPicked(uri: Uri) {
        if (_state.value.isWorking) return
        _state.value = MediaTestUiState(isWorking = true)
        viewModelScope.launch {
            val bytes = compressor.compress(uri)
            if (bytes == null) {
                _state.value = MediaTestUiState(error = MediaError.INVALID_IMAGE)
                return@launch
            }
            _state.value = when (val result = mediaRepository.upload(MediaKind.PET, bytes)) {
                is MediaResult.Success -> MediaTestUiState(uploaded = result.value, compressedBytes = bytes.size)
                is MediaResult.Failure -> MediaTestUiState(error = result.error, compressedBytes = bytes.size)
            }
        }
    }

    fun deleteUploaded() {
        val key = _state.value.uploaded?.key ?: return
        if (_state.value.isWorking) return
        _state.update { it.copy(isWorking = true, error = null) }
        viewModelScope.launch {
            _state.value = when (val result = mediaRepository.delete(key)) {
                is MediaResult.Success -> MediaTestUiState()
                is MediaResult.Failure -> _state.value.copy(isWorking = false, error = result.error)
            }
        }
    }
}
