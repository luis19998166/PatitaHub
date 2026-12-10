package com.patitahub.app.testing

import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.core.model.OwnPost
import com.patitahub.app.core.model.PostDetail
import com.patitahub.app.core.model.PostDraft
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.core.model.PostPin
import com.patitahub.app.core.model.Sighting
import com.patitahub.app.core.model.SightingDraft
import com.patitahub.app.core.posts.PostsRepository

/**
 * Publicaciones en memoria para tests. Imita la BD en lo que importa a la UI: publicar cobra
 * [costs] de [credits] (sin saldo → INSUFFICIENT_CREDITS) y cerrar dos veces → POST_CLOSED.
 */
class FakePostsRepository(
    var pins: List<PostPin> = emptyList(),
    val details: MutableMap<String, PostDetail> = mutableMapOf(),
    var own: List<OwnPost> = emptyList(),
    val sightingsByPost: MutableMap<String, List<Sighting>> = mutableMapOf(),
    var credits: Int = 10,
    var costs: Map<PostKind, Int> = mapOf(PostKind.LOST to 2, PostKind.ADOPTION to 2),
) : PostsRepository {

    /** Si no es null, la próxima llamada falla con este error (y se limpia). */
    var failWith: DataError? = null
    val calls = mutableListOf<String>()
    val created = mutableListOf<PostDraft>()
    val createdSightings = mutableListOf<SightingDraft>()
    private var nextId = 1

    private fun <T> respond(name: String, value: () -> DataResult<T>): DataResult<T> {
        calls += name
        failWith?.let { failWith = null; return DataResult.Failure(it) }
        return value()
    }

    override suspend fun nearby(center: LatLng, radiusKm: Int, kind: PostKind?) =
        respond("nearby:${kind?.db}:$radiusKm") {
            DataResult.Success(pins.filter { kind == null || it.kind == kind })
        }

    override suspend fun detail(postId: String) = respond("detail:$postId") { DataResult.Success(details[postId]) }

    override suspend fun myPosts() = respond("myPosts") { DataResult.Success(own) }

    override suspend fun cost(kind: PostKind) = respond("cost:${kind.db}") { DataResult.Success(costs.getValue(kind)) }

    override suspend fun create(draft: PostDraft) = respond<String>("create:${draft.kind.db}") {
        val cost = costs.getValue(draft.kind)
        if (credits < cost) return@respond DataResult.Failure(DataError.INSUFFICIENT_CREDITS)
        credits -= cost
        created += draft
        DataResult.Success("post-${nextId++}")
    }

    override suspend fun resolve(postId: String) = respond<Unit>("resolve:$postId") {
        val detail = details[postId] ?: return@respond DataResult.Failure(DataError.NOT_FOUND)
        if (detail.statusDb != "activa") return@respond DataResult.Failure(DataError.POST_CLOSED)
        details[postId] = detail.copy(statusDb = "resuelta", resolvedAtRaw = "2026-12-10T15:00:00+00:00")
        DataResult.Success(Unit)
    }

    override suspend fun sightings(postId: String) =
        respond("sightings:$postId") { DataResult.Success(sightingsByPost[postId].orEmpty()) }

    override suspend fun createSighting(draft: SightingDraft) = respond<Unit>("createSighting:${draft.postId}") {
        createdSightings += draft
        DataResult.Success(Unit)
    }
}

fun testPostPin(
    id: String = "p1",
    kind: PostKind = PostKind.LOST,
    petName: String? = "Firulais",
    lat: Double = -17.784,
    lng: Double = -63.182,
    distanceKm: Double = 0.5,
) = PostPin(
    id = id, kindDb = kind.db, speciesDb = "perro", petName = petName,
    photoKey = "${if (kind == PostKind.LOST) "lost" else "adoption"}/u/$id.jpg",
    lat = lat, lng = lng, lostAtRaw = if (kind == PostKind.LOST) "2026-12-10T12:00:00+00:00" else null,
    createdAtRaw = "2026-12-10T13:00:00+00:00", distanceKm = distanceKm,
)

fun testPostDetail(
    id: String = "p1",
    kind: PostKind = PostKind.LOST,
    status: String = "activa",
    isMine: Boolean = false,
    ownerPhone: String = "+59170000401",
) = PostDetail(
    id = id, kindDb = kind.db, speciesDb = "perro",
    petName = if (kind == PostKind.LOST) "Firulais" else null,
    description = "Collar rojo", photoKey = "lost/u/$id.jpg", lat = -17.784, lng = -63.182,
    lostAtRaw = if (kind == PostKind.LOST) "2026-12-10T12:00:00+00:00" else null,
    reason = if (kind == PostKind.ADOPTION) "Nos mudamos" else null,
    approxAge = if (kind == PostKind.ADOPTION) "2 años" else null,
    statusDb = status, createdAtRaw = "2026-12-10T13:00:00+00:00",
    expiresAtRaw = "2027-01-09T13:00:00+00:00", resolvedAtRaw = null,
    ownerName = "Dueña", ownerPhone = ownerPhone, isMine = isMine,
)

fun testOwnPost(
    id: String = "p1",
    kind: PostKind = PostKind.LOST,
    status: String = "activa",
    expiresAt: String = "2027-01-09T13:00:00+00:00",
) = OwnPost(
    id = id, kindDb = kind.db, speciesDb = "perro", petName = "Firulais", photoKey = "lost/u/$id.jpg",
    statusDb = status, createdAtRaw = "2026-12-10T13:00:00+00:00", expiresAtRaw = expiresAt,
)

fun testSighting(id: String = "s1", isMine: Boolean = false) = Sighting(
    id = id, photoKey = "sighting/u/$id.jpg", lat = -17.78, lng = -63.185,
    seenAtRaw = "2026-12-10T14:00:00+00:00", comment = "Iba hacia el parque",
    authorName = "Vecino", authorPhone = "+59170000402", isMine = isMine,
)
