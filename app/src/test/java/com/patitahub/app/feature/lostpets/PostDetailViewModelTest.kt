package com.patitahub.app.feature.lostpets

import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.core.model.PostStatus
import com.patitahub.app.feature.business.FakePhotos
import com.patitahub.app.testing.FakePostsRepository
import com.patitahub.app.testing.MainDispatcherRule
import com.patitahub.app.testing.testPostDetail
import com.patitahub.app.testing.testSighting
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PostDetailViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repo = FakePostsRepository()
    private val clock = Clock.fixed(Instant.parse("2026-12-10T15:00:00Z"), ZoneOffset.UTC)

    private fun vm(id: String = "p1") = PostDetailViewModel(repo, FakePhotos(), clock).also { it.start(id) }

    @Test
    fun `ajena activa de adopcion no pide avistamientos y se puede contactar`() = runTest {
        repo.details["p1"] = testPostDetail(kind = PostKind.ADOPTION)
        val state = vm().state.value
        assertEquals(listOf("detail:p1"), repo.calls)
        assertTrue(state.canContact)
        assertFalse(state.canReportSighting)
        assertFalse(state.canResolve)
        assertTrue(state.sightings.isEmpty())
    }

    @Test
    fun `ajena perdida activa permite avisar y solo muestra mis avisos`() = runTest {
        repo.details["p1"] = testPostDetail()
        repo.sightingsByPost["p1"] = listOf(testSighting("s1", isMine = true), testSighting("s2", isMine = false))
        val state = vm().state.value
        assertTrue(state.canReportSighting)
        assertEquals(listOf("s1"), state.sightings.map { it.id })
    }

    @Test
    fun `propia perdida muestra todos los avistamientos y permite marcar`() = runTest {
        repo.details["p1"] = testPostDetail(isMine = true)
        repo.sightingsByPost["p1"] = listOf(testSighting("s1"), testSighting("s2"))
        val state = vm().state.value
        assertEquals(2, state.sightings.size)
        assertTrue(state.canResolve)
        assertFalse(state.canContact)
        assertFalse(state.canReportSighting)
    }

    @Test
    fun `activa con fecha pasada cuenta como vencida y se puede marcar`() = runTest {
        repo.details["p1"] = testPostDetail(isMine = true).copy(expiresAtRaw = "2026-12-01T00:00:00+00:00")
        val state = vm().state.value
        assertEquals(PostStatus.EXPIRED, state.status)
        assertTrue(state.canResolve)
    }

    @Test
    fun `ajena vencida no se puede contactar ni avisar`() = runTest {
        repo.details["p1"] = testPostDetail().copy(expiresAtRaw = "2026-12-01T00:00:00+00:00")
        val state = vm().state.value
        assertFalse(state.canContact)
        assertFalse(state.canReportSighting)
    }

    @Test
    fun `no disponible cuando el detalle es null`() = runTest {
        val state = vm("nope").state.value
        assertTrue(state.unavailable)
        assertNull(state.post)
        assertFalse(state.isLoading)
    }

    @Test
    fun `error y reintentar`() = runTest {
        repo.details["p1"] = testPostDetail()
        repo.failWith = DataError.NETWORK
        val vm = vm()
        assertEquals(DataError.NETWORK, vm.state.value.error)
        vm.refresh()
        assertNull(vm.state.value.error)
        assertNotNull(vm.state.value.post)
    }

    @Test
    fun `marcar resuelta recarga y avisa`() = runTest {
        repo.details["p1"] = testPostDetail(isMine = true)
        val vm = vm()
        vm.resolve()
        val state = vm.state.value
        assertEquals(PostStatus.RESOLVED, state.status)
        assertEquals(PostKind.LOST, state.resolvedKind)
        assertFalse(state.isResolving)
        assertFalse(state.canResolve)
        assertEquals(1, repo.calls.count { it == "resolve:p1" })
        assertEquals(2, repo.calls.count { it == "detail:p1" })
        vm.consumeResolved()
        assertNull(vm.state.value.resolvedKind)
    }

    @Test
    fun `marcar con la publicacion ya cerrada muestra POST_CLOSED`() = runTest {
        repo.details["p1"] = testPostDetail(isMine = true)
        val vm = vm()
        repo.failWith = DataError.POST_CLOSED
        vm.resolve()
        assertEquals(DataError.POST_CLOSED, vm.state.value.resolveError)
        assertNull(vm.state.value.resolvedKind)
        assertFalse(vm.state.value.isResolving)
    }

    @Test
    fun `doble toque en marcar hace una sola llamada`() = runTest {
        repo.details["p1"] = testPostDetail(isMine = true)
        val vm = vm()
        vm.resolve()
        vm.resolve() // ya quedó resuelta: no se puede volver a marcar
        assertEquals(1, repo.calls.count { it == "resolve:p1" })
    }

    @Test
    fun `no dueno no puede marcar`() = runTest {
        repo.details["p1"] = testPostDetail(isMine = false)
        val vm = vm()
        vm.resolve()
        assertTrue(repo.calls.none { it.startsWith("resolve") })
    }
}
