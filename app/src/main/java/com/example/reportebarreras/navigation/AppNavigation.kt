package com.example.reportebarreras.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.reportebarreras.data.SupabaseRepository
import com.example.reportebarreras.ui.history.ReportHistoryRoute
import com.example.reportebarreras.ui.history.ReportHistoryScreen
import com.example.reportebarreras.ui.login.LoginRoute
import com.example.reportebarreras.ui.login.LoginScreen
import com.example.reportebarreras.ui.report.CreateReportRoute
import com.example.reportebarreras.ui.report.CreateReportScreen

@Composable
fun AppNavigation(navController: NavHostController) {
    var isLoadingSession by remember { mutableStateOf(true) }
    var startDestination by remember { mutableStateOf(LoginRoute.ROUTE) }

    LaunchedEffect(Unit) {
        val email = SupabaseRepository.retrieveUserSession()
        startDestination = if (email != null) {
            CreateReportRoute.createRoute(email)
        } else {
            LoginRoute.ROUTE
        }
        isLoadingSession = false
    }

    AnimatedContent(
        targetState = isLoadingSession,
        transitionSpec = {
            fadeIn(animationSpec = tween(500)) togetherWith fadeOut(animationSpec = tween(500))
        },
        label = "SplashToMainTransition"
    ) { loading ->
        if (loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            )
        } else {
            NavHost(
                navController = navController,
                startDestination = startDestination
            ) {
                composable(LoginRoute.ROUTE) {
                    LoginScreen(
                        onLoginSuccess = { email ->
                            navController.navigate(CreateReportRoute.createRoute(email)) {
                                popUpTo(LoginRoute.ROUTE) { inclusive = true }
                            }
                        }
                    )
                }

                composable(
                    route = CreateReportRoute.ROUTE,
                    arguments = listOf(navArgument("email") { type = NavType.StringType })
                ) { backStackEntry ->
                    val rawEmail = backStackEntry.arguments?.getString("email").orEmpty()
                    val email = Uri.decode(rawEmail).ifBlank {
                        SupabaseRepository.getCurrentUserEmail().orEmpty()
                    }

                    CreateReportScreen(
                        userEmail = email,
                        onLogout = {
                            navController.navigate(LoginRoute.ROUTE) {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onGoToHistory = {
                            navController.navigate(ReportHistoryRoute.createRoute(email))
                        }
                    )
                }

                composable(
                    route = ReportHistoryRoute.ROUTE,
                    arguments = listOf(navArgument("email") { type = NavType.StringType })
                ) { backStackEntry ->
                    val rawEmail = backStackEntry.arguments?.getString("email").orEmpty()
                    val email = Uri.decode(rawEmail).ifBlank {
                        SupabaseRepository.getCurrentUserEmail().orEmpty()
                    }

                    ReportHistoryScreen(
                        userEmail = email,
                        onBack = {
                            navController.popBackStack()
                        }
                    )
                }
            }
        }
    }
}
