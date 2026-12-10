package com.patitahub.app.feature.lostpets

import com.patitahub.app.core.config.MapConfig
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.core.model.PostStatus
import com.patitahub.app.core.model.PostPin
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.posts.PostsRepository
import com.patitahub.app.feature.business.FakeConfig
import com.patitahub.app.feature.business.FakeLocation
import com.patitahub.app.feature.business.FakePhotos
import com.patitahub.app.feature.map.MapPreferences
import com.patitahub.app.testing.FakePostsRepository
import com.patitahub.app.testing.MainDispatcherRule
import com.patitahub.app.testing.testOwnPost
import com.patitahub.app.testing.testPostPin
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

class LostPetsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private class FakePrefs(var radius: Int? = null) : MapPreferences {
        override fun searchRadiusKm() = radius
        override fun setSearchRadiusKm(km: Int) { radius = km }
    }

    /** Guarda el centro con el que se pidió, para verificarlo. */
    private class RecordingRepo(val inner: FakePostsRepository) : PostsRepository by inner {
        var lastCenter: LatLng? = null
        override suspend fun nearby(center: LatLng, radiusKm: Int, kind: PostKind?): DataResult<List<PostPin>> {
            lastCenter = center
            return inner.nearby(center, radiusKm, kind)
        }
    }

    private val fake = FakePostsRepository(
        pins = listOf(
            testPostPin("l1", PostKind.LOST),
            testPostPin("l2", PostKind.LOST),
            testPostPin("a1", PostKind.ADOPTION, petName = null),
        ),
        own = listOf(
            testOwnPost("m1", PostKind.LOST),
            testOwnPost("m2", PostKind.ADOPTION, expiresAt = "2026-12-01T00:00:00+00:00"),
            testOwnPost("m3", PostKind.LOST, status = "resuelta"),
        ),
    )
    private val repo = RecordingRepo(fake)
    private val plaza = MapConfig.DEFAULT.zoneCenter
    private val inZone = LatLng(-17.76, -63.19)
    private val outsideZone = LatLng(-17.5, -63.18)
    private val clock = Clock.fixed(Instant.parse("2026-12-10T15:00:00Z"), ZoneOffset.UTC)

    private fun vm(location: FakeLocation = FakeLocation(permission = false), prefs: FakePrefs = FakePrefs()) =
        LostPetsViewModel(repo, FakeConfig(), location, prefs, FakePhotos(), clock)

    @Test
    fun `perdidas pide solo perdidas con el radio por defecto`() = runTest {
        val vm = vm()
        vm.refresh(LostTab.LOST)
        val state = vm.state.value
        assertEquals(listOf("l1", "l2"), state.lost.items.map { it.id })
        assertTrue(state.lost.loaded)
        assertFalse(state.lost.isLoading)
        assertEquals(3, state.radiusKm)
        assertTrue("nearby:perdida:3" in fake.calls)
    }

    @Test
    fun `adopcion pide solo adopcion`() = runTest {
        val vm = vm()
        vm.refresh(LostTab.ADOPTION)
        assertEquals(listOf("a1"), vm.state.value.adoption.items.map { it.id })
        assertTrue("nearby:adopcion:3" in fake.calls)
    }

    @Test
    fun `usa el radio de las preferencias del mapa`() = runTest {
        val vm = vm(prefs = FakePrefs(7))
        vm.refresh(LostTab.LOST)
        assertEquals(7, vm.state.value.radiusKm)
        assertTrue("nearby:perdida:7" in fake.calls)
    }

    @Test
    fun `radio de preferencias fuera de rango se acota`() = runTest {
        val vm = vm(prefs = FakePrefs(99))
        vm.refresh(LostTab.LOST)
        assertEquals(15, vm.state.value.radiusKm)
    }

    @Test
    fun `con permiso y dentro de la zona usa la ubicacion del usuario`() = runTest {
        val vm = vm(FakeLocation(true, inZone))
        vm.refresh(LostTab.LOST)
        assertEquals(inZone, repo.lastCenter)
        assertFalse(vm.state.value.usingZoneCenter)
    }

    @Test
    fun `sin permiso usa el centro de la zona`() = runTest {
        val vm = vm(FakeLocation(false, inZone))
        vm.refresh(LostTab.LOST)
        assertEquals(plaza, repo.lastCenter)
        assertTrue(vm.state.value.usingZoneCenter)
    }

    @Test
    fun `ubicacion fuera de la zona usa el centro de la zona`() = runTest {
        val vm = vm(FakeLocation(true, outsideZone))
        vm.refresh(LostTab.ADOPTION)
        assertEquals(plaza, repo.lastCenter)
        assertTrue(vm.state.value.usingZoneCenter)
    }

    @Test
    fun `error muestra el error y reintentar lo recupera`() = runTest {
        val vm = vm()
        fake.failWith = DataError.NETWORK
        vm.refresh(LostTab.LOST)
        assertEquals(DataError.NETWORK, vm.state.value.lost.error)
        assertFalse(vm.state.value.lost.isLoading)
        assertFalse(vm.state.value.lost.loaded)

        vm.refresh(LostTab.LOST)
        assertNull(vm.state.value.lost.error)
        assertEquals(2, vm.state.value.lost.items.size)
    }

    @Test
    fun `recargar con datos ya cargados no vuelve a mostrar el spinner ni borra la lista`() = runTest {
        val vm = vm()
        vm.refresh(LostTab.LOST)
        fake.failWith = DataError.NETWORK
        vm.refresh(LostTab.LOST)
        val lost = vm.state.value.lost
        assertFalse(lost.isLoading)
        assertEquals(2, lost.items.size)
    }

    @Test
    fun `mis publicaciones calcula el estado vencida con el reloj`() = runTest {
        val vm = vm()
        vm.refresh(LostTab.MINE)
        val mine = vm.state.value.mine.items.associate { it.post.id to it.status }
        assertEquals(PostStatus.ACTIVE, mine["m1"])
        assertEquals(PostStatus.EXPIRED, mine["m2"])
        assertEquals(PostStatus.RESOLVED, mine["m3"])
        assertTrue("myPosts" in fake.calls)
    }

    @Test
    fun `mis publicaciones con error permite reintentar`() = runTest {
        val vm = vm()
        fake.failWith = DataError.UNKNOWN
        vm.refresh(LostTab.MINE)
        assertEquals(DataError.UNKNOWN, vm.state.value.mine.error)
        vm.refresh(LostTab.MINE)
        assertNull(vm.state.value.mine.error)
        assertEquals(3, vm.state.value.mine.items.size)
    }

    @Test
    fun `formatKm usa coma decimal`() {
        assertEquals("1,2", formatKm(1.23))
        assertEquals("3,0", formatKm(3.0))
    }
}
