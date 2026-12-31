package com.krishna.zevu.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.krishna.zevu.ZevuApp
import com.krishna.zevu.integrations.MediaSessionMonitor
import com.krishna.zevu.overlay.IslandOverlayService
import com.krishna.zevu.permissions.PermissionManager
import com.krishna.zevu.ui.screens.AboutScreen
import com.krishna.zevu.ui.screens.AppOpeningLogoReveal
import com.krishna.zevu.ui.screens.CustomizationStudioScreen
import com.krishna.zevu.ui.screens.FeatureManagerScreen
import com.krishna.zevu.ui.screens.FirstLaunchOnboarding
import com.krishna.zevu.ui.screens.HomeDashboardScreen
import com.krishna.zevu.ui.screens.MediaDiagnosticsScreen
import com.krishna.zevu.ui.screens.PerformanceCentreScreen
import com.krishna.zevu.ui.screens.PermissionsCentreScreen
import com.krishna.zevu.ui.screens.PrivacyCentreScreen
import com.krishna.zevu.ui.theme.ZevuColors
import com.krishna.zevu.ui.theme.ZevuTheme

private data class NavDest(val route: String, val label: String, val icon: ImageVector)

private val bottomDestinations = listOf(
    NavDest("home", "Home", Icons.Rounded.Dashboard),
    NavDest("studio", "Studio", Icons.Rounded.Palette),
    NavDest("features", "Features", Icons.Rounded.Tune),
    NavDest("performance", "Perf", Icons.Rounded.Speed),
    NavDest("about", "About", Icons.Rounded.Info)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Ensure overlay resumes automatically when user opens app with permissions granted
        val cfg = ZevuApp.instance.preferences.current()
        if (cfg.enabled && PermissionManager.check(this).overlayGranted) {
            IslandOverlayService.start(this)
        }

        setContent {
            ZevuTheme {
                val prefs = ZevuApp.instance.preferences
                val cfg by prefs.config.collectAsState()
                var showLaunchReveal by remember { mutableStateOf(cfg.onboardingCompleted && !cfg.reducedMotion) }

                Box(modifier = Modifier.fillMaxSize().background(ZevuColors.Background)) {
                    if (!cfg.onboardingCompleted) {
                        FirstLaunchOnboarding(onComplete = {
                            prefs.update { it.copy(onboardingCompleted = true) }
                            val perms = PermissionManager.check(this@MainActivity)
                            if (prefs.current().enabled && perms.overlayGranted) {
                                IslandOverlayService.start(this@MainActivity)
                            }
                        })
                    } else {
                        ZevuMainScaffold()
                        if (showLaunchReveal) {
                            AppOpeningLogoReveal(
                                reducedMotion = cfg.reducedMotion,
                                onFinished = { showLaunchReveal = false }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val perms = PermissionManager.check(this)
        if (perms.notificationListenerGranted) {
            MediaSessionMonitor.start(this)
        }
        val cfg = ZevuApp.instance.preferences.current()
        if (cfg.enabled && perms.overlayGranted) {
            IslandOverlayService.start(this)
        }
    }
}

@Composable
private fun ZevuMainScaffold() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "home"

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(ZevuColors.Background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        containerColor = ZevuColors.Background,
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF0A0D14),
                contentColor = ZevuColors.TextPrimary,
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                bottomDestinations.forEach { dest ->
                    val selected = currentRoute == dest.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(dest.route) {
                                popUpTo("home") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label, fontSize = 10.5.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ZevuColors.Background,
                            selectedTextColor = ZevuColors.Violet,
                            indicatorColor = ZevuColors.Violet,
                            unselectedIconColor = ZevuColors.TextSecondary,
                            unselectedTextColor = ZevuColors.TextSecondary
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ZevuColors.Background)
                .padding(padding)
        ) {
            NavHost(navController = navController, startDestination = "home") {
                composable("home") {
                    HomeDashboardScreen(onNavigate = { route -> navController.navigate(route) })
                }
                composable("studio") { CustomizationStudioScreen() }
                composable("features") {
                    FeatureManagerScreen(onNavigate = { route -> navController.navigate(route) })
                }
                composable("performance") { PerformanceCentreScreen() }
                composable("permissions") { PermissionsCentreScreen() }
                composable("privacy") { PrivacyCentreScreen() }
                composable("media_diagnostics") { MediaDiagnosticsScreen() }
                composable("about") { AboutScreen() }
            }
        }
    }
}
