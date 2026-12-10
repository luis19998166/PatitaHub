package com.patitahub.app.feature.map

import com.patitahub.app.core.model.BusinessType
import com.patitahub.app.core.config.AppConfigRepository
import com.patitahub.app.core.config.MapConfig
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.core.location.LocationProvider
import com.patitahub.app.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MapViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val plaza = MapConfig.DEFAULT.zoneCenter
    private val inZone = LatLng(-17.76, -63.19)
    private val outsideZone = LatLng(-17.5, -63.18) // ~31 km al norte

    private class FakeConfig(val config: MapConfig = MapConfig.DEFAULT) : AppConfigRepository {
        override suspend fun mapConfig() = config
    }

    private class FakeLocation(var permission: Boolean, var location: LatLng?) : LocationProvider {
        override fun hasPermission() = permission
        override suspend fun currentLocation() = location
    }

    private class FakePrefs(var radius: Int? = null) : MapPreferences {
        override fun searchRadiusKm() = radius
        override fun setSearchRadiusKm(km: Int) {
            radius = km
        }
    }

    private class FakePoints(val points: List<MapPoint> = emptyList()) : MapPointsRepository {
        var calls = 0
        override suspend fun pointsNear(center: LatLng, radiusKm: Int): List<MapPoint> {
            calls++
            return points
        }
    }

    private fun viewModel(
        location: FakeLocation = FakeLocation(permission = true, location = null),
        prefs: FakePrefs = FakePrefs(),
        points: FakePoints = FakePoints(),
    ) = MapViewModel(FakeConfig(), location, prefs, points)

    @Test
    fun `arranca centrado en la plaza con el radio por defecto`() = runTest {
        val state = viewModel().state.value
        assertEquals(plaza, state.center)
        assertEquals(3, state.radiusKm)
        assertEquals(LocationStatus.UNKNOWN, state.locationStatus)
    }

    @Test
    fun `usa el radio guardado, recortado al rango`() = runTest {
        assertEquals(8, viewModel(prefs = FakePrefs(8)).state.value.radiusKm)
        assertEquals(15, viewModel(prefs = FakePrefs(50)).state.value.radiusKm)
    }

    @Test
    fun `permiso denegado deja el centro en la plaza`() = runTest {
        val vm = viewModel(location = FakeLocation(permission = false, location = null))
        vm.onLocationPermissionResult(granted = false)
        assertEquals(LocationStatus.NO_PERMISSION, vm.state.value.locationStatus)
        assertEquals(plaza, vm.state.value.center)
    }

    @Test
    fun `ubicacion dentro de la zona centra en el usuario`() = runTest {
        val vm = viewModel(location = FakeLocation(permission = true, location = inZone))
        val before = vm.state.value.cameraVersion
        vm.locate()
        val state = vm.state.value
        assertEquals(LocationStatus.FOUND, state.locationStatus)
        assertEquals(inZone, state.center)
        assertEquals(inZone, state.userLocation)
        assertTrue(state.cameraVersion > before)
    }

    @Test
    fun `ubicacion fuera de la zona centra en la plaza pero muestra al usuario`() = runTest {
        val vm = viewModel(location = FakeLocation(permission = true, location = outsideZone))
        vm.locate()
        val state = vm.state.value
        assertEquals(LocationStatus.OUTSIDE_ZONE, state.locationStatus)
        assertEquals(plaza, state.center)
        assertEquals(outsideZone, state.userLocation)
    }

    @Test
    fun `sin señal de GPS queda UNAVAILABLE`() = runTest {
        val vm = viewModel(location = FakeLocation(permission = true, location = null))
        vm.locate()
        assertEquals(LocationStatus.UNAVAILABLE, vm.state.value.locationStatus)
        assertEquals(plaza, vm.state.value.center)
    }

    @Test
    fun `locate sin permiso no consulta la ubicacion`() = runTest {
        val vm = viewModel(location = FakeLocation(permission = false, location = inZone))
        vm.locate()
        assertEquals(LocationStatus.NO_PERMISSION, vm.state.value.locationStatus)
        assertNull(vm.state.value.userLocation)
    }

    @Test
    fun `cambiar el radio lo recorta, lo guarda al soltar y recarga puntos`() = runTest {
        val prefs = FakePrefs()
        val points = FakePoints()
        val vm = viewModel(prefs = prefs, points = points)
        val callsBefore = points.calls

        vm.onRadiusChange(20)
        assertEquals(15, vm.state.value.radiusKm)
        assertNull(prefs.radius) // todavía no se soltó

        vm.onRadiusChangeFinished()
        assertEquals(15, prefs.radius)
        assertEquals(callsBefore + 1, points.calls)
    }

    @Test
    fun `refreshPoints al volver recarga los puntos`() = runTest {
        val points = FakePoints()
        val vm = viewModel(points = points)
        val callsBefore = points.calls
        vm.refreshPoints()
        assertEquals(callsBefore + 1, points.calls)
    }

    @Test
    fun `capas, tipos de negocio y radio filtran los puntos visibles`() = runTest {
        val near = LatLng(-17.79, -63.18) // ~0,7 km de la plaza
        val far = LatLng(-17.83, -63.18) // ~5 km
        val vet = MapPoint("1", MapLayer.BUSINESSES, near, "Vet", BusinessType.VET)
        val shop = MapPoint("2", MapLayer.BUSINESSES, near, "Tienda", BusinessType.SHOP)
        val lost = MapPoint("3", MapLayer.LOST, near, "Perdido")
        val farAdoption = MapPoint("4", MapLayer.ADOPTION, far, "Lejos")
        val vm = viewModel(points = FakePoints(listOf(vet, shop, lost, farAdoption)))

        assertEquals(listOf(vet, shop, lost), vm.state.value.visiblePoints) // radio 3 km

        vm.toggleBusinessType(BusinessType.SHOP)
        assertEquals(listOf(vet, lost), vm.state.value.visiblePoints)

        vm.toggleLayer(MapLayer.LOST)
        assertEquals(listOf(vet), vm.state.value.visiblePoints)

        vm.onRadiusChange(6)
        vm.toggleLayer(MapLayer.BUSINESSES)
        assertEquals(listOf(farAdoption), vm.state.value.visiblePoints)
    }

    @Test
    fun `seleccionar y cerrar un punto`() = runTest {
        val point = MapPoint("1", MapLayer.LOST, plaza, "Firulais")
        val vm = viewModel()
        vm.select(point)
        assertEquals(point, vm.state.value.selected)
        vm.toggleLayer(MapLayer.LOST) // cambiar filtros cierra la ficha
        assertNull(vm.state.value.selected)
    }
}
