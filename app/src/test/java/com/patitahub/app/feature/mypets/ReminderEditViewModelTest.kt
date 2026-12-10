package com.patitahub.app.feature.mypets

import androidx.lifecycle.SavedStateHandle
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.model.ReminderKind
import com.patitahub.app.core.model.ReminderRepeat
import com.patitahub.app.core.reminders.ReminderSync
import com.patitahub.app.testing.FakePetsRepository
import com.patitahub.app.testing.FakeReminderScheduler
import com.patitahub.app.testing.MainDispatcherRule
import com.patitahub.app.testing.testPet
import com.patitahub.app.testing.testReminder
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ReminderEditViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val clock = Clock.fixed(FakePetsRepository.NOW, ZoneOffset.UTC)
    private val scheduler = FakeReminderScheduler()
    private val repo = FakePetsRepository(pets = listOf(testPet()))

    private fun vm(reminderId: String? = null): ReminderEditViewModel {
        val args = mutableMapOf<String, Any?>("petId" to "pet-a")
        if (reminderId != null) args["reminderId"] = reminderId
        return ReminderEditViewModel(SavedStateHandle(args), repo, ReminderSync(repo, scheduler, clock), clock)
    }

    @Test
    fun `alta arranca manana a las 9 sin tipo y sin repeticion`() {
        val state = vm().state.value
        assertEquals(Instant.parse("2026-12-11T09:00:00Z"), state.dueAt)
        assertNull(state.kind)
        assertEquals(ReminderRepeat.NONE, state.repeat)
        assertFalse(state.isEditing)
    }

    @Test
    fun `alta valida crea con los datos correctos y sincroniza`() = runTest {
        val viewModel = vm()
        viewModel.onKindChange(ReminderKind.VACCINE)
        viewModel.onTitleChange("  Antirrábica  ")
        viewModel.onDateChange(LocalDate.parse("2026-12-24"))
        viewModel.onTimeChange(18, 30)
        viewModel.onRepeatChange(ReminderRepeat.YEARLY)
        viewModel.save()
        val created = repo.reminders.single()
        assertEquals("pet-a", created.petId)
        assertEquals(ReminderKind.VACCINE, created.kind)
        assertEquals("Antirrábica", created.title)
        assertEquals(Instant.parse("2026-12-24T18:30:00Z"), created.dueAt)
        assertEquals(ReminderRepeat.YEARLY, created.repeat)
        assertNull(created.notes)
        assertTrue(viewModel.state.value.finished)
        assertEquals(1, scheduler.scheduled.size)
    }

    @Test
    fun `sin tipo no guarda y muestra el error`() = runTest {
        val viewModel = vm()
        viewModel.save()
        val state = viewModel.state.value
        assertTrue(state.showErrors)
        assertTrue(state.kindMissing)
        assertTrue(repo.reminders.isEmpty())
        assertFalse(state.finished)
    }

    @Test
    fun `fecha pasada en alta no guarda`() = runTest {
        val viewModel = vm()
        viewModel.onKindChange(ReminderKind.BATH)
        viewModel.onDateChange(LocalDate.parse("2026-12-09"))
        viewModel.save()
        assertTrue(viewModel.state.value.dueInPast)
        assertTrue(repo.reminders.isEmpty())
    }

    @Test
    fun `titulo y notas demasiado largos no guardan`() = runTest {
        val viewModel = vm()
        viewModel.onKindChange(ReminderKind.OTHER)
        viewModel.onTitleChange("x".repeat(61))
        viewModel.save()
        assertTrue(viewModel.state.value.titleTooLong)
        assertTrue(repo.reminders.isEmpty())
        viewModel.onTitleChange("x".repeat(60))
        viewModel.onNotesChange("y".repeat(301))
        viewModel.save()
        assertFalse(viewModel.state.value.titleTooLong)
        assertTrue(viewModel.state.value.notesTooLong)
        assertTrue(repo.reminders.isEmpty())
    }

    @Test
    fun `edicion precarga, permite fecha pasada y actualiza`() = runTest {
        repo.reminders += testReminder("r1", kind = "bano", dueAt = "2026-12-01T10:00:00Z", repeat = "mensual", title = "Baño")
        val viewModel = vm("r1")
        val loaded = viewModel.state.value
        assertTrue(loaded.isEditing)
        assertFalse(loaded.isLoading)
        assertEquals(ReminderKind.BATH, loaded.kind)
        assertEquals("Baño", loaded.title)
        assertEquals(ReminderRepeat.MONTHLY, loaded.repeat)
        assertEquals(Instant.parse("2026-12-01T10:00:00Z"), loaded.dueAt)

        viewModel.onTitleChange("Baño con champú")
        viewModel.save()
        val updated = repo.reminders.single()
        assertEquals("Baño con champú", updated.title)
        assertEquals(Instant.parse("2026-12-01T10:00:00Z"), updated.dueAt)
        assertTrue(viewModel.state.value.finished)
        assertTrue(repo.calls.contains("updateReminder:r1"))
        // Se sincronizó, pero una fecha pasada no se notifica (buildSchedule solo programa futuros).
        assertTrue(repo.calls.contains("reminders:null"))
        assertTrue(scheduler.scheduled.isEmpty())
    }

    @Test
    fun `edicion de uno inexistente muestra no encontrado`() = runTest {
        val state = vm("nope").state.value
        assertTrue(state.notFound)
        assertFalse(state.isLoading)
    }

    @Test
    fun `edicion con error de carga permite reintentar`() = runTest {
        repo.reminders += testReminder("r1")
        repo.failWith = DataError.NETWORK
        val viewModel = vm("r1")
        assertEquals(DataError.NETWORK, viewModel.state.value.loadError)
        viewModel.retry()
        assertNull(viewModel.state.value.loadError)
        assertEquals(ReminderKind.VACCINE, viewModel.state.value.kind)
    }

    @Test
    fun `borrar elimina, sincroniza y termina`() = runTest {
        repo.reminders += testReminder("r1")
        val viewModel = vm("r1")
        viewModel.delete()
        assertTrue(repo.reminders.isEmpty())
        assertTrue(viewModel.state.value.finished)
        assertTrue(scheduler.scheduled.isEmpty())
    }

    @Test
    fun `LIMIT_REACHED se muestra y no termina`() = runTest {
        repo.reminderLimit = 0
        val viewModel = vm()
        viewModel.onKindChange(ReminderKind.CHECKUP)
        viewModel.save()
        val state = viewModel.state.value
        assertEquals(DataError.LIMIT_REACHED, state.saveError)
        assertFalse(state.finished)
        assertFalse(state.isSaving)
    }
}
