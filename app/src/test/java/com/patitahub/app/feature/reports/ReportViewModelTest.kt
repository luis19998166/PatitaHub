package com.patitahub.app.feature.reports

import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.model.ReportReason
import com.patitahub.app.core.model.ReportTarget
import com.patitahub.app.testing.FakeReportsRepository
import com.patitahub.app.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ReportViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repo = FakeReportsRepository()
    private val vm = ReportViewModel(repo)

    @Test
    fun `abrir arranca limpio con el contenido elegido`() {
        vm.open(ReportTarget.BUSINESS, "biz-1")
        val state = vm.state.value
        assertTrue(state.isOpen)
        assertEquals(ReportTarget.BUSINESS, state.target)
        assertEquals("biz-1", state.targetId)
        assertNull(state.reason)
    }

    @Test
    fun `sin motivo no envia y muestra el error`() = runTest {
        vm.open(ReportTarget.POST, "p1")
        vm.send()
        assertTrue(vm.state.value.showErrors && vm.state.value.reasonMissing)
        assertTrue(repo.sent.isEmpty())
    }

    @Test
    fun `detalle largo no envia`() = runTest {
        vm.open(ReportTarget.POST, "p1")
        vm.selectReason(ReportReason.SPAM)
        vm.onDetailChange("x".repeat(REPORT_DETAIL_MAX + 1))
        vm.send()
        assertTrue(vm.state.value.detailTooLong)
        assertTrue(repo.sent.isEmpty())
    }

    @Test
    fun `envia y muestra el agradecimiento`() = runTest {
        vm.open(ReportTarget.SIGHTING, "s1")
        vm.selectReason(ReportReason.FAKE)
        vm.onDetailChange("  Foto de internet ")
        vm.send()
        assertEquals(ReportOutcome.SENT, vm.state.value.outcome)
        assertEquals(Triple(ReportTarget.SIGHTING, "s1", ReportReason.FAKE), repo.sent.single())
        assertEquals("  Foto de internet ", repo.details.single())
    }

    @Test
    fun `reportar dos veces avisa que ya lo habia reportado`() = runTest {
        repeat(2) {
            vm.open(ReportTarget.POST, "p1")
            vm.selectReason(ReportReason.SPAM)
            vm.send()
        }
        assertEquals(ReportOutcome.ALREADY_REPORTED, vm.state.value.outcome)
    }

    @Test
    fun `error de la BD se muestra y se puede reintentar`() = runTest {
        repo.failWith = DataError.NOT_ALLOWED
        vm.open(ReportTarget.POST, "p1")
        vm.selectReason(ReportReason.OTHER)
        vm.send()
        assertEquals(DataError.NOT_ALLOWED, vm.state.value.error)
        assertNull(vm.state.value.outcome)
        vm.send()
        assertEquals(ReportOutcome.SENT, vm.state.value.outcome)
    }

    @Test
    fun `a un negocio no se le ofrece ya se resolvio`() {
        assertFalse(ReportReason.ALREADY_RESOLVED in ReportTarget.BUSINESS.reasons())
        assertTrue(ReportReason.ALREADY_RESOLVED in ReportTarget.POST.reasons())
        assertEquals(ReportReason.entries.size, ReportTarget.SIGHTING.reasons().size)
    }

    @Test
    fun `cerrar oculta el dialogo`() {
        vm.open(ReportTarget.POST, "p1")
        vm.dismiss()
        assertFalse(vm.state.value.isOpen)
    }
}
