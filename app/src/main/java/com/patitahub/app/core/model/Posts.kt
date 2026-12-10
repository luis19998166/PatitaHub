package com.patitahub.app.core.model

import com.patitahub.app.core.geo.LatLng
import java.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Tipo de publicación (`public.post_kind`). */
enum class PostKind(val db: String) {
    LOST("perdida"),
    ADOPTION("adopcion"),
    ;

    companion object {
        fun fromDb(value: String): PostKind = entries.firstOrNull { it.db == value } ?: LOST
    }
}

/** `public.species`. */
enum class Species(val db: String) {
    DOG("perro"),
    CAT("gato"),
    OTHER("otro"),
    ;

    companion object {
        fun fromDb(value: String): Species = entries.firstOrNull { it.db == value } ?: OTHER
    }
}

/**
 * Estado visible de una publicación. VENCIDA no se guarda en la BD: sale de `expires_at` (D-027).
 * RESOLVED = encontrada (perdida) o adoptada (adopción).
 */
enum class PostStatus(val db: String) {
    ACTIVE("activa"),
    RESOLVED("resuelta"),
    EXPIRED("vencida"),
    HIDDEN("oculta"),
    ;

    companion object {
        fun fromDb(value: String): PostStatus = entries.firstOrNull { it.db == value } ?: HIDDEN
    }
}

/** Publicación vigente cerca (`posts_near`): mapa y lista "Encuentra". */
@Serializable
data class PostPin(
    val id: String,
    @SerialName("kind") val kindDb: String,
    @SerialName("species") val speciesDb: String,
    @SerialName("pet_name") val petName: String? = null,
    @SerialName("photo_key") val photoKey: String,
    val lat: Double,
    val lng: Double,
    @SerialName("lost_at") val lostAtRaw: String? = null,
    @SerialName("created_at") val createdAtRaw: String,
    @SerialName("distance_km") val distanceKm: Double,
) {
    val kind: PostKind get() = PostKind.fromDb(kindDb)
    val species: Species get() = Species.fromDb(speciesDb)
    val location: LatLng get() = LatLng(lat, lng)
    val lostAt: Instant? get() = parseTimestamp(lostAtRaw)
    val createdAt: Instant? get() = parseTimestamp(createdAtRaw)
}

/** Ficha (`post_public`). Incluye el contacto del dueño (spec 5.3). */
@Serializable
data class PostDetail(
    val id: String,
    @SerialName("kind") val kindDb: String,
    @SerialName("species") val speciesDb: String,
    @SerialName("pet_name") val petName: String? = null,
    val description: String? = null,
    @SerialName("photo_key") val photoKey: String,
    val lat: Double,
    val lng: Double,
    @SerialName("lost_at") val lostAtRaw: String? = null,
    val reason: String? = null,
    @SerialName("approx_age") val approxAge: String? = null,
    @SerialName("status") val statusDb: String,
    @SerialName("created_at") val createdAtRaw: String,
    @SerialName("expires_at") val expiresAtRaw: String,
    @SerialName("resolved_at") val resolvedAtRaw: String? = null,
    @SerialName("owner_name") val ownerName: String,
    @SerialName("owner_phone") val ownerPhone: String,
    @SerialName("is_mine") val isMine: Boolean,
) {
    val kind: PostKind get() = PostKind.fromDb(kindDb)
    val species: Species get() = Species.fromDb(speciesDb)
    val status: PostStatus get() = PostStatus.fromDb(statusDb)
    val location: LatLng get() = LatLng(lat, lng)
    val lostAt: Instant? get() = parseTimestamp(lostAtRaw)
    val createdAt: Instant? get() = parseTimestamp(createdAtRaw)
    val expiresAt: Instant? get() = parseTimestamp(expiresAtRaw)
    val resolvedAt: Instant? get() = parseTimestamp(resolvedAtRaw)
}

/** Publicación propia (fila de `public.posts`, la RLS deja leer las propias). */
@Serializable
data class OwnPost(
    val id: String,
    @SerialName("kind") val kindDb: String,
    @SerialName("species") val speciesDb: String,
    @SerialName("pet_name") val petName: String? = null,
    @SerialName("photo_key") val photoKey: String,
    @SerialName("status") val statusDb: String,
    @SerialName("created_at") val createdAtRaw: String,
    @SerialName("expires_at") val expiresAtRaw: String,
) {
    val kind: PostKind get() = PostKind.fromDb(kindDb)
    val species: Species get() = Species.fromDb(speciesDb)
    val createdAt: Instant? get() = parseTimestamp(createdAtRaw)
    val expiresAt: Instant? get() = parseTimestamp(expiresAtRaw)

    /** Igual que en la BD: activa con `expires_at` pasado = vencida. */
    fun status(now: Instant): PostStatus {
        val stored = PostStatus.fromDb(statusDb)
        val expires = expiresAt
        return if (stored == PostStatus.ACTIVE && expires != null && !expires.isAfter(now)) PostStatus.EXPIRED else stored
    }

    companion object {
        const val COLUMNS = "id,kind,species,pet_name,photo_key,status,created_at,expires_at"
    }
}

/** Avistamiento (`post_sightings`). El dueño ve el contacto de quien avisó. */
@Serializable
data class Sighting(
    val id: String,
    @SerialName("photo_key") val photoKey: String,
    val lat: Double,
    val lng: Double,
    @SerialName("seen_at") val seenAtRaw: String,
    val comment: String? = null,
    @SerialName("author_name") val authorName: String,
    @SerialName("author_phone") val authorPhone: String,
    @SerialName("is_mine") val isMine: Boolean,
) {
    val location: LatLng get() = LatLng(lat, lng)
    val seenAt: Instant? get() = parseTimestamp(seenAtRaw)
}

/** Datos para publicar. Perdida: [petName] y [lostAt] obligatorios. Adopción: [reason] obligatorio. */
data class PostDraft(
    val kind: PostKind,
    val species: Species,
    val photoKey: String,
    val location: LatLng,
    val petName: String? = null,
    val description: String? = null,
    val lostAt: Instant? = null,
    val reason: String? = null,
    val approxAge: String? = null,
)

data class SightingDraft(
    val postId: String,
    val photoKey: String,
    val location: LatLng,
    val seenAt: Instant,
    val comment: String? = null,
)
