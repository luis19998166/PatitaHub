package com.patitahub.app.feature.business

import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.model.Product
import com.patitahub.app.testing.FakeBusinessRepository
import com.patitahub.app.testing.FakeCreditsRepository
import com.patitahub.app.testing.MainDispatcherRule
import com.patitahub.app.testing.testBusiness
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MyBusinessAndStockViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repo = FakeBusinessRepository()
    private val credits = FakeCreditsRepository()

    // --- Mi negocio ---

    @Test
    fun `sin negocio carga vacio`() = runTest {
        val vm = MyBusinessViewModel(repo, credits)
        vm.refresh()
        val state = vm.state.value
        assertTrue(state.loaded)
        assertFalse(state.isLoading)
        assertNull(state.business)
        assertNull(state.error)
    }

    @Test
    fun `con negocio lo muestra y al volver recarga los cambios`() = runTest {
        repo.business = testBusiness(name = "Vet Uno")
        val vm = MyBusinessViewModel(repo, credits)
        vm.refresh()
        assertEquals("Vet Uno", vm.state.value.business?.name)

        repo.business = testBusiness(name = "Vet Dos", status = "verificado")
        vm.refresh()
        assertEquals("Vet Dos", vm.state.value.business?.name)
    }

    @Test
    fun `error de carga se muestra y reintentar lo resuelve`() = runTest {
        repo.failWith = DataError.NETWORK
        val vm = MyBusinessViewModel(repo, credits)
        vm.refresh()
        assertEquals(DataError.NETWORK, vm.state.value.error)
        assertFalse(vm.state.value.loaded)

        vm.refresh()
        assertNull(vm.state.value.error)
        assertTrue(vm.state.value.loaded)
    }

    // --- Comprar Pro con créditos (D-037) ---

    private fun verifiedWith(balance: Int) {
        repo.business = testBusiness(status = "verificado")
        repo.ownerCredits = balance
        credits.credits = balance
    }

    @Test
    fun `carga saldo y precio del Pro`() = runTest {
        verifiedWith(60)
        val vm = MyBusinessViewModel(repo, credits)
        vm.refresh()
        val s = vm.state.value
        assertEquals(60, s.credits)
        assertEquals(50, s.proOffer?.costCredits)
        assertTrue(s.canBuyPro)
        assertEquals(0, s.missingCredits)
    }

    @Test
    fun `negocio pendiente no puede comprar Pro`() = runTest {
        repo.business = testBusiness(status = "pendiente")
        credits.credits = 100
        val vm = MyBusinessViewModel(repo, credits)
        vm.refresh()
        assertFalse(vm.state.value.canBuyPro)
        vm.requestBuyPro()
        assertFalse(vm.state.value.confirmBuy)
    }

    @Test
    fun `con saldo insuficiente avisa cuanto falta`() = runTest {
        verifiedWith(20)
        val vm = MyBusinessViewModel(repo, credits)
        vm.refresh()
        assertEquals(30, vm.state.value.missingCredits)
    }

    @Test
    fun `comprar pide confirmacion, cobra y activa el Pro`() = runTest {
        verifiedWith(50)
        val vm = MyBusinessViewModel(repo, credits)
        vm.refresh()
        vm.requestBuyPro()
        assertTrue(vm.state.value.confirmBuy)
        assertFalse(repo.calls.contains("buyPro"))

        credits.credits = 0 // lo que la BD deja después del cobro
        vm.confirmBuyPro()
        val s = vm.state.value
        assertTrue(repo.calls.contains("buyPro"))
        assertFalse(s.confirmBuy)
        assertFalse(s.isBuying)
        assertNotNull(s.boughtUntil)
        assertTrue(s.business!!.isPro())
        assertEquals(0, s.credits)
    }

    @Test
    fun `si la BD rechaza la compra muestra el error`() = runTest {
        verifiedWith(50)
        repo.ownerCredits = 0 // la BD tiene menos saldo que la pantalla
        val vm = MyBusinessViewModel(repo, credits)
        vm.refresh()
        vm.requestBuyPro()
        vm.confirmBuyPro()
        assertEquals(DataError.INSUFFICIENT_CREDITS, vm.state.value.buyError)
        assertNull(vm.state.value.boughtUntil)
        assertFalse(vm.state.value.business!!.isPro())
    }

    // --- Stock ---

    private fun stockVm() = StockViewModel(repo, FakePhotos())

    @Test
    fun `stock sin negocio no pide productos`() = runTest {
        val vm = stockVm()
        vm.refresh()
        assertNull(vm.state.value.business)
        assertFalse(vm.state.value.hasPro)
        assertFalse(repo.calls.contains("myProducts"))
    }

    @Test
    fun `stock sin Pro vigente bloquea`() = runTest {
        repo.business = expiredProBusiness()
        val vm = stockVm()
        vm.refresh()
        assertNotNull(vm.state.value.business)
        assertFalse(vm.state.value.hasPro)
        assertFalse(repo.calls.contains("myProducts"))
    }

    @Test
    fun `stock con Pro lista los productos`() = runTest {
        repo.business = proBusiness()
        repo.products += Product("p1", "Alimento", "Dogui", 85.5)
        val vm = stockVm()
        vm.refresh()
        assertTrue(vm.state.value.hasPro)
        assertEquals(listOf("p1"), vm.state.value.products.map { it.id })
    }

    @Test
    fun `error al cargar el stock se muestra`() = runTest {
        repo.business = proBusiness()
        val vm = stockVm()
        vm.refresh()
        repo.failWith = DataError.NETWORK
        // el primer llamado (myBusiness) falla
        vm.refresh()
        assertEquals(DataError.NETWORK, vm.state.value.error)
    }

    @Test
    fun `cambiar disponibilidad guarda en el repositorio`() = runTest {
        repo.business = proBusiness()
        repo.products += Product("p1", "Alimento", null, 10.0, available = true)
        val vm = stockVm()
        vm.refresh()
        vm.setAvailable("p1", false)
        assertFalse(vm.state.value.products.single().available)
        assertFalse(repo.products.single().available)
        assertNull(vm.state.value.actionError)
    }

    @Test
    fun `si falla el switch de disponible se revierte y muestra el error`() = runTest {
        repo.business = proBusiness()
        repo.products += Product("p1", "Alimento", null, 10.0, available = true)
        val vm = stockVm()
        vm.refresh()
        repo.failWith = DataError.REQUIRES_PRO
        vm.setAvailable("p1", false)
        assertTrue(vm.state.value.products.single().available)
        assertEquals(DataError.REQUIRES_PRO, vm.state.value.actionError)
    }
}
