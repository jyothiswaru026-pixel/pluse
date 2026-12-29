package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CoverAuroraEnd
import com.example.ui.theme.CoverAuroraStart
import com.example.ui.theme.CoverCobaltEnd
import com.example.ui.theme.CoverCobaltStart
import com.example.ui.theme.CoverElectricEnd
import com.example.ui.theme.CoverElectricStart
import com.example.ui.theme.CoverMidnightEnd
import com.example.ui.theme.CoverMidnightStart
import com.example.ui.theme.CoverSlateEnd
import com.example.ui.theme.CoverSlateStart
import com.example.ui.theme.CoverTealEnd
import com.example.ui.theme.CoverTealStart
import com.example.ui.theme.NexoraBlue
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraPurple
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AccentKey(val label: String, val primary: Color, val secondary: Color) {
    PURPLE("Purple", NexoraPurple, NexoraBlue),
    BLUE("Blue", NexoraBlue, NexoraCyan),
    CYAN("Cyan", NexoraCyan, NexoraBlue),
    EMERALD("Emerald", NexoraEmerald, Color(0xFF0D9488)),
    VIOLET("Violet", Color(0xFF7C3AED), Color(0xFFEC4899)),
    SLATE("Charcoal", Color(0xFF1F2937), Color(0xFF4B5563));

    companion object {
        fun fromRaw(raw: String?): AccentKey =
            entries.firstOrNull { it.name == raw } ?: PURPLE
    }
}

enum class CoverStyle(val label: String, val start: Color, val end: Color) {
    ELECTRIC("Electric", CoverElectricStart, CoverElectricEnd),
    AURORA("Aurora", CoverAuroraStart, CoverAuroraEnd),
    MIDNIGHT("Midnight", CoverMidnightStart, CoverMidnightEnd),
    COBALT("Cobalt", CoverCobaltStart, CoverCobaltEnd),
    SLATE("Charcoal", CoverSlateStart, CoverSlateEnd),
    TEAL("Teal", CoverTealStart, CoverTealEnd);

    companion object {
        fun fromRaw(raw: String?): CoverStyle =
            entries.firstOrNull { it.name == raw } ?: ELECTRIC
    }
}

enum class OpportunityCategory(val label: String) {
    ENGINEERING("Engineering"),
    DESIGN("Design"),
    PRODUCT("Product"),
    MARKETING("Marketing"),
    RESEARCH("Research"),
    BUSINESS("Business"),
    CREATOR("Creator");

    companion object {
        fun fromRaw(raw: String?): OpportunityCategory =
            entries.firstOrNull { it.name == raw } ?: ENGINEERING
    }
}

enum class LocationType(val label: String) {
    REMOTE("Remote"),
    HYBRID("Hybrid"),
    ONSITE("On-site");

    companion object {
        fun fromRaw(raw: String?): LocationType =
            entries.firstOrNull { it.name == raw } ?: REMOTE
    }
}

enum class OpportunityType(val label: String) {
    FULL_TIME("Full-time"),
    INTERNSHIP("Internship"),
    FREELANCE("Freelance"),
    COLLABORATION("Collab"),
    GRANT("Grant");

    companion object {
        fun fromRaw(raw: String?): OpportunityType =
            entries.firstOrNull { it.name == raw } ?: COLLABORATION
    }
}

enum class ApplicationStatus(val label: String) {
    SUBMITTED("Submitted"),
    IN_REVIEW("In Review"),
    ACCEPTED("Accepted"),
    WITHDRAWN("Withdrawn");

    companion object {
        fun fromRaw(raw: String?): ApplicationStatus =
            entries.firstOrNull { it.name == raw } ?: SUBMITTED
    }
}

enum class SortOption(val label: String) {
    NEWEST("Newest"),
    DEADLINE("Deadline Soon"),
    MOST_APPLIED("Most Applied")
}

enum class NotificationType {
    APPLICATION_RECEIVED,
    APPLICATION_SENT,
    OPPORTUNITY_LIVE,
    STATUS_UPDATE;

    companion object {
        fun fromRaw(raw: String?): NotificationType =
            entries.firstOrNull { it.name == raw } ?: OPPORTUNITY_LIVE
    }
}

enum class AppDestination(val label: String) {
    DASHBOARD("Home"),
    EXPLORE("Explore"),
    CREATE("Publish"),
    WORKSPACE("My Work"),
    PROFILE("Profile")
}

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val darkTheme: Boolean = false,
    val appAlerts: Boolean = true,
    val oppAlerts: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedOpportunityRef(
    @DocumentId val id: String = "",
    val opportunityId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val headline: String = "",
    val bio: String = "",
    val skills: List<String> = emptyList(),
    val location: String? = null,
    val photoUrl: String? = null,
    val accentKey: String = AccentKey.PURPLE.name,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedAccent(): AccentKey = AccentKey.fromRaw(accentKey)
}

@Keep
@IgnoreExtraProperties
data class Opportunity(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val organization: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = OpportunityCategory.ENGINEERING.name,
    val locationType: String = LocationType.REMOTE.name,
    val location: String = "Remote",
    val opportunityType: String = OpportunityType.COLLABORATION.name,
    val skills: List<String> = emptyList(),
    val deadlineMillis: Long = System.currentTimeMillis() + 14L * 86_400_000L,
    val imageUrl: String? = null,
    val coverStyle: String = CoverStyle.ELECTRIC.name,
    val visibility: String = "PUBLIC",
    val applicantsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCategory(): OpportunityCategory = OpportunityCategory.fromRaw(category)
    fun resolvedLocationType(): LocationType = LocationType.fromRaw(locationType)
    fun resolvedOpportunityType(): OpportunityType = OpportunityType.fromRaw(opportunityType)
    fun resolvedCoverStyle(): CoverStyle = CoverStyle.fromRaw(coverStyle)
}

@Keep
@IgnoreExtraProperties
data class ApplicationRecord(
    @DocumentId val id: String = "",
    val applicantId: String = "",
    val applicantName: String = "",
    val applicantHandle: String = "",
    val applicantHeadline: String = "",
    val opportunityId: String = "",
    val opportunityTitle: String = "",
    val organization: String = "",
    val ownerId: String = "",
    val coverNote: String = "",
    val portfolioUrl: String? = null,
    val status: String = ApplicationStatus.SUBMITTED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedStatus(): ApplicationStatus = ApplicationStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val type: String = NotificationType.OPPORTUNITY_LIVE.name,
    val opportunityId: String? = null,
    val snippet: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedType(): NotificationType = NotificationType.fromRaw(type)
}

fun sanitizeHandle(raw: String, fallbackUid: String = "member"): String {
    val cleaned = raw.lowercase()
        .replace(Regex("[^a-z0-9_.]"), "")
        .trim('.')
        .take(24)
    return if (cleaned.length >= 2) cleaned else "nex_${fallbackUid.take(6).lowercase()}"
}

fun isValidHttpsUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val trimmed = url.trim()
    return trimmed.startsWith("https://") && trimmed.length <= 1000
}

fun parseSkillsList(raw: String, maxCount: Int = 10): List<String> =
    raw.split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .take(maxCount)
