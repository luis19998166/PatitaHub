package com.patitahub.app.feature.admin

import com.patitahub.app.core.data.DataError
import com.patitahub.app.testing.FakeCreditsRepository
import com.patitahub.app.testing.MainDispatcherRule
import com.patitahub.app.testing.testAdminUser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AdminCreditsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repo = FakeCreditsRepository()

    private fun vm(credits: Int = 3): AdminCreditsViewModel {
        repo.users["+59171234567"] = testAdminUser(phone = "+59171234567", credits = credits)
        return AdminCreditsViewModel(repo)
    }

    private fun AdminCreditsViewModel.found(amount: String = "5") {
        onPhoneChange("71234567")
        search()
        onAmountChange(amount)
    }

    private fun adjustCalls() = repo.calls.filter { it.startsWith("adjust") }

    @Test
    fun `celular invalido no llama al repo`() {
        val vm = vm()
        vm.onPhoneChange("12345")
        vm.search()
        assertTrue(vm.state.value.phoneInvalid)
        assertTrue(repo.calls.isEmpty())
    }

    @Test
    fun `celular con espacios se normaliza`() {
        val vm = vm()
        vm.onPhoneChange(" 7123 4567 ")
        vm.search()
        assertEquals(listOf("findUser:+59171234567"), repo.calls)
        assertNotNull(vm.state.value.user)
    }

    @Test
    fun `no encontrado`() {
        val vm = vm()
        vm.onPhoneChange("60000000")
        vm.search()
        assertTrue(vm.state.value.notFound)
        assertNull(vm.state.value.user)
    }

    @Test
    fun `error de busqueda avisa`() {
        val vm = vm()
        repo.failWith = DataError.NETWORK
        vm.onPhoneChange("71234567")
        vm.search()
        assertEquals(AdminCreditsMessage.Failure(DataError.NETWORK), vm.state.value.message)
        assertFalse(vm.state.value.isSearching)
    }

    @Test
    fun `sumar actualiza saldo y limpia campos`() {
        val vm = vm(3)
        vm.found("5")
        vm.onNoteChange("promo")
        vm.requestAdjust(add = true)
        assertEquals(PendingAdjust(true, 5), vm.state.value.pending)
        assertTrue(adjustCalls().isEmpty()) // falta confirmar
        vm.confirmAdjust()
        assertEquals(listOf("adjust:u1:5"), adjustCalls())
        val s = vm.state.value
        assertEquals(8, s.user?.credits)
        assertEquals("", s.amount)
        assertEquals("", s.note)
        assertEquals(AdminCreditsMessage.Updated(8), s.message)
        assertFalse(s.isActing)
    }

    @Test
    fun `quitar resta del saldo`() {
        val vm = vm(10)
        vm.found("4")
        vm.requestAdjust(add = false)
        vm.confirmAdjust()
        assertEquals(listOf("adjust:u1:-4"), adjustCalls())
        assertEquals(6, vm.state.value.user?.credits)
    }

    @Test
    fun `cancelar no llama al repo`() {
        val vm = vm()
        vm.found()
        vm.requestAdjust(true)
        vm.cancelAdjust()
        vm.confirmAdjust()
        assertTrue(adjustCalls().isEmpty())
    }

    @Test
    fun `cantidades invalidas no llaman al repo`() {
        val vm = vm()
        vm.found()
        listOf("0", "101", "", "abc").forEach { text ->
            vm.onAmountChange(text)
            vm.requestAdjust(true)
            assertTrue("'$text'", vm.state.value.amountInvalid)
            assertNull(vm.state.value.pending)
            vm.confirmAdjust()
        }
        assertTrue(adjustCalls().isEmpty())
    }

    @Test
    fun `quitar mas de lo que tiene muestra el error de la BD`() {
        val vm = vm(2)
        vm.found("5")
        vm.requestAdjust(false)
        vm.confirmAdjust()
        assertEquals(AdminCreditsMessage.Failure(DataError.INSUFFICIENT_CREDITS), vm.state.value.message)
        assertEquals(2, vm.state.value.user?.credits)
        assertFalse(vm.state.value.isActing)
    }

    @Test
    fun `doble confirmacion hace una sola llamada`() {
        val vm = vm()
        vm.found()
        vm.requestAdjust(true)
        vm.confirmAdjust()
        vm.confirmAdjust()
        assertEquals(1, adjustCalls().size)
    }

    @Test
    fun `cambiar el celular limpia el usuario`() {
        val vm = vm()
        vm.found()
        assertNotNull(vm.state.value.user)
        vm.onPhoneChange("71234568")
        assertNull(vm.state.value.user)
        assertEquals("", vm.state.value.amount)
        vm.requestAdjust(true)
        assertTrue(adjustCalls().isEmpty())
    }

    @Test
    fun `nota larga se ignora y la cantidad solo admite digitos`() {
        val vm = vm()
        vm.onNoteChange("x".repeat(201))
        assertEquals("", vm.state.value.note)
        vm.onAmountChange("1a2")
        assertEquals("12", vm.state.value.amount)
    }
}
