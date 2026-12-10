package com.patitahub.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.patitahub.app.core.auth.AuthState
import com.patitahub.app.core.model.AccountType
import com.patitahub.app.feature.admin.AdminScreen
import com.patitahub.app.feature.auth.LoginScreen
import com.patitahub.app.feature.auth.RegisterScreen
import com.patitahub.app.feature.auth.WelcomeScreen
import com.patitahub.app.feature.mediatest.MediaTestScreen

/**
 * Grafo raíz: auth → Home (con barra inferior) → Admin.
 * Entrar y salir de Home lo decide [authState], no las pantallas.
 */
@Composable
fun PatitaHubNavHost(
    authState: AuthState,
    navController: NavHostController = rememberNavController(),
) {
    val startDestination: Any = remember {
        if (authState is AuthState.SignedIn) Home(authState.profile.accountType.dbValue) else Welcome
    }

    NavHost(navController = navController, startDestination = startDestination) {
        composable<Welcome> {
            WelcomeScreen(
                onRegister = { type -> navController.navigate(Register(type.dbValue)) },
                onLogin = { navController.navigate(Login) },
            )
        }
        composable<Register> { entry ->
            val type = AccountType.fromDb(entry.toRoute<Register>().accountType) ?: AccountType.USUARIO
            RegisterScreen(initialAccountType = type, onBack = navController::popBackStack)
        }
        composable<Login> {
            LoginScreen(onBack = navController::popBackStack)
        }
        composable<Home> { entry ->
            val type = AccountType.fromDb(entry.toRoute<Home>().accountType) ?: AccountType.USUARIO
            HomeScaffold(
                accountType = type,
                onOpenAdmin = { navController.navigate(Admin) },
                onOpenMediaTest = { navController.navigate(MediaTest) },
            )
        }
        composable<Admin> {
            AdminScreen(onBack = navController::popBackStack)
        }
        composable<MediaTest> {
            MediaTestScreen(onBack = navController::popBackStack)
        }
    }

    LaunchedEffect(authState) {
        val destination = navController.currentDestination
        val insideApp = destination?.hasRoute<Home>() == true ||
            destination?.hasRoute<Admin>() == true ||
            destination?.hasRoute<MediaTest>() == true
        when (authState) {
            is AuthState.SignedIn -> if (!insideApp) navController.navigateToHome(authState.profile.accountType)
            AuthState.SignedOut -> if (insideApp) navController.navigateClearingStack(Welcome)
            else -> Unit
        }
    }
}

/** Entra a Home y borra el historial (no se vuelve con "atrás" al login). */
fun NavHostController.navigateToHome(accountType: AccountType) =
    navigateClearingStack(Home(accountType.dbValue))

private fun NavHostController.navigateClearingStack(route: Any) {
    navigate(route) {
        popUpTo(graph.id) { inclusive = true }
    }
}
