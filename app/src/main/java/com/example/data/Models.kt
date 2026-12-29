package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

val DUB_CATEGORIES = listOf("Funny", "Pranks", "Commentary", "Roast", "Poetry", "Challenges")

val REPORT_REASONS = listOf(
    "Inappropriate Audio",
    "Harassment",
    "Spam",
    "Copyright",
    "Other",
)

val AVATAR_COLORS = listOf(
    "#FF2D55",
    "#00E5C3",
    "#FFB800",
    "#7C5CFF",
    "#38BDF8",
    "#FB7185",
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserPrivate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String? = null,
    val displayName: String = "",
    val handle: String = "",
    val bio: String = "",
    val avatarColorHex: String = "#FF2D55",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val visibility: String = "public",
    val displayName: String = "",
    val handle: String = "",
    val bio: String = "",
    val avatarColorHex: String = "#FF2D55",
    val followersCount: Long = 0L,
    val dubsCount: Long = 0L,
    val likesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VideoClip(
    @DocumentId val id: String = "",
    val userId: String = "",
    val visibility: String = "public",
    val creatorHandle: String = "",
    val creatorDisplayName: String = "",
    val creatorAvatarColorHex: String = "#FF2D55",
    val title: String = "",
    val caption: String = "",
    val category: String = "Funny",
    val hashtags: List<String> = emptyList(),
    val mediaSourceType: String = "sample", // "sample" | "local_uri" | "remote_url"
    val mediaKey: String = "clip_cat",
    val storagePath: String? = null,
    val durationMs: Long = 15000L,
    val hasOriginalAudio: Boolean = true,
    val sampleAudioPreset: String = "comedy_bounce",
    val likesCount: Long = 0L,
    val dubsCount: Long = 0L,
    val commentsCount: Long = 0L,
    val characterCount: Long = 1L, // 1 = Single character, 2 = Dual (Boy & Girl)
    val characterLabels: List<String> = listOf("Main"),
    val thumbnailUri: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DubEntry(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val userId: String = "",
    val visibility: String = "public",
    val creatorHandle: String = "",
    val creatorDisplayName: String = "",
    val creatorAvatarColorHex: String = "#00E5C3",
    val caption: String = "",
    val category: String = "Funny",
    val hashtags: List<String> = emptyList(),
    val audioSourceType: String = "local_m4a", // "local_m4a" | "sample_dub" | "remote_url"
    val audioUri: String = "",
    val storagePath: String? = null,
    val audioOffsetMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 15000L,
    val durationMs: Long = 15000L,
    val originalAudioRemoved: Boolean = true,
    val originalMixVolume: Double = 0.0,
    val waveformPeaks: List<Double> = emptyList(),
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val characterRole: String = "single", // "single" | "boy" | "girl" | "both"
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CommentEntry(
    @DocumentId val id: String = "",
    val targetType: String = "video", // "video" | "dub"
    val targetId: String = "",
    val videoId: String = "",
    val userId: String = "",
    val visibility: String = "public",
    val authorHandle: String = "",
    val authorAvatarColorHex: String = "#FF2D55",
    val commentType: String = "text", // "text" | "voice"
    val text: String = "",
    val voiceAudioUri: String? = null,
    val voiceDurationMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BookmarkItem(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val dubId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LikeItem(
    @DocumentId val id: String = "",
    val targetType: String = "video",
    val targetId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FollowItem(
    @DocumentId val id: String = "",
    val targetUserId: String = "",
    val targetHandle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

/** Represents which audio version is actively playing for a VideoClip in the feed. */
sealed interface ActiveTrack {
    data object Original : ActiveTrack
    data class Dub(val dub: DubEntry) : ActiveTrack
}
