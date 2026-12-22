package com.patitahub.app.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.patitahub.app.core.model.AccountType
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.feature.account.AccountScreen
import com.patitahub.app.feature.business.MyBusinessScreen
import com.patitahub.app.feature.business.StockScreen
import com.patitahub.app.feature.lostpets.LostPetsScreen
import com.patitahub.app.feature.map.MapScreen
import com.patitahub.app.feature.mypets.MyPetsScreen
import com.patitahub.app.ui.components.BrandTopBar

/** Contenedor principal con barra inferior; las pestañas dependen del tipo de cuenta. */
@Composable
fun HomeScaffold(
    accountType: AccountType,
    actions: HomeActions,
) {
    val tabsNavController = rememberNavController()
    val destinations = TopLevelDestination.forAccount(accountType)
    val backStackEntry by tabsNavController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    Scaffold(
        topBar = { BrandTopBar(onOpenSettings = actions.openSettings) },
        bottomBar = {
            NavigationBar {
                destinations.forEach { destination ->
                    val selected = currentDestination?.hierarchy
                        ?.any { it.hasRoute(destination.route::class) } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            tabsNavController.navigate(destination.route) {
                                popUpTo(tabsNavController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                painterResource(if (selected) destination.selectedIcon else destination.icon),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                            )
                        },
                        label = { Text(stringResource(destination.labelRes)) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = tabsNavController,
            startDestination = destinations.first().route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable<MapTab> { MapScreen(onOpenBusiness = actions.openBusiness, onOpenPost = actions.openPost) }
            composable<LostPetsTab> {
                LostPetsScreen(onOpenPost = actions.openPost, onCreatePost = actions.createPost)
            }
            composable<MyPetsTab> { MyPetsScreen(onOpenPet = actions.openPet, onAddPet = actions.addPet) }
            composable<MyBusinessTab> {
                MyBusinessScreen(
                    onEdit = actions.editBusiness,
                    onEditPro = actions.editBusinessPro,
                    onOpenPublic = actions.openBusiness,
                )
            }
            composable<StockTab> {
                StockScreen(
                    onAddProduct = { actions.editProduct(null) },
                    onEditProduct = { id -> actions.editProduct(id) },
                )
            }
            composable<AccountTab> {
                AccountScreen(
                    onOpenSettings = actions.openSettings,
                    onOpenAdmin = actions.openAdmin,
                    onOpenMediaTest = actions.openMediaTest,
                    onOpenCreditHistory = actions.openCreditHistory,
                )
            }
        }
    }
}

/** Navegación que las pestañas piden al grafo raíz. */
data class HomeActions(
    val openSettings: () -> Unit,
    val openAdmin: () -> Unit,
    val openMediaTest: () -> Unit,
    val openCreditHistory: () -> Unit,
    val openPost: (postId: String) -> Unit,
    val createPost: (kind: PostKind) -> Unit,
    val openPet: (petId: String) -> Unit,
    val addPet: () -> Unit,
    val openBusiness: (businessId: String) -> Unit,
    val editBusiness: () -> Unit,
    val editBusinessPro: () -> Unit,
    /** null = producto nuevo. */
    val editProduct: (productId: String?) -> Unit,
)
