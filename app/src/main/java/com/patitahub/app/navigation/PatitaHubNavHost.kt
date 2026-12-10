package com.patitahub.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.patitahub.app.core.model.AccountType
import com.patitahub.app.feature.admin.AdminScreen
import com.patitahub.app.feature.auth.LoginScreen
import com.patitahub.app.feature.auth.RegisterScreen
import com.patitahub.app.feature.auth.WelcomeScreen

/** Grafo raíz: auth → Home (con barra inferior) → Admin. */
@Composable
fun PatitaHubNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = Welcome) {
        composable<Welcome> {
            WelcomeScreen(
                onRegister = { type -> navController.navigate(Register(type.dbValue)) },
                onLogin = { navController.navigate(Login) },
                onDevEnter = { type -> navController.navigateToHome(type) },
            )
        }
        composable<Register> { entry ->
            val type = AccountType.fromDb(entry.toRoute<Register>().accountType) ?: AccountType.USUARIO
            RegisterScreen(accountType = type, onBack = navController::popBackStack)
        }
        composable<Login> {
            LoginScreen(onBack = navController::popBackStack)
        }
        composable<Home> { entry ->
            val type = AccountType.fromDb(entry.toRoute<Home>().accountType) ?: AccountType.USUARIO
            HomeScaffold(
                accountType = type,
                onOpenAdmin = { navController.navigate(Admin) },
                onSignOut = {
                    navController.navigate(Welcome) {
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                },
            )
        }
        composable<Admin> {
            AdminScreen(onBack = navController::popBackStack)
        }
    }
}

/** Entra a Home y borra el historial de auth (no se vuelve atrás a la bienvenida). */
fun NavHostController.navigateToHome(accountType: AccountType) {
    navigate(Home(accountType.dbValue)) {
        popUpTo(graph.id) { inclusive = true }
    }
}
