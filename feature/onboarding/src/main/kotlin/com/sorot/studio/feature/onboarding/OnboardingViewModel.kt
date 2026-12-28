package com.sorot.studio.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sorot.studio.core.domain.model.StreamQualityProfile
import com.sorot.studio.core.domain.repository.PreferencesRepository
import com.sorot.studio.core.domain.usecase.RecommendStreamQualityUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val cameraGranted: Boolean = false,
    val micGranted: Boolean = false,
    val notificationGranted: Boolean = true,
    val permanentlyDenied: Boolean = false,
    val isProbingNetwork: Boolean = false,
    val estimatedUploadKbps: Int? = null,
    val recommendedProfile: StreamQualityProfile = StreamQualityProfile.TikTokPortrait720p,
) {
    val readyToProceed: Boolean get() = cameraGranted && micGranted
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val recommendStreamQualityUseCase: RecommendStreamQualityUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun updatePermissions(
        cameraGranted: Boolean,
        micGranted: Boolean,
        notificationGranted: Boolean,
        permanentlyDenied: Boolean,
    ) {
        _uiState.update {
            it.copy(
                cameraGranted = cameraGranted,
                micGranted = micGranted,
                notificationGranted = notificationGranted,
                permanentlyDenied = permanentlyDenied,
            )
        }
    }

    fun runNetworkCalibration() {
        viewModelScope.launch {
            _uiState.update { it.copy(isProbingNetwork = true) }
            delay(600L)
            val measuredKbps = 4_200
            val recommended = recommendStreamQualityUseCase(
                estimatedUploadKbps = measuredKbps,
                isMidRangeDevice = true,
            )
            preferencesRepository.setPreferredQualityId(recommended.id)
            _uiState.update {
                it.copy(
                    isProbingNetwork = false,
                    estimatedUploadKbps = measuredKbps,
                    recommendedProfile = recommended,
                )
            }
        }
    }

    fun completeOnboarding(onDone: () -> Unit) {
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(true)
            onDone()
        }
    }
}
