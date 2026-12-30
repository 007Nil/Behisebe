package com.nil.behisebe.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nil.behisebe.BehisebeApp
import com.nil.behisebe.data.db.ANY_CATEGORY
import com.nil.behisebe.ui.screens.addedit.AddEditScreen
import com.nil.behisebe.ui.screens.categories.CategoriesScreen
import com.nil.behisebe.ui.screens.find.FIND_CATEGORY
import com.nil.behisebe.ui.screens.find.FIND_MONTH
import com.nil.behisebe.ui.screens.find.FindScreen
import com.nil.behisebe.ui.screens.home.HomeScreen
import com.nil.behisebe.ui.screens.investments.InvestmentsScreen
import com.nil.behisebe.ui.screens.stats.StatsScreen

private const val ADD_EDIT_ROUTE = "add_edit?expenseId={expenseId}"
private const val NEW_EXPENSE_ID = -1L
private const val INVESTMENTS_ROUTE = "investments"
private const val FIND_ROUTE = "find?month={$FIND_MONTH}&categoryId={$FIND_CATEGORY}"
private const val KEY_SAVED_MONTH = "savedMonth"
private const val TRANSITION_MILLIS = 220

private enum class TopLevelScreen(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    Home("home", "Home", Icons.Outlined.Home, Icons.Filled.Home),
    Stats("stats", "Stats", Icons.Outlined.PieChart, Icons.Filled.PieChart),
    Categories("categories", "Categories", Icons.Outlined.Category, Icons.Filled.Category),
}

/**
 * [addExpenseRequested] is set by the launcher shortcut. It opens the form for a new expense,
 * unless that is already open: a form in progress is never replaced.
 */
@Composable
fun AppNavigation(addExpenseRequested: Boolean, onAddExpenseHandled: () -> Unit) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    // There is no entry yet on the very first frame, which always leads to a top-level screen.
    val showBottomBar =
        currentRoute == null || TopLevelScreen.entries.any { it.route == currentRoute }

    // Opening a form during a restore would let it write into the data being replaced.
    val backups = (LocalContext.current.applicationContext as BehisebeApp).backupRepository
    val isRestoring by backups.isRestoring.collectAsState()
    LaunchedEffect(addExpenseRequested, navBackStackEntry != null, isRestoring) {
        val entry = navBackStackEntry ?: return@LaunchedEffect
        if (!addExpenseRequested || isRestoring) return@LaunchedEffect
        if (!entry.isNewExpenseForm()) navController.navigate("add_edit")
        onAddExpenseHandled()
    }

    Scaffold(
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = expandVertically(tween(TRANSITION_MILLIS), expandFrom = Alignment.Top),
                exit = shrinkVertically(tween(TRANSITION_MILLIS), shrinkTowards = Alignment.Top),
            ) {
                NavigationBar {
                    TopLevelScreen.entries.forEach { screen ->
                        val selected = screen.route == currentRoute
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) screen.selectedIcon else screen.icon,
                                    contentDescription = null,
                                )
                            },
                            label = { Text(screen.label) },
                        )
                    }
                }
            }
        },
        // Each screen has its own Scaffold that handles the system bars, so this one only makes
        // room for the bottom bar.
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelScreen.Home.route,
            modifier = Modifier
                .padding(innerPadding)
                // The bottom bar already covers the navigation bar inset. On AddEdit, where the
                // bar is hidden, the padding is zero and the screen receives the full insets.
                .consumeWindowInsets(innerPadding)
                .windowInsetsPadding(
                    WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                ),
            enterTransition = { fadeIn(tween(TRANSITION_MILLIS)) },
            exitTransition = { fadeOut(tween(TRANSITION_MILLIS)) },
        ) {
            composable(TopLevelScreen.Home.route) { entry ->
                val savedMonth by entry.savedStateHandle
                    .getStateFlow<String?>(KEY_SAVED_MONTH, null)
                    .collectAsState()
                HomeScreen(
                    savedMonth = savedMonth,
                    onSavedMonthShown = { entry.savedStateHandle[KEY_SAVED_MONTH] = null },
                    onSearch = {
                        navController.navigate("find") { launchSingleTop = true }
                    },
                    onAddExpense = {
                        navController.navigate("add_edit") { launchSingleTop = true }
                    },
                    onEditExpense = { id ->
                        navController.navigate("add_edit?expenseId=$id") { launchSingleTop = true }
                    },
                )
            }
            composable(TopLevelScreen.Stats.route) {
                StatsScreen(
                    onOpenCategory = { month, categoryId ->
                        navController.navigate("find?month=$month&categoryId=$categoryId") {
                            launchSingleTop = true
                        }
                    },
                    onOpenInvestments = {
                        navController.navigate(INVESTMENTS_ROUTE) { launchSingleTop = true }
                    },
                )
            }
            composable(TopLevelScreen.Categories.route) {
                CategoriesScreen()
            }
            composable(
                route = ADD_EDIT_ROUTE,
                arguments = listOf(navArgument("expenseId") {
                    type = NavType.LongType
                    defaultValue = NEW_EXPENSE_ID
                }),
                enterTransition = {
                    fadeIn(tween(TRANSITION_MILLIS)) +
                        slideInVertically(tween(TRANSITION_MILLIS)) { it / 12 }
                },
                popExitTransition = {
                    fadeOut(tween(TRANSITION_MILLIS)) +
                        slideOutVertically(tween(TRANSITION_MILLIS)) { it / 12 }
                },
            ) { backStackEntry ->
                AddEditScreen(
                    expenseId = backStackEntry.arguments?.getLong("expenseId")
                        ?.takeIf { it != NEW_EXPENSE_ID },
                    onDone = { savedMonth ->
                        // Home reads this; anywhere else it has no effect.
                        if (savedMonth != null) {
                            navController.previousBackStackEntry?.savedStateHandle
                                ?.set(KEY_SAVED_MONTH, savedMonth)
                        }
                        navController.close(backStackEntry)
                    },
                )
            }
            composable(INVESTMENTS_ROUTE) { entry ->
                InvestmentsScreen(onBack = { navController.close(entry) })
            }
            composable(
                route = FIND_ROUTE,
                arguments = listOf(
                    navArgument(FIND_MONTH) { defaultValue = "" },
                    navArgument(FIND_CATEGORY) {
                        type = NavType.LongType
                        defaultValue = ANY_CATEGORY
                    },
                ),
            ) { entry ->
                FindScreen(
                    onBack = { navController.close(entry) },
                    onEditExpense = { id ->
                        navController.navigate("add_edit?expenseId=$id") { launchSingleTop = true }
                    },
                )
            }
        }
    }
}

private fun NavBackStackEntry.isNewExpenseForm(): Boolean =
    destination.route == ADD_EDIT_ROUTE && arguments?.getLong("expenseId") == NEW_EXPENSE_ID

/** Leaves the screen of [entry]. Does nothing if it is no longer on top, e.g. on a second tap. */
private fun NavController.close(entry: NavBackStackEntry) {
    if (currentBackStackEntry?.id == entry.id) popBackStack()
}
