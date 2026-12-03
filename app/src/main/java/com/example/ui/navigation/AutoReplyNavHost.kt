package com.example.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.*
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.TrainingViewModel

private data class TopTab(
    val route: AppRoute,
    val label: String,
    val icon: ImageVector
)

@Composable
fun AutoReplyNavHost(
    initialOnboardingDone: Boolean,
    mainViewModel: MainViewModel = hiltViewModel(),
    trainingViewModel: TrainingViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val settings by mainViewModel.settings.collectAsState()
    val toastMsg by mainViewModel.toastMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMsg) {
        toastMsg?.let {
            snackbarHostState.showSnackbar(it)
            mainViewModel.clearToast()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination?.route.orEmpty()
    val isOnboarding = currentDest.contains("Onboarding") || (!initialOnboardingDone && currentDest.isEmpty())
    val isAnalytics = currentDest.contains("Analytics")

    val tabs = remember {
        listOf(
            TopTab(AppRoute.Dashboard, "ড্যাশবোর্ড", Icons.Default.Dashboard),
            TopTab(AppRoute.Training, "ট্রেনিং", Icons.Default.Psychology),
            TopTab(AppRoute.ChatLog, "চ্যাট লগ", Icons.Default.Forum),
            TopTab(AppRoute.OrdersLeads, "অর্ডার", Icons.Default.ShoppingBag),
            TopTab(AppRoute.Settings, "সেটিংস", Icons.Default.Settings)
        )
    }

    var trainingInitialTab by remember { mutableIntStateOf(0) }

    val configuration = LocalConfiguration.current
    val useRail = configuration.screenWidthDp >= 600

    val startDest: AppRoute = if (initialOnboardingDone) AppRoute.Dashboard else AppRoute.Onboarding

    fun navigateTop(route: AppRoute) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Row(modifier = Modifier.fillMaxSize()) {
        if (useRail && !isOnboarding && !isAnalytics) {
            NavigationRail {
                tabs.forEach { tab ->
                    val selected = currentDest.contains(tab.route::class.simpleName ?: "")
                    NavigationRailItem(
                        selected = selected,
                        onClick = { navigateTop(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && !isOnboarding && !isAnalytics) {
                    NavigationBar {
                        tabs.forEach { tab ->
                            val selected = currentDest.contains(tab.route::class.simpleName ?: "")
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTop(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = startDest,
                modifier = Modifier.fillMaxSize().padding(innerPadding)
            ) {
                composable<AppRoute.Onboarding> {
                    OnboardingScreen(
                        mainViewModel = mainViewModel,
                        trainingViewModel = trainingViewModel,
                        onFinished = {
                            navController.navigate(AppRoute.Dashboard) {
                                popUpTo<AppRoute.Onboarding> { inclusive = true }
                            }
                        }
                    )
                }
                composable<AppRoute.Dashboard> {
                    DashboardScreen(
                        viewModel = mainViewModel,
                        onOpenAnalytics = { navController.navigate(AppRoute.Analytics) },
                        onOpenTrainingPlayground = {
                            trainingInitialTab = 5
                            navigateTop(AppRoute.Training)
                        }
                    )
                }
                composable<AppRoute.Training> {
                    TrainingScreen(viewModel = trainingViewModel, initialTab = trainingInitialTab)
                }
                composable<AppRoute.ChatLog> {
                    ChatLogScreen(viewModel = mainViewModel)
                }
                composable<AppRoute.OrdersLeads> {
                    OrdersLeadsScreen(viewModel = mainViewModel)
                }
                composable<AppRoute.Analytics> {
                    AnalyticsScreen(
                        viewModel = mainViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable<AppRoute.Settings> {
                    SettingsScreen(
                        viewModel = mainViewModel,
                        onOpenAnalytics = { navController.navigate(AppRoute.Analytics) },
                        onReopenOnboarding = { navController.navigate(AppRoute.Onboarding) }
                    )
                }
            }
        }
    }
}
