package com.patitahub.app.core.posts

import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.core.model.OwnPost
import com.patitahub.app.core.model.PostDetail
import com.patitahub.app.core.model.PostDraft
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.core.model.PostPin
import com.patitahub.app.core.model.Sighting
import com.patitahub.app.core.model.SightingDraft

/**
 * Mascotas perdidas, adopción y avistamientos (Fase 8). Publicar cobra créditos en la BD
 * (falla con INSUFFICIENT_CREDITS); la app solo muestra el costo.
 */
interface PostsRepository {
    /** Publicaciones vigentes en el radio, más nuevas primero. [kind] null = las dos. */
    suspend fun nearby(center: LatLng, radiusKm: Int, kind: PostKind? = null): DataResult<List<PostPin>>

    /** Success(null) si no existe o el usuario no la puede ver (cerrada / vencida ajena). */
    suspend fun detail(postId: String): DataResult<PostDetail?>

    /** Publicaciones propias, más nuevas primero (todas: vigentes, cerradas y vencidas). */
    suspend fun myPosts(): DataResult<List<OwnPost>>

    /** Créditos que cuesta publicar (de `app_config`). */
    suspend fun cost(kind: PostKind): DataResult<Int>

    /** Publica y cobra. Devuelve el id nuevo. */
    suspend fun create(draft: PostDraft): DataResult<String>

    /** Marca encontrada / adoptada (solo el dueño). */
    suspend fun resolve(postId: String): DataResult<Unit>

    suspend fun sightings(postId: String): DataResult<List<Sighting>>

    suspend fun createSighting(draft: SightingDraft): DataResult<Unit>
}
