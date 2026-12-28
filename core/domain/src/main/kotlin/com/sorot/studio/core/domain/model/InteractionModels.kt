package com.sorot.studio.core.domain.model

data class LiveComment(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorHandle: String,
    val body: String,
    val timestampEpochMs: Long,
    val isModerator: Boolean = false,
    val isVip: Boolean = false,
    val isPinned: Boolean = false,
)

sealed interface InteractionEvent {
    val id: String
    val timestampEpochMs: Long

    data class Gift(
        override val id: String,
        val senderId: String,
        val senderName: String,
        val giftName: String,
        val coinValue: Int,
        val quantity: Int = 1,
        override val timestampEpochMs: Long,
    ) : InteractionEvent

    data class NewFollower(
        override val id: String,
        val userId: String,
        val displayName: String,
        override val timestampEpochMs: Long,
    ) : InteractionEvent

    data class ViewerJoined(
        override val id: String,
        val displayName: String,
        val coalescedCount: Int = 1,
        override val timestampEpochMs: Long,
    ) : InteractionEvent

    data class ViewerCountUpdated(
        override val id: String,
        val activeViewers: Int,
        override val timestampEpochMs: Long,
    ) : InteractionEvent

    data class ForceStoppedByModeration(
        override val id: String,
        val reason: String,
        val appealUrl: String?,
        override val timestampEpochMs: Long,
    ) : InteractionEvent
}

data class ViewerMember(
    val userId: String,
    val displayName: String,
    val username: String,
    val isModerator: Boolean = false,
    val isMuted: Boolean = false,
    val isBlocked: Boolean = false,
    val joinedAtEpochMs: Long = 0L,
)

data class ModerationRule(
    val slowModeSeconds: Int = 0,
    val followersOnlyChat: Boolean = false,
    val blockedKeywords: List<String> = emptyList(),
)

enum class ModerationAction {
    MUTE,
    UNMUTE,
    BLOCK,
    UNBLOCK,
    PROMOTE_MODERATOR,
    DEMOTE_MODERATOR,
}

enum class ReportReason(val label: String) {
    HARASSMENT("Pelecehan atau ujaran kebencian"),
    SPAM("Spam atau penipuan"),
    INAPPROPRIATE("Konten tidak pantas"),
    IMPERSONATION("Penyamaran identitas"),
}

data class TelemetryPoint(
    val elapsedSeconds: Long,
    val viewerCount: Int,
    val bitrateKbps: Int,
    val fps: Float,
)

data class BroadcastSummary(
    val id: String,
    val ownerOpenId: String,
    val title: String,
    val category: String,
    val destinationLabel: String,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val durationSeconds: Long,
    val uniqueViewers: Int,
    val peakViewers: Int,
    val newFollowers: Int,
    val totalGiftCoins: Int,
    val totalComments: Int,
    val averageBitrateKbps: Int,
    val averageFps: Float,
    val isPartialRecovery: Boolean = false,
    val timeline: List<TelemetryPoint> = emptyList(),
)

data class SavedOverlayPreset(
    val id: String,
    val name: String,
    val config: OverlayConfig,
    val updatedAtEpochMs: Long,
)
