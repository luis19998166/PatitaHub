package com.patitahub.app.feature.mypets

import androidx.lifecycle.SavedStateHandle
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.media.MediaError
import com.patitahub.app.core.media.MediaKind
import com.patitahub.app.core.media.MediaResult
import com.patitahub.app.core.model.PetSex
import com.patitahub.app.core.model.Species
import com.patitahub.app.core.reminders.ReminderSync
import com.patitahub.app.feature.business.FakePhotos
import com.patitahub.app.testing.FakePetsRepository
import com.patitahub.app.testing.FakeReminderScheduler
import com.patitahub.app.testing.MainDispatcherRule
import com.patitahub.app.testing.testPet
import com.patitahub.app.testing.testReminder
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PetEditViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val clock = Clock.fixed(FakePetsRepository.NOW, ZoneOffset.UTC)
    private val scheduler = FakeReminderScheduler()
    private val photos = FakePhotos()

    private fun vm(repo: FakePetsRepository, petId: String? = null) = PetEditViewModel(
        SavedStateHandle(if (petId == null) emptyMap() else mapOf("petId" to petId)),
        repo,
        photos,
        ReminderSync(repo, scheduler, clock),
        clock,
    )

    private fun PetEditViewModel.fill() {
        onNameChange("  Luna  ")
        onSpeciesChange(Species.DOG)
    }

    @Test
    fun `alta valida crea y devuelve el id`() = runTest {
        val repo = FakePetsRepository()
        val vm = vm(repo)
        vm.fill()
        vm.onBreedChange(" Mestiza ")
        vm.onSexChange(PetSex.FEMALE)
        vm.onBirthDateChange(LocalDate.of(2024, 5, 1))
        vm.onNotesChange("  Tímida  ")
        vm.save()
        val state = vm.state.value
        assertEquals("pet-1", state.savedId)
        assertFalse(state.isSaving)
        val pet = repo.pets.single()
        assertEquals("Luna", pet.name)
        assertEquals("Mestiza", pet.breed)
        assertEquals("Tímida", pet.notes)
        assertEquals(PetSex.FEMALE, pet.sex)
        assertEquals("2024-05-01", pet.birthDateRaw)
    }

    @Test
    fun `nombre vacio o en blanco no guarda y muestra errores`() = runTest {
        val repo = FakePetsRepository()
        val vm = vm(repo)
        vm.onSpeciesChange(Species.CAT)
        assertFalse(vm.state.value.showErrors)
        vm.onNameChange("   ")
        vm.save()
        assertTrue(vm.state.value.showErrors)
        assertFalse(vm.state.value.nameValid)
        assertTrue(repo.pets.isEmpty())
    }

    @Test
    fun `nombre de mas de 40 se rechaza y 40 se acepta`() = runTest {
        val repo = FakePetsRepository()
        val vm = vm(repo)
        vm.fill()
        vm.onNameChange("a".repeat(41))
        vm.save()
        assertTrue(repo.pets.isEmpty())
        vm.onNameChange("a".repeat(40))
        vm.save()
        assertEquals(1, repo.pets.size)
    }

    @Test
    fun `sin especie no guarda`() = runTest {
        val repo = FakePetsRepository()
        val vm = vm(repo)
        vm.onNameChange("Luna")
        assertNull(vm.state.value.species)
        vm.save()
        assertTrue(vm.state.value.speciesMissing)
        assertTrue(repo.pets.isEmpty())
    }

    @Test
    fun `raza de mas de 40 y notas de mas de 500 se rechazan`() = runTest {
        val repo = FakePetsRepository()
        val vm = vm(repo)
        vm.fill()
        vm.onBreedChange("r".repeat(41))
        vm.save()
        assertFalse(vm.state.value.breedValid)
        assertTrue(repo.pets.isEmpty())
        vm.onBreedChange("")
        vm.onNotesChange("n".repeat(501))
        vm.save()
        assertFalse(vm.state.value.notesValid)
        assertTrue(repo.pets.isEmpty())
        vm.onNotesChange("n".repeat(500))
        vm.save()
        assertEquals(1, repo.pets.size)
    }

    @Test
    fun `nacimiento futuro se rechaza, hoy se acepta`() = runTest {
        val repo = FakePetsRepository()
        val vm = vm(repo)
        vm.fill()
        vm.onBirthDateChange(LocalDate.of(2026, 12, 11))
        vm.save()
        assertTrue(vm.state.value.birthInFuture)
        assertTrue(repo.pets.isEmpty())
        vm.onBirthDateChange(LocalDate.of(2026, 12, 10))
        vm.save()
        assertEquals(1, repo.pets.size)
    }

    @Test
    fun `edicion precarga y actualiza`() = runTest {
        val repo = FakePetsRepository(pets = listOf(testPet("pet-a", "Michi", photoKey = "pet/a.jpg")))
        val vm = vm(repo, "pet-a")
        val loaded = vm.state.value
        assertFalse(loaded.isNew)
        assertFalse(loaded.isLoading)
        assertEquals("Michi", loaded.name)
        assertEquals(Species.CAT, loaded.species)
        assertEquals("pet/a.jpg", loaded.photoKey)
        vm.onNameChange("Michu")
        vm.save()
        assertEquals("pet-a", vm.state.value.savedId)
        assertEquals("Michu", repo.pets.single().name)
        assertEquals("pet/a.jpg", repo.pets.single().photoKey)
    }

    @Test
    fun `edicion de mascota inexistente o con error de carga`() = runTest {
        val repo = FakePetsRepository()
        assertTrue(vm(repo, "nada").state.value.notFound)

        repo.failWith = DataError.NETWORK
        val vm = vm(repo, "nada")
        assertEquals(DataError.NETWORK, vm.state.value.loadError)
        vm.retry()
        assertNull(vm.state.value.loadError)
        assertTrue(vm.state.value.notFound)
    }

    @Test
    fun `borrar elimina la mascota sus recordatorios y sincroniza`() = runTest {
        val repo = FakePetsRepository(
            pets = listOf(testPet("pet-a")),
            reminders = listOf(testReminder("r1", "pet-a")),
        )
        val vm = vm(repo, "pet-a")
        vm.delete()
        assertTrue(vm.state.value.deleted)
        assertTrue(repo.pets.isEmpty())
        assertTrue(repo.reminders.isEmpty())
        assertTrue(scheduler.scheduled.isEmpty())
    }

    @Test
    fun `subida de foto ok guarda la clave`() = runTest {
        val vm = vm(FakePetsRepository())
        vm.onPhotoPicked("content://foto")
        assertEquals("logo/new.jpg", vm.state.value.photoKey)
        assertFalse(vm.state.value.isUploading)
        assertEquals(MediaKind.PET to "content://foto", photos.uploads.single())
        vm.removePhoto()
        assertNull(vm.state.value.photoKey)
    }

    @Test
    fun `subida de foto con error la informa y no cambia la clave`() = runTest {
        photos.result = MediaResult.Failure(MediaError.TOO_LARGE)
        val vm = vm(FakePetsRepository())
        vm.onPhotoPicked("content://foto")
        assertEquals(MediaError.TOO_LARGE, vm.state.value.photoError)
        assertNull(vm.state.value.photoKey)
        assertFalse(vm.state.value.isUploading)
    }

    @Test
    fun `LIMIT_REACHED en el alta se muestra`() = runTest {
        val repo = FakePetsRepository(pets = listOf(testPet("a"), testPet("b")), petLimit = 2)
        val vm = vm(repo)
        vm.fill()
        vm.save()
        assertEquals(DataError.LIMIT_REACHED, vm.state.value.saveError)
        assertNull(vm.state.value.savedId)
        assertFalse(vm.state.value.isSaving)
    }
}
