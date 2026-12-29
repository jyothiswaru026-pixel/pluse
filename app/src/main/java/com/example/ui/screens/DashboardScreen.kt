package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppNotification
import com.example.model.ApplicationRecord
import com.example.model.Opportunity
import com.example.model.PublicProfile
import com.example.model.UiState
import com.example.ui.components.CategoryActivityChart
import com.example.ui.components.EmptyStateView
import com.example.ui.components.NexoraWordmark
import com.example.ui.components.OpportunityCard
import com.example.ui.components.StatMetricCard
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.BrandGradient
import com.example.ui.theme.NexoraAmber
import com.example.ui.theme.NexoraBlue
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraPurple

@Composable
fun DashboardScreen(
    currentUserId: String,
    profile: PublicProfile,
    opportunitiesState: UiState<List<Opportunity>>,
    myApplicationsState: UiState<List<ApplicationRecord>>,
    notificationsState: UiState<List<AppNotification>>,
    savedIds: Set<String>,
    appliedIds: Set<String>,
    unreadCount: Int,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    onNavigateCreate: () -> Unit,
    onNavigateExplore: () -> Unit,
    onNavigateWorkspace: () -> Unit,
    onOpenOpportunity: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onApplyClick: (Opportunity) -> Unit,
    modifier: Modifier = Modifier
) {
    val allOpps = (opportunitiesState as? UiState.Success)?.data.orEmpty()
    val myApps = (myApplicationsState as? UiState.Success)?.data.orEmpty()
    val publishedCount = allOpps.count { it.authorId == currentUserId }
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty().take(3)
    val recommended = allOpps.filter { it.authorId != currentUserId }.ifEmpty { allOpps }.take(3)

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(bottom = 104.dp)
        ) {
            // Top App Bar
            item(key = "top_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexoraWordmark()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("dashboard_theme_toggle")
                        ) {
                            Icon(
                                imageVector = if (darkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = "Switch theme"
                            )
                        }
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("open_notifications_button")
                        ) {
                            if (unreadCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge(containerColor = NexoraPurple) {
                                            Text(if (unreadCount > 9) "9+" else "$unreadCount")
                                        }
                                    }
                                ) {
                                    Icon(Icons.Outlined.Notifications, contentDescription = "Notifications")
                                }
                            } else {
                                Icon(Icons.Outlined.Notifications, contentDescription = "Notifications")
                            }
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("open_settings_button")
                        ) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                        }
                    }
                }
            }

            // Welcome Banner & Profile Summary
            item(key = "welcome_banner") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(BrandGradient))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Welcome back,",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                            Text(
                                text = profile.displayName.substringBefore(" "),
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = profile.headline.ifBlank { "Ready to discover new opportunities" },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        UserAvatar(
                            name = profile.displayName,
                            photoUrl = profile.photoUrl,
                            accentKey = profile.resolvedAccent(),
                            size = 56.dp
                        )
                    }
                }
            }

            // Quick Actions
            item(key = "quick_actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onNavigateCreate,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quick_publish_button")
                    ) {
                        Icon(Icons.Outlined.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Publish", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onNavigateExplore,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Explore, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Explore", maxLines = 1)
                    }
                }
            }

            // KPI Stats Grid
            item(key = "kpi_grid") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMetricCard(
                            label = "Opportunities",
                            value = allOpps.size.toString(),
                            icon = Icons.Outlined.WorkOutline,
                            tint = NexoraPurple,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            label = "Applications",
                            value = myApps.size.toString(),
                            icon = Icons.Outlined.Description,
                            tint = NexoraBlue,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMetricCard(
                            label = "Saved",
                            value = savedIds.size.toString(),
                            icon = Icons.Outlined.Bookmark,
                            tint = NexoraAmber,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            label = "Published",
                            value = publishedCount.toString(),
                            icon = Icons.Outlined.RocketLaunch,
                            tint = NexoraEmerald,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Dynamic Activity Overview Chart
            item(key = "activity_chart") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Category Overview",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${allOpps.size} live",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        CategoryActivityChart(opportunities = allOpps)
                    }
                }
            }

            // Recent Activity / Notifications
            item(key = "recent_activity_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Activity",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onOpenNotifications) {
                        Text("View all")
                    }
                }
            }

            if (notifications.isEmpty()) {
                item(key = "no_recent_activity") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = "Publish an opportunity or submit an application to see live activity updates here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(notifications, key = { "notif_${it.id}" }) { notif ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onOpenNotifications)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(if (!notif.read) NexoraPurple else MaterialTheme.colorScheme.outline)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = notif.snippet ?: notif.actorName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatRelativeTime(notif.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Recommended Opportunities
            item(key = "recommended_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recommended for You",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onNavigateExplore) {
                        Text("See all")
                    }
                }
            }

            when (opportunitiesState) {
                is UiState.Loading -> {
                    item(key = "loading_opps") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "error_opps") {
                        EmptyStateView(
                            icon = Icons.Outlined.WorkOutline,
                            title = "Could not load opportunities",
                            subtitle = opportunitiesState.message
                        )
                    }
                }
                is UiState.Success -> {
                    if (recommended.isEmpty()) {
                        item(key = "empty_recommended") {
                            EmptyStateView(
                                icon = Icons.Outlined.RocketLaunch,
                                title = "Launch the first opportunity",
                                subtitle = "Be the first to publish a role, grant, or collaboration on NEXORA.",
                                actionLabel = "Publish Opportunity",
                                onAction = onNavigateCreate
                            )
                        }
                    } else {
                        items(recommended, key = { "rec_${it.id}" }) { opp ->
                            OpportunityCard(
                                opportunity = opp,
                                isSaved = savedIds.contains(opp.id),
                                isApplied = appliedIds.contains(opp.id),
                                isOwner = opp.authorId == currentUserId,
                                onViewDetails = { onOpenOpportunity(opp.id) },
                                onToggleSave = { onToggleSave(opp.id) },
                                onApplyClick = { onApplyClick(opp) },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
