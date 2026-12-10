package com.patitahub.app.core.reports

import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.data.dataCall
import com.patitahub.app.core.model.ReportReason
import com.patitahub.app.core.model.ReportTarget
import com.patitahub.app.core.model.ReportedItem
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class SupabaseReportsRepository @Inject constructor(
    private val client: SupabaseClient,
) : ReportsRepository {

    override suspend fun report(
        target: ReportTarget,
        targetId: String,
        reason: ReportReason,
        detail: String?,
    ): DataResult<Boolean> = dataCall {
        client.postgrest.rpc(
            "report_content",
            buildJsonObject {
                put("p_target", target.db)
                put("p_target_id", targetId)
                put("p_reason", reason.db)
                put("p_detail", detail?.trim()?.ifEmpty { null })
            },
        ).decodeAs<Boolean>()
    }

    override suspend fun pending(): DataResult<List<ReportedItem>> = dataCall {
        client.postgrest.rpc("admin_reports").decodeList<ReportedItem>()
    }

    override suspend fun resolve(target: ReportTarget, targetId: String, hide: Boolean): DataResult<Unit> = dataCall {
        client.postgrest.rpc(
            "admin_resolve_reports",
            buildJsonObject {
                put("p_target", target.db)
                put("p_target_id", targetId)
                put("p_hide", hide)
            },
        )
        Unit
    }
}
