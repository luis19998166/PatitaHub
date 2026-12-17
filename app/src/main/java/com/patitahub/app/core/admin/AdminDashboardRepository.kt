package com.patitahub.app.core.admin

import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.data.dataCall
import com.patitahub.app.core.model.CreditReason
import com.patitahub.app.core.model.parseTimestamp
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Totales y pendientes del panel (`admin_dashboard`, 0008). */
@Serializable
data class AdminDashboard(
    val users: Int = 0,
    @SerialName("business_accounts") val businessAccounts: Int = 0,
    @SerialName("new_accounts_week") val newAccountsWeek: Int = 0,
    @SerialName("businesses_pending") val businessesPending: Int = 0,
    @SerialName("businesses_verified") val businessesVerified: Int = 0,
    @SerialName("pro_active") val proActive: Int = 0,
    @SerialName("pro_expiring") val proExpiring: Int = 0,
    @SerialName("lost_active") val lostActive: Int = 0,
    @SerialName("adoption_active") val adoptionActive: Int = 0,
    val pets: Int = 0,
    @SerialName("reports_pending") val reportsPending: Int = 0,
    @SerialName("credits_in_circulation") val creditsInCirculation: Int = 0,
    @SerialName("recent_credits") val recentCredits: List<Movement> = emptyList(),
) {
    @Serializable
    data class Movement(
        val id: Long,
        @SerialName("user_name") val userName: String,
        val amount: Int,
        @SerialName("reason") val reasonDb: String,
        @SerialName("created_at") val createdAtRaw: String,
    ) {
        val reason: CreditReason? get() = CreditReason.fromDb(reasonDb)
        val createdAt: Instant? get() = parseTimestamp(createdAtRaw)
    }
}

interface AdminDashboardRepository {
    suspend fun load(): DataResult<AdminDashboard>
}

@Singleton
class SupabaseAdminDashboardRepository @Inject constructor(
    private val client: SupabaseClient,
) : AdminDashboardRepository {
    override suspend fun load(): DataResult<AdminDashboard> =
        dataCall { client.postgrest.rpc("admin_dashboard").decodeAs<AdminDashboard>() }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AdminDashboardModule {
    @Binds abstract fun bindAdminDashboard(impl: SupabaseAdminDashboardRepository): AdminDashboardRepository
}
