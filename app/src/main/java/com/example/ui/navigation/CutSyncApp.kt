package com.example.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import com.example.model.ThemePreference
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
import androidx.compose.material3.Surface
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
import com.example.model.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.LogoutScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOutUser
import com.example.ui.components.CinemaLaunchOverlay
import com.example.ui.components.CutSyncLogoMark
import com.example.ui.components.bouncyPress
import com.example.ui.screens.AnalyzeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ProfileScreen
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

@Serializable
data object ProfileRoute

@Serializable
data object LogoutRoute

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
    var justLoggedOutMessage by rememberSaveable { mutableStateOf<String?>(null) }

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
                onAuthSuccess = { justLoggedOutMessage = null },
                onSignUpProfileReady = { data ->
                    settingsViewModel.completeCreatorOnboarding(
                        displayName = data.creatorHandle,
                        niche = data.preferredNiche,
                        enrollInKin = data.enrollInKin
                    )
                },
                justLoggedOutMessage = justLoggedOutMessage,
                onDismissLoggedOutMessage = { justLoggedOutMessage = null }
            )
        } else {
            val uid = user.uid
            key(uid) {
                AuthenticatedStudioHost(
                    currentUser = user,
                    settingsViewModel = settingsViewModel,
                    onSignOut = {
                        justLoggedOutMessage = "Signed out safely — your blueprints & projects remain synced."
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
internal fun AuthenticatedStudioHost(
    currentUser: FirebaseUser?,
    settingsViewModel: SettingsViewModel,
    onSignOut: () -> Unit,
    overrideViewModel: CutSyncViewModel? = null,
    userDisplayNameOverride: String = currentUser?.displayName ?: "Creator",
    userEmailOverride: String = currentUser?.email.orEmpty(),
    userPhotoUrlOverride: android.net.Uri? = currentUser?.photoUrl,
    skipLogoutAnimationDelay: Boolean = false,
) {
    val uid = currentUser?.uid ?: "local_test_user"
    val palette = StudioTheme.colors
    val kinSettings by settingsViewModel.settingsState.collectAsStateWithLifecycle()
    val settingsBanner by settingsViewModel.settingsBanner.collectAsStateWithLifecycle()
    val effectiveDisplayName = kinSettings.creatorDisplayName.ifBlank { userDisplayNameOverride }

    val viewModel: CutSyncViewModel = overrideViewModel ?: viewModel(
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
    val blueprintsState by viewModel.blueprintsState.collectAsStateWithLifecycle()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val savedBlueprintsCount = (blueprintsState as? UiState.Success)?.data?.size ?: 0
    val savedProjectsCount = (projectsState as? UiState.Success)?.data?.size ?: 0

    LaunchedEffect(currentDestination?.route) {
        snackbarHostState.currentSnackbarData?.dismiss()
    }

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
                selectedIcon = Icons.Filled.Home,
                unselectedIcon = Icons.Outlined.Home,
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

    fun openProfile() {
        if (currentDestination?.hasRoute<ProfileRoute>() != true) {
            navController.navigate(ProfileRoute) {
                launchSingleTop = true
            }
        }
    }

    fun openLogout() {
        if (currentDestination?.hasRoute<LogoutRoute>() != true) {
            navController.navigate(LogoutRoute) {
                launchSingleTop = true
            }
        }
    }

    var accountMenuExpanded by remember { mutableStateOf(false) }
    val hideBottomChrome = currentDestination?.hasRoute<RemixSetupRoute>() == true ||
        currentDestination?.hasRoute<SettingsRoute>() == true ||
        currentDestination?.hasRoute<ProfileRoute>() == true ||
        currentDestination?.hasRoute<LogoutRoute>() == true

    fun getDestinationIndex(dest: androidx.navigation.NavDestination?): Int {
        return when {
            dest?.hasRoute<AnalyzeRoute>() == true -> 0
            dest?.hasRoute<StudioRoute>() == true -> 1
            dest?.hasRoute<LibraryRoute>() == true -> 2
            dest?.hasRoute<ProfileRoute>() == true -> 3
            else -> 0
        }
    }
    val currentTopLevelIndex = getDestinationIndex(currentDestination)
    var dragTotalX by remember { mutableFloatStateOf(0f) }
    val swipeThreshold = 100f

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = palette.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    if (!hideBottomChrome) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = palette.surface.copy(alpha = 0.94f),
                                border = BorderStroke(1.2.dp, palette.hairline),
                                shape = RoundedCornerShape(999.dp),
                                tonalElevation = 6.dp,
                                shadowElevation = 10.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Left Brand Title
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { navigateTopLevel(AnalyzeRoute) }
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        CutSyncLogoMark(size = 24.dp)
                                        Text(
                                            text = buildAnnotatedString {
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = palette.textPrimary)) {
                                                    append("Cut")
                                                }
                                                withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = palette.textSecondary)) {
                                                    append("Sync")
                                                }
                                            },
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }

                                    // Middle Engine Status Indicator Pill
                                    val isKin = kinSettings.isUsingOpenRouter
                                    val activeModel = kinSettings.activeProfile?.selectedModel
                                    Surface(
                                        color = palette.surfaceAlt,
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(0.8.dp, palette.hairline)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .background(if (isKin) palette.successAccent else palette.primaryAccent, CircleShape)
                                            )
                                            Text(
                                                text = if (isKin && activeModel != null) "Kin · ${activeModel.displayName.take(12)}" else "CutSync Core",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textSecondary,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    // Right Action Icons
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        IconButton(
                                            onClick = { openSettings() },
                                            modifier = Modifier
                                                .size(36.dp)
                                                .testTag("open_settings_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Settings,
                                                contentDescription = "Studio Settings",
                                                tint = palette.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        // Profile Pill Button
                                        val profileInteraction = remember { MutableInteractionSource() }
                                        Surface(
                                            color = palette.surfaceAlt,
                                            border = BorderStroke(1.dp, palette.hairline),
                                            shape = RoundedCornerShape(999.dp),
                                            modifier = Modifier
                                                .height(36.dp)
                                                .bouncyPress(profileInteraction, pressedScale = 0.95f)
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable(
                                                    interactionSource = profileInteraction,
                                                    indication = null,
                                                    onClick = { openProfile() }
                                                )
                                                .testTag("open_profile_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (userPhotoUrlOverride != null) {
                                                    AsyncImage(
                                                        model = userPhotoUrlOverride,
                                                        contentDescription = null,
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .clip(CircleShape),
                                                        contentScale = ContentScale.Crop
                                                    )
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .clip(CircleShape)
                                                            .background(palette.primaryAccent),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = effectiveDisplayName.firstOrNull()?.uppercaseChar()?.toString() ?: "C",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color.White,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = effectiveDisplayName.substringBefore(' '),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = palette.textPrimary,
                                                    maxLines = 1
                                                )
                                            }
                                        }

                                        // Account Options Overflow Menu Button
                                        Box {
                                            IconButton(
                                                onClick = { accountMenuExpanded = true },
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .testTag("account_menu_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.MoreVert,
                                                    contentDescription = "Account Options",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }

                                            DropdownMenu(
                                                expanded = accountMenuExpanded,
                                                onDismissRequest = { accountMenuExpanded = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("Kin & OpenRouter Keys") },
                                                    onClick = {
                                                        accountMenuExpanded = false
                                                        openSettings()
                                                    },
                                                    leadingIcon = {
                                                        Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Creator Profile") },
                                                    onClick = {
                                                        accountMenuExpanded = false
                                                        openProfile()
                                                    },
                                                    leadingIcon = {
                                                        Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    }
                                                )
                                                HorizontalDivider()
                                                DropdownMenuItem(
                                                    text = { Text("Sign out") },
                                                    onClick = {
                                                        accountMenuExpanded = false
                                                        openLogout()
                                                    },
                                                    leadingIcon = {
                                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = palette.errorAccent, modifier = Modifier.size(16.dp))
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                bottomBar = {
                    if (!useRail && !hideBottomChrome) {
                        // Apple HIG Translucent Floating Capsule Dock with Glowing Active Indicator
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(horizontal = 24.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = palette.surface.copy(alpha = 0.96f),
                                border = BorderStroke(1.2.dp, palette.primaryAccent.copy(alpha = 0.22f)),
                                shape = RoundedCornerShape(999.dp),
                                tonalElevation = 6.dp,
                                shadowElevation = 12.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    destinations.forEach { dest ->
                                        val selected = currentDestination?.hasRoute(dest.route::class) == true
                                        val itemInteraction = remember { MutableInteractionSource() }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp)
                                                .bouncyPress(itemInteraction, pressedScale = 0.95f)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(
                                                    if (selected) palette.primaryAccent.copy(alpha = 0.14f) else Color.Transparent
                                                )
                                                .clickable(
                                                    interactionSource = itemInteraction,
                                                    indication = null,
                                                    onClick = { navigateTopLevel(dest.route) }
                                                )
                                                .testTag(dest.testTag),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = stringResource(dest.labelRes),
                                                    tint = if (selected) palette.primaryAccent else palette.textSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = stringResource(dest.labelRes),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (selected) palette.primaryAccent else palette.textSecondary,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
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

                    val swipeModifier = if (!hideBottomChrome) {
                        Modifier.pointerInput(currentTopLevelIndex) {
                            detectHorizontalDragGestures(
                                onDragStart = { dragTotalX = 0f },
                                onDragEnd = {
                                    if (dragTotalX < -swipeThreshold) {
                                        when (currentTopLevelIndex) {
                                            0 -> navigateTopLevel(StudioRoute)
                                            1 -> navigateTopLevel(LibraryRoute)
                                            2 -> navigateTopLevel(ProfileRoute)
                                        }
                                    } else if (dragTotalX > swipeThreshold) {
                                        when (currentTopLevelIndex) {
                                            3 -> navigateTopLevel(LibraryRoute)
                                            2 -> navigateTopLevel(StudioRoute)
                                            1 -> navigateTopLevel(AnalyzeRoute)
                                        }
                                    }
                                    dragTotalX = 0f
                                },
                                onDragCancel = { dragTotalX = 0f },
                                onHorizontalDrag = { _, dragAmount ->
                                    dragTotalX += dragAmount
                                }
                            )
                        }
                    } else {
                        Modifier
                    }

                    NavHost(
                        navController = navController,
                        startDestination = AnalyzeRoute,
                        enterTransition = {
                            val initialIdx = getDestinationIndex(initialState.destination)
                            val targetIdx = getDestinationIndex(targetState.destination)
                            if (targetIdx >= initialIdx) {
                                slideInHorizontally(animationSpec = tween(300)) { it } + fadeIn(animationSpec = tween(200))
                            } else {
                                slideInHorizontally(animationSpec = tween(300)) { -it } + fadeIn(animationSpec = tween(200))
                            }
                        },
                        exitTransition = {
                            val initialIdx = getDestinationIndex(initialState.destination)
                            val targetIdx = getDestinationIndex(targetState.destination)
                            if (targetIdx >= initialIdx) {
                                slideOutHorizontally(animationSpec = tween(260)) { -it / 3 } + fadeOut(animationSpec = tween(180))
                            } else {
                                slideOutHorizontally(animationSpec = tween(260)) { it / 3 } + fadeOut(animationSpec = tween(180))
                            }
                        },
                        popEnterTransition = {
                            slideInHorizontally(animationSpec = tween(300)) { -it } + fadeIn(animationSpec = tween(200))
                        },
                        popExitTransition = {
                            slideOutHorizontally(animationSpec = tween(260)) { it } + fadeOut(animationSpec = tween(180))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .then(swipeModifier)
                    ) {
                        composable<AnalyzeRoute> {
                            AnalyzeScreen(
                                viewModel = viewModel,
                                kinSettings = kinSettings,
                                onOpenRemixSetup = { navController.navigate(RemixSetupRoute) },
                                onOpenSettings = { openSettings() },
                                userDisplayName = effectiveDisplayName,
                                onOpenLibrary = { navigateTopLevel(LibraryRoute) },
                                onOpenStudio = { navigateTopLevel(StudioRoute) }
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
                                            saveState = false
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
                                userDisplayName = effectiveDisplayName,
                                userEmail = userEmailOverride,
                                onBack = { navController.popBackStack() },
                                onOpenLogout = { openLogout() }
                            )
                        }
                        composable<ProfileRoute> {
                            ProfileScreen(
                                userDisplayName = effectiveDisplayName,
                                userEmail = userEmailOverride,
                                userPhotoUrl = userPhotoUrlOverride,
                                savedBlueprintsCount = savedBlueprintsCount,
                                savedProjectsCount = savedProjectsCount,
                                kinSettings = kinSettings,
                                onToggleTheme = {
                                    val next = if (palette.isDark) ThemePreference.LIGHT else ThemePreference.DARK
                                    settingsViewModel.setThemePreference(next)
                                },
                                onOpenSettings = { openSettings() },
                                onOpenLibrary = { navigateTopLevel(LibraryRoute) },
                                onOpenLogout = { openLogout() },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<LogoutRoute> {
                            LogoutScreen(
                                displayName = effectiveDisplayName,
                                email = userEmailOverride,
                                photoUrl = userPhotoUrlOverride,
                                savedBlueprintsCount = savedBlueprintsCount,
                                savedProjectsCount = savedProjectsCount,
                                kinSettings = kinSettings,
                                onCancel = { navController.popBackStack() },
                                onConfirmLogout = {
                                    viewModel.cancelActiveAnalysis()
                                    viewModel.cancelActiveRemix()
                                    viewModel.cancelExport()
                                    onSignOut()
                                },
                                skipExitAnimationDelay = skipLogoutAnimationDelay
                            )
                        }
                    }
                }
            }

        }
    }
}
