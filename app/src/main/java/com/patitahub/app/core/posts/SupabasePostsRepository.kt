package com.patitahub.app.core.posts

import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.data.dataCall
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.core.model.OwnPost
import com.patitahub.app.core.model.PostDetail
import com.patitahub.app.core.model.PostDraft
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.core.model.PostPin
import com.patitahub.app.core.model.Sighting
import com.patitahub.app.core.model.SightingDraft
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put

@Singleton
class SupabasePostsRepository @Inject constructor(
    private val client: SupabaseClient,
) : PostsRepository {

    @Serializable
    private data class IdRow(val id: String)

    @Serializable
    private data class ConfigRow(val value: JsonElement)

    override suspend fun nearby(center: LatLng, radiusKm: Int, kind: PostKind?): DataResult<List<PostPin>> =
        dataCall {
            client.postgrest.rpc(
                "posts_near",
                buildJsonObject {
                    put("p_lat", center.lat)
                    put("p_lng", center.lng)
                    put("p_radius_km", radiusKm.toDouble())
                    put("p_kind", kind?.db)
                },
            ).decodeList<PostPin>()
        }

    override suspend fun detail(postId: String): DataResult<PostDetail?> = dataCall {
        client.postgrest.rpc("post_public", buildJsonObject { put("p_post_id", postId) })
            .decodeList<PostDetail>()
            .firstOrNull()
    }

    override suspend fun myPosts(): DataResult<List<OwnPost>> {
        val uid = client.auth.currentUserOrNull()?.id ?: return DataResult.Failure(DataError.NOT_ALLOWED)
        return dataCall {
            client.from("posts")
                .select(Columns.raw(OwnPost.COLUMNS)) {
                    filter { eq("owner_id", uid) }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<OwnPost>()
        }
    }

    override suspend fun cost(kind: PostKind): DataResult<Int> = dataCall {
        val key = when (kind) {
            PostKind.LOST -> "lost_pet_cost_credits"
            PostKind.ADOPTION -> "adoption_cost_credits"
        }
        val row = client.from("app_config")
            .select(Columns.list("value")) { filter { eq("key", key) } }
            .decodeSingle<ConfigRow>()
        ((row.value as? JsonPrimitive)?.doubleOrNull ?: error("Costo inválido")).toInt()
    }

    override suspend fun create(draft: PostDraft): DataResult<String> = dataCall {
        client.postgrest.rpc(
            "create_post",
            buildJsonObject {
                put("p_kind", draft.kind.db)
                put("p_species", draft.species.db)
                put("p_photo_key", draft.photoKey)
                put("p_lat", draft.location.lat)
                put("p_lng", draft.location.lng)
                put("p_pet_name", draft.petName?.trim()?.ifEmpty { null })
                put("p_description", draft.description?.trim()?.ifEmpty { null })
                put("p_lost_at", draft.lostAt?.toString())
                put("p_reason", draft.reason?.trim()?.ifEmpty { null })
                put("p_approx_age", draft.approxAge?.trim()?.ifEmpty { null })
            },
        ).decodeAs<IdRow>().id
    }

    override suspend fun resolve(postId: String): DataResult<Unit> = dataCall {
        client.postgrest.rpc("resolve_post", buildJsonObject { put("p_post_id", postId) })
        Unit
    }

    override suspend fun sightings(postId: String): DataResult<List<Sighting>> = dataCall {
        client.postgrest.rpc("post_sightings", buildJsonObject { put("p_post_id", postId) })
            .decodeList<Sighting>()
    }

    override suspend fun createSighting(draft: SightingDraft): DataResult<Unit> = dataCall {
        client.postgrest.rpc(
            "create_sighting",
            buildJsonObject {
                put("p_post_id", draft.postId)
                put("p_photo_key", draft.photoKey)
                put("p_lat", draft.location.lat)
                put("p_lng", draft.location.lng)
                put("p_seen_at", draft.seenAt.toString())
                put("p_comment", draft.comment?.trim()?.ifEmpty { null })
            },
        )
        Unit
    }
}
