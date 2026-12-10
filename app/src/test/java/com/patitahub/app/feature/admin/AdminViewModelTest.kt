package com.patitahub.app.feature.admin

import com.patitahub.app.core.model.ReportTarget
import com.patitahub.app.testing.FakeReportsRepository
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.model.AdminBusiness
import com.patitahub.app.core.model.BusinessStatus
import com.patitahub.app.testing.FakeBusinessRepository
import com.patitahub.app.testing.MainDispatcherRule
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AdminViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val now = Instant.parse("2026-12-10T12:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val repo = FakeBusinessRepository()
    private val reports = FakeReportsRepository()

    private fun business(id: String, status: String = "pendiente", proUntil: Instant? = null) = AdminBusiness(
        id = id, name = "Negocio $id", typeDb = "tienda", lat = -17.78, lng = -63.18, statusDb = status,
        proUntilRaw = proUntil?.toString(), createdAt = "2026-12-01T10:00:00+00:00",
        owner = AdminBusiness.Owner("Ana", "Pérez", "+59171234567"),
    )

    private fun viewModel() = AdminViewModel(repo, reports, clock)

    @Test
    fun `carga todos con pendientes primero y por nombre`() {
        repo.adminBusinesses += listOf(business("b", "verificado"), business("c"), business("a", "rechazado"), business("d"))
        val state = viewModel().state.value
        assertNull(state.filter)
        assertEquals(listOf("c", "d", "b", "a"), state.businesses.map { it.id })
        assertEquals(2, state.count(BusinessStatus.PENDING))
        assertEquals(4, state.count(null))
        assertFalse(state.isLoading)
    }

    @Test
    fun `filtrar por estado no vuelve a pedir la lista`() {
        repo.adminBusinesses += listOf(business("a"), business("b", "verificado"))
        val vm = viewModel()
        vm.selectFilter(BusinessStatus.VERIFIED)
        assertEquals(listOf("b"), vm.state.value.businesses.map { it.id })
        assertEquals(1, repo.calls.count { it == "list" })
    }

    @Test
    fun `buscar por nombre del negocio, del duenio o celular ignora acentos`() {
        repo.adminBusinesses += listOf(business("a"), business("b", "verificado"))
        val vm = viewModel()
        vm.onQueryChange("NEGOCIO a")
        assertEquals(listOf("a"), vm.state.value.businesses.map { it.id })
        vm.onQueryChange("perez")
        assertEquals(2, vm.state.value.businesses.size)
        vm.onQueryChange("234567")
        assertEquals(2, vm.state.value.businesses.size)
        vm.onQueryChange("nada")
        assertTrue(vm.state.value.businesses.isEmpty())
    }

    @Test
    fun `error al cargar queda en el estado`() {
        repo.failWith = DataError.NETWORK
        val vm = viewModel()
        assertEquals(DataError.NETWORK, vm.state.value.loadError)
        vm.reload()
        assertNull(vm.state.value.loadError)
    }

    @Test
    fun `verificar llama al repo, recarga y avisa`() {
        repo.adminBusinesses += business("a")
        val vm = viewModel()
        vm.verify("a")
        assertTrue("verify:a" in repo.calls)
        assertEquals(BusinessStatus.VERIFIED, vm.state.value.businesses.single().status)
        assertEquals(AdminMessage.Success(AdminMessage.Done.VERIFIED), vm.state.value.message)
        assertFalse(vm.state.value.isActing)
    }

    @Test
    fun `rechazar con motivo vacio o corto no llama al repo`() {
        repo.adminBusinesses += business("a")
        val vm = viewModel()
        assertFalse(vm.reject("a", "  "))
        assertFalse(vm.reject("a", "ab"))
        assertFalse(vm.reject("a", "x".repeat(201)))
        assertTrue(repo.calls.none { it.startsWith("reject") })
    }

    @Test
    fun `rechazar con motivo valido lo manda recortado`() {
        repo.adminBusinesses += business("a")
        val vm = viewModel()
        assertTrue(vm.reject("a", "  Foto falsa  "))
        assertTrue("reject:a:Foto falsa" in repo.calls)
        assertEquals(AdminMessage.Success(AdminMessage.Done.REJECTED), vm.state.value.message)
    }

    @Test
    fun `calculo de Pro desde hoy suma meses`() {
        assertEquals(Instant.parse("2027-03-10T12:00:00Z"), computeProUntil(clock, null, 3))
        assertEquals(Instant.parse("2027-12-10T12:00:00Z"), computeProUntil(clock, null, 12))
    }

    @Test
    fun `calculo de Pro extiende desde el vencimiento vigente`() {
        val current = Instant.parse("2027-01-15T12:00:00Z")
        assertEquals(Instant.parse("2027-02-15T12:00:00Z"), computeProUntil(clock, current, 1))
    }

    @Test
    fun `Pro vencido cuenta desde hoy`() {
        val expired = Instant.parse("2026-01-01T00:00:00Z")
        assertEquals(Instant.parse("2027-01-10T12:00:00Z"), computeProUntil(clock, expired, 1))
    }

    @Test
    fun `calculo de Pro usa la zona del reloj`() {
        val zone = ZoneId.of("America/La_Paz") // UTC-4 todo el año
        val local = Clock.fixed(now, zone)
        val expected = ZonedDateTime.ofInstant(now, zone).plusMonths(6).toInstant()
        assertEquals(expected, computeProUntil(local, null, 6))
    }

    @Test
    fun `dar Pro llama a setPro con fecha`() {
        repo.adminBusinesses += business("a")
        val vm = viewModel()
        vm.grantPro(vm.state.value.businesses.first(), 3)
        assertTrue("setPro:a:true" in repo.calls)
        assertEquals(AdminMessage.Success(AdminMessage.Done.PRO_SET), vm.state.value.message)
        assertEquals(
            Instant.parse("2027-03-10T12:00:00Z"),
            repo.adminBusinesses.first().proUntilRaw?.let(Instant::parse),
        )
    }

    @Test
    fun `quitar Pro manda null`() {
        repo.adminBusinesses += business("a", proUntil = Instant.parse("2027-01-01T00:00:00Z"))
        val vm = viewModel()
        vm.removePro("a")
        assertTrue("setPro:a:false" in repo.calls)
        assertEquals(AdminMessage.Success(AdminMessage.Done.PRO_REMOVED), vm.state.value.message)
    }

    @Test
    fun `un error de la accion se muestra y se puede descartar`() {
        repo.adminBusinesses += business("a")
        val vm = viewModel()
        repo.failWith = DataError.NOT_ALLOWED
        vm.verify("a")
        assertEquals(AdminMessage.Failure(DataError.NOT_ALLOWED), vm.state.value.message)
        assertFalse(vm.state.value.isActing)
        vm.messageShown()
        assertNull(vm.state.value.message)
    }

    @Test
    fun `volver a mostrar un negocio oculto resuelve sus reportes sin ocultar`() {
        repo.adminBusinesses += business("a", "verificado")
        val vm = viewModel()
        vm.selectFilter(BusinessStatus.VERIFIED)
        vm.show("a")
        assertEquals(Triple(ReportTarget.BUSINESS, "a", false), reports.resolved.single())
        assertEquals(AdminMessage.Success(AdminMessage.Done.SHOWN), vm.state.value.message)
    }

    @Test
    fun `formato de fecha dd MM yyyy`() {
        assertEquals("10/12/2026", formatDate(now, ZoneOffset.UTC))
    }
}
