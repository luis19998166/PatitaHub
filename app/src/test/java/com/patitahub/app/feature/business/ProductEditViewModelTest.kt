package com.patitahub.app.feature.business

import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.model.Product
import com.patitahub.app.testing.FakeBusinessRepository
import com.patitahub.app.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ProductEditViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repo = FakeBusinessRepository()
    private val photos = FakePhotos()

    private fun vm(productId: String? = null) = ProductEditViewModel(repo, photos).also { it.start(productId) }

    @Test
    fun `parsePrice acepta coma o punto y rechaza lo invalido`() {
        assertEquals(85.5, parsePrice("85,50")!!, 0.0)
        assertEquals(85.5, parsePrice("85.5")!!, 0.0)
        assertEquals(0.0, parsePrice("0")!!, 0.0)
        assertEquals(100000.0, parsePrice("100000")!!, 0.0)
        assertNull(parsePrice(""))
        assertNull(parsePrice("100000,01"))
        assertNull(parsePrice("1,234"))
        assertNull(parsePrice("-5"))
        assertNull(parsePrice("abc"))
        assertNull(parsePrice("1,2,3"))
    }

    @Test
    fun `formatPrice usa coma decimal`() {
        assertEquals("85,50", formatPrice(85.5))
        assertEquals("0,00", formatPrice(0.0))
    }

    @Test
    fun `sin Pro no se puede guardar`() = runTest {
        repo.business = expiredProBusiness()
        val vm = vm()
        assertFalse(vm.state.value.hasPro)
        vm.onNameChange("Alimento")
        vm.onPriceChange("10")
        vm.save()
        assertFalse(repo.calls.contains("saveProduct"))
    }

    @Test
    fun `validaciones de nombre, marca y precio`() = runTest {
        repo.business = proBusiness()
        val vm = vm()
        vm.onNameChange("A")
        vm.onBrandChange("m".repeat(61))
        vm.onPriceChange("abc")
        vm.save()
        val errors = vm.state.value.errors
        assertTrue(errors.name && errors.brand && errors.price)
        assertFalse(repo.calls.contains("saveProduct"))
    }

    @Test
    fun `guardar un producto nuevo llama a saveProduct sin id`() = runTest {
        repo.business = proBusiness()
        val vm = vm()
        vm.onNameChange(" Alimento ")
        vm.onBrandChange("  ")
        vm.onPriceChange("85,50")
        vm.onAvailableChange(false)
        vm.save()
        assertTrue(vm.state.value.saved)
        val product = repo.products.single()
        assertEquals("Alimento", product.name)
        assertNull(product.brand)
        assertEquals(85.5, product.priceBs, 0.0)
        assertFalse(product.available)
    }

    @Test
    fun `al editar carga el producto y guarda con su id`() = runTest {
        repo.business = proBusiness()
        repo.products += Product("p9", "Collar", "Pet", 20.0, "product/c.jpg", true)
        val vm = vm("p9")
        val form = vm.state.value.form
        assertEquals("Collar", form.name)
        assertEquals("20,00", form.price)
        assertEquals("product/c.jpg", form.photoKey)

        vm.onPriceChange("25.5")
        vm.save()
        assertTrue(vm.state.value.saved)
        assertEquals(1, repo.products.size)
        assertEquals(25.5, repo.products.single().priceBs, 0.0)
        assertEquals("p9", repo.products.single().id)
    }

    @Test
    fun `producto inexistente da NOT_FOUND`() = runTest {
        repo.business = proBusiness()
        assertEquals(DataError.NOT_FOUND, vm("nope").state.value.loadError)
    }

    @Test
    fun `error del repositorio al guardar se muestra`() = runTest {
        repo.business = proBusiness()
        val vm = vm()
        vm.onNameChange("Alimento")
        vm.onPriceChange("10")
        repo.failWith = DataError.NETWORK
        vm.save()
        assertEquals(DataError.NETWORK, vm.state.value.saveError)
        assertFalse(vm.state.value.saved)
    }

    @Test
    fun `borrar llama a deleteProduct y cierra`() = runTest {
        repo.business = proBusiness()
        repo.products += Product("p9", "Collar", null, 20.0)
        val vm = vm("p9")
        vm.delete()
        assertTrue(vm.state.value.saved)
        assertTrue(repo.products.isEmpty())
    }

    @Test
    fun `producto nuevo no puede borrarse`() = runTest {
        repo.business = proBusiness()
        val vm = vm()
        vm.delete()
        assertFalse(repo.calls.contains("deleteProduct"))
    }

    @Test
    fun `subir foto guarda la clave`() = runTest {
        repo.business = proBusiness()
        val vm = vm()
        vm.onPhotoPicked("content://foto")
        assertEquals("logo/new.jpg", vm.state.value.form.photoKey)
        vm.removePhoto()
        assertNull(vm.state.value.form.photoKey)
    }
}
