package com.kiseki.app.ui.navigation

import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kiseki.app.ui.screens.auth.CreateVaultScreen
import com.kiseki.app.ui.screens.auth.UnlockVaultScreen
import com.kiseki.app.ui.screens.dayview.DayViewScreen
import com.kiseki.app.ui.screens.editor.EntryEditorScreen
import com.kiseki.app.ui.screens.home.HomeScreen
import com.kiseki.app.ui.screens.pixels.YearInPixelsScreen
import com.kiseki.app.ui.screens.search.SearchScreen
import com.kiseki.app.ui.screens.settings.SettingsScreen
import com.kiseki.app.ui.screens.storyline.StorylineScreen
import com.kiseki.app.ui.viewmodel.VaultViewModel

sealed class Screen(val route: String) {
    data object CreateVault : Screen("create_vault")
    data object UnlockVault : Screen("unlock_vault")
    data object Home : Screen("home")
    data object Storyline : Screen("storyline")
    data object Pixels : Screen("pixels")
    data object Search : Screen("search?tag={tag}") {
        fun createRoute(tag: String? = null) =
            if (!tag.isNullOrBlank()) "search?tag=${Uri.encode(tag)}" else "search"
    }
    data object Settings : Screen("settings")
    data object DayView : Screen("day_view/{date}") {
        fun createRoute(date: String) = "day_view/$date"
    }
    data object Editor : Screen("editor/{date}?entryId={entryId}") {
        fun createRoute(date: String, entryId: String? = null) =
            if (entryId != null) "editor/$date?entryId=$entryId" else "editor/$date"
    }
}

data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

val BOTTOM_NAV_ITEMS = listOf(
    BottomNavItem(Screen.Home.route, "Home", Icons.Default.Home),
    BottomNavItem(Screen.Storyline.route, "Storyline", Icons.Default.AutoStories),
    BottomNavItem(Screen.Pixels.route, "Pixels", Icons.Default.GridView),
    BottomNavItem("search", "Search", Icons.Default.Search),
    BottomNavItem(Screen.Settings.route, "Settings", Icons.Default.Settings)
)

@Composable
fun AppNavigation(viewModel: VaultViewModel) {
    val vaultExists by viewModel.vaultExists.collectAsState()
    val isUnlocked by viewModel.isUnlocked.collectAsState()

    when {
        vaultExists == null -> {
            // Initializing / checking metadata
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        vaultExists == false -> {
            CreateVaultScreen(viewModel = viewModel)
        }
        !isUnlocked -> {
            UnlockVaultScreen(viewModel = viewModel)
        }
        else -> {
            MainAppScaffold(viewModel = viewModel)
        }
    }
}

@Composable
private fun MainAppScaffold(viewModel: VaultViewModel) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Check if the current destination is one of the top-level bottom nav screens
    val isBottomBarVisible = currentRoute in listOf(
        Screen.Home.route,
        Screen.Storyline.route,
        Screen.Pixels.route,
        Screen.Search.route,
        "search",
        Screen.Settings.route
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (isBottomBarVisible) {
                val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                NavigationBar(
                    modifier = Modifier.drawBehind {
                        drawLine(
                            color = borderColor,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, 0f),
                            strokeWidth = 1.dp.toPx()
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    BOTTOM_NAV_ITEMS.forEach { item ->
                        val isSelected = currentRoute?.startsWith(item.route) == true ||
                                (item.route == "search" && currentRoute?.startsWith("search") == true)
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label
                                )
                            },
                            label = {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = Color.Transparent,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            enterTransition = { fadeIn(animationSpec = tween(220)) },
            exitTransition = { fadeOut(animationSpec = tween(180)) },
            popEnterTransition = { fadeIn(animationSpec = tween(220)) },
            popExitTransition = { fadeOut(animationSpec = tween(180)) }
        ) {
            composable(Screen.Home.route) {
                HomeScreen(
                    viewModel = viewModel,
                    onNavigateToDay = { date ->
                        navController.navigate(Screen.DayView.createRoute(date))
                    },
                    onNavigateToEditor = { date, entryId ->
                        navController.navigate(Screen.Editor.createRoute(date, entryId))
                    },
                    onNavigateToStoryline = {
                        navController.navigate(Screen.Storyline.route)
                    },
                    onNavigateToSearchWithTag = { tag ->
                        navController.navigate(Screen.Search.createRoute(tag))
                    }
                )
            }

            composable(Screen.Storyline.route) {
                StorylineScreen(
                    viewModel = viewModel,
                    onNavigateToDay = { date ->
                        navController.navigate(Screen.DayView.createRoute(date))
                    },
                    onNavigateToEditor = { date, entryId ->
                        navController.navigate(Screen.Editor.createRoute(date, entryId))
                    },
                    onNavigateToSearchWithTag = { tag ->
                        navController.navigate(Screen.Search.createRoute(tag))
                    }
                )
            }

            composable(Screen.Pixels.route) {
                YearInPixelsScreen(
                    viewModel = viewModel,
                    onNavigateToDay = { date ->
                        navController.navigate(Screen.DayView.createRoute(date))
                    }
                )
            }

            composable(
                route = Screen.Search.route,
                arguments = listOf(
                    navArgument("tag") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { backStackEntry ->
                val tag = backStackEntry.arguments?.getString("tag")
                SearchScreen(
                    initialTag = tag,
                    viewModel = viewModel,
                    onNavigateToDay = { date ->
                        navController.navigate(Screen.DayView.createRoute(date))
                    }
                )
            }

            composable(Screen.Settings.route) {
                SettingsScreen(
                    viewModel = viewModel,
                    onLockVault = {
                        // Handled automatically by isUnlocked state change
                    }
                )
            }

            composable(
                route = Screen.DayView.route,
                arguments = listOf(
                    navArgument("date") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val date = backStackEntry.arguments?.getString("date") ?: ""
                DayViewScreen(
                    initialDate = date,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onNavigateToEditor = { editDate, entryId ->
                        navController.navigate(Screen.Editor.createRoute(editDate, entryId))
                    },
                    onNavigateToSearchWithTag = { tag ->
                        navController.navigate(Screen.Search.createRoute(tag))
                    }
                )
            }

            composable(
                route = Screen.Editor.route,
                arguments = listOf(
                    navArgument("date") { type = NavType.StringType },
                    navArgument("entryId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { backStackEntry ->
                val date = backStackEntry.arguments?.getString("date") ?: ""
                val entryId = backStackEntry.arguments?.getString("entryId")
                EntryEditorScreen(
                    date = date,
                    entryId = entryId,
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}
