package com.example.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AiReelRepository
import com.example.data.CutSyncRepository
import com.example.data.SettingsRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOutUser
import com.example.ui.components.CinemaLaunchOverlay
import com.example.ui.screens.AnalyzeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.RemixSetupScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioEditorScreen
import com.example.ui.theme.StudioTheme
import com.example.viewmodel.CutSyncViewModel
import com.example.viewmodel.SettingsViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.Serializable

@Serializable
data object AnalyzeRoute

@Serializable
data object RemixSetupRoute

@Serializable
data object StudioRoute

@Serializable
data object LibraryRoute

@Serializable
data object SettingsRoute

private data class TopDestination(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun CutSyncApp(
    settingsViewModel: SettingsViewModel,
    auth: FirebaseAuth = Firebase.auth,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val kinSettings by settingsViewModel.settingsState.collectAsStateWithLifecycle()

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var showLaunchIntro by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                themePreference = kinSettings.themePreference,
                onToggleTheme = settingsViewModel::setThemePreference,
                onAuthSuccess = {}
            )
        } else {
            val uid = user.uid
            key(uid) {
                AuthenticatedStudioHost(
                    currentUser = user,
                    settingsViewModel = settingsViewModel,
                    onSignOut = {
                        signOutUser(credentialManager, scope)
                    }
                )
            }
        }

        if (showLaunchIntro) {
            CinemaLaunchOverlay(
                onFinished = { showLaunchIntro = false }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedStudioHost(
    currentUser: FirebaseUser,
    settingsViewModel: SettingsViewModel,
    onSignOut: () -> Unit,
) {
    val uid = currentUser.uid
    val palette = StudioTheme.colors
    val kinSettings by settingsViewModel.settingsState.collectAsStateWithLifecycle()
    val settingsBanner by settingsViewModel.settingsBanner.collectAsStateWithLifecycle()

    val viewModel: CutSyncViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CutSyncViewModel(
                    repository = CutSyncRepository(db),
                    aiRepository = AiReelRepository(),
                    settingsRepository = SettingsRepository(app.applicationContext),
                    currentUserId = uid
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    LaunchedEffect(statusBanner) {
        val message = statusBanner
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.dismissBanner()
        }
    }

    LaunchedEffect(settingsBanner) {
        val message = settingsBanner
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            settingsViewModel.dismissSettingsBanner()
        }
    }

    val destinations = remember {
        listOf(
            TopDestination(
                route = AnalyzeRoute,
                labelRes = R.string.nav_analyze,
                selectedIcon = Icons.Filled.AutoAwesome,
                unselectedIcon = Icons.Outlined.AutoAwesome,
                testTag = "nav_analyze"
            ),
            TopDestination(
                route = StudioRoute,
                labelRes = R.string.nav_studio,
                selectedIcon = Icons.Filled.Tune,
                unselectedIcon = Icons.Outlined.Tune,
                testTag = "nav_studio"
            ),
            TopDestination(
                route = LibraryRoute,
                labelRes = R.string.nav_library,
                selectedIcon = Icons.Filled.CollectionsBookmark,
                unselectedIcon = Icons.Outlined.CollectionsBookmark,
                testTag = "nav_library"
            )
        )
    }

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openSettings() {
        if (currentDestination?.hasRoute<SettingsRoute>() != true) {
            navController.navigate(SettingsRoute) {
                launchSingleTop = true
            }
        }
    }

    var accountMenuExpanded by remember { mutableStateOf(false) }
    val hideBottomChrome = currentDestination?.hasRoute<RemixSetupRoute>() == true ||
        currentDestination?.hasRoute<SettingsRoute>() == true

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            containerColor = palette.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column {
                    CenterAlignedTopAppBar(
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = palette.background,
                            titleContentColor = palette.textPrimary
                        ),
                        title = {
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = palette.textPrimary)) {
                                        append("Cut")
                                    }
                                    withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = palette.textSecondary)) {
                                        append("Sync")
                                    }
                                },
                                style = MaterialTheme.typography.titleLarge
                            )
                        },
                        actions = {
                            IconButton(
                                onClick = { openSettings() },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("open_settings_button")
                            ) {
                                Icon(
                                    imageVector = if (currentDestination?.hasRoute<SettingsRoute>() == true) {
                                        Icons.Filled.Settings
                                    } else {
                                        Icons.Outlined.Settings
                                    },
                                    contentDescription = "Kin and studio settings",
                                    tint = palette.textSecondary
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { accountMenuExpanded = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("account_menu_button")
                                ) {
                                    val photoUrl = currentUser.photoUrl
                                    if (photoUrl != null) {
                                        AsyncImage(
                                            model = photoUrl,
                                            contentDescription = "Account menu",
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(palette.surfaceAlt),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = (currentUser.displayName?.firstOrNull()
                                                    ?: currentUser.email?.firstOrNull()
                                                    ?: 'C').uppercaseChar().toString(),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = palette.textPrimary
                                            )
                                        }
                                    }
                                }
                                DropdownMenu(
                                    expanded = accountMenuExpanded,
                                    onDismissRequest = { accountMenuExpanded = false },
                                    containerColor = palette.surface
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = currentUser.displayName ?: "Creator",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = currentUser.email.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                    HorizontalDivider(color = palette.hairline)
                                    DropdownMenuItem(
                                        text = { Text("Kin & OpenRouter Keys", color = palette.textPrimary) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Key,
                                                contentDescription = null,
                                                tint = palette.textPrimary
                                            )
                                        },
                                        onClick = {
                                            accountMenuExpanded = false
                                            openSettings()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.sign_out), color = palette.errorAccent) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                                contentDescription = null,
                                                tint = palette.errorAccent
                                            )
                                        },
                                        onClick = {
                                            accountMenuExpanded = false
                                            onSignOut()
                                        }
                                    )
                                }
                            }
                        }
                    )
                    HorizontalDivider(color = palette.hairline)
                }
            },
            bottomBar = {
                if (!useRail && !hideBottomChrome) {
                    Column {
                        HorizontalDivider(color = palette.hairline)
                        NavigationBar(
                            containerColor = palette.surface,
                            tonalElevation = 0.dp
                        ) {
                            destinations.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = palette.textPrimary,
                                        selectedTextColor = palette.textPrimary,
                                        indicatorColor = Color.Transparent,
                                        unselectedIconColor = palette.textMuted,
                                        unselectedTextColor = palette.textMuted
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !hideBottomChrome) {
                    NavigationRail(
                        containerColor = palette.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentDestination?.hasRoute(dest.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = palette.textPrimary,
                                    selectedTextColor = palette.textPrimary,
                                    indicatorColor = Color.Transparent,
                                    unselectedIconColor = palette.textMuted,
                                    unselectedTextColor = palette.textMuted
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AnalyzeRoute,
                    enterTransition = { fadeIn(animationSpec = tween(220)) + slideInHorizontally(initialOffsetX = { it / 20 }) },
                    exitTransition = { fadeOut(animationSpec = tween(180)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(220)) },
                    popExitTransition = { fadeOut(animationSpec = tween(180)) + slideOutHorizontally(targetOffsetX = { it / 20 }) },
                    modifier = Modifier.weight(1f)
                ) {
                    composable<AnalyzeRoute> {
                        AnalyzeScreen(
                            viewModel = viewModel,
                            kinSettings = kinSettings,
                            onOpenRemixSetup = { navController.navigate(RemixSetupRoute) },
                            onOpenSettings = { openSettings() }
                        )
                    }
                    composable<RemixSetupRoute> {
                        RemixSetupScreen(
                            viewModel = viewModel,
                            kinSettings = kinSettings,
                            onBack = { navController.popBackStack() },
                            onRemixReady = {
                                navController.navigate(StudioRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                }
                            },
                            onOpenSettings = { openSettings() }
                        )
                    }
                    composable<StudioRoute> {
                        StudioEditorScreen(
                            viewModel = viewModel,
                            onNavigateToAnalyze = { navigateTopLevel(AnalyzeRoute) }
                        )
                    }
                    composable<LibraryRoute> {
                        LibraryScreen(
                            viewModel = viewModel,
                            onRecreateBlueprint = { blueprint ->
                                viewModel.selectBlueprintForRemix(blueprint)
                                navController.navigate(RemixSetupRoute)
                            },
                            onOpenProject = { project ->
                                viewModel.openProjectInStudio(project)
                                navigateTopLevel(StudioRoute)
                            },
                            onGoToAnalyze = { navigateTopLevel(AnalyzeRoute) }
                        )
                    }
                    composable<SettingsRoute> {
                        SettingsScreen(
                            settingsViewModel = settingsViewModel,
                            userDisplayName = currentUser.displayName ?: "Creator",
                            userEmail = currentUser.email.orEmpty(),
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
