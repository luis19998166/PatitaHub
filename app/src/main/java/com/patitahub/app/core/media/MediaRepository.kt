package com.patitahub.app.core.media

import kotlinx.serialization.Serializable

/** Tipo de foto; es la primera parte de la clave en R2 (mismos valores que KINDS en worker/src/index.js). */
enum class MediaKind(val path: String) {
    PET("pet"),
    LOST("lost"),
    SIGHTING("sighting"),
    ADOPTION("adoption"),
    PRODUCT("product"),
    LOGO("logo"),
    COVER("cover"),
    PROFILE("profile"),
}

/**
 * Foto subida. En la BD se guarda solo [key] (D-019); la URL se arma con [MediaRepository.urlFor],
 * así se puede cambiar el dominio del Worker sin tocar datos.
 */
@Serializable
data class UploadedMedia(val key: String, val url: String)

enum class MediaError {
    NOT_CONFIGURED,
    NOT_SIGNED_IN,
    INVALID_IMAGE,
    TOO_LARGE,
    FORBIDDEN,
    NOT_FOUND,
    NETWORK,
    SERVER,
}

sealed interface MediaResult<out T> {
    data class Success<T>(val value: T) : MediaResult<T>
    data class Failure(val error: MediaError) : MediaResult<Nothing>
}

interface MediaRepository {
    /** Sube una foto ya comprimida (JPEG). */
    suspend fun upload(kind: MediaKind, bytes: ByteArray): MediaResult<UploadedMedia>

    /** Borra una foto propia. */
    suspend fun delete(key: String): MediaResult<Unit>

    fun urlFor(key: String): String
}

/** Token de la sesión actual para autenticarse ante el Worker. */
fun interface AccessTokenProvider {
    suspend fun accessToken(): String?
}
