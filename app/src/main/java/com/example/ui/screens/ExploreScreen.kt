package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.Post
import com.example.model.PublicProfile
import com.example.model.TopicCategory
import com.example.model.UiState
import com.example.model.isValidHttpsUrl
import com.example.ui.components.EmptyFeedState
import com.example.ui.components.FollowChipButton
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.PulseCoral

@Composable
fun ExploreScreen(
    currentUserId: String,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedTopic: TopicCategory?,
    onSelectTopic: (TopicCategory?) -> Unit,
    postsState: UiState<List<Post>>,
    profilesState: UiState<List<PublicProfile>>,
    followingIds: Set<String>,
    onToggleFollow: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val creators = when (profilesState) {
        is UiState.Success -> profilesState.data.filter { it.userId != currentUserId }
        else -> emptyList()
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(bottom = 104.dp)
        ) {
            item(key = "explore_title") {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(
                        text = "Explore",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("Search moments, topics, or creators") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            unfocusedBorderColor = Color.Transparent,
                            focusedBorderColor = PulseCoral
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("explore_search_input")
                    )
                }
            }

            item(key = "explore_chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "all") {
                        FilterChip(
                            selected = selectedTopic == null,
                            onClick = { onSelectTopic(null) },
                            label = { Text("Trending") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.onBackground,
                                selectedLabelColor = MaterialTheme.colorScheme.background
                            ),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                    items(TopicCategory.entries, key = { it.name }) { topic ->
                        FilterChip(
                            selected = selectedTopic == topic,
                            onClick = { onSelectTopic(topic) },
                            label = { Text(topic.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PulseCoral,
                                selectedLabelColor = Color.White
                            ),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            if (creators.isNotEmpty()) {
                item(key = "creators_section") {
                    Column(modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)) {
                        Text(
                            text = "Creators on Pulse",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(creators, key = { it.userId }) { profile ->
                                val isFollowing = followingIds.contains(profile.userId)
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier
                                        .width(164.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable { onOpenProfile(profile.userId) }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        UserAvatar(
                                            name = profile.displayName,
                                            photoUrl = profile.photoUrl,
                                            accentKey = profile.resolvedAccent(),
                                            size = 54.dp
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = profile.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "@${profile.handle}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        FollowChipButton(
                                            following = isFollowing,
                                            onClick = { onToggleFollow(profile.userId) },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "grid_title") {
                Text(
                    text = "Discover Moments",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )
            }

            when (postsState) {
                is UiState.Loading -> {
                    item(key = "explore_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = PulseCoral)
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "explore_error") {
                        EmptyFeedState(
                            title = "Could not load explore",
                            subtitle = postsState.message
                        )
                    }
                }
                is UiState.Success -> {
                    val rows = postsState.data.chunked(2)
                    if (rows.isEmpty()) {
                        item(key = "explore_empty") {
                            EmptyFeedState(
                                title = "No matching moments",
                                subtitle = "Try a different keyword or topic tag."
                            )
                        }
                    } else {
                        items(rows.size, key = { idx -> "row_$idx" }) { rowIndex ->
                            val rowItems = rows[rowIndex]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowItems.forEach { post ->
                                    ExploreMomentTile(
                                        post = post,
                                        onClick = { onOpenComments(post.id) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowItems.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreMomentTile(
    post: Post,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = post.resolvedCardStyle()
    val hasImage = isValidHttpsUrl(post.imageUrl)

    Box(
        modifier = modifier
            .aspectRatio(0.9f)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(style.start, style.end)))
            .clickable(onClick = onClick)
    ) {
        if (hasImage) {
            AsyncImage(
                model = post.imageUrl,
                contentDescription = post.caption.take(40),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.30f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = post.resolvedTopic().label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            Column {
                Text(
                    text = post.caption,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = formatCompactCount(post.likesCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }
        }
    }
}
