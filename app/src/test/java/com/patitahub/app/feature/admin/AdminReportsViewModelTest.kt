package com.patitahub.app.feature.admin

import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.model.ReportTarget
import com.patitahub.app.feature.business.FakePhotos
import com.patitahub.app.testing.FakeReportsRepository
import com.patitahub.app.testing.MainDispatcherRule
import com.patitahub.app.testing.testReportedItem
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AdminReportsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `carga la bandeja`() = runTest {
        val repo = FakeReportsRepository(listOf(testReportedItem(), testReportedItem("negocio", "biz-1", "Vete", false, 1)))
        val vm = AdminReportsViewModel(repo, FakePhotos())
        assertFalse(vm.state.value.isLoading)
        assertEquals(2, vm.state.value.items.size)
    }

    @Test
    fun `error al cargar y reintentar`() = runTest {
        val repo = FakeReportsRepository(listOf(testReportedItem()))
        repo.failWith = DataError.NETWORK
        val vm = AdminReportsViewModel(repo, FakePhotos())
        assertEquals(DataError.NETWORK, vm.state.value.loadError)
        vm.refresh()
        assertNull(vm.state.value.loadError)
        assertEquals(1, vm.state.value.items.size)
    }

    @Test
    fun `restaurar pide confirmacion, resuelve y saca de la lista`() = runTest {
        val item = testReportedItem()
        val repo = FakeReportsRepository(listOf(item))
        val vm = AdminReportsViewModel(repo, FakePhotos())
        vm.ask(item, hide = false)
        assertEquals(PendingResolution(item, false), vm.state.value.pending)
        assertTrue(repo.resolved.isEmpty())
        vm.confirm()
        assertEquals(Triple(ReportTarget.POST, "post-1", false), repo.resolved.single())
        assertTrue(vm.state.value.items.isEmpty())
        assertNull(vm.state.value.pending)
        assertEquals(AdminReportsMessage.Resolved(hidden = false), vm.state.value.message)
    }

    @Test
    fun `ocultar y cancelar`() = runTest {
        val item = testReportedItem("avistamiento", "s1", "Avistamiento", false, 1)
        val repo = FakeReportsRepository(listOf(item))
        val vm = AdminReportsViewModel(repo, FakePhotos())
        vm.ask(item, hide = true)
        vm.cancel()
        assertNull(vm.state.value.pending)
        vm.ask(item, hide = true)
        vm.confirm()
        assertEquals(Triple(ReportTarget.SIGHTING, "s1", true), repo.resolved.single())
    }

    @Test
    fun `si falla queda en la lista con el error`() = runTest {
        val item = testReportedItem()
        val repo = FakeReportsRepository(listOf(item))
        val vm = AdminReportsViewModel(repo, FakePhotos())
        repo.failWith = DataError.NOT_ALLOWED
        vm.ask(item, hide = true)
        vm.confirm()
        assertEquals(1, vm.state.value.items.size)
        assertEquals(AdminReportsMessage.Failure(DataError.NOT_ALLOWED), vm.state.value.message)
    }
}
