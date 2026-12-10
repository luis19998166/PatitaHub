package com.patitahub.app.feature.lostpets

import androidx.lifecycle.SavedStateHandle
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.core.media.MediaError
import com.patitahub.app.core.media.MediaKind
import com.patitahub.app.core.media.MediaResult
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.core.model.Species
import com.patitahub.app.core.config.MapConfig
import com.patitahub.app.feature.business.FakeConfig
import com.patitahub.app.feature.business.FakeLocation
import com.patitahub.app.feature.business.FakePhotos
import com.patitahub.app.testing.FakeCreditsRepository
import com.patitahub.app.testing.FakePostsRepository
import com.patitahub.app.testing.MainDispatcherRule
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PostCreateViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val posts = FakePostsRepository(credits = 10)
    private val credits = FakeCreditsRepository(credits = 10)
    private val photos = FakePhotos()
    private val clock = Clock.fixed(Instant.parse("2026-12-10T15:00:00Z"), ZoneOffset.UTC)
    private val plaza = MapConfig.DEFAULT.zoneCenter
    private val inZone = LatLng(-17.76, -63.19)
    private val outsideZone = LatLng(-17.5, -63.18)

    private fun vm(
        kind: PostKind = PostKind.LOST,
        location: FakeLocation = FakeLocation(permission = false),
    ) = PostCreateViewModel(SavedStateHandle(mapOf("kind" to kind.db)), posts, credits, FakeConfig(), location, photos, clock)

    private fun PostCreateViewModel.fillLost() {
        onPhotoPicked("content://foto")
        onSpeciesChange(Species.DOG)
        onNameChange("  Firulais  ")
        onDescriptionChange("  Collar rojo  ")
    }

    private fun PostCreateViewModel.fillAdoption() {
        onPhotoPicked("content://foto")
        onSpeciesChange(Species.CAT)
        onReasonChange("  Nos mudamos  ")
        onApproxAgeChange(" 2 años ")
    }

    @Test
    fun `arranca con costo saldo y centro en la plaza`() = runTest {
        val state = vm().state.value
        assertEquals(2, state.cost)
        assertEquals(10, state.balance)
        assertNull(state.costError)
        assertEquals(plaza, state.center)
        assertEquals(clock.instant(), state.lostAt)
        assertFalse(state.insufficientCredits)
    }

    @Test
    fun `con ubicacion dentro de la zona arranca en el usuario, fuera no`() = runTest {
        assertEquals(inZone, vm(location = FakeLocation(true, inZone)).state.value.center)
        assertEquals(plaza, vm(location = FakeLocation(true, outsideZone)).state.value.center)
    }

    @Test
    fun `publicar perdida OK arma el draft correcto`() = runTest {
        val vm = vm()
        vm.fillLost()
        vm.onCenterChange(inZone)
        vm.publish()
        val draft = posts.created.single()
        assertEquals(PostKind.LOST, draft.kind)
        assertEquals(Species.DOG, draft.species)
        assertEquals("Firulais", draft.petName)
        assertEquals("Collar rojo", draft.description)
        assertEquals(clock.instant(), draft.lostAt)
        assertNull(draft.reason)
        assertNull(draft.approxAge)
        assertEquals(inZone, draft.location)
        assertEquals("logo/new.jpg", draft.photoKey)
        assertEquals(MediaKind.LOST, photos.uploads.single().first)
        assertEquals("post-1", vm.state.value.publishedId)
    }

    @Test
    fun `publicar adopcion OK arma el draft correcto`() = runTest {
        val vm = vm(PostKind.ADOPTION)
        vm.fillAdoption()
        vm.publish()
        val draft = posts.created.single()
        assertEquals(PostKind.ADOPTION, draft.kind)
        assertEquals("Nos mudamos", draft.reason)
        assertEquals("2 años", draft.approxAge)
        assertNull(draft.petName)
        assertNull(draft.description)
        assertNull(draft.lostAt)
        assertEquals(MediaKind.ADOPTION, photos.uploads.single().first)
        assertEquals("post-1", vm.state.value.publishedId)
    }

    @Test
    fun `sin foto no publica`() = runTest {
        val vm = vm()
        vm.onSpeciesChange(Species.DOG)
        vm.onNameChange("Firulais")
        vm.publish()
        assertTrue(posts.created.isEmpty())
        assertTrue(vm.state.value.showErrors)
        assertTrue(vm.state.value.photoMissing)
    }

    @Test
    fun `sin especie no publica`() = runTest {
        val vm = vm()
        vm.onPhotoPicked("content://foto")
        vm.onNameChange("Firulais")
        vm.publish()
        assertTrue(posts.created.isEmpty())
        assertTrue(vm.state.value.speciesMissing)
    }

    @Test
    fun `perdida sin nombre no publica`() = runTest {
        val vm = vm()
        vm.fillLost()
        vm.onNameChange("   ")
        vm.publish()
        assertTrue(posts.created.isEmpty())
        assertFalse(vm.state.value.nameValid)
    }

    @Test
    fun `adopcion sin motivo o con motivo corto no publica`() = runTest {
        val vm = vm(PostKind.ADOPTION)
        vm.fillAdoption()
        vm.onReasonChange("ab")
        vm.publish()
        assertTrue(posts.created.isEmpty())
        assertFalse(vm.state.value.reasonValid)
    }

    @Test
    fun `fecha futura no publica`() = runTest {
        val vm = vm()
        vm.fillLost()
        vm.onLostDateChange(LocalDate.of(2026, 12, 11))
        vm.publish()
        assertTrue(posts.created.isEmpty())
        assertTrue(vm.state.value.lostAtInFuture)
    }

    @Test
    fun `fecha y hora pasadas se combinan en la zona del reloj`() = runTest {
        val vm = vm()
        vm.onLostDateChange(LocalDate.of(2026, 12, 9))
        vm.onLostTimeChange(8, 30)
        assertEquals(Instant.parse("2026-12-09T08:30:00Z"), vm.state.value.lostAt)
        assertFalse(vm.state.value.lostAtInFuture)
    }

    @Test
    fun `fuera de zona no publica`() = runTest {
        val vm = vm()
        vm.fillLost()
        vm.onCenterChange(outsideZone)
        vm.publish()
        assertTrue(posts.created.isEmpty())
        assertFalse(vm.state.value.inZone)
        assertTrue(vm.state.value.showErrors)
    }

    @Test
    fun `saldo insuficiente deshabilita el boton por estado`() = runTest {
        credits.credits = 1
        val state = vm().state.value
        assertTrue(state.insufficientCredits)
        assertFalse(state.canPublish)
    }

    @Test
    fun `si igual se publica sin saldo, el error de la BD llega a la pantalla`() = runTest {
        credits.credits = 10 // la UI cree que alcanza
        posts.credits = 0 // la BD dice que no
        val vm = vm()
        vm.fillLost()
        vm.publish()
        assertEquals(DataError.INSUFFICIENT_CREDITS, vm.state.value.publishError)
        assertNull(vm.state.value.publishedId)
        assertFalse(vm.state.value.isPublishing)
    }

    @Test
    fun `si falla la carga del costo se puede publicar igual`() = runTest {
        posts.failWith = DataError.NETWORK
        val vm = vm()
        assertNull(vm.state.value.cost)
        assertEquals(DataError.NETWORK, vm.state.value.costError)
        assertTrue(vm.state.value.canPublish)
        vm.fillLost()
        vm.publish()
        assertEquals(1, posts.created.size)
    }

    @Test
    fun `error de la BD fuera de zona se muestra`() = runTest {
        val vm = vm()
        vm.fillLost()
        posts.failWith = DataError.OUTSIDE_ZONE
        vm.publish()
        assertEquals(DataError.OUTSIDE_ZONE, vm.state.value.publishError)
    }

    @Test
    fun `doble toque llama create una sola vez`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val slowPosts = object : com.patitahub.app.core.posts.PostsRepository by posts {
            override suspend fun create(draft: com.patitahub.app.core.model.PostDraft): com.patitahub.app.core.data.DataResult<String> {
                gate.await()
                return posts.create(draft)
            }
        }
        val vm = PostCreateViewModel(
            SavedStateHandle(mapOf("kind" to "perdida")), slowPosts, credits, FakeConfig(), FakeLocation(false), photos, clock,
        )
        vm.fillLost()
        vm.publish()
        vm.publish()
        assertTrue(vm.state.value.isPublishing)
        gate.complete(Unit)
        assertEquals(1, posts.created.size)
    }

    @Test
    fun `foto subiendo no publica`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val slowPhotos = object : com.patitahub.app.feature.business.PhotoUploader by photos {
            override suspend fun upload(kind: MediaKind, uri: String): MediaResult<String> {
                gate.await()
                return MediaResult.Success("lost/u/x.jpg")
            }
        }
        val vm = PostCreateViewModel(
            SavedStateHandle(mapOf("kind" to "perdida")), posts, credits, FakeConfig(), FakeLocation(false), slowPhotos, clock,
        )
        vm.onPhotoPicked("content://foto")
        vm.onSpeciesChange(Species.DOG)
        vm.onNameChange("Firulais")
        assertTrue(vm.state.value.isUploading)
        assertFalse(vm.state.value.canPublish)
        vm.publish()
        assertTrue(posts.created.isEmpty())
        gate.complete(Unit)
        assertFalse(vm.state.value.isUploading)
        assertEquals("lost/u/x.jpg", vm.state.value.photoKey)
        vm.publish()
        assertEquals(1, posts.created.size)
    }

    @Test
    fun `error al subir la foto se muestra y se puede reintentar`() = runTest {
        photos.result = MediaResult.Failure(MediaError.NETWORK)
        val vm = vm()
        vm.onPhotoPicked("content://foto")
        assertEquals(MediaError.NETWORK, vm.state.value.photoError)
        assertNull(vm.state.value.photoKey)
        photos.result = MediaResult.Success("lost/u/ok.jpg")
        vm.onPhotoPicked("content://foto")
        assertNull(vm.state.value.photoError)
        assertEquals("lost/u/ok.jpg", vm.state.value.photoKey)
    }

    @Test
    fun `textos largos se recortan al maximo`() = runTest {
        val vm = vm()
        vm.onNameChange("x".repeat(100))
        vm.onDescriptionChange("y".repeat(900))
        assertEquals(POST_NAME_MAX, vm.state.value.name.length)
        assertEquals(POST_DESCRIPTION_MAX, vm.state.value.description.length)
    }
}
