package com.patitahub.app.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.ui.graphics.vector.ImageVector
import com.patitahub.app.R
import com.patitahub.app.core.model.AccountType

/** Pestañas de la barra inferior. */
enum class TopLevelDestination(
    val route: Any,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    MAP(MapTab, R.string.tab_map, Icons.Filled.Map),
    LOST_PETS(LostPetsTab, R.string.tab_lost_pets, Icons.Filled.Search),
    MY_PETS(MyPetsTab, R.string.tab_my_pets, Icons.Filled.Pets),
    ACCOUNT(AccountTab, R.string.tab_account, Icons.Filled.AccountCircle),
    MY_BUSINESS(MyBusinessTab, R.string.tab_my_business, Icons.Filled.Storefront),
    STOCK(StockTab, R.string.tab_stock, Icons.Filled.Inventory2);

    companion object {
        /**
         * Pestañas según el tipo de cuenta (especificación §6). El admin usa las de usuario
         * y entra al panel desde Cuenta.
         */
        fun forAccount(accountType: AccountType): List<TopLevelDestination> = when (accountType) {
            AccountType.USUARIO, AccountType.ADMIN -> listOf(MAP, LOST_PETS, MY_PETS, ACCOUNT)
            AccountType.NEGOCIO -> listOf(MY_BUSINESS, STOCK, MAP, ACCOUNT)
        }
    }
}
