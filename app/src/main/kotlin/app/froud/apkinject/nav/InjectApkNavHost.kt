package app.froud.apkinject.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.froud.apkinject.InjectApkApp
import app.froud.apkinject.R
import app.froud.apkinject.ui.about.AboutScreen
import app.froud.apkinject.ui.antisplit.AntisplitScreen
import app.froud.apkinject.ui.filemanager.FileManagerScreen
import app.froud.apkinject.ui.history.HistoryScreen
import app.froud.apkinject.ui.home.HomeScreen
import app.froud.apkinject.ui.inject.InjectScreen
import app.froud.apkinject.ui.onboarding.DocumentScreen
import app.froud.apkinject.ui.onboarding.PermissionScreen
import app.froud.apkinject.ui.splash.SplashScreen
import app.froud.apkinject.ui.theme.Accent
import app.froud.apkinject.ui.theme.Bg
import app.froud.apkinject.ui.theme.TextSecondary

private data class TabItem(val route: String, val labelRes: Int, val icon: ImageVector)

private val tabs = listOf(
    TabItem(Routes.HOME, R.string.nav_home, Icons.Filled.Home),
    TabItem(Routes.ANTISPLIT, R.string.nav_antisplit, Icons.Filled.Shield),
    TabItem(Routes.FILES, R.string.nav_files, Icons.Filled.Folder),
)

@Composable
fun InjectApkNavHost(navController: NavHostController = rememberNavController()) {
    val context = LocalContext.current
    val app = context.applicationContext as InjectApkApp

    NavHost(navController = navController, startDestination = Routes.SPLASH) {
        composable(Routes.SPLASH) {
            SplashScreen(
                onFinished = {
                    val target = if (app.container.onboardingCompleted) Routes.HOME else Routes.PERMISSIONS
                    navController.navigate(target) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.PERMISSIONS) {
            PermissionScreen(
                onContinue = {
                    app.container.onboardingCompleted = true
                    navController.navigate(Routes.DOCUMENT)
                }
            )
        }

        composable(Routes.DOCUMENT) {
            DocumentScreen(
                onContinue = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.PERMISSIONS) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.HOME) {
            MainScaffold(navController) { modifier ->
                HomeScreen(
                    modifier = modifier,
                    onPickApkFile = { path -> navController.navigate(Routes.inject(path, "", false)) },
                    onPickInstalled = { packageName, path -> navController.navigate(Routes.inject(path, packageName, true)) },
                    onHistory = { navController.navigate(Routes.HISTORY) },
                    onAbout = { navController.navigate(Routes.ABOUT) },
                    onSettings = { navController.navigate(Routes.PERMISSIONS) },
                )
            }
        }

        composable(Routes.ANTISPLIT) {
            MainScaffold(navController) { modifier ->
                AntisplitScreen(modifier = modifier)
            }
        }

        composable(Routes.FILES) {
            MainScaffold(navController) { modifier ->
                FileManagerScreen(
                    modifier = modifier,
                    onOpenInject = { path -> navController.navigate(Routes.inject(path, "", false)) },
                    onOpenAntisplit = { path -> navController.navigate(Routes.antisplit(path)) },
                )
            }
        }

        composable(
            route = Routes.ANTISPLIT_NEW_PATTERN,
            arguments = listOf(navArgument("path") { type = NavType.StringType; defaultValue = "" }),
        ) { entry ->
            AntisplitScreen(initialPath = entry.arguments?.getString("path").orEmpty())
        }

        composable(Routes.HISTORY) { HistoryScreen(onBack = { navController.popBackStack() }) }
        composable(Routes.ABOUT) { AboutScreen(onBack = { navController.popBackStack() }) }

        composable(
            route = Routes.INJECT_PATTERN,
            arguments = listOf(
                navArgument("path") { type = NavType.StringType; defaultValue = "" },
                navArgument("packageName") { type = NavType.StringType; defaultValue = "" },
                navArgument("installed") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { entry ->
            InjectScreen(
                path = entry.arguments?.getString("path").orEmpty(),
                packageName = entry.arguments?.getString("packageName").orEmpty(),
                installed = entry.arguments?.getBoolean("installed") ?: false,
                onClose = { navController.popBackStack() },
                onOpenFileManager = {
                    navController.navigate(Routes.FILES) {
                        launchSingleTop = true
                    }
                },
            )
        }
    }
}

@Composable
private fun MainScaffold(
    navController: NavHostController,
    content: @Composable (Modifier) -> Unit,
) {
    Scaffold(
        containerColor = Bg,
        bottomBar = {
            val backStackEntry by navController.currentBackStackEntryAsState()
            val selected = backStackEntry?.destination?.route
            NavigationBar(containerColor = Bg, tonalElevation = 0.dp) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = selected == tab.route,
                        onClick = {
                            if (selected != tab.route) {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(stringResource(tab.labelRes)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Accent,
                            selectedTextColor = Accent,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary,
                            indicatorColor = Bg,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            content(Modifier.fillMaxSize())
        }
    }
}
