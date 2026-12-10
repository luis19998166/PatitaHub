package com.patitahub.app.feature.lostpets

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.patitahub.app.R
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.core.model.PostStatus
import com.patitahub.app.core.model.Species

// Textos compartidos de la Fase 8 (lista, publicar, ficha, avistamiento). Strings en strings_posts.xml.

@Composable
fun Species.label(): String = stringResource(
    when (this) {
        Species.DOG -> R.string.post_species_dog
        Species.CAT -> R.string.post_species_cat
        Species.OTHER -> R.string.post_species_other
    },
)

@Composable
fun PostKind.label(): String = stringResource(
    when (this) {
        PostKind.LOST -> R.string.post_kind_lost
        PostKind.ADOPTION -> R.string.post_kind_adoption
    },
)

/** "Activa", "Encontrada" / "Adoptada", "Vencida", "Oculta". */
@Composable
fun PostStatus.label(kind: PostKind): String = stringResource(
    when (this) {
        PostStatus.ACTIVE -> R.string.post_status_active
        PostStatus.RESOLVED -> if (kind == PostKind.LOST) R.string.post_status_found else R.string.post_status_adopted
        PostStatus.EXPIRED -> R.string.post_status_expired
        PostStatus.HIDDEN -> R.string.post_status_hidden
    },
)

/** Título de una publicación: el nombre si hay, si no la especie ("Gato en adopción"). */
@Composable
fun postTitle(petName: String?, species: Species, kind: PostKind): String =
    petName?.takeIf { it.isNotBlank() }
        ?: stringResource(
            if (kind == PostKind.LOST) R.string.post_title_lost_unnamed else R.string.post_title_adoption_unnamed,
            species.label(),
        )
