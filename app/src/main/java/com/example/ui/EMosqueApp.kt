package com.example.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.auth.signOutUser
import com.example.data.EMosqueRepository
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.MosqueDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RegisterMosqueScreen
import com.example.ui.viewmodel.EMosqueViewModel
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_EXPLORE = "explore"
private const val ROUTE_COMMUNITY = "community"
private const val ROUTE_PROFILE = "profile"
private const val ROUTE_REGISTER = "register"
private const val ROUTE_EDIT = "edit/{mosqueId}"
private const val ROUTE_DETAIL = "detail/{mosqueId}"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val topLevelDestinations = listOf(
    NavDestination(ROUTE_EXPLORE, R.string.nav_mosques, Icons.Rounded.Mosque, Icons.Outlined.Mosque),
    NavDestination(ROUTE_COMMUNITY, R.string.nav_community, Icons.Rounded.Campaign, Icons.Outlined.Campaign),
    NavDestination(ROUTE_PROFILE, R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person),
)

private val topLevelRoutes = topLevelDestinations.mapTo(HashSet()) { it.route }

@Composable
fun EMosqueApp(
    currentUserId: String,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: EMosqueViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val db = FirebaseFirestore.getInstance(
                    context.applicationContext.getString(R.string.firestore_database_id)
                )
                EMosqueViewModel(
                    repository = EMosqueRepository(db),
                    currentUserId = currentUserId,
                )
            }
        },
    )

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val isTopLevel = currentRoute in topLevelRoutes

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (isTopLevel && !useNavRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        topLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        navController.navigate(dest.route) {
                                            popUpTo(ROUTE_EXPLORE) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_${dest.route}"),
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentRoute == ROUTE_EXPLORE || currentRoute == ROUTE_PROFILE) {
                    ExtendedFloatingActionButton(
                        onClick = { navController.navigate(ROUTE_REGISTER) },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("Register") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_register_mosque"),
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isTopLevel && useNavRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        topLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        navController.navigate(dest.route) {
                                            popUpTo(ROUTE_EXPLORE) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_EXPLORE,
                    enterTransition = { fadeIn(animationSpec = tween(180)) },
                    exitTransition = { fadeOut(animationSpec = tween(150)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                    popExitTransition = { fadeOut(animationSpec = tween(150)) },
                    modifier = Modifier.weight(1f),
                ) {
                    composable(ROUTE_EXPLORE) {
                        ExploreScreen(
                            viewModel = viewModel,
                            onMosqueClick = { id -> navController.navigate("detail/$id") },
                            onRegisterClick = { navController.navigate(ROUTE_REGISTER) },
                        )
                    }
                    composable(ROUTE_COMMUNITY) {
                        FeedScreen(
                            viewModel = viewModel,
                            onMosqueClick = { id -> navController.navigate("detail/$id") },
                        )
                    }
                    composable(ROUTE_PROFILE) {
                        ProfileScreen(
                            viewModel = viewModel,
                            onMosqueClick = { id -> navController.navigate("detail/$id") },
                            onRegisterClick = { navController.navigate(ROUTE_REGISTER) },
                            onSignOutClick = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = onSignedOut,
                                )
                            },
                        )
                    }
                    composable(ROUTE_REGISTER) {
                        RegisterMosqueScreen(
                            editingMosqueId = null,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onSaved = { newId ->
                                navController.navigate("detail/$newId") {
                                    popUpTo(ROUTE_REGISTER) { inclusive = true }
                                }
                            },
                        )
                    }
                    composable(
                        route = ROUTE_EDIT,
                        arguments = listOf(navArgument("mosqueId") { type = NavType.StringType }),
                    ) { entry ->
                        val mosqueId = entry.arguments?.getString("mosqueId") ?: return@composable
                        RegisterMosqueScreen(
                            editingMosqueId = mosqueId,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onSaved = { navController.popBackStack() },
                        )
                    }
                    composable(
                        route = ROUTE_DETAIL,
                        arguments = listOf(navArgument("mosqueId") { type = NavType.StringType }),
                    ) { entry ->
                        val mosqueId = entry.arguments?.getString("mosqueId") ?: return@composable
                        MosqueDetailScreen(
                            mosqueId = mosqueId,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onEditMosque = { id -> navController.navigate("edit/$id") },
                        )
                    }
                }
            }
        }
    }
}
