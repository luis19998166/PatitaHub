package com.patitahub.app.feature.lostpets

import com.patitahub.app.core.config.MapConfig
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.core.media.MediaError
import com.patitahub.app.core.media.MediaKind
import com.patitahub.app.core.media.MediaResult
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.feature.business.FakeConfig
import com.patitahub.app.feature.business.FakeLocation
import com.patitahub.app.feature.business.FakePhotos
import com.patitahub.app.testing.FakePostsRepository
import com.patitahub.app.testing.MainDispatcherRule
import com.patitahub.app.testing.testPostDetail
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SightingCreateViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repo = FakePostsRepository()
    private val photos = FakePhotos()
    private val location = FakeLocation()
    private val now = Instant.parse("2026-12-10T15:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)

    private fun vm(id: String = "p1") =
        SightingCreateViewModel(repo, photos, FakeConfig(), location, clock).also { it.start(id) }

    private fun ready(): SightingCreateViewModel {
        repo.details["p1"] = testPostDetail()
        return vm().also { it.onPhotoPicked("content://foto") }
    }

    private fun createdCount() = repo.calls.count { it.startsWith("createSighting") }

    @Test
    fun `carga el destino y centra en el lugar de la publicacion`() = runTest {
        repo.details["p1"] = testPostDetail()
        val state = vm().state.value
        assertTrue(state.canSight)
        assertEquals(LatLng(-17.784, -63.182), state.center)
        assertEquals(now, state.seenAt)
    }

    @Test
    fun `publicacion cerrada no permite avisar`() = runTest {
        repo.details["p1"] = testPostDetail(status = "resuelta")
        val vm = vm()
        assertFalse(vm.state.value.canSight)
        vm.onPhotoPicked("content://foto")
        vm.send()
        assertEquals(0, createdCount())
        assertTrue(photos.uploads.isEmpty())
    }

    @Test
    fun `publicacion vencida o inexistente no permite avisar`() = runTest {
        repo.details["p1"] = testPostDetail().copy(expiresAtRaw = "2026-12-01T00:00:00+00:00")
        assertFalse(vm().state.value.canSight)
        assertFalse(vm("nope").state.value.canSight)
    }

    @Test
    fun `adopcion no permite avisar`() = runTest {
        repo.details["p1"] = testPostDetail(kind = PostKind.ADOPTION)
        assertFalse(vm().state.value.canSight)
    }

    @Test
    fun `error de carga`() = runTest {
        repo.failWith = DataError.NETWORK
        val vm = vm()
        assertEquals(DataError.NETWORK, vm.state.value.loadError)
    }

    @Test
    fun `sin foto no envia`() = runTest {
        repo.details["p1"] = testPostDetail()
        val vm = vm()
        vm.send()
        assertEquals(0, createdCount())
        assertTrue(vm.state.value.photoMissing)
    }

    @Test
    fun `fecha futura no envia`() = runTest {
        val vm = ready()
        vm.onSeenAtChange(now.plusSeconds(3600))
        vm.send()
        assertEquals(0, createdCount())
        assertTrue(vm.state.value.dateError)
    }

    @Test
    fun `fuera de zona no envia`() = runTest {
        val vm = ready()
        vm.onCenterChange(LatLng(0.0, 0.0))
        vm.send()
        assertEquals(0, createdCount())
        assertTrue(vm.state.value.zoneError)
    }

    @Test
    fun `envio correcto arma el draft y termina`() = runTest {
        val vm = ready()
        val point = LatLng(-17.78, -63.19)
        val seen = now.minusSeconds(1800)
        vm.onCenterChange(point)
        vm.onSeenAtChange(seen)
        vm.onCommentChange("  Iba hacia el parque  ")
        vm.send()
        val draft = repo.createdSightings.single()
        assertEquals("p1", draft.postId)
        assertEquals("logo/new.jpg", draft.photoKey)
        assertEquals(point, draft.location)
        assertEquals(seen, draft.seenAt)
        assertEquals("Iba hacia el parque", draft.comment)
        assertEquals(MediaKind.SIGHTING, photos.uploads.single().first)
        assertTrue(vm.state.value.done)
    }

    @Test
    fun `comentario vacio va como null y se limita a 300`() = runTest {
        val vm = ready()
        vm.onCommentChange("   ")
        vm.send()
        assertNull(repo.createdSightings.single().comment)
        vm.onCommentChange("x".repeat(400))
        assertEquals(SIGHTING_COMMENT_MAX, vm.state.value.comment.length)
    }

    @Test
    fun `error de la BD se muestra y no termina`() = runTest {
        val vm = ready()
        repo.failWith = DataError.POST_CLOSED
        vm.send()
        assertEquals(DataError.POST_CLOSED, vm.state.value.sendError)
        assertFalse(vm.state.value.done)
        assertFalse(vm.state.value.isSending)
    }

    @Test
    fun `doble toque en enviar hace una sola llamada`() = runTest {
        val vm = ready()
        vm.send()
        vm.send()
        assertEquals(1, createdCount())
    }

    @Test
    fun `mientras sube la foto no envia`() = runTest {
        repo.details["p1"] = testPostDetail()
        val vm = vm()
        vm.onPhotoPicked("content://foto")
        // Simula una subida en curso: el estado impide enviar.
        assertTrue(vm.state.value.canSend)
        val uploading = vm.state.value.copy(isUploading = true)
        assertFalse(uploading.canSend)
    }

    @Test
    fun `falla la subida de la foto`() = runTest {
        repo.details["p1"] = testPostDetail()
        photos.result = MediaResult.Failure(MediaError.TOO_LARGE)
        val vm = vm()
        vm.onPhotoPicked("content://foto")
        assertEquals(MediaError.TOO_LARGE, vm.state.value.photoError)
        vm.send()
        assertEquals(0, createdCount())
    }

    @Test
    fun `usar mi ubicacion mueve el punto`() = runTest {
        repo.details["p1"] = testPostDetail()
        location.location = LatLng(-17.79, -63.18)
        val vm = vm()
        vm.useMyLocation()
        assertEquals(LatLng(-17.79, -63.18), vm.state.value.center)
    }

    @Test
    fun `combineDateTime une el dia con la hora en la zona`() {
        val day = Instant.parse("2026-12-10T00:00:00Z").toEpochMilli()
        val zone = ZoneOffset.ofHours(-4)
        assertEquals(Instant.parse("2026-12-10T14:30:00Z"), combineDateTime(day, 10, 30, zone))
    }
}
