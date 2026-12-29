package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.performSignOut
import com.example.model.AppDestination
import com.example.model.UiState
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.PulseTheme
import com.example.ui.viewmodel.SocialViewModel

@Composable
fun PulseApp(
    viewModel: SocialViewModel,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val darkTheme = userPrefs?.darkTheme == true

    val destination by viewModel.selectedDestination.collectAsStateWithLifecycle()
    val selectedTopic by viewModel.selectedTopic.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val filteredPostsState by viewModel.filteredPostsState.collectAsStateWithLifecycle()
    val storiesState by viewModel.storiesState.collectAsStateWithLifecycle()
    val profilesState by viewModel.profilesState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
    val likedPostIds by viewModel.likedPostIds.collectAsStateWithLifecycle()
    val savedPostIds by viewModel.savedPostIds.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val seenStoryAuthorIds by viewModel.seenStoryAuthorIds.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val activeCommentPostId by viewModel.activeCommentPostId.collectAsStateWithLifecycle()
    val activeCommentsState by viewModel.activeCommentsState.collectAsStateWithLifecycle()
    val activeStoryAuthorId by viewModel.activeStoryAuthorId.collectAsStateWithLifecycle()
    val viewingProfileUserId by viewModel.viewingProfileUserId.collectAsStateWithLifecycle()

    var createStoryMode by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Back handler returns secondary tabs to Home feed cleanly
    BackHandler(enabled = destination != AppDestination.HOME) {
        viewModel.selectDestination(AppDestination.HOME)
    }

    val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
    val myPosts = remember(allPosts, viewModel.currentUserId) {
        allPosts.filter { it.authorId == viewModel.currentUserId }
    }
    val savedPosts = remember(allPosts, savedPostIds) {
        allPosts.filter { savedPostIds.contains(it.id) }
    }

    PulseTheme(darkTheme = darkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 680.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp
                        ) {
                            AppDestination.entries.forEach { tab ->
                                val selected = destination == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab == AppDestination.CREATE) createStoryMode = false
                                        viewModel.selectDestination(tab)
                                    },
                                    icon = {
                                        DestinationIcon(
                                            destination = tab,
                                            selected = selected,
                                            unreadCount = unreadCount
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = PulseCoral,
                                        selectedTextColor = PulseCoral,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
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
                            AppDestination.entries.forEach { tab ->
                                val selected = destination == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab == AppDestination.CREATE) createStoryMode = false
                                        viewModel.selectDestination(tab)
                                    },
                                    icon = {
                                        DestinationIcon(
                                            destination = tab,
                                            selected = selected,
                                            unreadCount = unreadCount
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = PulseCoral,
                                        selectedTextColor = PulseCoral,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = destination,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        modifier = Modifier.weight(1f),
                        label = "pulse_screen_transition"
                    ) { screen ->
                        when (screen) {
                            AppDestination.HOME -> FeedScreen(
                                currentUserId = viewModel.currentUserId,
                                myProfile = myProfile,
                                postsState = filteredPostsState,
                                storiesState = storiesState,
                                likedPostIds = likedPostIds,
                                savedPostIds = savedPostIds,
                                seenStoryAuthorIds = seenStoryAuthorIds,
                                selectedTopic = selectedTopic,
                                onSelectTopic = viewModel::selectTopic,
                                onCreatePostClick = {
                                    createStoryMode = false
                                    viewModel.selectDestination(AppDestination.CREATE)
                                },
                                onAddStoryClick = {
                                    createStoryMode = true
                                    viewModel.selectDestination(AppDestination.CREATE)
                                },
                                onOpenStory = viewModel::openStoryViewer,
                                onOpenComments = viewModel::openComments,
                                onOpenProfile = viewModel::openUserProfile,
                                onToggleLike = viewModel::toggleLike,
                                onToggleSave = viewModel::toggleSave,
                                onDeletePost = viewModel::deletePost
                            )
                            AppDestination.EXPLORE -> ExploreScreen(
                                currentUserId = viewModel.currentUserId,
                                searchQuery = searchQuery,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                selectedTopic = selectedTopic,
                                onSelectTopic = viewModel::selectTopic,
                                postsState = filteredPostsState,
                                profilesState = profilesState,
                                followingIds = followingIds,
                                onToggleFollow = viewModel::toggleFollow,
                                onOpenProfile = viewModel::openUserProfile,
                                onOpenComments = viewModel::openComments
                            )
                            AppDestination.CREATE -> CreatePostScreen(
                                initialModeStory = createStoryMode,
                                isSubmitting = isSubmitting,
                                onPublishPost = { caption, topic, style, loc, url, done ->
                                    viewModel.createPost(caption, topic, style, loc, url, done)
                                },
                                onPublishStory = { text, style, done ->
                                    viewModel.createStory(text, style, done)
                                }
                            )
                            AppDestination.ACTIVITY -> ActivityScreen(
                                notificationsState = notificationsState,
                                onMarkRead = viewModel::markNotificationRead,
                                onMarkAllRead = viewModel::markAllNotificationsRead,
                                onOpenPost = viewModel::openComments,
                                onOpenProfile = viewModel::openUserProfile
                            )
                            AppDestination.PROFILE -> ProfileScreen(
                                profile = myProfile,
                                myPosts = myPosts,
                                savedPosts = savedPosts,
                                darkTheme = darkTheme,
                                onToggleDarkTheme = viewModel::toggleDarkTheme,
                                onUpdateProfile = viewModel::updateProfile,
                                onOpenPost = viewModel::openComments,
                                onCreatePostClick = {
                                    createStoryMode = false
                                    viewModel.selectDestination(AppDestination.CREATE)
                                },
                                onSignOutClick = {
                                    performSignOut(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onSignOutComplete = onSignedOut
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Live Comments Modal
            val commentPost = activeCommentPostId?.let { id -> allPosts.firstOrNull { it.id == id } }
            if (commentPost != null) {
                CommentsSheet(
                    post = commentPost,
                    currentUserId = viewModel.currentUserId,
                    commentsState = activeCommentsState,
                    onAddComment = { text, done -> viewModel.addComment(commentPost, text, done) },
                    onDeleteComment = { commentId -> viewModel.deleteComment(commentPost.id, commentId) },
                    onDismiss = viewModel::closeComments
                )
            }

            // Full-Screen Story Viewer
            if (activeStoryAuthorId != null && storiesState is UiState.Success) {
                val authorStories = (storiesState as UiState.Success).data
                    .filter { it.authorId == activeStoryAuthorId }
                if (authorStories.isNotEmpty()) {
                    StoryViewerDialog(
                        stories = authorStories,
                        currentUserId = viewModel.currentUserId,
                        onDeleteStory = viewModel::deleteStory,
                        onDismiss = viewModel::closeStoryViewer
                    )
                } else {
                    viewModel.closeStoryViewer()
                }
            }

            // Viewing Another Creator's Profile
            if (viewingProfileUserId != null && profilesState is UiState.Success) {
                val targetProfile = (profilesState as UiState.Success).data
                    .firstOrNull { it.userId == viewingProfileUserId }
                if (targetProfile != null) {
                    val targetPosts = allPosts.filter { it.authorId == targetProfile.userId }
                    UserProfileSheet(
                        profile = targetProfile,
                        posts = targetPosts,
                        isFollowing = followingIds.contains(targetProfile.userId),
                        onToggleFollow = { viewModel.toggleFollow(targetProfile.userId) },
                        onOpenPost = viewModel::openComments,
                        onDismiss = viewModel::closeUserProfile
                    )
                }
            }
        }
    }
}

@Composable
private fun DestinationIcon(
    destination: AppDestination,
    selected: Boolean,
    unreadCount: Int
) {
    val icon: ImageVector = when (destination) {
        AppDestination.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
        AppDestination.EXPLORE -> if (selected) Icons.Filled.Explore else Icons.Outlined.Explore
        AppDestination.CREATE -> if (selected) Icons.Filled.AddCircle else Icons.Outlined.AddCircleOutline
        AppDestination.ACTIVITY -> if (selected) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder
        AppDestination.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
    }
    if (destination == AppDestination.ACTIVITY && unreadCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = PulseCoral) {
                    Text(text = if (unreadCount > 9) "9+" else unreadCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = destination.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = destination.label)
    }
}
