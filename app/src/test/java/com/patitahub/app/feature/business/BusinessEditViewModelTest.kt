package com.patitahub.app.feature.business

import com.patitahub.app.core.config.MapConfig
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.core.model.BusinessType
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

class BusinessEditViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repo = FakeBusinessRepository()
    private val plaza = MapConfig.DEFAULT.zoneCenter
    private val inZone = LatLng(-17.76, -63.19)
    private val outsideZone = LatLng(-17.5, -63.18)

    private fun vm(location: FakeLocation = FakeLocation(permission = false)) =
        BusinessEditViewModel(repo, FakeConfig(), location)

    @Test
    fun `sin negocio arranca vacio y centrado en la plaza`() = runTest {
        val state = vm().state.value
        assertFalse(state.isLoading)
        assertNull(state.existing)
        assertEquals("", state.name)
        assertEquals(plaza, state.center)
        assertFalse(state.showReviewWarning)
    }

    @Test
    fun `sin negocio y con ubicacion dentro de la zona arranca en el usuario`() = runTest {
        val state = vm(FakeLocation(true, inZone)).state.value
        assertEquals(inZone, state.center)
    }

    @Test
    fun `ubicacion del usuario fuera de la zona no se usa al arrancar`() = runTest {
        assertEquals(plaza, vm(FakeLocation(true, outsideZone)).state.value.center)
    }

    @Test
    fun `con negocio carga sus datos y avisa que cambiar vuelve a revision`() = runTest {
        repo.business = testBusiness(name = "Vet Uno", type = "tienda", status = "verificado", lat = -17.79, lng = -63.2)
        val state = vm().state.value
        assertEquals("Vet Uno", state.name)
        assertEquals(BusinessType.SHOP, state.type)
        assertEquals(LatLng(-17.79, -63.2), state.center)
        assertTrue(state.showReviewWarning)
    }

    @Test
    fun `negocio pendiente no muestra el aviso de revision`() = runTest {
        repo.business = testBusiness(status = "pendiente")
        assertFalse(vm().state.value.showReviewWarning)
    }

    @Test
    fun `nombre invalido no guarda y marca el error`() = runTest {
        val vm = vm()
        vm.onNameChange("A")
        vm.save()
        assertTrue(vm.state.value.nameError)
        assertFalse(repo.calls.contains("create"))
        vm.onNameChange("x".repeat(81))
        vm.save()
        assertFalse(repo.calls.contains("create"))
    }

    @Test
    fun `punto fuera de la zona no guarda`() = runTest {
        val vm = vm()
        vm.onNameChange("Vet Nueva")
        vm.onCenterChange(outsideZone)
        vm.save()
        assertTrue(vm.state.value.zoneError)
        assertFalse(repo.calls.contains("create"))
    }

    @Test
    fun `guardar un negocio nuevo llama a create con los datos elegidos`() = runTest {
        val vm = vm()
        vm.onNameChange("  Vet Nueva ")
        vm.onTypeChange(BusinessType.SHOP)
        vm.onCenterChange(inZone)
        vm.save()
        assertTrue(vm.state.value.saved)
        assertEquals(listOf("myBusiness", "create"), repo.calls)
        assertEquals("Vet Nueva", repo.business?.name)
        assertEquals("tienda", repo.business?.typeDb)
        assertEquals(inZone.lat, repo.business?.lat ?: 0.0, 0.0)
    }

    @Test
    fun `guardar un negocio existente llama a update`() = runTest {
        repo.business = testBusiness(name = "Vet Uno")
        val vm = vm()
        vm.onNameChange("Vet Renombrada")
        vm.save()
        assertTrue(vm.state.value.saved)
        assertTrue(repo.calls.contains("update"))
        assertFalse(repo.calls.contains("create"))
        assertEquals("Vet Renombrada", repo.business?.name)
    }

    @Test
    fun `error de la BD se muestra y no cierra la pantalla`() = runTest {
        val vm = vm()
        vm.onNameChange("Vet Nueva")
        repo.failWith = DataError.OUTSIDE_ZONE
        vm.save()
        assertEquals(DataError.OUTSIDE_ZONE, vm.state.value.saveError)
        assertFalse(vm.state.value.saved)
        assertFalse(vm.state.value.isSaving)
    }

    @Test
    fun `usar mi ubicacion mueve el mapa`() = runTest {
        val vm = vm(FakeLocation(true, inZone))
        val before = vm.state.value.recenterVersion
        vm.useMyLocation()
        assertEquals(inZone, vm.state.value.center)
        assertTrue(vm.state.value.recenterVersion > before)
    }

    @Test
    fun `usar mi ubicacion sin permiso o sin senal avisa`() = runTest {
        val noPermission = vm(FakeLocation(false, inZone))
        noPermission.useMyLocation()
        assertEquals(LocationNotice.NO_PERMISSION, noPermission.state.value.locationNotice)

        val noSignal = vm(FakeLocation(true, null))
        noSignal.useMyLocation()
        assertEquals(LocationNotice.UNAVAILABLE, noSignal.state.value.locationNotice)
    }

    @Test
    fun `error al cargar el negocio se puede reintentar`() = runTest {
        repo.failWith = DataError.NETWORK
        val vm = vm()
        assertEquals(DataError.NETWORK, vm.state.value.loadError)
        vm.load()
        assertNull(vm.state.value.loadError)
    }
}
