package com.patitahub.app.feature.mypets

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.media.MediaError
import com.patitahub.app.core.media.MediaKind
import com.patitahub.app.core.media.MediaResult
import com.patitahub.app.core.model.Pet
import com.patitahub.app.core.model.PetDraft
import com.patitahub.app.core.model.PetSex
import com.patitahub.app.core.model.Species
import com.patitahub.app.core.pets.PetsRepository
import com.patitahub.app.core.reminders.ReminderSync
import com.patitahub.app.feature.business.PhotoUploader
import com.patitahub.app.feature.business.blankToNull
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val PET_NAME_MAX = 40
const val PET_BREED_MAX = 40
const val PET_NOTES_MAX = 500

data class PetEditUiState(
    val zone: ZoneId = ZoneId.systemDefault(),
    val today: LocalDate = LocalDate.now(),
    val isNew: Boolean = true,
    val isLoading: Boolean = false,
    val loadError: DataError? = null,
    val notFound: Boolean = false,
    val photoKey: String? = null,
    val isUploading: Boolean = false,
    val photoError: MediaError? = null,
    val name: String = "",
    val species: Species? = null,
    val breed: String = "",
    val sex: PetSex = PetSex.UNKNOWN,
    val birthDate: LocalDate? = null,
    val notes: String = "",
    val showErrors: Boolean = false,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val saveError: DataError? = null,
    val savedId: String? = null,
    val deleted: Boolean = false,
) {
    val trimmedName: String get() = name.trim()
    val nameValid: Boolean get() = trimmedName.length in 1..PET_NAME_MAX
    val speciesMissing: Boolean get() = species == null
    val breedValid: Boolean get() = breed.trim().length <= PET_BREED_MAX
    val notesValid: Boolean get() = notes.trim().length <= PET_NOTES_MAX
    val birthInFuture: Boolean get() = birthDate?.isAfter(today) == true

    val isValid: Boolean
        get() = nameValid && !speciesMissing && breedValid && notesValid && !birthInFuture

    val isBusy: Boolean get() = isUploading || isSaving || isDeleting
    val canSave: Boolean get() = !isLoading && !isBusy
}

@HiltViewModel
class PetEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: PetsRepository,
    private val photos: PhotoUploader,
    private val reminderSync: ReminderSync,
    private val clock: Clock,
) : ViewModel() {

    private val petId: String? = savedStateHandle.get<String>("petId")

    private val _state = MutableStateFlow(
        PetEditUiState(
            zone = clock.zone,
            today = LocalDate.now(clock),
            isNew = petId == null,
            isLoading = petId != null,
        ),
    )
    val state: StateFlow<PetEditUiState> = _state.asStateFlow()

    init {
        if (petId != null) load(petId)
    }

    fun mediaUrl(key: String): String = photos.urlFor(key)

    fun retry() {
        val id = petId ?: return
        _state.update { it.copy(isLoading = true, loadError = null) }
        load(id)
    }

    private fun load(id: String) {
        viewModelScope.launch {
            when (val result = repository.pet(id)) {
                is DataResult.Failure -> _state.update { it.copy(isLoading = false, loadError = result.error) }
                is DataResult.Success -> {
                    val pet = result.value
                    _state.update {
                        if (pet == null) it.copy(isLoading = false, notFound = true) else it.prefilled(pet)
                    }
                }
            }
        }
    }

    private fun PetEditUiState.prefilled(pet: Pet) = copy(
        isLoading = false,
        photoKey = pet.photoKey,
        name = pet.name,
        species = pet.species,
        breed = pet.breed.orEmpty(),
        sex = pet.sex,
        birthDate = pet.birthDate,
        notes = pet.notes.orEmpty(),
    )

    // --- Campos ---

    fun onNameChange(value: String) = edit { copy(name = value) }
    fun onSpeciesChange(value: Species) = edit { copy(species = value) }
    fun onBreedChange(value: String) = edit { copy(breed = value) }
    fun onSexChange(value: PetSex) = edit { copy(sex = value) }
    fun onBirthDateChange(value: LocalDate?) = edit { copy(birthDate = value) }
    fun onNotesChange(value: String) = edit { copy(notes = value) }
    fun removePhoto() = edit { copy(photoKey = null) }

    private inline fun edit(transform: PetEditUiState.() -> PetEditUiState) =
        _state.update { it.transform().copy(saveError = null) }

    fun onPhotoPicked(uri: String) {
        val current = _state.value
        if (current.isBusy) return
        _state.update { it.copy(isUploading = true, photoError = null) }
        viewModelScope.launch {
            when (val result = photos.upload(MediaKind.PET, uri)) {
                is MediaResult.Success ->
                    _state.update { it.copy(isUploading = false, photoKey = result.value, saveError = null) }
                is MediaResult.Failure -> _state.update { it.copy(isUploading = false, photoError = result.error) }
            }
        }
    }

    // --- Guardar y borrar ---

    fun save() {
        val current = _state.value
        if (!current.canSave) return
        val validated = current.copy(today = LocalDate.now(clock), showErrors = true)
        if (!validated.isValid) {
            _state.value = validated
            return
        }
        val draft = PetDraft(
            name = validated.trimmedName,
            species = validated.species!!,
            breed = validated.breed.blankToNull(),
            sex = validated.sex,
            birthDate = validated.birthDate,
            photoKey = validated.photoKey,
            notes = validated.notes.blankToNull(),
        )
        _state.value = validated.copy(isSaving = true, saveError = null)
        viewModelScope.launch {
            val result = if (petId == null) repository.createPet(draft) else repository.updatePet(petId, draft)
            when (result) {
                is DataResult.Success -> {
                    reminderSync.sync()
                    _state.update { it.copy(isSaving = false, savedId = result.value.id) }
                }
                is DataResult.Failure -> _state.update { it.copy(isSaving = false, saveError = result.error) }
            }
        }
    }

    fun delete() {
        val id = petId ?: return
        if (!_state.value.canSave) return
        _state.update { it.copy(isDeleting = true, saveError = null) }
        viewModelScope.launch {
            when (val result = repository.deletePet(id)) {
                is DataResult.Success -> {
                    reminderSync.sync()
                    _state.update { it.copy(isDeleting = false, deleted = true) }
                }
                is DataResult.Failure -> _state.update { it.copy(isDeleting = false, saveError = result.error) }
            }
        }
    }
}
