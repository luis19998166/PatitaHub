package com.patitahub.app.feature.admin

import com.patitahub.app.core.admin.AdminDashboard
import com.patitahub.app.core.admin.AdminDashboardRepository
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.CreditReason
import com.patitahub.app.testing.MainDispatcherRule
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class AdminHomeViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private var result: DataResult<AdminDashboard> = DataResult.Success(AdminDashboard(users = 3, businessesPending = 1))
    private val repo = object : AdminDashboardRepository {
        override suspend fun load() = result
    }

    @Test
    fun `carga el resumen`() {
        val vm = AdminHomeViewModel(repo)
        vm.refresh()
        assertEquals(3, vm.state.value.data?.users)
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun `si falla conserva los datos y al reintentar limpia el error`() {
        val vm = AdminHomeViewModel(repo)
        vm.refresh()
        val ok = result
        result = DataResult.Failure(DataError.NETWORK)
        vm.refresh()
        assertEquals(DataError.NETWORK, vm.state.value.loadError)
        assertEquals(1, vm.state.value.data?.businessesPending)
        result = ok
        vm.refresh()
        assertNull(vm.state.value.loadError)
    }

    @Test
    fun `lee la respuesta de admin_dashboard`() {
        val data = Json { ignoreUnknownKeys = true }.decodeFromString<AdminDashboard>(
            """{"users":8,"pro_active":4,"recent_credits":[{"id":1,"user_name":"Ana Paz","amount":-2,
               "reason":"mascota_perdida","created_at":"2026-12-10T14:30:00+00:00"}]}""",
        )
        assertEquals(4, data.proActive)
        assertEquals(CreditReason.LOST_PET, data.recentCredits.single().reason)
    }

    @Test
    fun `iniciales y montos con signo`() {
        assertEquals("AS", initials("Ana María Suárez"))
        assertEquals("A", initials(" ana "))
        assertEquals("", initials(""))
        assertEquals("+5", signedAmount(5))
        assertEquals("−2", signedAmount(-2))
    }
}
