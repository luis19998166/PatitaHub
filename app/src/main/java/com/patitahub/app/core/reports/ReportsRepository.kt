package com.patitahub.app.core.reports

import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.ReportReason
import com.patitahub.app.core.model.ReportTarget
import com.patitahub.app.core.model.ReportedItem

/** Reportes y moderación (spec 5.6 y 5.7). El umbral y el ocultado los decide la BD (D-012, D-029). */
interface ReportsRepository {
    /** true si es un reporte nuevo; false si ya lo había reportado (no es un error). */
    suspend fun report(target: ReportTarget, targetId: String, reason: ReportReason, detail: String?): DataResult<Boolean>

    /** Solo admin: contenido con reportes pendientes. */
    suspend fun pending(): DataResult<List<ReportedItem>>

    /** Solo admin: [hide] = true lo deja oculto; false lo restaura. Cierra los reportes pendientes. */
    suspend fun resolve(target: ReportTarget, targetId: String, hide: Boolean): DataResult<Unit>
}
