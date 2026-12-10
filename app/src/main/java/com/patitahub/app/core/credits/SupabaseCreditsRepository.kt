package com.patitahub.app.core.credits

import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.data.dataCall
import com.patitahub.app.core.model.AdminUser
import com.patitahub.app.core.model.CreditTransaction
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class SupabaseCreditsRepository @Inject constructor(
    private val client: SupabaseClient,
) : CreditsRepository, AdminCreditsRepository {

    @Serializable
    private data class CreditsRow(val credits: Int)

    private fun currentUserId(): String? = client.auth.currentUserOrNull()?.id

    override suspend fun balance(): DataResult<Int> {
        val uid = currentUserId() ?: return DataResult.Failure(DataError.NOT_ALLOWED)
        return dataCall {
            client.from("profiles")
                .select(Columns.list("credits")) { filter { eq("id", uid) } }
                .decodeSingle<CreditsRow>()
                .credits
        }
    }

    override suspend fun history(limit: Int): DataResult<List<CreditTransaction>> {
        val uid = currentUserId() ?: return DataResult.Failure(DataError.NOT_ALLOWED)
        return dataCall {
            client.from("credit_transactions")
                .select(Columns.raw(CreditTransaction.COLUMNS)) {
                    filter { eq("user_id", uid) }
                    order("created_at", Order.DESCENDING)
                    order("id", Order.DESCENDING)
                    limit(limit.toLong())
                }
                .decodeList<CreditTransaction>()
        }
    }

    override suspend fun listUsers(query: String?): DataResult<List<AdminUser>> = dataCall {
        client.postgrest.rpc(
            "admin_list_users",
            buildJsonObject {
                put("p_query", query?.trim()?.ifEmpty { null })
                put("p_limit", 300)
            },
        ).decodeList<AdminUser>()
    }

    override suspend fun adjust(userId: String, amount: Int, note: String?): DataResult<Int> = dataCall {
        client.postgrest.rpc(
            "admin_adjust_credits",
            buildJsonObject {
                put("p_user", userId)
                put("p_amount", amount)
                put("p_note", note)
            },
        ).decodeAs<Int>()
    }
}
