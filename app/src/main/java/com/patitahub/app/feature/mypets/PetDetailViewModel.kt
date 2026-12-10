package com.patitahub.app.feature.mypets

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.Extension
import com.patitahub.app.core.model.Pet
import com.patitahub.app.core.model.PetLimits
import com.patitahub.app.core.model.Reminder
import com.patitahub.app.core.model.ReminderDone
import com.patitahub.app.core.pets.PetsRepository
import com.patitahub.app.core.reminders.ReminderSync
import com.patitahub.app.feature.business.PhotoUploader
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Máximo de hechos visibles en la ficha. */
const val PET_HISTORY_MAX = 20

/** Edad aproximada de la mascota. */
sealed interface PetAge {
    data object LessThanMonth : PetAge
    data class Months(val count: Int) : PetAge
    data class Years(val count: Int) : PetAge
}

/** Edad aproximada a [today]: años si cumplió uno, si no meses, si no "menos de un mes". */
fun approxAge(birthDate: LocalDate, today: LocalDate): PetAge {
    if (birthDate.isAfter(today)) return PetAge.LessThanMonth
    val period = Period.between(birthDate, today)
    return when {
        period.years >= 1 -> PetAge.Years(period.years)
        period.months >= 1 -> PetAge.Months(period.months)
        else -> PetAge.LessThanMonth
    }
}

private val DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** `10/12/2026` en la zona indicada. */
fun formatDate(instant: Instant, zone: ZoneId): String = DATE_FORMAT.format(instant.atZone(zone))

fun formatDate(date: LocalDate): String = DATE_FORMAT.format(date)

/** Aviso de "hecho": [next] es la próxima fecha si el recordatorio se repite. */
data class DoneEvent(val next: Instant?)

data class PetDetailUiState(
    val isLoading: Boolean = true,
    val loaded: Boolean = false,
    val error: DataError? = null,
    val notFound: Boolean = false,
    val pet: Pet? = null,
    val reminders: List<Reminder> = emptyList(),
    val history: List<ReminderDone> = emptyList(),
    val limits: PetLimits? = null,
    val now: Instant = Instant.EPOCH,
    val today: LocalDate = LocalDate.of(1970, 1, 1),
    val completingId: String? = null,
    val doneEvent: DoneEvent? = null,
    val actionError: DataError? = null,
    val showExtend: Boolean = false,
    val isBuying: Boolean = false,
    val extendError: DataError? = null,
    /** Evento de un solo uso: ir a la pantalla de alta de recordatorio. */
    val goToAddReminder: Boolean = false,
)

@HiltViewModel
class PetDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: PetsRepository,
    private val sync: ReminderSync,
    private val photos: PhotoUploader,
    private val clock: Clock,
) : ViewModel() {

    private val petId: String = savedStateHandle.get<String>("petId").orEmpty()

    private val _state = MutableStateFlow(PetDetailUiState())
    val state: StateFlow<PetDetailUiState> = _state.asStateFlow()

    private var job: Job? = null

    val zone: ZoneId get() = clock.zone

    init {
        refresh()
    }

    fun mediaUrl(key: String): String = photos.urlFor(key)

    /** Seguro de llamar varias veces (la pantalla lo hace en cada ON_RESUME). */
    fun refresh() {
        job?.cancel()
        _state.update { it.copy(isLoading = !it.loaded, error = null) }
        job = viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val (pet, reminders, history, limits) = coroutineScope {
            val p = async { repository.pet(petId) }
            val r = async { repository.reminders(petId) }
            val h = async { repository.history(petId) }
            val l = async { repository.limits() }
            Loaded(p.await(), r.await(), h.await(), l.await())
        }
        val failure = listOf(pet, reminders, history, limits).filterIsInstance<DataResult.Failure>().firstOrNull()
        if (failure != null) {
            _state.update { it.copy(isLoading = false, error = if (it.loaded) null else failure.error) }
            return
        }
        val petValue = (pet as DataResult.Success).value
        val now = clock.instant()
        if (petValue == null) {
            _state.update { it.copy(isLoading = false, loaded = true, notFound = true, pet = null, now = now) }
            return
        }
        val remindersValue = (reminders as DataResult.Success).value
            .sortedBy { it.dueAt ?: Instant.MAX }
        val historyValue = (history as DataResult.Success).value
            .sortedByDescending { it.doneAt ?: Instant.MIN }
            .take(PET_HISTORY_MAX)
        _state.update {
            it.copy(
                isLoading = false, loaded = true, error = null, notFound = false,
                pet = petValue, reminders = remindersValue, history = historyValue,
                limits = (limits as DataResult.Success).value,
                now = now, today = now.atZone(clock.zone).toLocalDate(),
            )
        }
    }

    private data class Loaded(
        val pet: DataResult<Pet?>,
        val reminders: DataResult<List<Reminder>>,
        val history: DataResult<List<ReminderDone>>,
        val limits: DataResult<PetLimits>,
    )

    /** Marca como hecho; un segundo toque mientras corre se ignora. */
    fun complete(reminderId: String) {
        if (_state.value.completingId != null) return
        _state.update { it.copy(completingId = reminderId, actionError = null) }
        viewModelScope.launch {
            when (val result = repository.completeReminder(reminderId)) {
                is DataResult.Success -> {
                    sync.sync()
                    load()
                    _state.update { it.copy(completingId = null, doneEvent = DoneEvent(result.value?.dueAt)) }
                }
                is DataResult.Failure ->
                    _state.update { it.copy(completingId = null, actionError = result.error) }
            }
        }
    }

    /** "Agregar recordatorio": con cupo navega; sin cupo ofrece ampliar con créditos. */
    fun requestAddReminder() {
        val limits = _state.value.limits ?: return
        if (limits.canAddReminder) {
            _state.update { it.copy(goToAddReminder = true) }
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
            when (val result = repository.buyExtension(Extension.REMINDERS)) {
                is DataResult.Success -> {
                    val limits = repository.limits()
                    _state.update {
                        it.copy(
                            isBuying = false,
                            showExtend = false,
                            limits = (limits as? DataResult.Success)?.value ?: it.limits,
                            goToAddReminder = true,
                        )
                    }
                }
                is DataResult.Failure -> _state.update { it.copy(isBuying = false, extendError = result.error) }
            }
        }
    }

    fun consumeDone() = _state.update { it.copy(doneEvent = null) }
    fun consumeActionError() = _state.update { it.copy(actionError = null) }
    fun consumeGoToAdd() = _state.update { it.copy(goToAddReminder = false) }
}
