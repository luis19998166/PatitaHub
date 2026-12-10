package com.patitahub.app.core.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseConfigTest {

    @Test
    fun `url https y clave presentes es configuracion valida`() {
        val config = SupabaseConfig("https://abcd.supabase.co", "sb_publishable_xyz")
        assertTrue(config.isConfigured)
        assertEquals("abcd.supabase.co", config.host)
    }

    @Test
    fun `host ignora barra final y espacios`() {
        assertEquals("abcd.supabase.co", SupabaseConfig("  https://abcd.supabase.co/ ", "k").host)
    }

    @Test
    fun `url vacia no es valida`() {
        val config = SupabaseConfig("", "k")
        assertFalse(config.isConfigured)
        assertNull(config.host)
    }

    @Test
    fun `url http no es valida`() {
        assertFalse(SupabaseConfig("http://abcd.supabase.co", "k").isConfigured)
    }

    @Test
    fun `url sin host no es valida`() {
        assertFalse(SupabaseConfig("https://", "k").isConfigured)
    }

    @Test
    fun `clave vacia no es valida`() {
        assertFalse(SupabaseConfig("https://abcd.supabase.co", "  ").isConfigured)
    }
}
