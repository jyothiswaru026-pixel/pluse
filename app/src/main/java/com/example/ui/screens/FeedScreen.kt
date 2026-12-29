package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Post
import com.example.model.PublicProfile
import com.example.model.Story
import com.example.model.TopicCategory
import com.example.model.UiState
import com.example.model.isValidHttpsUrl
import com.example.ui.components.EmptyFeedState
import com.example.ui.components.HeartBurstOverlay
import com.example.ui.components.MomentCardVisual
import com.example.ui.components.PulseWordmark
import com.example.ui.components.StoryRingAvatar
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.PulseCoral
import kotlinx.coroutines.delay

@Composable
fun FeedScreen(
    currentUserId: String,
    myProfile: PublicProfile,
    postsState: UiState<List<Post>>,
    storiesState: UiState<List<Story>>,
    likedPostIds: Set<String>,
    savedPostIds: Set<String>,
    seenStoryAuthorIds: Set<String>,
    selectedTopic: TopicCategory?,
    onSelectTopic: (TopicCategory?) -> Unit,
    onCreatePostClick: () -> Unit,
    onAddStoryClick: () -> Unit,
    onOpenStory: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    onToggleLike: (Post, Boolean) -> Unit,
    onToggleSave: (String) -> Unit,
    onDeletePost: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var postToDelete by remember { mutableStateOf<Post?>(null) }

    val storyGroups = remember(storiesState) {
        if (storiesState is UiState.Success) {
            storiesState.data.groupBy { it.authorId }
                .entries
                .sortedByDescending { entry ->
                    entry.value.maxOfOrNull { it.createdAt?.toDate()?.time ?: 0L } ?: 0L
                }
        } else {
            emptyList()
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(bottom = 104.dp)
        ) {
            // Top Editorial Bar
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PulseWordmark()
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(PulseCoral)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Live",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Stories Strip
            item(key = "stories_strip") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "add_story") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(76.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(onClick = onAddStoryClick)
                                .padding(vertical = 4.dp)
                                .testTag("add_story_button")
                        ) {
                            Box(modifier = Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                                UserAvatar(
                                    name = myProfile.displayName,
                                    photoUrl = myProfile.photoUrl,
                                    accentKey = myProfile.resolvedAccent(),
                                    size = 60.dp
                                )
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.background)
                                        .padding(2.dp)
                                        .clip(CircleShape)
                                        .background(PulseCoral),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "Add story",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Your story",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    items(storyGroups, key = { it.key }) { (authorId, stories) ->
                        val latest = stories.first()
                        val seen = seenStoryAuthorIds.contains(authorId)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(76.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenStory(authorId) }
                                .padding(vertical = 4.dp)
                        ) {
                            StoryRingAvatar(
                                name = latest.authorName,
                                photoUrl = latest.authorPhotoUrl,
                                accentKey = latest.resolvedAccent(),
                                seen = seen,
                                size = 56.dp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (authorId == currentUserId) "You" else latest.authorName.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            // Topic Filter Chips
            item(key = "topic_chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "all_topics") {
                        FilterChip(
                            selected = selectedTopic == null,
                            onClick = { onSelectTopic(null) },
                            label = { Text("For You") },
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
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = Color.White
                            ),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            // Feed Content
            when (postsState) {
                is UiState.Loading -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 80.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = PulseCoral)
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "error") {
                        EmptyFeedState(
                            title = "Feed unavailable",
                            subtitle = postsState.message
                        )
                    }
                }
                is UiState.Success -> {
                    val posts = postsState.data
                    if (posts.isEmpty()) {
                        item(key = "empty") {
                            EmptyFeedState(
                                title = if (selectedTopic == null) "Start the conversation" else "No ${selectedTopic.label.lowercase()} posts yet",
                                subtitle = "Publish a styled moment or photo link to share live with everyone on Pulse.",
                                actionLabel = "Create First Post",
                                onAction = onCreatePostClick
                            )
                        }
                    } else {
                        items(posts, key = { it.id }) { post ->
                            PostFeedCard(
                                post = post,
                                isOwnPost = post.authorId == currentUserId,
                                isLiked = likedPostIds.contains(post.id),
                                isSaved = savedPostIds.contains(post.id),
                                onProfileClick = { onOpenProfile(post.authorId) },
                                onLikeClick = { onToggleLike(post, false) },
                                onDoubleTapLike = { onToggleLike(post, true) },
                                onCommentClick = { onOpenComments(post.id) },
                                onSaveClick = { onToggleSave(post.id) },
                                onShareClick = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "${post.authorName} (@${post.authorHandle}) on Pulse:\n\"${post.caption}\""
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share post"))
                                },
                                onDeleteClick = { postToDelete = post },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (postToDelete != null) {
        val target = postToDelete!!
        AlertDialog(
            onDismissRequest = { postToDelete = null },
            title = { Text("Delete post?") },
            text = { Text("This removes your post from the live feed permanently.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePost(target.id)
                        postToDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { postToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun PostFeedCard(
    post: Post,
    isOwnPost: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    onProfileClick: () -> Unit,
    onLikeClick: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onCommentClick: () -> Unit,
    onSaveClick: () -> Unit,
    onShareClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showHeartBurst by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(650)
            showHeartBurst = false
        }
    }

    val likeColor by animateColorAsState(
        targetValue = if (isLiked) PulseCoral else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "like_color"
    )
    val likeScale by animateFloatAsState(
        targetValue = if (isLiked) 1.15f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "like_scale"
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("post_card_${post.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Author Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onProfileClick)
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        name = post.authorName,
                        photoUrl = post.authorPhotoUrl,
                        accentKey = post.resolvedAccent(),
                        size = 42.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = post.authorName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "· ${formatRelativeTime(post.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "@${post.authorHandle}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!post.location.isNullOrBlank()) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Outlined.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = post.location,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Post options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Share post") },
                            leadingIcon = { Icon(Icons.Outlined.Share, null) },
                            onClick = {
                                menuExpanded = false
                                onShareClick()
                            }
                        )
                        if (isOwnPost) {
                            DropdownMenuItem(
                                text = { Text("Delete post", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteClick()
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Visual Moment Card or Photo with Double-Tap Heart Burst
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(post.id) {
                        detectTapGestures(
                            onDoubleTap = {
                                showHeartBurst = true
                                onDoubleTapLike()
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                MomentCardVisual(
                    caption = post.caption,
                    cardStyle = post.resolvedCardStyle(),
                    topicLabel = post.resolvedTopic().label,
                    imageUrl = post.imageUrl,
                    aspectRatioValue = if (isValidHttpsUrl(post.imageUrl)) 1.0f else 1.28f,
                    showCaptionInsideCard = !isValidHttpsUrl(post.imageUrl)
                )
                HeartBurstOverlay(visible = showHeartBurst)
            }

            // Show caption text below photo posts
            if (isValidHttpsUrl(post.imageUrl)) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = post.caption,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Action Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onLikeClick,
                        modifier = Modifier.testTag("like_button_${post.id}")
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isLiked) "Unlike post" else "Like post",
                            tint = likeColor,
                            modifier = Modifier
                                .size(24.dp)
                                .scale(likeScale)
                        )
                    }
                    Text(
                        text = formatCompactCount(post.likesCount),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isLiked) PulseCoral else MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = onCommentClick,
                        modifier = Modifier.testTag("comment_button_${post.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "Comments",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = formatCompactCount(post.commentsCount),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(onClick = onShareClick) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Share",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onSaveClick,
                    modifier = Modifier.testTag("save_button_${post.id}")
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (isSaved) "Remove bookmark" else "Save post",
                        tint = if (isSaved) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
        }
    }
}
