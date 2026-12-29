package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SocialRepository
import com.example.data.userFriendlyErrorMessage
import com.example.model.AccentKey
import com.example.model.AppDestination
import com.example.model.AppNotification
import com.example.model.CardStyle
import com.example.model.Comment
import com.example.model.Post
import com.example.model.PrivateUserPrefs
import com.example.model.PublicProfile
import com.example.model.Story
import com.example.model.TopicCategory
import com.example.model.UiState
import com.example.model.sanitizeHandle
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SocialViewModel(
    private val repository: SocialRepository,
    val currentUserId: String,
    private val initialDisplayName: String,
    private val initialPhotoUrl: String?
) : ViewModel() {

    private val _selectedDestination = MutableStateFlow(AppDestination.HOME)
    val selectedDestination: StateFlow<AppDestination> = _selectedDestination.asStateFlow()

    private val _selectedTopic = MutableStateFlow<TopicCategory?>(null)
    val selectedTopic: StateFlow<TopicCategory?> = _selectedTopic.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeCommentPostId = MutableStateFlow<String?>(null)
    val activeCommentPostId: StateFlow<String?> = _activeCommentPostId.asStateFlow()

    private val _activeStoryAuthorId = MutableStateFlow<String?>(null)
    val activeStoryAuthorId: StateFlow<String?> = _activeStoryAuthorId.asStateFlow()

    private val _viewingProfileUserId = MutableStateFlow<String?>(null)
    val viewingProfileUserId: StateFlow<String?> = _viewingProfileUserId.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _seenStoryAuthorIds = MutableStateFlow<Set<String>>(emptySet())
    val seenStoryAuthorIds: StateFlow<Set<String>> = _seenStoryAuthorIds.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            val result = repository.ensureUserInitialized(initialDisplayName, initialPhotoUrl)
            result.onFailure { error ->
                emitMessage(userFriendlyErrorMessage(error, "Couldn't initialize your profile yet."))
            }
        }
    }

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(userFriendlyErrorMessage(rootError, "Failed to load $label.")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val postsState: StateFlow<UiState<List<Post>>> =
        repository.observePosts(currentUserId).toUiState("feed")

    val storiesState: StateFlow<UiState<List<Story>>> =
        repository.observeStories(currentUserId).toUiState("stories")

    val profilesState: StateFlow<UiState<List<PublicProfile>>> =
        repository.observePublicProfiles(currentUserId).toUiState("profiles")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId).toUiState("activity")

    val likedPostIds: StateFlow<Set<String>> =
        repository.observeLikedPostIds(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val savedPostIds: StateFlow<Set<String>> =
        repository.observeSavedPostIds(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val followingIds: StateFlow<Set<String>> =
        repository.observeFollowingIds(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val userPrefs: StateFlow<PrivateUserPrefs?> =
        repository.observeUserPrefs(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(null)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val myProfile: StateFlow<PublicProfile> = profilesState
        .map { state ->
            val fallback = fallbackProfile()
            when (state) {
                is UiState.Success -> state.data.firstOrNull { it.userId == currentUserId } ?: fallback
                else -> fallback
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), fallbackProfile())

    val unreadNotificationsCount: StateFlow<Int> = notificationsState
        .map { state ->
            when (state) {
                is UiState.Success -> state.data.count { !it.read }
                else -> 0
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 0)

    val filteredPostsState: StateFlow<UiState<List<Post>>> = combine(
        postsState,
        selectedTopic,
        searchQuery
    ) { state, topic, query ->
        when (state) {
            is UiState.Success -> {
                val trimmed = query.trim().lowercase()
                val filtered = state.data.filter { post ->
                    val matchesTopic = topic == null || post.resolvedTopic() == topic
                    val matchesQuery = trimmed.isEmpty() ||
                        post.caption.lowercase().contains(trimmed) ||
                        post.authorName.lowercase().contains(trimmed) ||
                        post.authorHandle.lowercase().contains(trimmed) ||
                        post.topic.lowercase().contains(trimmed) ||
                        (post.location?.lowercase()?.contains(trimmed) == true)
                    matchesTopic && matchesQuery
                }
                UiState.Success(filtered)
            }
            else -> state
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val activeCommentsState: StateFlow<UiState<List<Comment>>> = _activeCommentPostId
        .flatMapLatest { postId ->
            if (postId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeComments(currentUserId, postId)
                    .map<List<Comment>, UiState<List<Comment>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing comments", rootError)
                        emit(UiState.Error(userFriendlyErrorMessage(rootError, "Failed to load comments.")))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private fun fallbackProfile(): PublicProfile {
        val safeName = initialDisplayName.trim().ifBlank { "Creator" }.take(40)
        return PublicProfile(
            id = currentUserId,
            userId = currentUserId,
            displayName = safeName,
            handle = sanitizeHandle(safeName, currentUserId),
            bio = "Sharing moments in real time on Pulse.",
            photoUrl = initialPhotoUrl,
            accentKey = AccentKey.CORAL.name
        )
    }

    private fun emitMessage(msg: String) {
        _snackbarEvents.tryEmit(msg)
    }

    fun selectDestination(destination: AppDestination) {
        _selectedDestination.value = destination
    }

    fun selectTopic(topic: TopicCategory?) {
        _selectedTopic.value = if (_selectedTopic.value == topic) null else topic
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openComments(postId: String) {
        _activeCommentPostId.value = postId
    }

    fun closeComments() {
        _activeCommentPostId.value = null
    }

    fun openStoryViewer(authorId: String) {
        _activeStoryAuthorId.value = authorId
        _seenStoryAuthorIds.value = _seenStoryAuthorIds.value + authorId
    }

    fun closeStoryViewer() {
        _activeStoryAuthorId.value = null
    }

    fun openUserProfile(userId: String) {
        if (userId == currentUserId) {
            _selectedDestination.value = AppDestination.PROFILE
        } else {
            _viewingProfileUserId.value = userId
        }
    }

    fun closeUserProfile() {
        _viewingProfileUserId.value = null
    }

    fun createPost(
        caption: String,
        topic: TopicCategory,
        cardStyle: CardStyle,
        location: String?,
        imageUrl: String?,
        onSuccess: () -> Unit
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                repository.ensureUserInitialized(initialDisplayName, initialPhotoUrl)
                val result = repository.createPost(
                    authorProfile = myProfile.value,
                    caption = caption,
                    topic = topic,
                    cardStyle = cardStyle,
                    location = location,
                    imageUrl = imageUrl
                )
                result.fold(
                    onSuccess = {
                        emitMessage("Post published live!")
                        _selectedDestination.value = AppDestination.HOME
                        onSuccess()
                    },
                    onFailure = { error ->
                        emitMessage(userFriendlyErrorMessage(error, "Could not publish post."))
                    }
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun createStory(
        text: String,
        cardStyle: CardStyle,
        onSuccess: () -> Unit
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                repository.ensureUserInitialized(initialDisplayName, initialPhotoUrl)
                val result = repository.createStory(
                    authorProfile = myProfile.value,
                    text = text,
                    cardStyle = cardStyle
                )
                result.fold(
                    onSuccess = {
                        emitMessage("Story is live!")
                        _selectedDestination.value = AppDestination.HOME
                        onSuccess()
                    },
                    onFailure = { error ->
                        emitMessage(userFriendlyErrorMessage(error, "Could not publish story."))
                    }
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            repository.deletePost(postId).fold(
                onSuccess = { emitMessage("Post deleted.") },
                onFailure = { emitMessage(userFriendlyErrorMessage(it, "Couldn't delete post.")) }
            )
        }
    }

    fun deleteStory(storyId: String) {
        viewModelScope.launch {
            repository.deleteStory(storyId).fold(
                onSuccess = {
                    emitMessage("Story removed.")
                    closeStoryViewer()
                },
                onFailure = { emitMessage(userFriendlyErrorMessage(it, "Couldn't delete story.")) }
            )
        }
    }

    fun toggleLike(post: Post, forceLikeOnly: Boolean = false) {
        val currentlyLiked = likedPostIds.value.contains(post.id)
        if (forceLikeOnly && currentlyLiked) return
        viewModelScope.launch {
            repository.toggleLike(post, currentlyLiked, myProfile.value).onFailure { error ->
                emitMessage(userFriendlyErrorMessage(error, "Couldn't update like."))
            }
        }
    }

    fun toggleSave(postId: String) {
        val currentlySaved = savedPostIds.value.contains(postId)
        viewModelScope.launch {
            repository.toggleSave(postId, currentlySaved).fold(
                onSuccess = {
                    emitMessage(if (currentlySaved) "Removed from saved" else "Saved to your collection")
                },
                onFailure = { error ->
                    emitMessage(userFriendlyErrorMessage(error, "Couldn't update bookmark."))
                }
            )
        }
    }

    fun addComment(post: Post, text: String, onSuccess: () -> Unit) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.addComment(post, myProfile.value, trimmed).fold(
                onSuccess = { onSuccess() },
                onFailure = { error ->
                    emitMessage(userFriendlyErrorMessage(error, "Couldn't post comment."))
                }
            )
        }
    }

    fun deleteComment(postId: String, commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(postId, commentId).onFailure { error ->
                emitMessage(userFriendlyErrorMessage(error, "Couldn't delete comment."))
            }
        }
    }

    fun toggleFollow(targetUserId: String) {
        if (targetUserId == currentUserId) return
        val currentlyFollowing = followingIds.value.contains(targetUserId)
        viewModelScope.launch {
            repository.ensureUserInitialized(initialDisplayName, initialPhotoUrl)
            repository.toggleFollow(targetUserId, currentlyFollowing, myProfile.value).onFailure { error ->
                emitMessage(userFriendlyErrorMessage(error, "Couldn't update follow status."))
            }
        }
    }

    fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        accentKey: AccentKey,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            repository.ensureUserInitialized(initialDisplayName, initialPhotoUrl)
            repository.updateProfile(
                displayName = displayName,
                handle = handle,
                bio = bio,
                accentKey = accentKey,
                photoUrl = myProfile.value.photoUrl
            ).fold(
                onSuccess = {
                    emitMessage("Profile updated!")
                    onSuccess()
                },
                onFailure = { error ->
                    emitMessage(userFriendlyErrorMessage(error, "Couldn't update profile."))
                }
            )
        }
    }

    fun toggleDarkTheme(darkTheme: Boolean) {
        viewModelScope.launch {
            repository.ensureUserInitialized(initialDisplayName, initialPhotoUrl)
            repository.updateDarkTheme(darkTheme).onFailure { error ->
                emitMessage(userFriendlyErrorMessage(error, "Couldn't save theme preference."))
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun markAllNotificationsRead() {
        val current = notificationsState.value
        if (current !is UiState.Success) return
        val unreadIds = current.data.filter { !it.read }.map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            repository.markAllNotificationsRead(unreadIds).fold(
                onSuccess = { emitMessage("All caught up!") },
                onFailure = { emitMessage(userFriendlyErrorMessage(it, "Couldn't mark notifications read.")) }
            )
        }
    }

    private companion object {
        const val TAG = "SocialVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
