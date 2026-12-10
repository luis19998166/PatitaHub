package com.patitahub.app.feature.account

import com.patitahub.app.core.config.SupabaseConfig
import dagger.Lazy
import io.github.jan.supabase.SupabaseClient
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountViewModelTest {

    private val validConfig = SupabaseConfig("https://abcd.supabase.co", "sb_publishable_xyz")

    @Test
    fun `con configuracion valida el estado es Ready con el host`() {
        val client = mockk<Lazy<SupabaseClient>> { every { get() } returns mockk() }
        val viewModel = AccountViewModel(validConfig, client)
        assertEquals(SupabaseStatus.Ready("abcd.supabase.co"), viewModel.supabaseStatus)
    }

    @Test
    fun `sin claves no intenta crear el cliente`() {
        val client = mockk<Lazy<SupabaseClient>>()
        val viewModel = AccountViewModel(SupabaseConfig("", ""), client)
        assertEquals(SupabaseStatus.MissingConfig, viewModel.supabaseStatus)
        verify(exactly = 0) { client.get() }
    }

    @Test
    fun `si crear el cliente falla el estado es Error`() {
        val status = resolveSupabaseStatus(validConfig) { error("boom") }
        assertEquals(SupabaseStatus.Error, status)
    }
}
