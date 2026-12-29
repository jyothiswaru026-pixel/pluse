package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.performSignOut
import com.example.model.AppDestination
import com.example.model.UiState
import com.example.ui.components.NexoraWordmark
import com.example.ui.theme.NexoraRose
import com.example.ui.viewmodel.NexoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexoraApp(
    viewModel: NexoraViewModel,
    userEmail: String?,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedDestination by viewModel.selectedDestination.collectAsStateWithLifecycle()
    val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val opportunitiesState by viewModel.opportunitiesState.collectAsStateWithLifecycle()
    val filteredOpportunitiesState by viewModel.filteredOpportunitiesState.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val myApplicationsState by viewModel.myApplicationsState.collectAsStateWithLifecycle()
    val receivedApplicationsState by viewModel.receivedApplicationsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val savedIds by viewModel.savedOpportunityIds.collectAsStateWithLifecycle()
    val appliedIds by viewModel.appliedOpportunityIds.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val activeDetailId by viewModel.activeOpportunityDetailId.collectAsStateWithLifecycle()
    val applyTarget by viewModel.applyTargetOpportunity.collectAsStateWithLifecycle()
    val showNotifications by viewModel.showNotificationsSheet.collectAsStateWithLifecycle()
    val showSettings by viewModel.showSettingsSheet.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()

    var showSignOutConfirm by remember { mutableStateOf(false) }

    val darkTheme = settings?.darkTheme ?: false

    val allOpportunities = (opportunitiesState as? UiState.Success)?.data.orEmpty()
    val activeOpportunity = remember(allOpportunities, activeDetailId) {
        allOpportunities.firstOrNull { it.id == activeDetailId }
    }
    val myOpportunities = remember(allOpportunities, viewModel.currentUserId) {
        allOpportunities.filter { it.authorId == viewModel.currentUserId }
    }
    val myApplicationsCount = (myApplicationsState as? UiState.Success)?.data?.size ?: 0

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = selectedDestination != AppDestination.DASHBOARD) {
        viewModel.selectDestination(AppDestination.DASHBOARD)
    }

    val navItems = remember {
        listOf(
            NavItem(AppDestination.DASHBOARD, Icons.Outlined.Dashboard, Icons.Filled.Dashboard),
            NavItem(AppDestination.EXPLORE, Icons.Outlined.Explore, Icons.Filled.Explore),
            NavItem(AppDestination.CREATE, Icons.Outlined.AddCircleOutline, Icons.Filled.AddCircle),
            NavItem(AppDestination.WORKSPACE, Icons.Outlined.WorkOutline, Icons.Filled.Work),
            NavItem(AppDestination.PROFILE, Icons.Outlined.Person, Icons.Filled.Person)
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (selectedDestination != AppDestination.DASHBOARD) {
                    TopAppBar(
                        title = { NexoraWordmark() },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        ),
                        actions = {
                            IconButton(
                                onClick = { viewModel.updateSettings(darkTheme = !darkTheme) },
                                modifier = Modifier.testTag("topbar_theme_toggle")
                            ) {
                                Icon(
                                    imageVector = if (darkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                    contentDescription = if (darkTheme) "Switch to light mode" else "Switch to dark mode"
                                )
                            }
                            IconButton(
                                onClick = { viewModel.setNotificationsSheetVisible(true) },
                                modifier = Modifier.testTag("topbar_notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (unreadCount > 0) {
                                            Badge {
                                                Text(if (unreadCount > 9) "9+" else unreadCount.toString())
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Notifications,
                                        contentDescription = "Notifications"
                                    )
                                }
                            }
                            IconButton(
                                onClick = { viewModel.setSettingsSheetVisible(true) },
                                modifier = Modifier.testTag("topbar_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = "Settings"
                                )
                            }
                        }
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { item ->
                            val selected = selectedDestination == item.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.icon,
                                        contentDescription = item.destination.label
                                    )
                                },
                                label = { Text(item.destination.label) },
                                modifier = Modifier.testTag("nav_${item.destination.name.lowercase()}")
                            )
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
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.size(12.dp))
                        navItems.forEach { item ->
                            val selected = selectedDestination == item.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.icon,
                                        contentDescription = item.destination.label
                                    )
                                },
                                label = { Text(item.destination.label) },
                                modifier = Modifier.testTag("rail_${item.destination.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    AnimatedContent(
                        targetState = selectedDestination,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "destination_transition"
                    ) { destination ->
                        when (destination) {
                            AppDestination.DASHBOARD -> DashboardScreen(
                                currentUserId = viewModel.currentUserId,
                                profile = myProfile,
                                opportunitiesState = opportunitiesState,
                                myApplicationsState = myApplicationsState,
                                notificationsState = notificationsState,
                                savedIds = savedIds,
                                appliedIds = appliedIds,
                                unreadCount = unreadCount,
                                darkTheme = darkTheme,
                                onToggleTheme = { viewModel.updateSettings(darkTheme = !darkTheme) },
                                onOpenNotifications = { viewModel.setNotificationsSheetVisible(true) },
                                onOpenSettings = { viewModel.setSettingsSheetVisible(true) },
                                onNavigateCreate = { viewModel.selectDestination(AppDestination.CREATE) },
                                onNavigateExplore = { viewModel.selectDestination(AppDestination.EXPLORE) },
                                onNavigateWorkspace = { viewModel.selectDestination(AppDestination.WORKSPACE) },
                                onOpenOpportunity = { viewModel.openOpportunityDetails(it) },
                                onToggleSave = { viewModel.toggleSaveOpportunity(it) },
                                onApplyClick = { viewModel.openApplyDialog(it) }
                            )

                            AppDestination.EXPLORE -> ExploreScreen(
                                currentUserId = viewModel.currentUserId,
                                filters = filters,
                                opportunitiesState = filteredOpportunitiesState,
                                savedIds = savedIds,
                                appliedIds = appliedIds,
                                onQueryChange = viewModel::updateSearchQuery,
                                onSelectCategory = viewModel::selectCategory,
                                onSelectLocationType = viewModel::selectLocationType,
                                onSelectOpportunityType = viewModel::selectOpportunityType,
                                onSelectSort = viewModel::selectSortOption,
                                onResetFilters = viewModel::resetFilters,
                                onOpenDetails = viewModel::openOpportunityDetails,
                                onToggleSave = viewModel::toggleSaveOpportunity,
                                onApplyClick = viewModel::openApplyDialog
                            )

                            AppDestination.CREATE -> CreateOpportunityScreen(
                                isSubmitting = isSubmitting,
                                onPublish = { title, org, desc, cat, locType, loc, oppType, skills, deadline, cover, imageUrl, reset ->
                                    viewModel.createOpportunity(
                                        title = title,
                                        organization = org,
                                        description = desc,
                                        category = cat,
                                        locationType = locType,
                                        location = loc,
                                        opportunityType = oppType,
                                        skills = skills,
                                        deadlineMillis = deadline,
                                        coverStyle = cover,
                                        imageUrl = imageUrl,
                                        onSuccess = reset
                                    )
                                }
                            )

                            AppDestination.WORKSPACE -> WorkspaceScreen(
                                currentUserId = viewModel.currentUserId,
                                opportunitiesState = opportunitiesState,
                                myApplicationsState = myApplicationsState,
                                receivedApplicationsState = receivedApplicationsState,
                                savedIds = savedIds,
                                appliedIds = appliedIds,
                                onViewDetails = viewModel::openOpportunityDetails,
                                onToggleSave = viewModel::toggleSaveOpportunity,
                                onApplyClick = viewModel::openApplyDialog,
                                onWithdrawApplication = viewModel::withdrawApplication,
                                onUpdateApplicationStatus = viewModel::updateApplicationStatus,
                                onExploreClick = { viewModel.selectDestination(AppDestination.EXPLORE) },
                                onPublishClick = { viewModel.selectDestination(AppDestination.CREATE) }
                            )

                            AppDestination.PROFILE -> ProfileScreen(
                                profile = myProfile,
                                userEmail = userEmail,
                                myOpportunities = myOpportunities,
                                savedIds = savedIds,
                                applicationsCount = myApplicationsCount,
                                onViewDetails = viewModel::openOpportunityDetails,
                                onToggleSave = viewModel::toggleSaveOpportunity,
                                onSaveProfile = viewModel::updateProfile,
                                onOpenSettings = { viewModel.setSettingsSheetVisible(true) },
                                onSignOutClick = { showSignOutConfirm = true },
                                onPublishClick = { viewModel.selectDestination(AppDestination.CREATE) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (activeOpportunity != null) {
        OpportunityDetailsSheet(
            opportunity = activeOpportunity,
            isSaved = savedIds.contains(activeOpportunity.id),
            isApplied = appliedIds.contains(activeOpportunity.id),
            isOwner = activeOpportunity.authorId == viewModel.currentUserId,
            onDismiss = viewModel::closeOpportunityDetails,
            onToggleSave = { viewModel.toggleSaveOpportunity(activeOpportunity.id) },
            onApplyClick = {
                viewModel.closeOpportunityDetails()
                viewModel.openApplyDialog(activeOpportunity)
            },
            onDeleteOpportunity = { viewModel.deleteOpportunity(activeOpportunity.id) }
        )
    }

    applyTarget?.let { target ->
        ApplyOpportunityDialog(
            opportunity = target,
            isSubmitting = isSubmitting,
            onDismiss = viewModel::closeApplyDialog,
            onSubmit = { note, portfolio ->
                viewModel.submitApplication(
                    opportunity = target,
                    coverNote = note,
                    portfolioUrl = portfolio,
                    onSuccess = {}
                )
            }
        )
    }

    if (showNotifications) {
        NotificationsSheet(
            state = notificationsState,
            onDismiss = { viewModel.setNotificationsSheetVisible(false) },
            onMarkRead = viewModel::markNotificationRead,
            onMarkAllRead = viewModel::markAllNotificationsRead,
            onDeleteNotification = viewModel::deleteNotification,
            onOpenOpportunity = viewModel::openOpportunityDetails
        )
    }

    if (showSettings) {
        SettingsSheet(
            settings = settings,
            userEmail = userEmail,
            displayName = myProfile.displayName,
            onDismiss = { viewModel.setSettingsSheetVisible(false) },
            onToggleDarkTheme = { viewModel.updateSettings(darkTheme = it) },
            onToggleAppAlerts = { viewModel.updateSettings(appAlerts = it) },
            onToggleOppAlerts = { viewModel.updateSettings(oppAlerts = it) },
            onSignOutClick = { showSignOutConfirm = true }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("Sign out of NEXORA?") },
            text = { Text("Your opportunities, applications, and settings stay synced to your Google account.") },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirm = false
                        performSignOut(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = onSignedOut
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NexoraRose),
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private data class NavItem(
    val destination: AppDestination,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector
)
