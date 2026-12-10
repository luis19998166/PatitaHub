package com.patitahub.app.navigation

import com.patitahub.app.core.model.AccountType
import com.patitahub.app.navigation.TopLevelDestination.ACCOUNT
import com.patitahub.app.navigation.TopLevelDestination.LOST_PETS
import com.patitahub.app.navigation.TopLevelDestination.MAP
import com.patitahub.app.navigation.TopLevelDestination.MY_BUSINESS
import com.patitahub.app.navigation.TopLevelDestination.MY_PETS
import com.patitahub.app.navigation.TopLevelDestination.STOCK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TopLevelDestinationTest {

    @Test
    fun `usuario ve Mapa, Encuentra, Mis mascotas y Cuenta`() {
        assertEquals(
            listOf(MAP, LOST_PETS, MY_PETS, ACCOUNT),
            TopLevelDestination.forAccount(AccountType.USUARIO),
        )
    }

    @Test
    fun `negocio ve Mi negocio, Stock, Mapa y Cuenta`() {
        assertEquals(
            listOf(MY_BUSINESS, STOCK, MAP, ACCOUNT),
            TopLevelDestination.forAccount(AccountType.NEGOCIO),
        )
    }

    @Test
    fun `admin usa las pestanas de usuario`() {
        assertEquals(
            TopLevelDestination.forAccount(AccountType.USUARIO),
            TopLevelDestination.forAccount(AccountType.ADMIN),
        )
    }

    @Test
    fun `todas las cuentas tienen Cuenta y no repiten pestanas`() {
        AccountType.entries.forEach { type ->
            val tabs = TopLevelDestination.forAccount(type)
            assertTrue(ACCOUNT in tabs)
            assertEquals(tabs.size, tabs.toSet().size)
        }
    }
}
