package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AccentKey
import com.example.model.ApplicationRecord
import com.example.model.ApplicationStatus
import com.example.model.Opportunity
import com.example.model.UiState
import com.example.model.isValidHttpsUrl
import com.example.ui.components.EmptyStateView
import com.example.ui.components.OpportunityCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.NexoraAmber
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraRose

@Composable
fun WorkspaceScreen(
    currentUserId: String,
    opportunitiesState: UiState<List<Opportunity>>,
    myApplicationsState: UiState<List<ApplicationRecord>>,
    receivedApplicationsState: UiState<List<ApplicationRecord>>,
    savedIds: Set<String>,
    appliedIds: Set<String>,
    onViewDetails: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onApplyClick: (Opportunity) -> Unit,
    onWithdrawApplication: (ApplicationRecord) -> Unit,
    onUpdateApplicationStatus: (ApplicationRecord, ApplicationStatus) -> Unit,
    onExploreClick: () -> Unit,
    onPublishClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var statusFilter by rememberSaveable { mutableStateOf<ApplicationStatus?>(null) }
    var pendingWithdraw by remember { mutableStateOf<ApplicationRecord?>(null) }

    val tabLabels = listOf("Applied", "Received", "Saved")
    val myAppsCount = (myApplicationsState as? UiState.Success)?.data?.size ?: 0
    val receivedCount = (receivedApplicationsState as? UiState.Success)?.data?.size ?: 0
    val savedCount = savedIds.size

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "My Workspace",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Track applications, review applicants, and revisit saved roles.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("workspace_tabs")
        ) {
            tabLabels.forEachIndexed { index, label ->
                val count = when (index) {
                    0 -> myAppsCount
                    1 -> receivedCount
                    else -> savedCount
                }
                SegmentedButton(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = tabLabels.size),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("workspace_tab_${label.lowercase()}")
                ) {
                    Text(
                        text = "$label ($count)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when (selectedTab) {
            0 -> {
                MyApplicationsTab(
                    state = myApplicationsState,
                    statusFilter = statusFilter,
                    onStatusFilterChange = { statusFilter = it },
                    onViewOpportunity = onViewDetails,
                    onWithdrawRequest = { pendingWithdraw = it },
                    onExploreClick = onExploreClick
                )
            }
            1 -> {
                ReceivedApplicationsTab(
                    state = receivedApplicationsState,
                    onViewOpportunity = onViewDetails,
                    onUpdateStatus = onUpdateApplicationStatus,
                    onPublishClick = onPublishClick
                )
            }
            else -> {
                SavedOpportunitiesTab(
                    currentUserId = currentUserId,
                    opportunitiesState = opportunitiesState,
                    savedIds = savedIds,
                    appliedIds = appliedIds,
                    onViewDetails = onViewDetails,
                    onToggleSave = onToggleSave,
                    onApplyClick = onApplyClick,
                    onExploreClick = onExploreClick
                )
            }
        }
    }

    pendingWithdraw?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingWithdraw = null },
            title = { Text("Withdraw application?") },
            text = {
                Text(
                    "Your application for \"${target.opportunityTitle}\" will be removed and you can reapply later if needed."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onWithdrawApplication(target)
                        pendingWithdraw = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NexoraRose),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("confirm_withdraw_button")
                ) {
                    Text("Withdraw")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingWithdraw = null },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun MyApplicationsTab(
    state: UiState<List<ApplicationRecord>>,
    statusFilter: ApplicationStatus?,
    onStatusFilterChange: (ApplicationStatus?) -> Unit,
    onViewOpportunity: (String) -> Unit,
    onWithdrawRequest: (ApplicationRecord) -> Unit,
    onExploreClick: () -> Unit
) {
    val filterOptions = listOf(
        null to "All",
        ApplicationStatus.SUBMITTED to "Submitted",
        ApplicationStatus.IN_REVIEW to "In Review",
        ApplicationStatus.ACCEPTED to "Accepted"
    )

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(filterOptions) { (status, label) ->
            FilterChip(
                selected = statusFilter == status,
                onClick = { onStatusFilterChange(status) },
                label = { Text(label) },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("app_filter_${label.lowercase().replace(" ", "_")}")
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    when (state) {
        is UiState.Loading -> LoadingPane()
        is UiState.Error -> EmptyStateView(
            icon = Icons.Outlined.Description,
            title = "Couldn't load applications",
            subtitle = state.message
        )
        is UiState.Success -> {
            val filtered = if (statusFilter == null) {
                state.data
            } else {
                state.data.filter { it.resolvedStatus() == statusFilter }
            }
            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Outlined.Description,
                    title = if (state.data.isEmpty()) "No applications yet" else "No matching applications",
                    subtitle = if (state.data.isEmpty()) {
                        "Explore open roles and submit a pitch to track progress in real time."
                    } else {
                        "Try switching the status filter to view all submissions."
                    },
                    actionLabel = if (state.data.isEmpty()) "Explore Opportunities" else "Show All",
                    onAction = {
                        if (state.data.isEmpty()) onExploreClick() else onStatusFilterChange(null)
                    }
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.id }) { app ->
                        ApplicationCard(
                            application = app,
                            onViewOpportunity = { onViewOpportunity(app.opportunityId) },
                            onWithdraw = { onWithdrawRequest(app) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ApplicationCard(
    application: ApplicationRecord,
    onViewOpportunity: () -> Unit,
    onWithdraw: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onViewOpportunity)
            .testTag("my_application_card_${application.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = application.opportunityTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${application.organization} • ${formatRelativeTime(application.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusBadge(status = application.resolvedStatus())
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = application.coverNote,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (isValidHttpsUrl(application.portfolioUrl)) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = { uriHandler.openUri(application.portfolioUrl!!.trim()) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInBrowser,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open Portfolio Link", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onWithdraw,
                    colors = ButtonDefaults.textButtonColors(contentColor = NexoraRose),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("withdraw_app_${application.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Withdraw")
                }
                Spacer(modifier = Modifier.width(6.dp))
                OutlinedButton(
                    onClick = onViewOpportunity,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("View Role")
                }
            }
        }
    }
}

@Composable
private fun ReceivedApplicationsTab(
    state: UiState<List<ApplicationRecord>>,
    onViewOpportunity: (String) -> Unit,
    onUpdateStatus: (ApplicationRecord, ApplicationStatus) -> Unit,
    onPublishClick: () -> Unit
) {
    when (state) {
        is UiState.Loading -> LoadingPane()
        is UiState.Error -> EmptyStateView(
            icon = Icons.Outlined.Inbox,
            title = "Couldn't load received applications",
            subtitle = state.message
        )
        is UiState.Success -> {
            if (state.data.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Outlined.Inbox,
                    title = "No incoming pitches yet",
                    subtitle = "Publish an opportunity to start receiving real-time applications from collaborators.",
                    actionLabel = "Publish Opportunity",
                    onAction = onPublishClick
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.data, key = { it.id }) { app ->
                        ReceivedApplicationCard(
                            application = app,
                            onViewOpportunity = { onViewOpportunity(app.opportunityId) },
                            onMarkInReview = { onUpdateStatus(app, ApplicationStatus.IN_REVIEW) },
                            onAccept = { onUpdateStatus(app, ApplicationStatus.ACCEPTED) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceivedApplicationCard(
    application: ApplicationRecord,
    onViewOpportunity: () -> Unit,
    onMarkInReview: () -> Unit,
    onAccept: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val status = application.resolvedStatus()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("received_app_card_${application.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    name = application.applicantName,
                    photoUrl = null,
                    accentKey = AccentKey.BLUE,
                    size = 42.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = application.applicantName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "@${application.applicantHandle} • ${application.applicantHeadline}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusBadge(status = status)
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "For: ${application.opportunityTitle}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onViewOpportunity)
                    .padding(vertical = 2.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = application.coverNote,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isValidHttpsUrl(application.portfolioUrl)) {
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(
                    onClick = { uriHandler.openUri(application.portfolioUrl!!.trim()) },
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInBrowser,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("View Portfolio")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onMarkInReview,
                    enabled = status != ApplicationStatus.IN_REVIEW && status != ApplicationStatus.ACCEPTED,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("review_app_${application.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RateReview,
                        contentDescription = null,
                        tint = if (status == ApplicationStatus.SUBMITTED) NexoraAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("In Review", maxLines = 1)
                }
                Button(
                    onClick = onAccept,
                    enabled = status != ApplicationStatus.ACCEPTED,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NexoraEmerald),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("accept_app_${application.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (status == ApplicationStatus.ACCEPTED) "Accepted" else "Accept", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SavedOpportunitiesTab(
    currentUserId: String,
    opportunitiesState: UiState<List<Opportunity>>,
    savedIds: Set<String>,
    appliedIds: Set<String>,
    onViewDetails: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onApplyClick: (Opportunity) -> Unit,
    onExploreClick: () -> Unit
) {
    when (opportunitiesState) {
        is UiState.Loading -> LoadingPane()
        is UiState.Error -> EmptyStateView(
            icon = Icons.Outlined.BookmarkBorder,
            title = "Couldn't load saved roles",
            subtitle = opportunitiesState.message
        )
        is UiState.Success -> {
            val savedList = opportunitiesState.data.filter { savedIds.contains(it.id) }
            if (savedList.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Outlined.BookmarkBorder,
                    title = "No saved opportunities",
                    subtitle = "Tap the bookmark icon on any listing to keep it handy for later.",
                    actionLabel = "Browse Opportunities",
                    onAction = onExploreClick
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(savedList, key = { it.id }) { opp ->
                        OpportunityCard(
                            opportunity = opp,
                            isSaved = true,
                            isApplied = appliedIds.contains(opp.id),
                            isOwner = opp.authorId == currentUserId,
                            onViewDetails = { onViewDetails(opp.id) },
                            onToggleSave = { onToggleSave(opp.id) },
                            onApplyClick = { onApplyClick(opp) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingPane() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator()
    }
}
