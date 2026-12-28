package com.sorot.studio.feature.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sorot.studio.core.domain.model.BroadcastSummary
import com.sorot.studio.core.domain.repository.AuthRepository
import com.sorot.studio.core.domain.repository.BroadcastHistoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AnalyticsUiState(
    val history: List<BroadcastSummary> = emptyList(),
    val selectedSummary: BroadcastSummary? = null,
    val isLoading: Boolean = false,
)

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val historyRepository: BroadcastHistoryRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnalyticsUiState(isLoading = true))
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.sessionFlow.collectLatest { session ->
                val openId = session?.user?.openId ?: "default"
                historyRepository.observeHistory(openId).collectLatest { list ->
                    _uiState.update { it.copy(history = list, isLoading = false) }
                }
            }
        }
    }

    fun loadSummary(summaryId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val saved = historyRepository.getSummaryById(summaryId)
            val resolved = saved ?: run {
                val openId = authRepository.getCurrentSession()?.user?.openId ?: "default"
                historyRepository.findUnfinishedBroadcast(openId)?.also { partial ->
                    historyRepository.saveSummary(partial)
                    historyRepository.clearUnfinishedSnapshots(partial.id)
                }
            }
            _uiState.update { it.copy(selectedSummary = resolved, isLoading = false) }
        }
    }
}
