package com.patitahub.app.feature.mypets

import androidx.lifecycle.SavedStateHandle
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.reminders.ReminderSync
import com.patitahub.app.feature.business.FakePhotos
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PetDetailViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val clock = Clock.fixed(FakePetsRepository.NOW, ZoneOffset.UTC)
    private val scheduler = FakeReminderScheduler()

    private fun vm(repo: FakePetsRepository, petId: String = "pet-a") = PetDetailViewModel(
        SavedStateHandle(mapOf("petId" to petId)),
        repo,
        ReminderSync(repo, scheduler, clock),
        FakePhotos(),
        clock,
    )

    @Test
    fun `carga datos, recordatorios ordenados e historial`() = runTest {
        val repo = FakePetsRepository(
            pets = listOf(testPet()),
            reminders = listOf(
                testReminder("r2", dueAt = "2026-12-25T10:00:00Z"),
                testReminder("r1", dueAt = "2026-12-05T10:00:00Z"),
            ),
        )
        repo.completeReminder("r2")
        repo.reminders += testReminder("r3", dueAt = "2026-12-30T10:00:00Z")
        val state = vm(repo).state.value
        assertFalse(state.isLoading)
        assertEquals("Michi", state.pet?.name)
        assertEquals(listOf("r1", "r3"), state.reminders.map { it.id })
        assertEquals(1, state.history.size)
        assertNotNull(state.limits)
        assertEquals(LocalDate.parse("2026-12-10"), state.today)
    }

    @Test
    fun `mascota inexistente queda como no encontrada`() = runTest {
        val state = vm(FakePetsRepository(), "nope").state.value
        assertTrue(state.notFound)
        assertNull(state.pet)
        assertNull(state.error)
    }

    @Test
    fun `error muestra reintentar y refresh recupera`() = runTest {
        val repo = FakePetsRepository(pets = listOf(testPet()))
        repo.failWith = DataError.NETWORK
        val viewModel = vm(repo)
        assertEquals(DataError.NETWORK, viewModel.state.value.error)
        assertNull(viewModel.state.value.pet)
        viewModel.refresh()
        assertNull(viewModel.state.value.error)
        assertEquals("Michi", viewModel.state.value.pet?.name)
    }

    @Test
    fun `hecho de una vez sale de la lista, entra al historial y sincroniza`() = runTest {
        val repo = FakePetsRepository(pets = listOf(testPet()), reminders = listOf(testReminder("r1")))
        val viewModel = vm(repo)
        viewModel.complete("r1")
        val state = viewModel.state.value
        assertTrue(state.reminders.isEmpty())
        assertEquals(1, state.history.size)
        assertNotNull(state.doneEvent)
        assertNull(state.doneEvent?.next)
        assertNull(state.completingId)
        assertTrue(scheduler.scheduled.isEmpty())
        viewModel.consumeDone()
        assertNull(viewModel.state.value.doneEvent)
    }

    @Test
    fun `hecho semanal queda con nueva fecha y avisa la proxima`() = runTest {
        val repo = FakePetsRepository(
            pets = listOf(testPet()),
            reminders = listOf(testReminder("r1", dueAt = "2026-12-20T13:00:00Z", repeat = "semanal")),
        )
        val viewModel = vm(repo)
        viewModel.complete("r1")
        val state = viewModel.state.value
        assertEquals(1, state.reminders.size)
        assertEquals(Instant.parse("2026-12-27T13:00:00Z"), state.reminders.single().dueAt)
        assertEquals(Instant.parse("2026-12-27T13:00:00Z"), state.doneEvent?.next)
        assertEquals(1, state.history.size)
        assertEquals(1, scheduler.scheduled.size)
    }

    @Test
    fun `fallo al marcar hecho muestra el error y no avisa`() = runTest {
        val repo = FakePetsRepository(pets = listOf(testPet()), reminders = listOf(testReminder("r1")))
        val viewModel = vm(repo)
        repo.failWith = DataError.NETWORK
        viewModel.complete("r1")
        val state = viewModel.state.value
        assertEquals(DataError.NETWORK, state.actionError)
        assertNull(state.doneEvent)
        assertNull(state.completingId)
        assertEquals(1, state.reminders.size)
    }

    @Test
    fun `agregar con cupo navega`() = runTest {
        val repo = FakePetsRepository(pets = listOf(testPet()))
        val viewModel = vm(repo)
        viewModel.requestAddReminder()
        assertTrue(viewModel.state.value.goToAddReminder)
        assertFalse(viewModel.state.value.showExtend)
        viewModel.consumeGoToAdd()
        assertFalse(viewModel.state.value.goToAddReminder)
    }

    @Test
    fun `agregar sin cupo abre el dialogo`() = runTest {
        val repo = FakePetsRepository(pets = listOf(testPet()), reminders = listOf(testReminder()), reminderLimit = 1)
        val viewModel = vm(repo)
        viewModel.requestAddReminder()
        assertTrue(viewModel.state.value.showExtend)
        assertFalse(viewModel.state.value.goToAddReminder)
        viewModel.dismissExtend()
        assertFalse(viewModel.state.value.showExtend)
    }

    @Test
    fun `ampliar sin creditos muestra INSUFFICIENT_CREDITS y deja el dialogo`() = runTest {
        val repo = FakePetsRepository(
            pets = listOf(testPet()), reminders = listOf(testReminder()), reminderLimit = 1, credits = 0,
        )
        val viewModel = vm(repo)
        viewModel.requestAddReminder()
        viewModel.confirmExtend()
        val state = viewModel.state.value
        assertEquals(DataError.INSUFFICIENT_CREDITS, state.extendError)
        assertTrue(state.showExtend)
        assertFalse(state.isBuying)
        assertFalse(state.goToAddReminder)
    }

    @Test
    fun `ampliar con creditos sube el limite y navega`() = runTest {
        val repo = FakePetsRepository(
            pets = listOf(testPet()), reminders = listOf(testReminder()), reminderLimit = 1, credits = 2,
        )
        val viewModel = vm(repo)
        viewModel.requestAddReminder()
        viewModel.confirmExtend()
        val state = viewModel.state.value
        assertEquals(4, state.limits?.remindersLimit)
        assertEquals(1, state.limits?.credits)
        assertFalse(state.showExtend)
        assertTrue(state.goToAddReminder)
    }

    @Test
    fun `edad aproximada`() {
        val today = LocalDate.parse("2026-12-10")
        assertEquals(PetAge.Years(2), approxAge(LocalDate.parse("2024-11-01"), today))
        assertEquals(PetAge.Years(1), approxAge(LocalDate.parse("2025-12-10"), today))
        assertEquals(PetAge.Months(5), approxAge(LocalDate.parse("2026-07-01"), today))
        assertEquals(PetAge.Months(1), approxAge(LocalDate.parse("2026-11-10"), today))
        assertEquals(PetAge.LessThanMonth, approxAge(LocalDate.parse("2026-11-20"), today))
        assertEquals(PetAge.LessThanMonth, approxAge(LocalDate.parse("2027-01-01"), today))
    }
}
