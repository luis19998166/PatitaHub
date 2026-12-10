package com.patitahub.app.core.model

import java.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Qué se reporta (`public.report_target`). */
enum class ReportTarget(val db: String) {
    POST("publicacion"),
    SIGHTING("avistamiento"),
    BUSINESS("negocio"),
    ;

    companion object {
        fun fromDb(value: String): ReportTarget = entries.firstOrNull { it.db == value } ?: POST
    }
}

/** Motivo (`public.report_reason`). */
enum class ReportReason(val db: String) {
    FAKE("falso"),
    INAPPROPRIATE("inapropiado"),
    SPAM("spam"),
    ALREADY_RESOLVED("ya_resuelto"),
    OTHER("otro"),
    ;

    companion object {
        fun fromDb(value: String): ReportReason = entries.firstOrNull { it.db == value } ?: OTHER
    }
}

/** Contenido con reportes pendientes, para la bandeja del admin (`admin_reports`). */
@Serializable
data class ReportedItem(
    @SerialName("target_type") val targetDb: String,
    @SerialName("target_id") val targetId: String,
    val title: String,
    @SerialName("photo_key") val photoKey: String? = null,
    @SerialName("owner_name") val ownerName: String,
    @SerialName("owner_phone") val ownerPhone: String,
    @SerialName("is_hidden") val isHidden: Boolean,
    @SerialName("report_count") val reportCount: Int,
    @SerialName("reasons") val reasonsDb: List<String> = emptyList(),
    val details: List<String> = emptyList(),
    @SerialName("last_report_at") val lastReportAtRaw: String,
) {
    val target: ReportTarget get() = ReportTarget.fromDb(targetDb)
    val reasons: List<ReportReason> get() = reasonsDb.map(ReportReason::fromDb)
    val lastReportAt: Instant? get() = parseTimestamp(lastReportAtRaw)
}
