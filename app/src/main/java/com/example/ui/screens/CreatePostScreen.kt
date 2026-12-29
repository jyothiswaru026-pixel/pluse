package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CardStyle
import com.example.model.TopicCategory
import com.example.model.isValidHttpsUrl
import com.example.ui.components.MomentCardVisual
import com.example.ui.theme.PulseCoral

@Composable
fun CreatePostScreen(
    initialModeStory: Boolean = false,
    isSubmitting: Boolean,
    onPublishPost: (
        caption: String,
        topic: TopicCategory,
        cardStyle: CardStyle,
        location: String?,
        imageUrl: String?,
        onDone: () -> Unit
    ) -> Unit,
    onPublishStory: (
        text: String,
        cardStyle: CardStyle,
        onDone: () -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var modeIndex by remember(initialModeStory) { mutableIntStateOf(if (initialModeStory) 1 else 0) }
    var caption by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var imageUrl by remember { mutableStateOf("") }
    var selectedTopic by remember { mutableStateOf(TopicCategory.DAILY) }
    var selectedStyle by remember { mutableStateOf(CardStyle.SUNSET) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val isStory = modeIndex == 1
    val maxChars = if (isStory) 180 else 500
    val previewCaption = caption.ifBlank {
        if (isStory) "Share a quick thought with your circle..." else "Your moment preview appears here."
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .padding(bottom = 104.dp)
        ) {
            Text(
                text = if (isStory) "New Story" else "Create Post",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(14.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = modeIndex == 0,
                    onClick = {
                        modeIndex = 0
                        validationError = null
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("mode_post_button")
                ) {
                    Text("Feed Post")
                }
                SegmentedButton(
                    selected = modeIndex == 1,
                    onClick = {
                        modeIndex = 1
                        validationError = null
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("mode_story_button")
                ) {
                    Text("Story")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Live Card Preview
            MomentCardVisual(
                caption = previewCaption,
                cardStyle = selectedStyle,
                topicLabel = if (isStory) "Story" else selectedTopic.label,
                imageUrl = if (!isStory && isValidHttpsUrl(imageUrl)) imageUrl else null,
                aspectRatioValue = if (isStory) 1.05f else 1.32f
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Card Theme",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(CardStyle.entries, key = { it.name }) { style ->
                    val isSelected = selectedStyle == style
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(style.start, style.end)))
                            .then(
                                if (isSelected) {
                                    Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { selectedStyle = style },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "${style.label} selected",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = caption,
                onValueChange = {
                    if (it.length <= maxChars) {
                        caption = it
                        validationError = null
                    }
                },
                label = { Text(if (isStory) "Story text" else "Caption") },
                placeholder = { Text("Write something memorable...") },
                supportingText = { Text("${caption.length} / $maxChars") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_caption_input")
            )

            if (!isStory) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Topic",
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TopicCategory.entries, key = { it.name }) { topic ->
                        FilterChip(
                            selected = selectedTopic == topic,
                            onClick = { selectedTopic = topic },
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

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = location,
                    onValueChange = { if (it.length <= 48) location = it },
                    label = { Text("Location (optional)") },
                    leadingIcon = { Icon(Icons.Outlined.LocationOn, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = imageUrl,
                    onValueChange = {
                        imageUrl = it
                        validationError = null
                    },
                    label = { Text("HTTPS photo URL (optional)") },
                    placeholder = { Text("https://example.com/photo.jpg") },
                    leadingIcon = { Icon(Icons.Outlined.Image, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (validationError != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = {
                    val trimmed = caption.trim()
                    if (trimmed.isEmpty()) {
                        validationError = if (isStory) "Enter text for your story." else "Write a caption for your post."
                        return@Button
                    }
                    if (!isStory && imageUrl.isNotBlank() && !isValidHttpsUrl(imageUrl)) {
                        validationError = "Photo URL must start with https://"
                        return@Button
                    }
                    if (isStory) {
                        onPublishStory(trimmed, selectedStyle) {
                            caption = ""
                        }
                    } else {
                        onPublishPost(
                            trimmed,
                            selectedTopic,
                            selectedStyle,
                            location.trim().ifBlank { null },
                            imageUrl.trim().ifBlank { null }
                        ) {
                            caption = ""
                            location = ""
                            imageUrl = ""
                        }
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("publish_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Publishing...")
                } else {
                    Text(
                        text = if (isStory) "Share Story Live" else "Publish to Feed",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
