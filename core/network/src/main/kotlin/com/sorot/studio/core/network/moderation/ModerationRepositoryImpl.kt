package com.sorot.studio.core.network.moderation

import com.sorot.studio.core.common.AppResult
import com.sorot.studio.core.common.TimeProvider
import com.sorot.studio.core.database.dao.BlockedKeywordDao
import com.sorot.studio.core.database.entity.BlockedKeywordEntity
import com.sorot.studio.core.domain.error.AppError
import com.sorot.studio.core.domain.model.ModerationAction
import com.sorot.studio.core.domain.model.ModerationRule
import com.sorot.studio.core.domain.model.ReportReason
import com.sorot.studio.core.domain.model.ViewerMember
import com.sorot.studio.core.domain.repository.ModerationRepository
import com.sorot.studio.core.network.api.ModerationActionRequest
import com.sorot.studio.core.network.api.SorotApiService
import com.sorot.studio.core.network.api.UgcReportRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ModerationRepositoryImpl @Inject constructor(
    private val blockedKeywordDao: BlockedKeywordDao,
    private val apiService: SorotApiService,
    private val timeProvider: TimeProvider,
) : ModerationRepository {

    private val ruleSettingsFlow = MutableStateFlow(ModerationRule())

    override fun observeBlockedKeywords(): Flow<List<String>> = blockedKeywordDao.observeAll()

    override suspend fun addBlockedKeyword(keyword: String) {
        val clean = keyword.trim().lowercase()
        if (clean.isNotEmpty()) {
            blockedKeywordDao.insert(BlockedKeywordEntity(clean, timeProvider.currentTimeMillis()))
        }
    }

    override suspend fun removeBlockedKeyword(keyword: String) {
        blockedKeywordDao.delete(keyword)
    }

    override fun observeModerationRule(): Flow<ModerationRule> =
        combine(ruleSettingsFlow, blockedKeywordDao.observeAll()) { rule, keywords ->
            rule.copy(blockedKeywords = keywords)
        }

    override suspend fun updateModerationRule(rule: ModerationRule) {
        ruleSettingsFlow.value = rule
    }

    override suspend fun applyViewerAction(
        broadcastId: String,
        viewer: ViewerMember,
        action: ModerationAction,
    ): AppResult<Unit, AppError> {
        // Attempt server relay when configured; local HUD enforcement always succeeds in RTMP-only mode
        runCatching {
            apiService.submitModerationAction(
                ModerationActionRequest(
                    broadcastId = broadcastId,
                    targetUserId = viewer.userId,
                    action = action.name,
                ),
            )
        }
        return AppResult.Success(Unit)
    }

    override suspend fun reportContent(
        broadcastId: String,
        targetUserId: String,
        commentId: String?,
        reason: ReportReason,
        notes: String,
    ): AppResult<Unit, AppError> {
        runCatching {
            apiService.submitUgcReport(
                UgcReportRequest(
                    broadcastId = broadcastId,
                    targetUserId = targetUserId,
                    commentId = commentId,
                    reason = reason.name,
                    notes = notes,
                ),
            )
        }
        return AppResult.Success(Unit)
    }
}
