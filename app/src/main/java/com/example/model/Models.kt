package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CardAuroraEnd
import com.example.ui.theme.CardAuroraStart
import com.example.ui.theme.CardCoralEnd
import com.example.ui.theme.CardCoralStart
import com.example.ui.theme.CardMatchaEnd
import com.example.ui.theme.CardMatchaStart
import com.example.ui.theme.CardMidnightEnd
import com.example.ui.theme.CardMidnightStart
import com.example.ui.theme.CardStudioEnd
import com.example.ui.theme.CardStudioStart
import com.example.ui.theme.CardSunsetEnd
import com.example.ui.theme.CardSunsetStart
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.PulseEmerald
import com.example.ui.theme.PulseIndigo
import com.example.ui.theme.PulseMagenta
import com.example.ui.theme.PulseTangerine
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
    CORAL("Coral", PulseCoral, PulseTangerine),
    INDIGO("Indigo", PulseIndigo, Color(0xFF8E54E9)),
    SUNSET("Sunset", Color(0xFFFF6A00), Color(0xFFEE0979)),
    EMERALD("Emerald", PulseEmerald, Color(0xFF0E7490)),
    BERRY("Berry", PulseMagenta, Color(0xFF6B21A8)),
    OBSIDIAN("Slate", Color(0xFF282D3D), Color(0xFF5A627A));

    companion object {
        fun fromRaw(raw: String?): AccentKey =
            entries.firstOrNull { it.name == raw } ?: CORAL
    }
}

enum class CardStyle(val label: String, val start: Color, val end: Color) {
    SUNSET("Sunset", CardSunsetStart, CardSunsetEnd),
    MIDNIGHT("Midnight", CardMidnightStart, CardMidnightEnd),
    AURORA("Aurora", CardAuroraStart, CardAuroraEnd),
    MATCHA("Matcha", CardMatchaStart, CardMatchaEnd),
    CORAL("Coral", CardCoralStart, CardCoralEnd),
    STUDIO("Studio", CardStudioStart, CardStudioEnd);

    companion object {
        fun fromRaw(raw: String?): CardStyle =
            entries.firstOrNull { it.name == raw } ?: SUNSET
    }
}

enum class TopicCategory(val label: String) {
    DAILY("Daily"),
    PHOTO("Photo"),
    DESIGN("Design"),
    TRAVEL("Travel"),
    MUSIC("Music"),
    FOOD("Food"),
    TECH("Tech");

    companion object {
        fun fromRaw(raw: String?): TopicCategory =
            entries.firstOrNull { it.name == raw } ?: DAILY
    }
}

enum class NotificationType {
    LIKE,
    COMMENT,
    FOLLOW;

    companion object {
        fun fromRaw(raw: String?): NotificationType =
            entries.firstOrNull { it.name == raw } ?: LIKE
    }
}

@Keep
@IgnoreExtraProperties
data class PrivateUserPrefs(
    @DocumentId val id: String = "",
    val userId: String = "",
    val darkTheme: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val bio: String = "",
    val photoUrl: String? = null,
    val accentKey: String = AccentKey.CORAL.name,
    val visibility: String = "PUBLIC",
    val postsCount: Long = 0L,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedAccent(): AccentKey = AccentKey.fromRaw(accentKey)
}

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorPhotoUrl: String? = null,
    val authorAccentKey: String = AccentKey.CORAL.name,
    val caption: String = "",
    val imageUrl: String? = null,
    val cardStyle: String = CardStyle.SUNSET.name,
    val topic: String = TopicCategory.DAILY.name,
    val location: String? = null,
    val visibility: String = "PUBLIC",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCardStyle(): CardStyle = CardStyle.fromRaw(cardStyle)
    fun resolvedTopic(): TopicCategory = TopicCategory.fromRaw(topic)
    fun resolvedAccent(): AccentKey = AccentKey.fromRaw(authorAccentKey)
}

@Keep
@IgnoreExtraProperties
data class Comment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorPhotoUrl: String? = null,
    val authorAccentKey: String = AccentKey.CORAL.name,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedAccent(): AccentKey = AccentKey.fromRaw(authorAccentKey)
}

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorPhotoUrl: String? = null,
    val authorAccentKey: String = AccentKey.CORAL.name,
    val text: String = "",
    val cardStyle: String = CardStyle.AURORA.name,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCardStyle(): CardStyle = CardStyle.fromRaw(cardStyle)
    fun resolvedAccent(): AccentKey = AccentKey.fromRaw(authorAccentKey)
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val actorHandle: String = "",
    val actorPhotoUrl: String? = null,
    val type: String = NotificationType.LIKE.name,
    val postId: String? = null,
    val snippet: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedType(): NotificationType = NotificationType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class PostRef(
    @DocumentId val id: String = "",
    val postId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowingRef(
    @DocumentId val id: String = "",
    val targetUserId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class AppDestination(val label: String) {
    HOME("Feed"),
    EXPLORE("Explore"),
    CREATE("Post"),
    ACTIVITY("Activity"),
    PROFILE("Profile")
}

fun sanitizeHandle(raw: String, fallbackUid: String = "user"): String {
    val cleaned = raw.lowercase()
        .replace(Regex("[^a-z0-9_.]"), "")
        .trim('.')
        .take(24)
    return if (cleaned.length >= 2) cleaned else "pulse_${fallbackUid.take(6).lowercase()}"
}

fun isValidHttpsUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    return url.trim().startsWith("https://") && url.trim().length <= 1000
}
