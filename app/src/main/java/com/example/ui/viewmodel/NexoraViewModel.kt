package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.NexoraRepository
import com.example.data.userFriendlyErrorMessage
import com.example.model.AccentKey
import com.example.model.AppDestination
import com.example.model.AppNotification
import com.example.model.ApplicationRecord
import com.example.model.ApplicationStatus
import com.example.model.CoverStyle
import com.example.model.LocationType
import com.example.model.Opportunity
import com.example.model.OpportunityCategory
import com.example.model.OpportunityType
import com.example.model.PublicProfile
import com.example.model.SortOption
import com.example.model.UiState
import com.example.model.UserSettings
import com.example.model.sanitizeHandle
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ExploreFilters(
    val query: String = "",
    val category: OpportunityCategory? = null,
    val locationType: LocationType? = null,
    val opportunityType: OpportunityType? = null,
    val sortOption: SortOption = SortOption.NEWEST
)

class NexoraViewModel(
    private val repository: NexoraRepository,
    val currentUserId: String,
    private val initialDisplayName: String,
    private val initialPhotoUrl: String?
) : ViewModel() {

    private val _selectedDestination = MutableStateFlow(AppDestination.DASHBOARD)
    val selectedDestination: StateFlow<AppDestination> = _selectedDestination.asStateFlow()

    private val _filters = MutableStateFlow(ExploreFilters())
    val filters: StateFlow<ExploreFilters> = _filters.asStateFlow()

    private val _activeOpportunityDetailId = MutableStateFlow<String?>(null)
    val activeOpportunityDetailId: StateFlow<String?> = _activeOpportunityDetailId.asStateFlow()

    private val _applyTargetOpportunity = MutableStateFlow<Opportunity?>(null)
    val applyTargetOpportunity: StateFlow<Opportunity?> = _applyTargetOpportunity.asStateFlow()

    private val _showNotificationsSheet = MutableStateFlow(false)
    val showNotificationsSheet: StateFlow<Boolean> = _showNotificationsSheet.asStateFlow()

    private val _showSettingsSheet = MutableStateFlow(false)
    val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserInitialized(initialDisplayName, initialPhotoUrl).onFailure {
                emitMessage(userFriendlyErrorMessage(it, "Unable to initialize your profile."))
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

    val opportunitiesState: StateFlow<UiState<List<Opportunity>>> =
        repository.observeOpportunities(currentUserId).toUiState("opportunities")

    val profilesState: StateFlow<UiState<List<PublicProfile>>> =
        repository.observePublicProfiles(currentUserId).toUiState("profiles")

    val myApplicationsState: StateFlow<UiState<List<ApplicationRecord>>> =
        repository.observeMyApplications(currentUserId).toUiState("applications")

    val receivedApplicationsState: StateFlow<UiState<List<ApplicationRecord>>> =
        repository.observeReceivedApplications(currentUserId).toUiState("incoming applications")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId).toUiState("notifications")

    val savedOpportunityIds: StateFlow<Set<String>> =
        repository.observeSavedOpportunityIds(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val userSettings: StateFlow<UserSettings?> =
        repository.observeUserSettings(currentUserId)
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

    val appliedOpportunityIds: StateFlow<Set<String>> = myApplicationsState
        .map { state ->
            when (state) {
                is UiState.Success -> state.data.map { it.opportunityId }.toSet()
                else -> emptySet()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val filteredOpportunitiesState: StateFlow<UiState<List<Opportunity>>> = combine(
        opportunitiesState,
        _filters
    ) { state, filter ->
        when (state) {
            is UiState.Success -> {
                val query = filter.query.trim().lowercase()
                val filtered = state.data.filter { opp ->
                    val matchesCategory = filter.category == null || opp.resolvedCategory() == filter.category
                    val matchesLocation = filter.locationType == null || opp.resolvedLocationType() == filter.locationType
                    val matchesType = filter.opportunityType == null || opp.resolvedOpportunityType() == filter.opportunityType
                    val matchesQuery = query.isEmpty() ||
                        opp.title.lowercase().contains(query) ||
                        opp.organization.lowercase().contains(query) ||
                        opp.description.lowercase().contains(query) ||
                        opp.location.lowercase().contains(query) ||
                        opp.skills.any { it.lowercase().contains(query) }
                    matchesCategory && matchesLocation && matchesType && matchesQuery
                }
                val sorted = when (filter.sortOption) {
                    SortOption.NEWEST -> filtered.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    SortOption.DEADLINE -> filtered.sortedBy { it.deadlineMillis }
                    SortOption.MOST_APPLIED -> filtered.sortedByDescending { it.applicantsCount }
                }
                UiState.Success(sorted)
            }
            else -> state
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private fun fallbackProfile(): PublicProfile {
        val safeName = initialDisplayName.trim().ifBlank { "Member" }.take(50)
        return PublicProfile(
            id = currentUserId,
            userId = currentUserId,
            displayName = safeName,
            handle = sanitizeHandle(safeName, currentUserId),
            headline = "Builder & Collaborator",
            bio = "Exploring digital opportunities and partnerships on NEXORA.",
            skills = listOf("Strategy", "Collaboration"),
            location = "Global Remote",
            photoUrl = initialPhotoUrl,
            accentKey = AccentKey.PURPLE.name
        )
    }

    private fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    fun selectDestination(destination: AppDestination) {
        _selectedDestination.value = destination
    }

    fun updateSearchQuery(query: String) {
        _filters.value = _filters.value.copy(query = query)
    }

    fun selectCategory(category: OpportunityCategory?) {
        _filters.value = _filters.value.copy(
            category = if (_filters.value.category == category) null else category
        )
    }

    fun selectLocationType(locationType: LocationType?) {
        _filters.value = _filters.value.copy(
            locationType = if (_filters.value.locationType == locationType) null else locationType
        )
    }

    fun selectOpportunityType(opportunityType: OpportunityType?) {
        _filters.value = _filters.value.copy(
            opportunityType = if (_filters.value.opportunityType == opportunityType) null else opportunityType
        )
    }

    fun selectSortOption(sortOption: SortOption) {
        _filters.value = _filters.value.copy(sortOption = sortOption)
    }

    fun resetFilters() {
        _filters.value = ExploreFilters()
    }

    fun openOpportunityDetails(opportunityId: String) {
        _activeOpportunityDetailId.value = opportunityId
    }

    fun closeOpportunityDetails() {
        _activeOpportunityDetailId.value = null
    }

    fun openApplyDialog(opportunity: Opportunity) {
        _applyTargetOpportunity.value = opportunity
    }

    fun closeApplyDialog() {
        _applyTargetOpportunity.value = null
    }

    fun setNotificationsSheetVisible(visible: Boolean) {
        _showNotificationsSheet.value = visible
    }

    fun setSettingsSheetVisible(visible: Boolean) {
        _showSettingsSheet.value = visible
    }

    fun createOpportunity(
        title: String,
        organization: String,
        description: String,
        category: OpportunityCategory,
        locationType: LocationType,
        location: String,
        opportunityType: OpportunityType,
        skills: List<String>,
        deadlineMillis: Long,
        coverStyle: CoverStyle,
        imageUrl: String?,
        onSuccess: () -> Unit
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                repository.ensureUserInitialized(initialDisplayName, initialPhotoUrl)
                repository.createOpportunity(
                    authorProfile = myProfile.value,
                    title = title,
                    organization = organization,
                    description = description,
                    category = category,
                    locationType = locationType,
                    location = location,
                    opportunityType = opportunityType,
                    skills = skills,
                    deadlineMillis = deadlineMillis,
                    coverStyle = coverStyle,
                    imageUrl = imageUrl
                ).fold(
                    onSuccess = {
                        emitMessage("Opportunity published live!")
                        _selectedDestination.value = AppDestination.EXPLORE
                        onSuccess()
                    },
                    onFailure = { error ->
                        emitMessage(userFriendlyErrorMessage(error, "Could not publish opportunity."))
                    }
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun deleteOpportunity(opportunityId: String) {
        viewModelScope.launch {
            repository.deleteOpportunity(opportunityId).fold(
                onSuccess = {
                    emitMessage("Opportunity removed.")
                    closeOpportunityDetails()
                },
                onFailure = { emitMessage(userFriendlyErrorMessage(it, "Could not delete opportunity.")) }
            )
        }
    }

    fun toggleSaveOpportunity(opportunityId: String) {
        val currentlySaved = savedOpportunityIds.value.contains(opportunityId)
        viewModelScope.launch {
            repository.toggleSaveOpportunity(opportunityId, currentlySaved).fold(
                onSuccess = {
                    emitMessage(if (currentlySaved) "Removed from saved" else "Saved opportunity")
                },
                onFailure = { emitMessage(userFriendlyErrorMessage(it, "Could not update saved state.")) }
            )
        }
    }

    fun submitApplication(
        opportunity: Opportunity,
        coverNote: String,
        portfolioUrl: String?,
        onSuccess: () -> Unit
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                repository.ensureUserInitialized(initialDisplayName, initialPhotoUrl)
                repository.submitApplication(
                    opportunity = opportunity,
                    applicantProfile = myProfile.value,
                    coverNote = coverNote,
                    portfolioUrl = portfolioUrl
                ).fold(
                    onSuccess = {
                        emitMessage("Application submitted!")
                        closeApplyDialog()
                        onSuccess()
                    },
                    onFailure = { error ->
                        emitMessage(userFriendlyErrorMessage(error, "Could not submit application."))
                    }
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun withdrawApplication(application: ApplicationRecord) {
        viewModelScope.launch {
            repository.withdrawApplication(application).fold(
                onSuccess = { emitMessage("Application withdrawn.") },
                onFailure = { emitMessage(userFriendlyErrorMessage(it, "Could not withdraw application.")) }
            )
        }
    }

    fun updateApplicationStatus(application: ApplicationRecord, status: ApplicationStatus) {
        viewModelScope.launch {
            repository.updateApplicationStatus(application, status, myProfile.value.displayName).fold(
                onSuccess = { emitMessage("Marked as ${status.label}.") },
                onFailure = { emitMessage(userFriendlyErrorMessage(it, "Could not update status.")) }
            )
        }
    }

    fun updateProfile(
        displayName: String,
        handle: String,
        headline: String,
        bio: String,
        location: String?,
        skills: List<String>,
        accentKey: AccentKey,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            repository.ensureUserInitialized(initialDisplayName, initialPhotoUrl)
            repository.updateProfile(
                displayName = displayName,
                handle = handle,
                headline = headline,
                bio = bio,
                location = location,
                skills = skills,
                accentKey = accentKey,
                photoUrl = myProfile.value.photoUrl
            ).fold(
                onSuccess = {
                    emitMessage("Profile saved!")
                    onSuccess()
                },
                onFailure = { emitMessage(userFriendlyErrorMessage(it, "Could not update profile.")) }
            )
        }
    }

    fun updateSettings(
        darkTheme: Boolean? = null,
        appAlerts: Boolean? = null,
        oppAlerts: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.ensureUserInitialized(initialDisplayName, initialPhotoUrl)
            repository.updateSettings(darkTheme, appAlerts, oppAlerts).onFailure {
                emitMessage(userFriendlyErrorMessage(it, "Could not save settings."))
            }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        val current = notificationsState.value
        if (current !is UiState.Success) return
        val unreadIds = current.data.filter { !it.read }.map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            repository.markAllNotificationsRead(unreadIds).fold(
                onSuccess = { emitMessage("All notifications marked read.") },
                onFailure = { emitMessage(userFriendlyErrorMessage(it, "Could not update notifications.")) }
            )
        }
    }

    fun deleteNotification(id: String) {
        viewModelScope.launch { repository.deleteNotification(id) }
    }

    private companion object {
        const val TAG = "NexoraVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
