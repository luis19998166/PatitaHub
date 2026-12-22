package com.patitahub.app.feature.settings

import app.cash.turbine.test
import com.patitahub.app.core.auth.AuthError
import com.patitahub.app.core.auth.AuthResult
import com.patitahub.app.core.auth.AuthState
import com.patitahub.app.core.media.MediaError
import com.patitahub.app.core.media.MediaKind
import com.patitahub.app.core.media.MediaResult
import com.patitahub.app.core.theme.ThemeMode
import com.patitahub.app.feature.business.FakePhotos
import com.patitahub.app.testing.FakeAuthRepository
import com.patitahub.app.testing.FakeThemeRepository
import com.patitahub.app.testing.MainDispatcherRule
import com.patitahub.app.testing.testProfile
import com.patitahub.app.ui.theme.AppColor
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val photos = FakePhotos().apply { result = MediaResult.Success("profile/new.jpg") }
    private val theme = FakeThemeRepository()

    private fun auth(photoKey: String? = null, type: String = "usuario") =
        FakeAuthRepository(AuthState.SignedIn(testProfile(type).copy(photoKey = photoKey)))

    private fun FakeAuthRepository.photoKey() = (authState.value as AuthState.SignedIn).profile.photoKey

    @Test
    fun `subir una foto la guarda y borra la anterior`() = runTest {
        val auth = auth("profile/old.jpg")
        SettingsViewModel(auth, theme, photos).onPhotoPicked("content://foto")
        assertEquals(listOf(MediaKind.PROFILE to "content://foto"), photos.uploads)
        assertEquals("profile/new.jpg", auth.photoKey())
        assertEquals(listOf("profile/old.jpg"), photos.deleted)
    }

    @Test
    fun `si no se puede guardar queda la anterior y se borra la nueva`() = runTest {
        val auth = auth("profile/old.jpg").apply { result = AuthResult.Failure(AuthError.NETWORK) }
        val vm = SettingsViewModel(auth, theme, photos)
        vm.state.test {
            awaitItem()
            vm.onPhotoPicked("content://foto")
            assertEquals(AuthError.NETWORK, expectMostRecentItem().saveError)
        }
        assertEquals("profile/old.jpg", auth.photoKey())
        assertEquals(listOf("profile/new.jpg"), photos.deleted)
    }

    @Test
    fun `si falla la subida avisa y no toca el perfil`() = runTest {
        photos.result = MediaResult.Failure(MediaError.INVALID_IMAGE)
        val auth = auth("profile/old.jpg")
        val vm = SettingsViewModel(auth, theme, photos)
        vm.state.test {
            awaitItem()
            vm.onPhotoPicked("content://foto")
            val last = expectMostRecentItem()
            assertEquals(MediaError.INVALID_IMAGE, last.mediaError)
            assertFalse(last.isWorking)
        }
        assertEquals("profile/old.jpg", auth.photoKey())
        assertTrue(photos.deleted.isEmpty())
    }

    @Test
    fun `quitar la foto la borra`() = runTest {
        val auth = auth("profile/old.jpg")
        SettingsViewModel(auth, theme, photos).removePhoto()
        assertNull(auth.photoKey())
        assertEquals(listOf("profile/old.jpg"), photos.deleted)
    }

    @Test
    fun `los negocios no tienen foto de perfil`() {
        assertFalse(SettingsViewModel(auth(type = "negocio"), theme, photos).state.value.canHavePhoto)
        assertTrue(SettingsViewModel(auth(), theme, photos).state.value.canHavePhoto)
    }

    @Test
    fun `el tema y el color se guardan`() {
        val vm = SettingsViewModel(auth(), theme, photos)
        vm.setMode(ThemeMode.DARK)
        vm.setColor(AppColor.LILA)
        assertEquals(ThemeMode.DARK, theme.mode.value)
        assertEquals(AppColor.LILA, theme.color.value)
    }
}
