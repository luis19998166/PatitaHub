package com.patitahub.app.feature.account

import app.cash.turbine.test
import com.patitahub.app.core.auth.AuthState
import com.patitahub.app.feature.business.FakePhotos
import com.patitahub.app.testing.FakeAuthRepository
import com.patitahub.app.testing.MainDispatcherRule
import com.patitahub.app.testing.testProfile
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class AccountViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `expone el perfil de la sesion`() = runTest {
        val profile = testProfile()
        val viewModel = AccountViewModel(FakeAuthRepository(AuthState.SignedIn(profile)), FakePhotos())
        assertEquals(profile, viewModel.profile.value)
    }

    @Test
    fun `al cerrar sesion el perfil pasa a null`() = runTest {
        val repo = FakeAuthRepository(AuthState.SignedIn(testProfile()))
        val viewModel = AccountViewModel(repo, FakePhotos())

        viewModel.profile.test {
            assertEquals(testProfile(), awaitItem())
            viewModel.signOut()
            assertNull(awaitItem())
        }
        assertEquals(1, repo.signOutCalls)
    }
}
