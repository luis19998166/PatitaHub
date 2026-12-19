package com.patitahub.app.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Motivo de un movimiento de créditos (`public.credit_reason`). */
enum class CreditReason(val dbValue: String) {
    ADMIN_GRANT("asignacion_admin"),
    ADMIN_ADJUST("ajuste_admin"),
    LOST_PET("mascota_perdida"),
    ADOPTION("adopcion"),
    EXTRA_PETS("ampliacion_mascotas"),
    EXTRA_REMINDERS("ampliacion_recordatorios"),
    PRO_PLAN("plan_pro"),
    ;

    companion object {
        fun fromDb(value: String): CreditReason? = entries.firstOrNull { it.dbValue == value }
    }
}

/** Fila de `public.credit_transactions`. `amount` > 0 suma, < 0 gasta. */
@Serializable
data class CreditTransaction(
    val id: Long,
    val amount: Int,
    @SerialName("balance_after") val balanceAfter: Int,
    @SerialName("reason") val reasonDb: String,
    @SerialName("reference_id") val referenceId: String? = null,
    val note: String? = null,
    @SerialName("created_at") val createdAtRaw: String,
) {
    /** Null si la BD devuelve un motivo que esta versión de la app no conoce. */
    val reason: CreditReason? get() = CreditReason.fromDb(reasonDb)
    val createdAt get() = parseTimestamp(createdAtRaw)

    companion object {
        const val COLUMNS = "id,amount,balance_after,reason,reference_id,note,created_at"
    }
}

/** Una cuenta en el panel admin (`admin_list_users`, 0007). */
@Serializable
data class AdminUser(
    val id: String,
    @SerialName("first_name") val firstName: String,
    @SerialName("last_name") val lastName: String,
    val phone: String,
    @SerialName("account_type") val accountTypeDb: String,
    val credits: Int,
    @SerialName("created_at") val createdAtRaw: String? = null,
    @SerialName("business_name") val businessName: String? = null,
    @SerialName("business_status") val businessStatusDb: String? = null,
    val pets: Int = 0,
    @SerialName("active_posts") val activePosts: Int = 0,
) {
    val fullName: String get() = "$firstName $lastName"
    val createdAt: java.time.Instant? get() = parseTimestamp(createdAtRaw)
    val businessStatus: BusinessStatus? get() = businessStatusDb?.let(BusinessStatus::fromDb)
    val accountType: AccountType get() = AccountType.fromDb(accountTypeDb) ?: AccountType.USUARIO
}
