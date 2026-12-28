package com.sorot.studio.feature.prelive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sorot.studio.core.common.AppResult
import com.sorot.studio.core.domain.model.BroadcastConfig
import com.sorot.studio.core.domain.model.BroadcastPrivacy
import com.sorot.studio.core.domain.model.BroadcastSummary
import com.sorot.studio.core.domain.model.InteractionMode
import com.sorot.studio.core.domain.model.PerformanceMetrics
import com.sorot.studio.core.domain.model.StreamDestination
import com.sorot.studio.core.domain.model.StreamQualityProfile
import com.sorot.studio.core.domain.repository.AuthRepository
import com.sorot.studio.core.domain.repository.BroadcastHistoryRepository
import com.sorot.studio.core.domain.repository.CredentialRepository
import com.sorot.studio.core.domain.repository.ModerationRepository
import com.sorot.studio.core.domain.repository.PreferencesRepository
import com.sorot.studio.core.domain.state.ActiveBroadcastConfigHolder
import com.sorot.studio.core.domain.state.StudioWorkspaceController
import com.sorot.studio.core.domain.usecase.CalculateHourlyDataUsageUseCase
import com.sorot.studio.core.domain.usecase.StartBroadcastUseCase
import com.sorot.studio.core.domain.usecase.ValidateTikTokRtmpCredentialsUseCase
import com.sorot.studio.core.media.LiveStreamEngine
import com.sorot.studio.core.media.ProcessStatsSampler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Named

data class PreLiveUiState(
    val title: String = "",
    val category: String = "Just Chatting",
    val creatorName: String? = null,
    val creatorAvatarUrl: String? = null,
    val thumbnailUri: String? = null,
    val privacy: BroadcastPrivacy = BroadcastPrivacy.PUBLIC,
    val ageRestricted18Plus: Boolean = false,
    val serverUrlInput: String = "",
    val streamKeyInput: String = "",
    val bridgeWssUrlInput: String = "",
    val useLocalSimulator: Boolean = false,
    val savedTikTokDestination: StreamDestination.TikTokCustomRtmp? = null,
    val interactionMode: InteractionMode = InteractionMode.RTMP_ONLY,
    val selectedProfile: StreamQualityProfile = StreamQualityProfile.TikTokPortrait720p,
    val estimatedMbPerHour: Double = 1286.0,
    val vuLevelNormalized: Float = 0f,
    val isFrontCamera: Boolean = true,
    val isFlashEnabled: Boolean = false,
    val isMicMuted: Boolean = false,
    val showDestinationSheet: Boolean = false,
    val isTestingConnection: Boolean = false,
    val connectionTestFeedback: String? = null,
    val destinationValidationError: String? = null,
    val validationError: String? = null,
    val countdownSeconds: Int? = null,
    val unfinishedBroadcast: BroadcastSummary? = null,
    val isDebugBuild: Boolean = false,
)

@HiltViewModel
class PreLiveViewModel @Inject constructor(
    val streamEngine: LiveStreamEngine,
    val workspaceController: StudioWorkspaceController,
    private val authRepository: AuthRepository,
    private val credentialRepository: CredentialRepository,
    private val historyRepository: BroadcastHistoryRepository,
    private val moderationRepository: ModerationRepository,
    private val preferencesRepository: PreferencesRepository,
    private val validateTikTokRtmpCredentialsUseCase: ValidateTikTokRtmpCredentialsUseCase,
    private val startBroadcastUseCase: StartBroadcastUseCase,
    private val calculateHourlyDataUsageUseCase: CalculateHourlyDataUsageUseCase,
    private val activeBroadcastConfigHolder: ActiveBroadcastConfigHolder,
    private val processStatsSampler: ProcessStatsSampler,
    @Named("is_debug_build") private val isDebugBuild: Boolean,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        PreLiveUiState(
            isDebugBuild = isDebugBuild,
            estimatedMbPerHour = calculateHourlyDataUsageUseCase(StreamQualityProfile.TikTokPortrait720p),
        ),
    )
    val uiState: StateFlow<PreLiveUiState> = _uiState.asStateFlow()

    private var countdownJob: Job? = null
    private var statsJob: Job? = null

    init {
        loadSavedDestinationAndRecovery()
        observeEngineState()
    }

    private fun loadSavedDestinationAndRecovery() {
        viewModelScope.launch {
            val session = authRepository.getCurrentSession()
            val openId = session?.user?.openId
            _uiState.update {
                it.copy(
                    creatorName = session?.user?.displayName,
                    creatorAvatarUrl = session?.user?.avatarUrl,
                )
            }
            if (openId != null) {
                val saved = credentialRepository.loadTikTokDestination(openId)
                val unfinished = historyRepository.findUnfinishedBroadcast(openId)
                _uiState.update {
                    it.copy(
                        savedTikTokDestination = saved,
                        serverUrlInput = saved?.serverUrl.orEmpty(),
                        streamKeyInput = saved?.streamKey.orEmpty(),
                        bridgeWssUrlInput = saved?.bridgeWssUrl.orEmpty(),
                        unfinishedBroadcast = unfinished,
                    )
                }
            }
            preferencesRepository.preferencesFlow.collectLatest { prefs ->
                val profile = StreamQualityProfile.AllPresets.firstOrNull { it.id == prefs.preferredQualityId }
                    ?: StreamQualityProfile.TikTokPortrait720p
                _uiState.update {
                    it.copy(
                        selectedProfile = profile,
                        interactionMode = prefs.defaultInteractionMode,
                        estimatedMbPerHour = calculateHourlyDataUsageUseCase(profile),
                    )
                }
            }
        }
    }

    private fun observeEngineState() {
        viewModelScope.launch {
            streamEngine.telemetryFlow.collectLatest { telemetry ->
                val normalized = ((telemetry.audioLevelDb + 60f) / 60f).coerceIn(0f, 1f)
                workspaceController.syncMicMeter(normalized, _uiState.value.isMicMuted)
                _uiState.update { it.copy(vuLevelNormalized = normalized) }
            }
        }
        viewModelScope.launch {
            streamEngine.isFrontCamera.collectLatest { front ->
                _uiState.update { it.copy(isFrontCamera = front) }
            }
        }
        viewModelScope.launch {
            streamEngine.isFlashEnabled.collectLatest { flash ->
                _uiState.update { it.copy(isFlashEnabled = flash) }
            }
        }
        viewModelScope.launch {
            streamEngine.isMicMuted.collectLatest { muted ->
                _uiState.update { it.copy(isMicMuted = muted) }
            }
        }
    }

    /** Starts real CPU/memory sampling. Called from the UI so it only runs while the screen is visible. */
    fun startPerformanceMonitoring() {
        if (statsJob?.isActive == true) return
        statsJob = viewModelScope.launch {
            processStatsSampler.statsFlow().collect { stats ->
                val telemetry = streamEngine.telemetryFlow.value
                workspaceController.updatePerformance(
                    PerformanceMetrics(
                        cpuUsagePercent = stats.cpuPercent,
                        memoryUsedMb = stats.memoryMb,
                        fps = _uiState.value.selectedProfile.fps.toFloat(),
                        droppedFrames = telemetry.droppedFrames,
                        bitrateKbps = telemetry.actualBitrateKbps,
                        rttMs = telemetry.rttMs,
                    ),
                )
            }
        }
    }

    fun stopPerformanceMonitoring() {
        statsJob?.cancel()
        statsJob = null
    }

    fun onTitleChanged(title: String) {
        val clipped = title.take(80)
        workspaceController.updateLiveInfo(clipped, workspaceController.state.value.liveDescription)
        _uiState.update { it.copy(title = clipped, validationError = null) }
    }

    fun onDescriptionChanged(description: String) {
        workspaceController.updateLiveInfo(_uiState.value.title, description)
    }
    fun onCategoryChanged(category: String) = _uiState.update { it.copy(category = category) }
    fun onThumbnailSelected(uri: String?) = _uiState.update { it.copy(thumbnailUri = uri) }
    fun onPrivacyChanged(privacy: BroadcastPrivacy) = _uiState.update { it.copy(privacy = privacy) }
    fun onAgeRestrictedChanged(enabled: Boolean) = _uiState.update { it.copy(ageRestricted18Plus = enabled) }

    fun onProfileSelected(profile: StreamQualityProfile) {
        viewModelScope.launch { preferencesRepository.setPreferredQualityId(profile.id) }
        _uiState.update {
            it.copy(
                selectedProfile = profile,
                estimatedMbPerHour = calculateHourlyDataUsageUseCase(profile),
            )
        }
    }

    fun onInteractionModeChanged(mode: InteractionMode) {
        viewModelScope.launch { preferencesRepository.setDefaultInteractionMode(mode) }
        _uiState.update { it.copy(interactionMode = mode) }
    }

    fun openDestinationSheet(open: Boolean) {
        _uiState.update {
            it.copy(
                showDestinationSheet = open,
                destinationValidationError = null,
                connectionTestFeedback = null,
            )
        }
    }

    fun onServerUrlChanged(value: String) = _uiState.update {
        it.copy(serverUrlInput = value, destinationValidationError = null)
    }

    fun onStreamKeyChanged(value: String) = _uiState.update {
        it.copy(streamKeyInput = value, destinationValidationError = null)
    }

    fun onBridgeWssChanged(value: String) = _uiState.update {
        it.copy(bridgeWssUrlInput = value, destinationValidationError = null)
    }

    fun onUseSimulatorToggled(useSim: Boolean) {
        _uiState.update {
            it.copy(
                useLocalSimulator = useSim,
                interactionMode = if (useSim) InteractionMode.LOCAL_SIMULATOR else it.interactionMode,
                validationError = null,
            )
        }
    }

    fun saveTikTokDestination() {
        val s = _uiState.value
        val result = validateTikTokRtmpCredentialsUseCase(
            rawServerUrl = s.serverUrlInput,
            rawStreamKey = s.streamKeyInput,
            rawBridgeWssUrl = s.bridgeWssUrlInput,
        )
        when (result) {
            is AppResult.Failure -> _uiState.update {
                it.copy(destinationValidationError = result.error.userMessage)
            }
            is AppResult.Success -> {
                val dest = result.data
                viewModelScope.launch {
                    val openId = authRepository.getCurrentSession()?.user?.openId ?: "default"
                    credentialRepository.saveTikTokDestination(openId, dest)
                    val mode = if (!dest.bridgeWssUrl.isNullOrBlank()) {
                        InteractionMode.RELAY_BRIDGE_WSS
                    } else {
                        InteractionMode.RTMP_ONLY
                    }
                    _uiState.update {
                        it.copy(
                            savedTikTokDestination = dest,
                            serverUrlInput = dest.serverUrl,
                            streamKeyInput = dest.streamKey,
                            bridgeWssUrlInput = dest.bridgeWssUrl.orEmpty(),
                            useLocalSimulator = false,
                            interactionMode = mode,
                            showDestinationSheet = false,
                            destinationValidationError = null,
                            validationError = null,
                        )
                    }
                }
            }
        }
    }

    fun testTikTokRtmpConnection() {
        val s = _uiState.value
        val validated = validateTikTokRtmpCredentialsUseCase(
            rawServerUrl = s.serverUrlInput,
            rawStreamKey = s.streamKeyInput,
            rawBridgeWssUrl = s.bridgeWssUrlInput,
        )
        if (validated is AppResult.Failure) {
            _uiState.update { it.copy(destinationValidationError = validated.error.userMessage) }
            return
        }
        val dest = (validated as AppResult.Success).data
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true, connectionTestFeedback = null) }
            val preflight = streamEngine.testConnection(dest.buildFullIngestUrl())
            when (preflight) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isTestingConnection = false, connectionTestFeedback = preflight.data.message)
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isTestingConnection = false, destinationValidationError = preflight.error.userMessage)
                }
            }
        }
    }

    fun switchCamera() = streamEngine.switchCamera()
    fun toggleFlash() = streamEngine.setFlashEnabled(!_uiState.value.isFlashEnabled)
    fun toggleMic() = streamEngine.setMicMuted(!_uiState.value.isMicMuted)

    fun dismissUnfinishedRecovery() {
        val unfinished = _uiState.value.unfinishedBroadcast ?: return
        viewModelScope.launch {
            historyRepository.clearUnfinishedSnapshots(unfinished.id)
            _uiState.update { it.copy(unfinishedBroadcast = null) }
        }
    }

    fun startGoLiveCountdown(onReadyToBroadcast: () -> Unit) {
        viewModelScope.launch {
            val s = _uiState.value
            val destination: StreamDestination = when {
                s.useLocalSimulator && s.isDebugBuild -> StreamDestination.LocalSimulator
                s.savedTikTokDestination != null -> s.savedTikTokDestination
                else -> {
                    _uiState.update {
                        it.copy(
                            validationError = "Tautkan Server URL & Stream Key TikTok LIVE terlebih dahulu.",
                            showDestinationSheet = true,
                        )
                    }
                    return@launch
                }
            }

            val config = BroadcastConfig(
                title = s.title,
                category = s.category,
                thumbnailUri = s.thumbnailUri,
                privacy = s.privacy,
                ageRestricted18Plus = s.ageRestricted18Plus,
                destination = destination,
                interactionMode = if (destination is StreamDestination.LocalSimulator) {
                    InteractionMode.LOCAL_SIMULATOR
                } else {
                    s.interactionMode
                },
                streamProfile = s.selectedProfile,
            )

            val blockedWords = moderationRepository.observeBlockedKeywords().first()
            when (val validation = startBroadcastUseCase(config, blockedWords)) {
                is AppResult.Failure -> {
                    _uiState.update { it.copy(validationError = validation.error.userMessage) }
                    return@launch
                }
                is AppResult.Success -> {
                    activeBroadcastConfigHolder.update(validation.data)
                    countdownJob?.cancel()
                    countdownJob = viewModelScope.launch {
                        for (sec in 3 downTo 1) {
                            _uiState.update { it.copy(countdownSeconds = sec) }
                            delay(1_000L)
                        }
                        _uiState.update { it.copy(countdownSeconds = null) }
                        onReadyToBroadcast()
                    }
                }
            }
        }
    }

    fun cancelCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        _uiState.update { it.copy(countdownSeconds = null) }
    }
}
