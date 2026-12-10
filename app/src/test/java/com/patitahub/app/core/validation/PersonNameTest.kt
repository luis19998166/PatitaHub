package com.patitahub.app.core.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PersonNameTest {

    @Test
    fun `limpia espacios`() {
        assertEquals("Ana María", PersonName.parse("  Ana   María "))
    }

    @Test
    fun `acepta 2 y 50 caracteres`() {
        assertEquals("Al", PersonName.parse("Al"))
        assertEquals("a".repeat(50), PersonName.parse("a".repeat(50)))
    }

    @Test
    fun `rechaza muy corto, muy largo, vacio o null`() {
        assertNull(PersonName.parse("A"))
        assertNull(PersonName.parse(" A "))
        assertNull(PersonName.parse("a".repeat(51)))
        assertNull(PersonName.parse("   "))
        assertNull(PersonName.parse(null))
    }
}
