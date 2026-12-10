package com.patitahub.app.feature.mypets

import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.reminders.ReminderSync
import com.patitahub.app.feature.business.FakePhotos
import com.patitahub.app.testing.FakePetsRepository
import com.patitahub.app.testing.FakeReminderScheduler
import com.patitahub.app.testing.MainDispatcherRule
import com.patitahub.app.testing.testPet
import com.patitahub.app.testing.testReminder
import java.time.Clock
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MyPetsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val clock = Clock.fixed(FakePetsRepository.NOW, ZoneOffset.UTC)
    private val scheduler = FakeReminderScheduler()

    private fun repo(
        petLimit: Int = 2,
        credits: Int = 0,
        pets: List<com.patitahub.app.core.model.Pet> = listOf(testPet("pet-a", "Michi"), testPet("pet-b", "Firu", "perro")),
    ) = FakePetsRepository(
        pets = pets,
        reminders = listOf(
            testReminder("r3", "pet-a", dueAt = "2026-12-30T10:00:00Z"),
            testReminder("r1", "pet-b", dueAt = "2026-12-01T10:00:00Z"),
            testReminder("r2", "pet-a", kind = "bano", dueAt = "2026-12-20T10:00:00Z"),
        ),
        petLimit = petLimit,
        credits = credits,
    )

    private fun vm(repo: FakePetsRepository) =
        MyPetsViewModel(repo, ReminderSync(repo, scheduler, clock), FakePhotos(), clock)

    @Test
    fun `carga mascotas, proximos ordenados y uso`() = runTest {
        val state = vm(repo()).state.value
        assertFalse(state.isLoading)
        assertNull(state.error)
        assertEquals(listOf("Michi", "Firu"), state.pets.map { it.name })
        assertEquals(listOf("r1", "r2", "r3"), state.upcoming.map { it.reminder.id })
        assertEquals("Firu", state.upcoming.first().petName)
        assertTrue(state.isOverdue(state.upcoming.first()))
        assertFalse(state.isOverdue(state.upcoming[1]))
        assertEquals("r2", state.nextFor("pet-a")?.reminder?.id)
        assertNull(state.nextFor("otra"))
        assertEquals(2, state.limits?.petsUsed)
        assertEquals(3, state.limits?.remindersUsed)
    }

    @Test
    fun `solo muestra los 5 mas proximos`() = runTest {
        val r = repo()
        r.reminderLimit = 20
        repeat(5) { r.reminders += testReminder("x$it", "pet-a", dueAt = "2027-01-0${it + 1}T10:00:00Z") }
        assertEquals(5, vm(r).state.value.upcoming.size)
        assertEquals(8, vm(r).state.value.reminders.size)
    }

    @Test
    fun `error de red muestra error y retry recupera`() = runTest {
        val r = repo()
        r.failWith = DataError.NETWORK
        val vm = vm(r)
        assertEquals(DataError.NETWORK, vm.state.value.error)
        assertFalse(vm.state.value.isLoading)
        vm.retry()
        assertNull(vm.state.value.error)
        assertEquals(2, vm.state.value.pets.size)
    }

    @Test
    fun `un fallo al refrescar con datos no tira la pantalla`() = runTest {
        val r = repo()
        val vm = vm(r)
        r.failWith = DataError.NETWORK
        vm.refresh()
        assertNull(vm.state.value.error)
        assertEquals(2, vm.state.value.pets.size)
    }

    @Test
    fun `marcar hecho completa, recarga y sincroniza`() = runTest {
        val r = repo()
        val vm = vm(r)
        vm.complete("r1")
        assertTrue("complete:r1" in r.calls)
        assertEquals(listOf("r2", "r3"), vm.state.value.upcoming.map { it.reminder.id })
        assertEquals(2, scheduler.scheduled.size)
    }

    @Test
    fun `si marcar hecho falla avisa con el error`() = runTest {
        val r = repo()
        val vm = vm(r)
        r.failWith = DataError.NETWORK
        vm.complete("r1")
        assertEquals(DataError.NETWORK, vm.state.value.completeError)
        assertEquals(3, vm.state.value.reminders.size)
        vm.onCompleteErrorShown()
        assertNull(vm.state.value.completeError)
    }

    @Test
    fun `agregar con cupo libre pide navegar`() = runTest {
        val vm = vm(repo(petLimit = 3))
        vm.onAddPetClick()
        assertTrue(vm.state.value.addPetRequested)
        assertFalse(vm.state.value.showExtend)
        vm.onAddPetHandled()
        assertFalse(vm.state.value.addPetRequested)
    }

    @Test
    fun `agregar sin cupo abre el dialogo`() = runTest {
        val vm = vm(repo(petLimit = 2))
        vm.onAddPetClick()
        assertTrue(vm.state.value.showExtend)
        assertFalse(vm.state.value.addPetRequested)
        vm.dismissExtend()
        assertFalse(vm.state.value.showExtend)
    }

    @Test
    fun `confirmar sin creditos muestra INSUFFICIENT_CREDITS en el dialogo`() = runTest {
        val vm = vm(repo(credits = 0))
        vm.onAddPetClick()
        vm.confirmExtend()
        assertEquals(DataError.INSUFFICIENT_CREDITS, vm.state.value.extendError)
        assertTrue(vm.state.value.showExtend)
        assertFalse(vm.state.value.isBuying)
        assertFalse(vm.state.value.addPetRequested)
    }

    @Test
    fun `confirmar con creditos amplia el cupo y navega`() = runTest {
        val r = repo(credits = 1)
        val vm = vm(r)
        vm.onAddPetClick()
        vm.confirmExtend()
        assertEquals(3, r.petLimit)
        assertEquals(3, vm.state.value.limits?.petsLimit)
        assertTrue(vm.state.value.limits?.canAddPet == true)
        assertFalse(vm.state.value.showExtend)
        assertTrue(vm.state.value.addPetRequested)
        assertNotNull(vm.state.value.limits)
    }
}
