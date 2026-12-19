package com.patitahub.app.feature.admin

import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.model.AccountType
import com.patitahub.app.testing.FakeCreditsRepository
import com.patitahub.app.testing.MainDispatcherRule
import com.patitahub.app.testing.testAdminUser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AdminUsersViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val ana = testAdminUser("u1", "+59171111111", credits = 2, firstName = "Ana")
    private val vet = testAdminUser("u2", "+59162222222", accountType = "negocio", firstName = "Bruno")
    private val repo = FakeCreditsRepository(users = mutableMapOf(ana.phone to ana, vet.phone to vet))

    @Test
    fun `al abrir lista todas las cuentas`() {
        val vm = AdminUsersViewModel(repo)
        assertEquals(2, vm.state.value.users.size)
        assertEquals("listUsers:", repo.calls.first())
    }

    @Test
    fun `filtrar por tipo de cuenta con contadores`() {
        val vm = AdminUsersViewModel(repo)
        vm.selectType(AccountType.NEGOCIO)
        assertEquals(listOf("u2"), vm.state.value.visibleUsers.map { it.id })
        assertEquals(1, vm.state.value.count(AccountType.USUARIO))
        assertEquals(2, vm.state.value.count(null))
    }

    @Test
    fun `buscar consulta al servidor con el texto`() {
        val vm = AdminUsersViewModel(repo)
        vm.onQueryChange("ana")
        vm.search()
        assertEquals("listUsers:ana", repo.calls.last())
        assertEquals(listOf("u1"), vm.state.value.users.map { it.id })
    }

    @Test
    fun `cantidad invalida no llama al repositorio`() {
        val vm = AdminUsersViewModel(repo)
        vm.openCredits(ana)
        vm.onAmountChange("0")
        vm.requestAdjust(add = true)
        assertTrue(vm.state.value.dialog!!.amountInvalid)
        vm.onAmountChange("150")
        vm.requestAdjust(add = true)
        assertTrue(vm.state.value.dialog!!.amountInvalid)
        assertTrue(repo.calls.none { it.startsWith("adjust") })
    }

    @Test
    fun `sumar menos que la recarga minima no llama al repositorio`() {
        val vm = AdminUsersViewModel(repo)
        vm.openCredits(ana)
        vm.onAmountChange("9")
        vm.requestAdjust(add = true)
        assertTrue(vm.state.value.dialog!!.belowMinTopup)
        assertNull(vm.state.value.dialog!!.confirmAdd)
        // Quitar poco sí se puede (corrección)
        vm.requestAdjust(add = false)
        assertEquals(false, vm.state.value.dialog!!.confirmAdd)
        assertTrue(repo.calls.none { it.startsWith("adjust") })
    }

    @Test
    fun `sumar pide confirmacion y actualiza el saldo en la lista`() {
        val vm = AdminUsersViewModel(repo)
        vm.openCredits(ana)
        vm.onAmountChange("15a")
        vm.requestAdjust(add = true)
        assertEquals(true, vm.state.value.dialog!!.confirmAdd)
        assertTrue(repo.calls.none { it.startsWith("adjust") })
        vm.confirmAdjust()
        assertTrue("adjust:u1:15" in repo.calls)
        assertNull(vm.state.value.dialog)
        assertEquals(17, vm.state.value.users.first { it.id == "u1" }.credits)
        assertEquals(AdminUsersMessage.Updated("Ana Usuario", 17), vm.state.value.message)
    }

    @Test
    fun `quitar mas de lo que tiene muestra el error y deja el dialogo`() {
        val vm = AdminUsersViewModel(repo)
        vm.openCredits(ana)
        vm.onAmountChange("3")
        vm.requestAdjust(add = false)
        vm.confirmAdjust()
        assertEquals(AdminUsersMessage.Failure(DataError.INSUFFICIENT_CREDITS), vm.state.value.message)
        assertNull(vm.state.value.dialog!!.confirmAdd)
        assertEquals(2, vm.state.value.users.first { it.id == "u1" }.credits)
    }

    @Test
    fun `error al cargar y reintentar`() {
        repo.failWith = DataError.NETWORK
        val vm = AdminUsersViewModel(repo)
        assertEquals(DataError.NETWORK, vm.state.value.loadError)
        vm.search()
        assertNull(vm.state.value.loadError)
        assertEquals(2, vm.state.value.users.size)
    }
}
