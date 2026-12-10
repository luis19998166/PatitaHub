package com.patitahub.app.feature.mypets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.Extension
import com.patitahub.app.core.model.Pet
import com.patitahub.app.core.model.PetLimits
import com.patitahub.app.core.model.Reminder
import com.patitahub.app.core.pets.PetsRepository
import com.patitahub.app.core.reminders.ReminderSync
import com.patitahub.app.feature.business.PhotoUploader
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val UPCOMING_MAX = 5

/** Un recordatorio con la fecha ya interpretada (los que no tienen fecha válida no se muestran). */
data class UpcomingReminder(val reminder: Reminder, val dueAt: Instant, val petName: String)

data class MyPetsUiState(
    val zone: ZoneId = ZoneId.systemDefault(),
    val now: Instant = Instant.now(),
    val isLoading: Boolean = true,
    val error: DataError? = null,
    val pets: List<Pet> = emptyList(),
    /** Todos los recordatorios activos, ordenados por fecha. */
    val reminders: List<UpcomingReminder> = emptyList(),
    val limits: PetLimits? = null,
    val showExtend: Boolean = false,
    val isBuying: Boolean = false,
    val extendError: DataError? = null,
    /** Error al marcar "Hecho"; la pantalla lo muestra en un Snackbar y avisa con [MyPetsViewModel.onCompleteErrorShown]. */
    val completeError: DataError? = null,
    /** La pantalla debe navegar a "agregar mascota" y avisar con [MyPetsViewModel.onAddPetHandled]. */
    val addPetRequested: Boolean = false,
) {
    val upcoming: List<UpcomingReminder> get() = reminders.take(UPCOMING_MAX)
    fun nextFor(petId: String): UpcomingReminder? = reminders.firstOrNull { it.reminder.petId == petId }
    fun isOverdue(item: UpcomingReminder): Boolean = item.dueAt.isBefore(now)
}

@HiltViewModel
class MyPetsViewModel @Inject constructor(
    private val repository: PetsRepository,
    private val reminderSync: ReminderSync,
    private val photos: PhotoUploader,
    private val clock: Clock,
) : ViewModel() {

    private val _state = MutableStateFlow(MyPetsUiState(zone = clock.zone, now = clock.instant()))
    val state: StateFlow<MyPetsUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun mediaUrl(key: String): String = photos.urlFor(key)

    /** Recarga todo. Si ya hay datos no vuelve a mostrar el indicador de carga. */
    fun refresh() {
        viewModelScope.launch { load() }
    }

    fun retry() {
        _state.update { it.copy(isLoading = true, error = null) }
        refresh()
    }

    private suspend fun load() {
        val (pets, reminders, limits) = coroutineScope {
            val p = async { repository.pets() }
            val r = async { repository.reminders() }
            val l = async { repository.limits() }
            Triple(p.await(), r.await(), l.await())
        }
        val failure = (pets as? DataResult.Failure)?.error
            ?: (reminders as? DataResult.Failure)?.error
            ?: (limits as? DataResult.Failure)?.error
        if (failure != null) {
            // Con datos ya cargados no tiramos la pantalla por un fallo de refresco.
            _state.update { if (it.limits != null) it.copy(isLoading = false) else it.copy(isLoading = false, error = failure) }
            return
        }
        val petList = (pets as DataResult.Success).value
        val names = petList.associate { it.id to it.name }
        val items = (reminders as DataResult.Success).value.mapNotNull { r ->
            val due = r.dueAt ?: return@mapNotNull null
            UpcomingReminder(r, due, names[r.petId].orEmpty())
        }.sortedBy { it.dueAt }
        _state.update {
            it.copy(
                isLoading = false,
                error = null,
                now = clock.instant(),
                pets = petList,
                reminders = items,
                limits = (limits as DataResult.Success).value,
            )
        }
    }

    fun complete(reminderId: String) {
        viewModelScope.launch {
            when (val result = repository.completeReminder(reminderId)) {
                is DataResult.Success -> {
                    load()
                    reminderSync.sync()
                }
                is DataResult.Failure -> _state.update { it.copy(completeError = result.error) }
            }
        }
    }

    fun onCompleteErrorShown() = _state.update { it.copy(completeError = null) }

    // --- Agregar mascota / ampliar cupo ---

    fun onAddPetClick() {
        val limits = _state.value.limits ?: return
        if (limits.canAddPet) {
            _state.update { it.copy(addPetRequested = true) }
        } else {
            _state.update { it.copy(showExtend = true, extendError = null) }
        }
    }

    fun dismissExtend() {
        if (_state.value.isBuying) return
        _state.update { it.copy(showExtend = false, extendError = null) }
    }

    fun confirmExtend() {
        if (_state.value.isBuying) return
        _state.update { it.copy(isBuying = true, extendError = null) }
        viewModelScope.launch {
            when (val result = repository.buyExtension(Extension.PETS)) {
                is DataResult.Success -> {
                    load()
                    _state.update { it.copy(isBuying = false, showExtend = false, addPetRequested = true) }
                }
                is DataResult.Failure -> _state.update { it.copy(isBuying = false, extendError = result.error) }
            }
        }
    }

    fun onAddPetHandled() = _state.update { it.copy(addPetRequested = false) }
}
