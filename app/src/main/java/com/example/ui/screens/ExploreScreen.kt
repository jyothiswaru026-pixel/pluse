package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.LocationType
import com.example.model.Opportunity
import com.example.model.OpportunityCategory
import com.example.model.OpportunityType
import com.example.model.SortOption
import com.example.model.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.OpportunityCard
import com.example.ui.viewmodel.ExploreFilters

@Composable
fun ExploreScreen(
    currentUserId: String,
    filters: ExploreFilters,
    opportunitiesState: UiState<List<Opportunity>>,
    savedIds: Set<String>,
    appliedIds: Set<String>,
    onQueryChange: (String) -> Unit,
    onSelectCategory: (OpportunityCategory?) -> Unit,
    onSelectLocationType: (LocationType?) -> Unit,
    onSelectOpportunityType: (OpportunityType?) -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onResetFilters: () -> Unit,
    onOpenDetails: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onApplyClick: (Opportunity) -> Unit,
    modifier: Modifier = Modifier
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val hasActiveFilters = filters.query.isNotBlank() ||
        filters.category != null ||
        filters.locationType != null ||
        filters.opportunityType != null

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(bottom = 104.dp)
        ) {
            item(key = "explore_header") {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Explore",
                            style = MaterialTheme.typography.headlineLarge
                        )
                        Box {
                            OutlinedButton(
                                onClick = { sortMenuExpanded = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Sort, contentDescription = "Sort options")
                                Text(
                                    text = "  ${filters.sortOption.label}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false }
                            ) {
                                SortOption.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label) },
                                        onClick = {
                                            sortMenuExpanded = false
                                            onSelectSort(option)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = filters.query,
                        onValueChange = onQueryChange,
                        placeholder = { Text("Search roles, organizations, or skills") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                        trailingIcon = {
                            if (filters.query.isNotEmpty()) {
                                IconButton(onClick = { onQueryChange("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            unfocusedBorderColor = Color.Transparent,
                            focusedBorderColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("explore_search_input")
                    )
                }
            }

            // Category Filter Chips
            item(key = "category_filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "cat_all") {
                        FilterChip(
                            selected = filters.category == null,
                            onClick = { onSelectCategory(null) },
                            label = { Text("All Categories") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.onBackground,
                                selectedLabelColor = MaterialTheme.colorScheme.background
                            ),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                    items(OpportunityCategory.entries, key = { it.name }) { cat ->
                        FilterChip(
                            selected = filters.category == cat,
                            onClick = { onSelectCategory(cat) },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = Color.White
                            ),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            // Location + Type Filter Chips
            item(key = "secondary_filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(LocationType.entries, key = { "loc_${it.name}" }) { loc ->
                        FilterChip(
                            selected = filters.locationType == loc,
                            onClick = { onSelectLocationType(loc) },
                            label = { Text(loc.label) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                    items(OpportunityType.entries, key = { "type_${it.name}" }) { type ->
                        FilterChip(
                            selected = filters.opportunityType == type,
                            onClick = { onSelectOpportunityType(type) },
                            label = { Text(type.label) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            if (hasActiveFilters) {
                item(key = "reset_row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val count = (opportunitiesState as? UiState.Success)?.data?.size ?: 0
                        Text(
                            text = "$count matching result${if (count == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = onResetFilters) {
                            Text("Reset filters")
                        }
                    }
                }
            }

            when (opportunitiesState) {
                is UiState.Loading -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "error") {
                        EmptyStateView(
                            icon = Icons.Outlined.SearchOff,
                            title = "Unable to load opportunities",
                            subtitle = opportunitiesState.message
                        )
                    }
                }
                is UiState.Success -> {
                    val items = opportunitiesState.data
                    if (items.isEmpty()) {
                        item(key = "empty") {
                            EmptyStateView(
                                icon = Icons.Outlined.SearchOff,
                                title = "No opportunities found",
                                subtitle = if (hasActiveFilters) {
                                    "Try clearing your filters or searching a different keyword."
                                } else {
                                    "Publish the first opportunity to kick off the NEXORA board."
                                },
                                actionLabel = if (hasActiveFilters) "Reset Filters" else null,
                                onAction = if (hasActiveFilters) onResetFilters else null
                            )
                        }
                    } else {
                        items(items, key = { it.id }) { opp ->
                            OpportunityCard(
                                opportunity = opp,
                                isSaved = savedIds.contains(opp.id),
                                isApplied = appliedIds.contains(opp.id),
                                isOwner = opp.authorId == currentUserId,
                                onViewDetails = { onOpenDetails(opp.id) },
                                onToggleSave = { onToggleSave(opp.id) },
                                onApplyClick = { onApplyClick(opp) },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
