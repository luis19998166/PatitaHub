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
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.feature.admin.AdminScreen
import com.patitahub.app.feature.credits.CreditHistoryScreen
import com.patitahub.app.feature.lostpets.PostCreateScreen
import com.patitahub.app.feature.lostpets.PostDetailScreen
import com.patitahub.app.feature.lostpets.SightingCreateScreen
import com.patitahub.app.feature.mypets.PetDetailScreen
import com.patitahub.app.feature.mypets.PetEditScreen
import com.patitahub.app.feature.mypets.ReminderEditScreen
import com.patitahub.app.feature.auth.LoginScreen
import com.patitahub.app.feature.auth.RegisterScreen
import com.patitahub.app.feature.auth.WelcomeScreen
import com.patitahub.app.feature.business.BusinessEditScreen
import com.patitahub.app.feature.business.BusinessProEditScreen
import com.patitahub.app.feature.business.ProductEditScreen
import com.patitahub.app.feature.businessdetail.BusinessDetailScreen
import com.patitahub.app.feature.mediatest.MediaTestScreen
import com.patitahub.app.feature.settings.SettingsScreen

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
                actions = HomeActions(
                    openSettings = { navController.navigate(Settings) },
                    openAdmin = { navController.navigate(Admin) },
                    openMediaTest = { navController.navigate(MediaTest) },
                    openCreditHistory = { navController.navigate(CreditHistory) },
                    openPost = { id -> navController.navigate(PostDetailRoute(id)) },
                    createPost = { kind -> navController.navigate(PostCreate(kind.db)) },
                    openBusiness = { id -> navController.navigate(BusinessDetail(id)) },
                    editBusiness = { navController.navigate(BusinessEdit) },
                    editBusinessPro = { navController.navigate(BusinessProEdit) },
                    editProduct = { id -> navController.navigate(ProductEdit(id)) },
                    openPet = { id -> navController.navigate(PetDetailRoute(id)) },
                    addPet = { navController.navigate(PetEdit()) },
                ),
            )
        }
        composable<Admin> {
            AdminScreen(onBack = navController::popBackStack)
        }
        composable<Settings> {
            SettingsScreen(onBack = navController::popBackStack)
        }
        composable<MediaTest> {
            MediaTestScreen(onBack = navController::popBackStack)
        }
        composable<CreditHistory> {
            CreditHistoryScreen(onBack = navController::popBackStack)
        }
        composable<PostCreate> { entry ->
            PostCreateScreen(
                kind = PostKind.fromDb(entry.toRoute<PostCreate>().kind),
                onBack = navController::popBackStack,
                onPublished = { id ->
                    navController.navigate(PostDetailRoute(id)) { popUpTo<PostCreate> { inclusive = true } }
                },
            )
        }
        composable<PostDetailRoute> { entry ->
            val postId = entry.toRoute<PostDetailRoute>().postId
            PostDetailScreen(
                postId = postId,
                onBack = navController::popBackStack,
                onAddSighting = { navController.navigate(SightingCreate(postId)) },
            )
        }
        composable<PetEdit> { entry ->
            val isNew = entry.toRoute<PetEdit>().petId == null
            PetEditScreen(
                onBack = navController::popBackStack,
                onSaved = { id ->
                    if (isNew) {
                        navController.navigate(PetDetailRoute(id)) { popUpTo<PetEdit> { inclusive = true } }
                    } else {
                        navController.popBackStack()
                    }
                },
                onDeleted = { navController.popBackStack<Home>(inclusive = false) },
            )
        }
        composable<PetDetailRoute> { entry ->
            val petId = entry.toRoute<PetDetailRoute>().petId
            PetDetailScreen(
                petId = petId,
                onBack = navController::popBackStack,
                onEditPet = { navController.navigate(PetEdit(petId)) },
                onAddReminder = { navController.navigate(ReminderEdit(petId)) },
                onEditReminder = { id -> navController.navigate(ReminderEdit(petId, id)) },
            )
        }
        composable<ReminderEdit> {
            ReminderEditScreen(onDone = navController::popBackStack)
        }
        composable<SightingCreate> { entry ->
            SightingCreateScreen(
                postId = entry.toRoute<SightingCreate>().postId,
                onDone = navController::popBackStack,
            )
        }
        composable<BusinessEdit> {
            BusinessEditScreen(onDone = navController::popBackStack)
        }
        composable<BusinessProEdit> {
            BusinessProEditScreen(onDone = navController::popBackStack)
        }
        composable<ProductEdit> { entry ->
            ProductEditScreen(productId = entry.toRoute<ProductEdit>().productId, onDone = navController::popBackStack)
        }
        composable<BusinessDetail> { entry ->
            BusinessDetailScreen(businessId = entry.toRoute<BusinessDetail>().businessId, onBack = navController::popBackStack)
        }
    }

    LaunchedEffect(authState) {
        val destination = navController.currentDestination
        // Dentro de la app = cualquier pantalla que no sea de auth.
        val insideApp = destination != null &&
            !destination.hasRoute<Welcome>() &&
            !destination.hasRoute<Register>() &&
            !destination.hasRoute<Login>()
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
