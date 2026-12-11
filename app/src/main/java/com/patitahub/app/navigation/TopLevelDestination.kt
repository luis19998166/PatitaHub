package com.patitahub.app.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.patitahub.app.R
import com.patitahub.app.core.model.AccountType

/** Pestañas de la barra inferior. */
enum class TopLevelDestination(
    val route: Any,
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val selectedIcon: Int,
) {
    MAP(MapTab, R.string.tab_map, R.drawable.ic_map, R.drawable.ic_map_filled),
    LOST_PETS(LostPetsTab, R.string.tab_lost_pets, R.drawable.ic_search, R.drawable.ic_search_filled),
    MY_PETS(MyPetsTab, R.string.tab_my_pets, R.drawable.ic_paw, R.drawable.ic_paw_filled),
    ACCOUNT(AccountTab, R.string.tab_account, R.drawable.ic_profile, R.drawable.ic_profile_filled),
    MY_BUSINESS(MyBusinessTab, R.string.tab_my_business, R.drawable.ic_business, R.drawable.ic_business_filled),
    STOCK(StockTab, R.string.tab_stock, R.drawable.ic_stock, R.drawable.ic_stock_filled);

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
