package com.patitahub.app.feature.business

import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.media.MediaError
import com.patitahub.app.core.media.MediaKind
import com.patitahub.app.core.media.MediaResult
import com.patitahub.app.core.model.AccentColor
import com.patitahub.app.testing.FakeBusinessRepository
import com.patitahub.app.testing.MainDispatcherRule
import com.patitahub.app.testing.testBusiness
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BusinessProEditViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repo = FakeBusinessRepository()
    private val photos = FakePhotos()

    private fun vm() = BusinessProEditViewModel(repo, photos)

    @Test
    fun `sin Pro vigente no se puede editar ni guardar`() = runTest {
        repo.business = expiredProBusiness()
        val vm = vm()
        assertFalse(vm.state.value.hasPro)
        vm.onDescriptionChange("hola")
        vm.save()
        assertFalse(repo.calls.contains("updatePro"))
        assertFalse(vm.state.value.saved)
    }

    @Test
    fun `sin Pro tampoco sube fotos`() = runTest {
        repo.business = testBusiness()
        val vm = vm()
        vm.onPhotoPicked(MediaKind.LOGO, "content://foto")
        assertTrue(photos.uploads.isEmpty())
    }

    @Test
    fun `con Pro carga los datos actuales en el formulario`() = runTest {
        repo.business = proBusiness().copy(
            contactPhone = "+59171234567", description = "Desc", accentColorKey = "azul", logoKey = "logo/a.jpg",
        )
        val form = vm().state.value.form
        assertEquals("+59171234567", form.phone)
        assertEquals("Desc", form.description)
        assertEquals(AccentColor.AZUL, form.accent)
        assertEquals("logo/a.jpg", form.logoKey)
    }

    @Test
    fun `validaciones de telefono, textos y enlaces`() = runTest {
        val bad = ProForm(
            phone = "12345",
            description = "x".repeat(501),
            hours = "y".repeat(201),
            facebook = "http://facebook.com/x",
            instagram = "https://instagram.com/con espacio",
        ).validate()
        assertTrue(bad.phone && bad.description && bad.hours && bad.facebook && bad.instagram)

        val good = ProForm(
            phone = "71234567",
            facebook = "https://www.facebook.com/mivet",
            instagram = "https://instagram.com/mivet",
        ).validate()
        assertFalse(good.hasAny)
        assertFalse(ProForm().validate().hasAny) // todo es opcional
        assertTrue(ProForm(facebook = "https://evil.com/facebook.com/x").validate().facebook)
        assertTrue(ProForm(instagram = "https://m.instagram.com/x").validate().instagram)
    }

    @Test
    fun `datos invalidos no se guardan`() = runTest {
        repo.business = proBusiness()
        val vm = vm()
        vm.onPhoneChange("123")
        vm.save()
        assertTrue(vm.state.value.errors.phone)
        assertFalse(repo.calls.contains("updatePro"))
    }

    @Test
    fun `guardar normaliza el telefono, vacia a null y llama a updatePro`() = runTest {
        repo.business = proBusiness()
        val vm = vm()
        vm.onPhoneChange("712 34567".replace(" ", ""))
        vm.onHoursChange("  Lun a Sab 8:00-20:00 ")
        vm.onAccentChange(AccentColor.VERDE)
        vm.onFacebookChange("https://facebook.com/mivet")
        vm.save()
        assertTrue(vm.state.value.saved)
        val saved = repo.business!!
        assertEquals("+59171234567", saved.contactPhone)
        assertEquals("Lun a Sab 8:00-20:00", saved.openingHours)
        assertNull(saved.description)
        assertNull(saved.instagramUrl)
        assertEquals("verde", saved.accentColorKey)
        assertEquals("https://facebook.com/mivet", saved.facebookUrl)
    }

    @Test
    fun `error del repositorio se muestra`() = runTest {
        repo.business = proBusiness()
        val vm = vm()
        repo.failWith = DataError.REQUIRES_PRO
        // el primer llamado que falla es updatePro (la carga ya ocurrio)
        vm.save()
        assertEquals(DataError.REQUIRES_PRO, vm.state.value.saveError)
        assertFalse(vm.state.value.saved)
    }

    @Test
    fun `subir logo guarda la clave y se puede quitar`() = runTest {
        repo.business = proBusiness()
        val vm = vm()
        vm.onPhotoPicked(MediaKind.LOGO, "content://foto")
        assertEquals(listOf(MediaKind.LOGO to "content://foto"), photos.uploads)
        assertEquals("logo/new.jpg", vm.state.value.form.logoKey)
        assertNull(vm.state.value.uploading)

        vm.removePhoto(MediaKind.LOGO)
        assertNull(vm.state.value.form.logoKey)
    }

    @Test
    fun `falla la subida de portada y se muestra el error`() = runTest {
        repo.business = proBusiness()
        photos.result = MediaResult.Failure(MediaError.TOO_LARGE)
        val vm = vm()
        vm.onPhotoPicked(MediaKind.COVER, "content://foto")
        assertEquals(MediaError.TOO_LARGE, vm.state.value.photoError)
        assertNull(vm.state.value.form.coverKey)
    }
}
