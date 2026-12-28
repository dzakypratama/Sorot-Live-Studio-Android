package com.sorot.studio.feature.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sorot.studio.core.common.AppResult
import com.sorot.studio.core.domain.model.ModerationAction
import com.sorot.studio.core.domain.model.ModerationRule
import com.sorot.studio.core.domain.model.ReportReason
import com.sorot.studio.core.domain.model.ViewerMember
import com.sorot.studio.core.domain.repository.ModerationRepository
import com.sorot.studio.core.domain.usecase.ModerateViewerUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ModerationUiState(
    val viewers: List<ViewerMember> = emptyList(),
    val rule: ModerationRule = ModerationRule(),
    val newKeywordInput: String = "",
    val feedbackMessage: String? = null,
)

@HiltViewModel
class ModerationViewModel @Inject constructor(
    private val moderationRepository: ModerationRepository,
    private val moderateViewerUseCase: ModerateViewerUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ModerationUiState())
    val uiState: StateFlow<ModerationUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            moderationRepository.observeModerationRule().collectLatest { rule ->
                _uiState.update { it.copy(rule = rule) }
            }
        }
    }

    fun syncViewers(viewers: List<ViewerMember>) {
        _uiState.update { it.copy(viewers = viewers) }
    }

    fun onKeywordInputChanged(value: String) {
        _uiState.update { it.copy(newKeywordInput = value) }
    }

    fun addBlockedKeyword() {
        val word = _uiState.value.newKeywordInput.trim()
        if (word.isEmpty()) return
        viewModelScope.launch {
            moderationRepository.addBlockedKeyword(word)
            _uiState.update { it.copy(newKeywordInput = "", feedbackMessage = "Kata \"$word\" diblokir.") }
        }
    }

    fun removeBlockedKeyword(keyword: String) {
        viewModelScope.launch {
            moderationRepository.removeBlockedKeyword(keyword)
        }
    }

    fun updateSlowMode(seconds: Int) {
        val updated = _uiState.value.rule.copy(slowModeSeconds = seconds)
        viewModelScope.launch { moderationRepository.updateModerationRule(updated) }
    }

    fun toggleFollowersOnlyChat(enabled: Boolean) {
        val updated = _uiState.value.rule.copy(followersOnlyChat = enabled)
        viewModelScope.launch { moderationRepository.updateModerationRule(updated) }
    }

    fun applyViewerAction(
        broadcastId: String,
        viewer: ViewerMember,
        action: ModerationAction,
        onAppliedLocally: (String, ModerationAction) -> Unit = { _, _ -> },
    ) {
        val previousViewers = _uiState.value.viewers
        val optimistic = previousViewers.map { item ->
            if (item.userId != viewer.userId) item else when (action) {
                ModerationAction.MUTE -> item.copy(isMuted = true)
                ModerationAction.UNMUTE -> item.copy(isMuted = false)
                ModerationAction.BLOCK -> item.copy(isBlocked = true)
                ModerationAction.UNBLOCK -> item.copy(isBlocked = false)
                ModerationAction.PROMOTE_MODERATOR -> item.copy(isModerator = true)
                ModerationAction.DEMOTE_MODERATOR -> item.copy(isModerator = false)
            }
        }
        _uiState.update { it.copy(viewers = optimistic, feedbackMessage = null) }

        viewModelScope.launch {
            when (val res = moderateViewerUseCase(broadcastId, viewer, action)) {
                is AppResult.Success -> {
                    onAppliedLocally(viewer.userId, action)
                    _uiState.update { it.copy(feedbackMessage = "Aksi moderasi diterapkan.") }
                }
                is AppResult.Failure -> {
                    // Rollback optimistic update on failure
                    _uiState.update {
                        it.copy(
                            viewers = previousViewers,
                            feedbackMessage = res.error.userMessage,
                        )
                    }
                }
            }
        }
    }

    fun submitReport(
        broadcastId: String,
        targetUserId: String,
        commentId: String?,
        reason: ReportReason,
        notes: String,
    ) {
        viewModelScope.launch {
            moderationRepository.reportContent(broadcastId, targetUserId, commentId, reason, notes)
            _uiState.update { it.copy(feedbackMessage = "Laporan UGC diterima untuk ditinjau.") }
        }
    }
}
