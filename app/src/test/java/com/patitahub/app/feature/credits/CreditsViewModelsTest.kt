package com.patitahub.app.feature.credits

import com.patitahub.app.core.data.DataError
import com.patitahub.app.testing.FakeCreditsRepository
import com.patitahub.app.testing.MainDispatcherRule
import com.patitahub.app.testing.testTransaction
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class CreditsViewModelsTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repo = FakeCreditsRepository()

    @Test
    fun `saldo carga bien`() {
        repo.credits = 7
        val vm = CreditsBalanceViewModel(repo)
        vm.refresh()
        assertEquals(7, vm.state.value.balance)
        assertFalse(vm.state.value.isLoading)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `saldo con error y reintentar`() {
        repo.credits = 3
        repo.failWith = DataError.NETWORK
        val vm = CreditsBalanceViewModel(repo)
        vm.refresh()
        assertEquals(DataError.NETWORK, vm.state.value.error)
        assertNull(vm.state.value.balance)
        vm.refresh()
        assertNull(vm.state.value.error)
        assertEquals(3, vm.state.value.balance)
    }

    @Test
    fun `historial carga saldo y movimientos`() {
        repo.credits = 4
        repo.transactions = listOf(testTransaction(2, -1, 4, "mascota_perdida"), testTransaction(1, 5, 5))
        val state = CreditHistoryViewModel(repo).state.value
        assertEquals(4, state.balance)
        assertEquals(listOf(2L, 1L), state.transactions.map { it.id })
        assertFalse(state.isLoading)
        assertNull(state.error)
    }

    @Test
    fun `historial vacio`() {
        val state = CreditHistoryViewModel(repo).state.value
        assertEquals(0, state.balance)
        assertEquals(emptyList<Any>(), state.transactions)
    }

    @Test
    fun `historial con error y reintentar`() {
        repo.failWith = DataError.NETWORK
        val vm = CreditHistoryViewModel(repo)
        assertEquals(DataError.NETWORK, vm.state.value.error)
        assertFalse(vm.state.value.isLoading)
        repo.credits = 2
        vm.load()
        assertNull(vm.state.value.error)
        assertEquals(2, vm.state.value.balance)
    }

    @Test
    fun `formato de fecha en la zona indicada`() {
        val instant = Instant.parse("2026-12-10T14:30:00Z")
        assertEquals("10/12/2026 14:30", formatDateTime(instant, ZoneOffset.UTC))
        assertEquals("10/12/2026 10:30", formatDateTime(instant, ZoneId.of("America/La_Paz")))
    }

    @Test
    fun `formato de monto con signo`() {
        assertEquals("+5", formatSignedAmount(5))
        assertEquals("−2", formatSignedAmount(-2))
        assertEquals("0", formatSignedAmount(0))
    }

    @Test
    fun `motivo desconocido no rompe`() {
        assertNull(testTransaction(1, 1, 1, reason = "otra_cosa").reason)
    }
}
