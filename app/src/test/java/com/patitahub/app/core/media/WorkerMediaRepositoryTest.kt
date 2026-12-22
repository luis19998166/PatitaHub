package com.patitahub.app.core.media

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkerMediaRepositoryTest {

    private val baseUrl = "https://media.test"
    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2, 3)
    private val requests = mutableListOf<HttpRequestData>()

    private fun repository(
        token: String? = "token-a",
        url: String = baseUrl,
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ): WorkerMediaRepository {
        val engine = MockEngine { request ->
            requests += request
            handler(request)
        }
        return WorkerMediaRepository(HttpClient(engine) { expectSuccess = false }, url) { token }
    }

    @Test
    fun `subida correcta manda el JPEG con el token y devuelve la clave`() = runTest {
        val repo = repository {
            respond(
                """{"key":"pet/u/k.jpg","url":"$baseUrl/media/pet/u/k.jpg"}""",
                HttpStatusCode.Created,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }

        val result = repo.upload(MediaKind.LOST, jpeg)

        assertEquals(MediaResult.Success(UploadedMedia("pet/u/k.jpg", "$baseUrl/media/pet/u/k.jpg")), result)
        val request = requests.single()
        assertEquals(HttpMethod.Post, request.method)
        assertEquals("$baseUrl/upload?kind=lost", request.url.toString())
        assertEquals("Bearer token-a", request.headers[HttpHeaders.Authorization])
        assertEquals("image/jpeg", request.body.contentType.toString())
        assertArrayEquals(jpeg, request.body.toByteArray())
    }

    @Test
    fun `errores del Worker se traducen`() = runTest {
        mapOf(
            HttpStatusCode.Unauthorized to MediaError.NOT_SIGNED_IN,
            HttpStatusCode.PayloadTooLarge to MediaError.TOO_LARGE,
            HttpStatusCode.UnsupportedMediaType to MediaError.INVALID_IMAGE,
            HttpStatusCode.InternalServerError to MediaError.SERVER,
        ).forEach { (status, expected) ->
            val repo = repository { respond("{}", status) }
            assertEquals("HTTP $status", MediaResult.Failure(expected), repo.upload(MediaKind.PET, jpeg))
        }
    }

    @Test
    fun `sin red devuelve NETWORK`() = runTest {
        val repo = repository { throw IOException("sin red") }
        assertEquals(MediaResult.Failure(MediaError.NETWORK), repo.upload(MediaKind.PET, jpeg))
    }

    @Test
    fun `validaciones locales no llaman al Worker`() = runTest {
        val noToken = repository(token = null) { error("no debería llamar") }
        assertEquals(MediaResult.Failure(MediaError.NOT_SIGNED_IN), noToken.upload(MediaKind.PET, jpeg))

        val noUrl = repository(url = "") { error("no debería llamar") }
        assertEquals(MediaResult.Failure(MediaError.NOT_CONFIGURED), noUrl.upload(MediaKind.PET, jpeg))

        val repo = repository { error("no debería llamar") }
        assertEquals(MediaResult.Failure(MediaError.INVALID_IMAGE), repo.upload(MediaKind.PET, ByteArray(0)))
        assertEquals(
            MediaResult.Failure(MediaError.TOO_LARGE),
            repo.upload(MediaKind.PET, ByteArray(MAX_UPLOAD_BYTES + 1)),
        )
        assertTrue(requests.isEmpty())
    }

    @Test
    fun `borrar usa DELETE sobre la URL de la foto`() = runTest {
        val repo = repository { respond("", HttpStatusCode.NoContent) }
        assertEquals(MediaResult.Success(Unit), repo.delete("pet/u/k.jpg"))
        val request = requests.single()
        assertEquals(HttpMethod.Delete, request.method)
        assertEquals("$baseUrl/media/pet/u/k.jpg", request.url.toString())
        assertEquals("Bearer token-a", request.headers[HttpHeaders.Authorization])
    }

    @Test
    fun `borrar una foto ajena devuelve FORBIDDEN`() = runTest {
        val repo = repository { respond("{}", HttpStatusCode.Forbidden) }
        assertEquals(MediaResult.Failure(MediaError.FORBIDDEN), repo.delete("pet/otro/k.jpg"))
    }

    @Test
    fun `los tipos coinciden con los del Worker`() {
        assertEquals(
            listOf("pet", "lost", "sighting", "adoption", "product", "logo", "cover", "profile"),
            MediaKind.entries.map { it.path },
        )
    }
}
