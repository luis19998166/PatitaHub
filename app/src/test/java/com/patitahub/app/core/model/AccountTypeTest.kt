package com.patitahub.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountTypeTest {

    @Test
    fun `fromDb reconoce los tres tipos`() {
        assertEquals(AccountType.USUARIO, AccountType.fromDb("usuario"))
        assertEquals(AccountType.NEGOCIO, AccountType.fromDb("negocio"))
        assertEquals(AccountType.ADMIN, AccountType.fromDb("admin"))
    }

    @Test
    fun `fromDb ignora mayusculas y espacios`() {
        assertEquals(AccountType.NEGOCIO, AccountType.fromDb("  Negocio "))
    }

    @Test
    fun `fromDb devuelve null para valores desconocidos`() {
        assertNull(AccountType.fromDb("superadmin"))
        assertNull(AccountType.fromDb(""))
        assertNull(AccountType.fromDb(null))
    }

    @Test
    fun `dbValue coincide con los valores de la base de datos`() {
        assertEquals(listOf("usuario", "negocio", "admin"), AccountType.entries.map { it.dbValue })
    }
}
