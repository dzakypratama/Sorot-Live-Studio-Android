package com.sorot.studio.core.domain.repository

import com.sorot.studio.core.common.AppResult
import com.sorot.studio.core.domain.error.AppError
import com.sorot.studio.core.domain.model.AuthSession
import com.sorot.studio.core.domain.model.BroadcastSummary
import com.sorot.studio.core.domain.model.InteractionEvent
import com.sorot.studio.core.domain.model.InteractionMode
import com.sorot.studio.core.domain.model.LiveComment
import com.sorot.studio.core.domain.model.ModerationAction
import com.sorot.studio.core.domain.model.ModerationRule
import com.sorot.studio.core.domain.model.PkceChallenge
import com.sorot.studio.core.domain.model.ReportReason
import com.sorot.studio.core.domain.model.SavedOverlayPreset
import com.sorot.studio.core.domain.model.StreamDestination
import com.sorot.studio.core.domain.model.StreamQualityProfile
import com.sorot.studio.core.domain.model.TelemetryPoint
import com.sorot.studio.core.domain.model.ViewerMember
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val sessionFlow: Flow<AuthSession?>
    suspend fun getCurrentSession(): AuthSession?
    suspend fun savePendingPkce(challenge: PkceChallenge)
    suspend fun consumePendingPkce(): PkceChallenge?
    suspend fun exchangeAuthorizationCode(
        code: String,
        codeVerifier: String,
        redirectUri: String,
    ): AppResult<AuthSession, AppError.AuthError>
    suspend fun refreshSession(): AppResult<AuthSession, AppError.AuthError>
    suspend fun signInDemoAccount(): AppResult<AuthSession, AppError.AuthError>
    suspend fun signOutAndRevoke(): AppResult<Unit, AppError.AuthError>
    suspend fun deleteAccount(): AppResult<Unit, AppError.AuthError>
}

interface CredentialRepository {
    suspend fun saveTikTokDestination(
        ownerOpenId: String,
        destination: StreamDestination.TikTokCustomRtmp,
    )
    suspend fun loadTikTokDestination(ownerOpenId: String): StreamDestination.TikTokCustomRtmp?
    suspend fun clearCredentialsForUser(ownerOpenId: String)
}

interface BroadcastHistoryRepository {
    fun observeHistory(ownerOpenId: String): Flow<List<BroadcastSummary>>
    suspend fun getSummaryById(id: String): BroadcastSummary?
    suspend fun saveSummary(summary: BroadcastSummary)
    suspend fun saveTelemetrySnapshot(
        broadcastId: String,
        ownerOpenId: String,
        title: String,
        category: String,
        destinationLabel: String,
        startedAtEpochMs: Long,
        point: TelemetryPoint,
    )
    suspend fun findUnfinishedBroadcast(ownerOpenId: String): BroadcastSummary?
    suspend fun clearUnfinishedSnapshots(broadcastId: String)
    suspend fun deleteAllForUser(ownerOpenId: String)
}

interface ModerationRepository {
    fun observeBlockedKeywords(): Flow<List<String>>
    suspend fun addBlockedKeyword(keyword: String)
    suspend fun removeBlockedKeyword(keyword: String)
    fun observeModerationRule(): Flow<ModerationRule>
    suspend fun updateModerationRule(rule: ModerationRule)
    suspend fun applyViewerAction(
        broadcastId: String,
        viewer: ViewerMember,
        action: ModerationAction,
    ): AppResult<Unit, AppError>
    suspend fun reportContent(
        broadcastId: String,
        targetUserId: String,
        commentId: String?,
        reason: ReportReason,
        notes: String,
    ): AppResult<Unit, AppError>
}

interface OverlayPresetRepository {
    fun observePresets(): Flow<List<SavedOverlayPreset>>
    suspend fun savePreset(preset: SavedOverlayPreset)
    suspend fun deletePreset(id: String)
}

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val guidelinesAccepted: Boolean = false,
    val ageConfirmed18Plus: Boolean = false,
    val preferredQualityId: String = StreamQualityProfile.TikTokPortrait720p.id,
    val defaultInteractionMode: InteractionMode = InteractionMode.RTMP_ONLY,
    val reducedMotionPreferred: Boolean = false,
)

interface PreferencesRepository {
    val preferencesFlow: Flow<UserPreferences>
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setGuidelinesAccepted(accepted: Boolean, ageConfirmed: Boolean)
    suspend fun setPreferredQualityId(qualityId: String)
    suspend fun setDefaultInteractionMode(mode: InteractionMode)
    suspend fun setReducedMotionPreferred(reduced: Boolean)
}

enum class InteractionConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
}

interface InteractionSource {
    val mode: InteractionMode
    val connectionState: Flow<InteractionConnectionState>
    val commentsFlow: Flow<List<LiveComment>>
    val eventsFlow: Flow<InteractionEvent>
    val viewersFlow: Flow<List<ViewerMember>>

    suspend fun connect(broadcastId: String, bridgeWssUrl: String?)
    suspend fun disconnect()
    suspend fun sendHostComment(body: String)
    suspend fun pinComment(commentId: String?)
    suspend fun applyLocalModeration(viewerId: String, action: ModerationAction)
}
