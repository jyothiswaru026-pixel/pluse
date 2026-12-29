package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.CoverStyle
import com.example.model.LocationType
import com.example.model.OpportunityCategory
import com.example.model.OpportunityType
import com.example.model.isValidHttpsUrl
import com.example.model.parseSkillsList
import com.example.ui.components.OpportunityCoverHeader
import com.example.ui.components.formatDeadlineFull

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateOpportunityScreen(
    isSubmitting: Boolean,
    onPublish: (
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
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var title by remember { mutableStateOf("") }
    var organization by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("Global Remote") }
    var skillsRaw by remember { mutableStateOf("") }
    var imageUrl by remember { mutableStateOf("") }
    var localPreviewUri by remember { mutableStateOf<Uri?>(null) }
    var category by remember { mutableStateOf(OpportunityCategory.ENGINEERING) }
    var locationType by remember { mutableStateOf(LocationType.REMOTE) }
    var opportunityType by remember { mutableStateOf(OpportunityType.COLLABORATION) }
    var coverStyle by remember { mutableStateOf(CoverStyle.ELECTRIC) }
    var deadlineMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 21L * 86_400_000L) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        localPreviewUri = uri
    }

    val parsedSkills = remember(skillsRaw) { parseSkillsList(skillsRaw, 10) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .padding(bottom = 104.dp)
        ) {
            Text(
                text = "Publish Opportunity",
                style = MaterialTheme.typography.headlineLarge
            )
            Text(
                text = "Share a role, collaboration, internship, or grant with the NEXORA community.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Live Cover Preview (supports zero-permission Photo Picker local preview or HTTPS URL or gradient theme)
            if (localPreviewUri != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(136.dp)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    AsyncImage(
                        model = localPreviewUri,
                        contentDescription = "Selected cover image preview",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Surface(
                        color = Color.Black.copy(alpha = 0.56f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "Device preview only (add HTTPS URL for cloud sync)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            } else {
                OpportunityCoverHeader(
                    title = title.ifBlank { "Your Opportunity Title" },
                    organization = organization.ifBlank { "Organization" },
                    categoryLabel = category.label,
                    coverStyle = coverStyle,
                    imageUrl = if (isValidHttpsUrl(imageUrl)) imageUrl else null,
                    height = 128.dp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(CoverStyle.entries, key = { it.name }) { style ->
                        val selected = coverStyle == style && localPreviewUri == null
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(style.start, style.end)))
                                .then(
                                    if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                    else Modifier
                                )
                                .clickable {
                                    coverStyle = style
                                    localPreviewUri = null
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(Icons.Filled.Check, contentDescription = style.label, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Preview")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 90) { title = it; errorMessage = null } },
                label = { Text("Opportunity title *") },
                placeholder = { Text("e.g. Product Design Fellow") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_title_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = organization,
                onValueChange = { if (it.length <= 60) { organization = it; errorMessage = null } },
                label = { Text("Organization *") },
                placeholder = { Text("e.g. Nexora Studio") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_org_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 1500) { description = it; errorMessage = null } },
                label = { Text("Description *") },
                placeholder = { Text("Outline responsibilities, goals, and what makes this opportunity exciting.") },
                supportingText = { Text("${description.length} / 1500") },
                minLines = 4,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_desc_input")
            )

            Spacer(modifier = Modifier.height(10.dp))
            Text("Category", style = MaterialTheme.typography.titleSmall)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                items(OpportunityCategory.entries, key = { it.name }) { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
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

            Spacer(modifier = Modifier.height(8.dp))
            Text("Opportunity type", style = MaterialTheme.typography.titleSmall)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                items(OpportunityType.entries, key = { it.name }) { type ->
                    FilterChip(
                        selected = opportunityType == type,
                        onClick = { opportunityType = type },
                        label = { Text(type.label) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text("Work mode", style = MaterialTheme.typography.titleSmall)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 6.dp)
            ) {
                LocationType.entries.forEach { loc ->
                    FilterChip(
                        selected = locationType == loc,
                        onClick = {
                            locationType = loc
                            if (loc == LocationType.REMOTE && location.isBlank()) location = "Global Remote"
                        },
                        label = { Text(loc.label) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    )
                }
            }

            OutlinedTextField(
                value = location,
                onValueChange = { if (it.length <= 60) location = it },
                label = { Text("Location *") },
                placeholder = { Text("e.g. San Francisco or Global Remote") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = skillsRaw,
                onValueChange = { skillsRaw = it },
                label = { Text("Required skills (comma-separated)") },
                placeholder = { Text("Figma, Kotlin, Research, SQL") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            if (parsedSkills.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    parsedSkills.forEach { skill ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = skill,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Deadline: ${formatDeadlineFull(deadlineMillis)}")
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = imageUrl,
                onValueChange = { imageUrl = it; errorMessage = null },
                label = { Text("Public HTTPS cover URL (optional)") },
                placeholder = { Text("https://example.com/banner.jpg") },
                leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = errorMessage ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = {
                    val t = title.trim()
                    val o = organization.trim()
                    val d = description.trim()
                    when {
                        t.length < 3 -> errorMessage = "Title must be at least 3 characters."
                        o.isEmpty() -> errorMessage = "Please enter an organization name."
                        d.length < 10 -> errorMessage = "Description must be at least 10 characters."
                        imageUrl.isNotBlank() && !isValidHttpsUrl(imageUrl) ->
                            errorMessage = "Cover image URL must start with https://"
                        else -> {
                            errorMessage = null
                            onPublish(
                                t,
                                o,
                                d,
                                category,
                                locationType,
                                location.trim().ifBlank { locationType.label },
                                opportunityType,
                                parsedSkills,
                                deadlineMillis,
                                coverStyle,
                                imageUrl.trim().ifBlank { null }
                            ) {
                                title = ""
                                organization = ""
                                description = ""
                                skillsRaw = ""
                                imageUrl = ""
                                localPreviewUri = null
                            }
                        }
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("publish_opportunity_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Publishing...")
                } else {
                    Text(
                        text = "Publish Opportunity",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = deadlineMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { deadlineMillis = it }
                        showDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
