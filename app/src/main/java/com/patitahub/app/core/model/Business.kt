package com.patitahub.app.core.model

import com.patitahub.app.core.geo.LatLng
import java.time.Instant
import java.time.OffsetDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Tipo de negocio (enum `business_type` en la BD). */
enum class BusinessType(val db: String) {
    VET("veterinaria"),
    SHOP("tienda"),
    ;

    companion object {
        fun fromDb(value: String?): BusinessType = entries.firstOrNull { it.db == value } ?: SHOP
    }
}

/** Estado de verificación (enum `business_status`). */
enum class BusinessStatus(val db: String) {
    PENDING("pendiente"),
    VERIFIED("verificado"),
    REJECTED("rechazado"),
    ;

    companion object {
        fun fromDb(value: String?): BusinessStatus = entries.firstOrNull { it.db == value } ?: PENDING
    }
}

/** Paleta de color de acento de los negocios Pro (CHECK de `businesses.accent_color`). */
enum class AccentColor(val key: String, val argb: Long) {
    NARANJA("naranja", 0xFFE8743B),
    VERDE("verde", 0xFF2E7D32),
    AZUL("azul", 0xFF1E63B5),
    VIOLETA("violeta", 0xFF6A3FB5),
    ROSA("rosa", 0xFFC2185B),
    ROJO("rojo", 0xFFC62828),
    TURQUESA("turquesa", 0xFF00838F),
    MARRON("marron", 0xFF6D4C41),
    ;

    companion object {
        fun fromKey(key: String?): AccentColor? = entries.firstOrNull { it.key == key }
    }
}

/** Fila de `businesses` (la ven el dueño y el admin). */
@Serializable
data class Business(
    val id: String,
    @SerialName("owner_id") val ownerId: String,
    val name: String,
    @SerialName("type") val typeDb: String,
    val lat: Double,
    val lng: Double,
    @SerialName("status") val statusDb: String,
    @SerialName("rejection_reason") val rejectionReason: String? = null,
    @SerialName("verified_at") val verifiedAt: String? = null,
    @SerialName("pro_until") val proUntilRaw: String? = null,
    @SerialName("contact_phone") val contactPhone: String? = null,
    val description: String? = null,
    @SerialName("opening_hours") val openingHours: String? = null,
    @SerialName("accent_color") val accentColorKey: String? = null,
    @SerialName("facebook_url") val facebookUrl: String? = null,
    @SerialName("instagram_url") val instagramUrl: String? = null,
    @SerialName("logo_key") val logoKey: String? = null,
    @SerialName("cover_key") val coverKey: String? = null,
    /** Oculto por moderación (0006, D-029): no aparece en el mapa ni en la ficha pública. */
    val hidden: Boolean = false,
) {
    val type: BusinessType get() = BusinessType.fromDb(typeDb)
    val status: BusinessStatus get() = BusinessStatus.fromDb(statusDb)
    val location: LatLng get() = LatLng(lat, lng)
    val accentColor: AccentColor? get() = AccentColor.fromKey(accentColorKey)
    val proUntil: Instant? get() = parseTimestamp(proUntilRaw)
    fun isPro(now: Instant = Instant.now()): Boolean = proUntil?.isAfter(now) == true

    val pro: ProDetails
        get() = ProDetails(contactPhone, description, openingHours, accentColor, facebookUrl, instagramUrl, logoKey, coverKey)
}

/** Datos básicos (gratis): nombre, tipo y lugar. Cambiarlos vuelve el negocio a revisión (D-024). */
data class BusinessDraft(val name: String, val type: BusinessType, val location: LatLng)

/** Personalización Pro. */
data class ProDetails(
    val contactPhone: String? = null,
    val description: String? = null,
    val openingHours: String? = null,
    val accentColor: AccentColor? = null,
    val facebookUrl: String? = null,
    val instagramUrl: String? = null,
    val logoKey: String? = null,
    val coverKey: String? = null,
)

/** Negocio verificado en el mapa (`businesses_near`). */
@Serializable
data class BusinessPin(
    val id: String,
    val name: String,
    @SerialName("type") val typeDb: String,
    val lat: Double,
    val lng: Double,
    @SerialName("is_pro") val isPro: Boolean,
    @SerialName("accent_color") val accentColorKey: String? = null,
    @SerialName("logo_key") val logoKey: String? = null,
) {
    val type: BusinessType get() = BusinessType.fromDb(typeDb)
    val location: LatLng get() = LatLng(lat, lng)
}

/** Ficha pública (`business_public`): sin Pro vigente, los datos Pro vienen en null. */
@Serializable
data class PublicBusiness(
    val id: String,
    val name: String,
    @SerialName("type") val typeDb: String,
    val lat: Double,
    val lng: Double,
    @SerialName("is_pro") val isPro: Boolean,
    @SerialName("contact_phone") val contactPhone: String? = null,
    val description: String? = null,
    @SerialName("opening_hours") val openingHours: String? = null,
    @SerialName("accent_color") val accentColorKey: String? = null,
    @SerialName("facebook_url") val facebookUrl: String? = null,
    @SerialName("instagram_url") val instagramUrl: String? = null,
    @SerialName("logo_key") val logoKey: String? = null,
    @SerialName("cover_key") val coverKey: String? = null,
) {
    val type: BusinessType get() = BusinessType.fromDb(typeDb)
    val location: LatLng get() = LatLng(lat, lng)
    val accentColor: AccentColor? get() = AccentColor.fromKey(accentColorKey)
}

/** Producto del stock. */
@Serializable
data class Product(
    val id: String,
    val name: String,
    val brand: String? = null,
    @SerialName("price_bs") val priceBs: Double,
    @SerialName("photo_key") val photoKey: String? = null,
    val available: Boolean = true,
)

data class ProductDraft(
    val name: String,
    val brand: String?,
    val priceBs: Double,
    val photoKey: String?,
    val available: Boolean,
)

/** Negocio visto por el admin, con los datos del dueño para poder contactarlo y visitarlo. */
@Serializable
data class AdminBusiness(
    val id: String,
    val name: String,
    @SerialName("type") val typeDb: String,
    val lat: Double,
    val lng: Double,
    @SerialName("status") val statusDb: String,
    @SerialName("rejection_reason") val rejectionReason: String? = null,
    @SerialName("pro_until") val proUntilRaw: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    /** Oculto por moderación (D-029). */
    val hidden: Boolean = false,
    val owner: Owner? = null,
) {
    @Serializable
    data class Owner(
        @SerialName("first_name") val firstName: String,
        @SerialName("last_name") val lastName: String,
        val phone: String,
    ) {
        val fullName: String get() = "$firstName $lastName"
    }

    val type: BusinessType get() = BusinessType.fromDb(typeDb)
    val status: BusinessStatus get() = BusinessStatus.fromDb(statusDb)
    val location: LatLng get() = LatLng(lat, lng)
    val proUntil: Instant? get() = parseTimestamp(proUntilRaw)
    fun isPro(now: Instant = Instant.now()): Boolean = proUntil?.isAfter(now) == true
}

/** Timestamps de Postgres (`2026-12-10T10:00:00.123456+00:00`). */
fun parseTimestamp(raw: String?): Instant? =
    raw?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
