package com.patitahub.app.flows

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.patitahub.app.R
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.core.model.Species
import com.patitahub.app.feature.business.FakeConfig
import com.patitahub.app.feature.business.FakeLocation
import com.patitahub.app.feature.business.FakePhotos
import com.patitahub.app.feature.lostpets.PostCreateScreen
import com.patitahub.app.feature.lostpets.PostCreateViewModel
import com.patitahub.app.testing.FakeCreditsRepository
import com.patitahub.app.testing.FakePostsRepository
import com.patitahub.app.ui.theme.PatitaHubTheme
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Flujo crítico "publicar" (spec 7): mascota perdida, con foto obligatoria y cobro de 2 créditos. */
@RunWith(AndroidJUnit4::class)
class PublishFlowTest {
    @get:Rule val compose = createComposeRule()

    private val clock = Clock.fixed(Instant.parse("2026-12-10T15:00:00Z"), ZoneOffset.UTC)

    private fun viewModel(posts: FakePostsRepository, credits: Int) = PostCreateViewModel(
        SavedStateHandle(mapOf("kind" to PostKind.LOST.db)),
        posts,
        FakeCreditsRepository(credits = credits),
        FakeConfig(),
        FakeLocation(permission = false),
        FakePhotos(),
        clock,
    )

    @Test
    fun publicar_perdida_pide_foto_y_despues_publica() {
        val posts = FakePostsRepository(credits = 10)
        val vm = viewModel(posts, credits = 10)
        var publishedId: String? = null
        compose.setContent {
            PatitaHubTheme { PostCreateScreen(PostKind.LOST, onBack = {}, onPublished = { publishedId = it }, viewModel = vm) }
        }
        val publish = compose.button(str(R.string.post_create_publish, 2))

        compose.button(str(R.string.post_species_dog)).performScrollTo().performClick()
        compose.field(str(R.string.post_create_name_lost)).performScrollTo().performTextInput("Firulais")
        publish.performScrollTo().performClick()
        compose.onNodeWithTextOnce(str(R.string.post_create_photo_error)).performScrollTo().assertIsDisplayed()
        assertTrue(posts.created.isEmpty())

        // El selector de fotos del sistema no se maneja desde el test: se simula su resultado.
        compose.runOnIdle { vm.onPhotoPicked("content://foto") }
        publish.performScrollTo().performClick()
        compose.waitUntil(5_000) { publishedId != null }

        val draft = posts.created.single()
        assertEquals(PostKind.LOST, draft.kind)
        assertEquals(Species.DOG, draft.species)
        assertEquals("Firulais", draft.petName)
    }

    @Test
    fun sin_creditos_no_deja_publicar() {
        val posts = FakePostsRepository(credits = 0)
        val vm = viewModel(posts, credits = 0)
        compose.setContent {
            PatitaHubTheme { PostCreateScreen(PostKind.LOST, onBack = {}, onPublished = {}, viewModel = vm) }
        }
        compose.onNodeWithTextOnce(str(R.string.post_create_insufficient)).performScrollTo().assertIsDisplayed()
        assertTrue(posts.created.isEmpty())
    }
}
