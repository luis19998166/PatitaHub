package com.patitahub.app.testing

import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.ReportReason
import com.patitahub.app.core.model.ReportTarget
import com.patitahub.app.core.model.ReportedItem
import com.patitahub.app.core.reports.ReportsRepository

/** Reportes en memoria: un usuario cuenta una vez por contenido (el segundo devuelve false). */
class FakeReportsRepository(items: List<ReportedItem> = emptyList()) : ReportsRepository {
    val items = items.toMutableList()
    val sent = mutableListOf<Triple<ReportTarget, String, ReportReason>>()
    val details = mutableListOf<String?>()
    val resolved = mutableListOf<Triple<ReportTarget, String, Boolean>>()
    var failWith: DataError? = null

    override suspend fun report(target: ReportTarget, targetId: String, reason: ReportReason, detail: String?): DataResult<Boolean> {
        failWith?.let { failWith = null; return DataResult.Failure(it) }
        val first = sent.none { it.first == target && it.second == targetId }
        sent += Triple(target, targetId, reason)
        details += detail
        return DataResult.Success(first)
    }

    override suspend fun pending(): DataResult<List<ReportedItem>> {
        failWith?.let { failWith = null; return DataResult.Failure(it) }
        return DataResult.Success(items.toList())
    }

    override suspend fun resolve(target: ReportTarget, targetId: String, hide: Boolean): DataResult<Unit> {
        failWith?.let { failWith = null; return DataResult.Failure(it) }
        resolved += Triple(target, targetId, hide)
        items.removeAll { it.target == target && it.targetId == targetId }
        return DataResult.Success(Unit)
    }
}

fun testReportedItem(
    target: String = "publicacion",
    id: String = "post-1",
    title: String = "Rocky",
    hidden: Boolean = true,
    count: Int = 3,
) = ReportedItem(
    targetDb = target, targetId = id, title = title, ownerName = "Dueña Test", ownerPhone = "+59170000000",
    isHidden = hidden, reportCount = count, reasonsDb = listOf("falso", "spam"), details = listOf("No es real"),
    lastReportAtRaw = "2026-12-10T15:00:00Z",
)
