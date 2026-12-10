package com.patitahub.app.core.media

import com.patitahub.app.core.di.MediaWorkerUrl
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

/** Máximo que acepta el Worker (MAX_BYTES en worker/src/index.js). */
const val MAX_UPLOAD_BYTES = 5 * 1024 * 1024

/** Cliente del Worker de fotos (D-006): sube, borra y arma URLs. */
@Singleton
class WorkerMediaRepository @Inject constructor(
    private val httpClient: HttpClient,
    @param:MediaWorkerUrl private val baseUrl: String,
    private val tokens: AccessTokenProvider,
) : MediaRepository {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun upload(kind: MediaKind, bytes: ByteArray): MediaResult<UploadedMedia> {
        if (baseUrl.isBlank()) return MediaResult.Failure(MediaError.NOT_CONFIGURED)
        if (bytes.isEmpty()) return MediaResult.Failure(MediaError.INVALID_IMAGE)
        if (bytes.size > MAX_UPLOAD_BYTES) return MediaResult.Failure(MediaError.TOO_LARGE)
        val token = tokens.accessToken() ?: return MediaResult.Failure(MediaError.NOT_SIGNED_IN)

        return call {
            val response = httpClient.post("$baseUrl/upload") {
                parameter("kind", kind.path)
                bearerAuth(token)
                contentType(ContentType.Image.JPEG)
                setBody(bytes)
            }
            if (response.status == HttpStatusCode.Created) {
                MediaResult.Success(json.decodeFromString<UploadedMedia>(response.bodyAsText()))
            } else {
                MediaResult.Failure(errorFor(response.status))
            }
        }
    }

    override suspend fun delete(key: String): MediaResult<Unit> {
        if (baseUrl.isBlank()) return MediaResult.Failure(MediaError.NOT_CONFIGURED)
        val token = tokens.accessToken() ?: return MediaResult.Failure(MediaError.NOT_SIGNED_IN)
        return call {
            val response = httpClient.delete(urlFor(key)) { bearerAuth(token) }
            if (response.status == HttpStatusCode.NoContent) {
                MediaResult.Success(Unit)
            } else {
                MediaResult.Failure(errorFor(response.status))
            }
        }
    }

    override fun urlFor(key: String): String = "$baseUrl/media/$key"

    private inline fun <T> call(block: () -> MediaResult<T>): MediaResult<T> = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: IOException) {
        MediaResult.Failure(MediaError.NETWORK)
    } catch (_: Exception) {
        MediaResult.Failure(MediaError.SERVER)
    }

    companion object {
        fun errorFor(status: HttpStatusCode): MediaError = when (status.value) {
            401 -> MediaError.NOT_SIGNED_IN
            403 -> MediaError.FORBIDDEN
            404 -> MediaError.NOT_FOUND
            413 -> MediaError.TOO_LARGE
            400, 415 -> MediaError.INVALID_IMAGE
            else -> MediaError.SERVER
        }
    }
}
