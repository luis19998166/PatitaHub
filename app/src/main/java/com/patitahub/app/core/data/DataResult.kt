package com.patitahub.app.core.data

import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import java.io.IOException
import kotlinx.coroutines.CancellationException

/** Errores de datos que la UI sabe explicar. */
enum class DataError {
    /** El punto está fuera de la zona de servicio (lo rechaza la BD). */
    OUTSIDE_ZONE,
    /** Hace falta el plan Pro vigente. */
    REQUIRES_PRO,
    /** No alcanzan los créditos (lo rechaza la BD al cobrar). */
    INSUFFICIENT_CREDITS,
    /** La publicación ya está cerrada o vencida. */
    POST_CLOSED,
    /** Se llegó al límite de mascotas o recordatorios (se amplía con créditos, D-011). */
    LIMIT_REACHED,
    /** Ya existe (p. ej. un segundo negocio en la misma cuenta). */
    ALREADY_EXISTS,
    /** Sin permiso para esa acción. */
    NOT_ALLOWED,
    /** Datos que la BD rechazó por formato. */
    INVALID,
    NOT_FOUND,
    NETWORK,
    UNKNOWN,
}

sealed interface DataResult<out T> {
    data class Success<T>(val value: T) : DataResult<T>
    data class Failure(val error: DataError) : DataResult<Nothing>
}

inline fun <T, R> DataResult<T>.map(transform: (T) -> R): DataResult<R> = when (this) {
    is DataResult.Success -> DataResult.Success(transform(value))
    is DataResult.Failure -> this
}

fun <T> DataResult<T>.getOrNull(): T? = (this as? DataResult.Success)?.value

/** Ejecuta una llamada a Supabase y traduce las excepciones a [DataError]. */
suspend fun <T> dataCall(block: suspend () -> T): DataResult<T> = try {
    DataResult.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    DataResult.Failure(e.toDataError())
}

fun Throwable.toDataError(): DataError = when (this) {
    is PostgrestRestException -> when {
        hint == "zona_servicio" -> DataError.OUTSIDE_ZONE
        hint == "requiere_pro" -> DataError.REQUIRES_PRO
        hint == "creditos_insuficientes" -> DataError.INSUFFICIENT_CREDITS
        hint == "publicacion_cerrada" -> DataError.POST_CLOSED
        hint == "limite_mascotas" || hint == "limite_recordatorios" -> DataError.LIMIT_REACHED
        code == "23505" -> DataError.ALREADY_EXISTS
        code == "42501" -> DataError.NOT_ALLOWED
        code == "P0002" || code == "PGRST116" -> DataError.NOT_FOUND
        code in setOf("23514", "22023", "23502", "22P02", "22001") -> DataError.INVALID
        else -> DataError.UNKNOWN
    }
    is HttpRequestException, is IOException -> DataError.NETWORK
    else -> DataError.UNKNOWN
}
