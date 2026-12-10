package com.patitahub.app.feature.mypets

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.Reminder
import com.patitahub.app.core.model.ReminderDraft
import com.patitahub.app.core.model.ReminderKind
import com.patitahub.app.core.model.ReminderRepeat
import com.patitahub.app.core.pets.PetsRepository
import com.patitahub.app.core.reminders.ReminderSync
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val REMINDER_TITLE_MAX = 60
const val REMINDER_NOTES_MAX = 300

data class ReminderEditUiState(
    val isEditing: Boolean = false,
    /** Solo en edición: cargando el recordatorio. */
    val isLoading: Boolean = false,
    val loadError: DataError? = null,
    val notFound: Boolean = false,
    val kind: ReminderKind? = null,
    val title: String = "",
    val dueAt: Instant = Instant.EPOCH,
    val repeat: ReminderRepeat = ReminderRepeat.NONE,
    val notes: String = "",
    val zone: ZoneId = ZoneId.of("UTC"),
    val now: Instant = Instant.EPOCH,
    val showErrors: Boolean = false,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val saveError: DataError? = null,
    /** Terminó bien (guardó o borró): la pantalla vuelve. */
    val finished: Boolean = false,
) {
    val kindMissing: Boolean get() = kind == null
    val titleTooLong: Boolean get() = title.trim().length > REMINDER_TITLE_MAX
    val notesTooLong: Boolean get() = notes.trim().length > REMINDER_NOTES_MAX

    /** En alta no se admite una fecha que ya pasó; en edición se puede dejar como estaba. */
    val dueInPast: Boolean get() = !isEditing && !dueAt.isAfter(now)
    val isValid: Boolean get() = !kindMissing && !titleTooLong && !notesTooLong && !dueInPast
    val busy: Boolean get() = isSaving || isDeleting
    val canSave: Boolean get() = !busy && !isLoading && !notFound && loadError == null
}

@HiltViewModel
class ReminderEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: PetsRepository,
    private val sync: ReminderSync,
    private val clock: Clock,
) : ViewModel() {

    private val petId: String = savedStateHandle.get<String>("petId").orEmpty()
    private val reminderId: String? = savedStateHandle.get<String>("reminderId")

    private val _state = MutableStateFlow(
        ReminderEditUiState(
            isEditing = reminderId != null,
            isLoading = reminderId != null,
            dueAt = defaultDueAt(),
            zone = clock.zone,
            now = clock.instant(),
        ),
    )
    val state: StateFlow<ReminderEditUiState> = _state.asStateFlow()

    init {
        if (reminderId != null) load(reminderId)
    }

    /** Mañana a las 09:00 en la zona del reloj. */
    private fun defaultDueAt(): Instant =
        clock.instant().atZone(clock.zone).toLocalDate().plusDays(1)
            .atTime(9, 0).atZone(clock.zone).toInstant()

    fun retry() {
        if (reminderId != null) load(reminderId)
    }

    private fun load(id: String) {
        _state.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            when (val result = repository.reminder(id)) {
                is DataResult.Failure -> _state.update { it.copy(isLoading = false, loadError = result.error) }
                is DataResult.Success -> {
                    val reminder = result.value
                    if (reminder == null) {
                        _state.update { it.copy(isLoading = false, notFound = true) }
                    } else {
                        _state.update { it.prefilledWith(reminder) }
                    }
                }
            }
        }
    }

    private fun ReminderEditUiState.prefilledWith(reminder: Reminder) = copy(
        isLoading = false,
        loadError = null,
        notFound = false,
        kind = reminder.kind,
        title = reminder.title.orEmpty(),
        dueAt = reminder.dueAt ?: dueAt,
        repeat = reminder.repeat,
        notes = reminder.notes.orEmpty(),
    )

    fun onKindChange(kind: ReminderKind) = _state.update { it.copy(kind = kind) }
    fun onTitleChange(value: String) = _state.update { it.copy(title = value) }
    fun onRepeatChange(repeat: ReminderRepeat) = _state.update { it.copy(repeat = repeat) }
    fun onNotesChange(value: String) = _state.update { it.copy(notes = value) }

    fun onDateChange(date: LocalDate) = _state.update {
        val time = it.dueAt.atZone(it.zone).toLocalTime()
        it.copy(dueAt = date.atTime(time).atZone(it.zone).toInstant())
    }

    fun onTimeChange(hour: Int, minute: Int) = _state.update {
        val date = it.dueAt.atZone(it.zone).toLocalDate()
        it.copy(dueAt = date.atTime(LocalTime.of(hour, minute)).atZone(it.zone).toInstant())
    }

    fun save() {
        val current = _state.value
        if (!current.canSave) return
        // La hora puede haber avanzado desde que se abrió la pantalla.
        val now = clock.instant()
        _state.update { it.copy(showErrors = true, now = now) }
        val checked = _state.value
        if (!checked.isValid) return
        val draft = ReminderDraft(
            petId = petId,
            kind = checked.kind ?: return,
            dueAt = checked.dueAt,
            repeat = checked.repeat,
            title = checked.title.trim().ifBlank { null },
            notes = checked.notes.trim().ifBlank { null },
        )
        _state.update { it.copy(isSaving = true, saveError = null) }
        viewModelScope.launch {
            val result = if (reminderId == null) {
                repository.createReminder(draft)
            } else {
                repository.updateReminder(reminderId, draft)
            }
            when (result) {
                is DataResult.Success -> {
                    sync.sync()
                    _state.update { it.copy(isSaving = false, finished = true) }
                }
                is DataResult.Failure -> _state.update { it.copy(isSaving = false, saveError = result.error) }
            }
        }
    }

    fun delete() {
        val id = reminderId ?: return
        if (_state.value.busy) return
        _state.update { it.copy(isDeleting = true, saveError = null) }
        viewModelScope.launch {
            when (val result = repository.deleteReminder(id)) {
                is DataResult.Success -> {
                    sync.sync()
                    _state.update { it.copy(isDeleting = false, finished = true) }
                }
                is DataResult.Failure -> _state.update { it.copy(isDeleting = false, saveError = result.error) }
            }
        }
    }
}
