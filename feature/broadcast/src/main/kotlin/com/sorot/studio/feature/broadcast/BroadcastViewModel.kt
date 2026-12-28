package com.sorot.studio.feature.broadcast

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sorot.studio.core.common.AppResult
import com.sorot.studio.core.common.TimeProvider
import com.sorot.studio.core.designsystem.components.StreamHealthLevel
import com.sorot.studio.core.domain.error.AppError
import com.sorot.studio.core.domain.model.ActivityType
import com.sorot.studio.core.domain.model.BroadcastConfig
import com.sorot.studio.core.domain.model.InteractionEvent
import com.sorot.studio.core.domain.model.LiveComment
import com.sorot.studio.core.domain.model.ModerationAction
import com.sorot.studio.core.domain.model.OverlayConfig
import com.sorot.studio.core.domain.model.PerformanceMetrics
import com.sorot.studio.core.domain.model.StreamDestination
import com.sorot.studio.core.domain.model.StreamQualityProfile
import com.sorot.studio.core.domain.model.StreamTelemetry
import com.sorot.studio.core.domain.model.TelemetryPoint
import com.sorot.studio.core.domain.model.ThermalLevel
import com.sorot.studio.core.domain.model.ViewerMember
import com.sorot.studio.core.domain.repository.AuthRepository
import com.sorot.studio.core.domain.repository.BroadcastHistoryRepository
import com.sorot.studio.core.domain.repository.InteractionConnectionState
import com.sorot.studio.core.domain.repository.InteractionSource
import com.sorot.studio.core.domain.state.ActiveBroadcastConfigHolder
import com.sorot.studio.core.domain.state.BroadcastEvent
import com.sorot.studio.core.domain.state.BroadcastState
import com.sorot.studio.core.domain.state.BroadcastStateMachine
import com.sorot.studio.core.domain.state.StudioWorkspaceController
import com.sorot.studio.core.domain.usecase.CalculateHourlyDataUsageUseCase
import com.sorot.studio.core.domain.usecase.EndBroadcastUseCase
import com.sorot.studio.core.media.EngineState
import com.sorot.studio.core.media.LiveStreamEngine
import com.sorot.studio.core.media.ProcessStatsSampler
import com.sorot.studio.core.media.ThermalPolicyEvaluator
import com.sorot.studio.core.media.service.BroadcastForegroundService
import com.sorot.studio.core.media.service.BroadcastServiceBus
import com.sorot.studio.core.network.interaction.InteractionSourceFactory
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class BroadcastUiState(
    val broadcastId: String = UUID.randomUUID().toString(),
    val config: BroadcastConfig = BroadcastConfig(
        title = "",
        category = "Just Chatting",
        destination = StreamDestination.LocalSimulator,
    ),
    val creatorName: String? = null,
    val creatorAvatarUrl: String? = null,
    val broadcastState: BroadcastState = BroadcastState.Idle,
    val telemetry: StreamTelemetry = StreamTelemetry(),
    val elapsedSeconds: Long = 0L,
    val activeViewers: Int = 0,
    val peakViewers: Int = 0,
    val newFollowers: Int = 0,
    val totalGiftCoins: Int = 0,
    val comments: List<LiveComment> = emptyList(),
    val viewers: List<ViewerMember> = emptyList(),
    val latestBannerEvent: InteractionEvent? = null,
    val interactionConnectionState: InteractionConnectionState = InteractionConnectionState.DISCONNECTED,
    val isFrontCamera: Boolean = true,
    val isFlashEnabled: Boolean = false,
    val isMicMuted: Boolean = false,
    val zoomRatio: Float = 1.0f,
    val hostCommentDraft: String = "",
    val overlayConfig: OverlayConfig = OverlayConfig(),
    val activeProfile: StreamQualityProfile = StreamQualityProfile.TikTokPortrait720p,
    val estimatedMbPerHour: Double = 1286.0,
    val showEndConfirmDialog: Boolean = false,
    val showQualitySheet: Boolean = false,
    val showOverlaySheet: Boolean = false,
    val showModerationSheet: Boolean = false,
    val showStudioConsoleSheet: Boolean = false,
    val bannerWarning: String? = null,
    val forceStoppedReason: String? = null,
    val endedSummaryId: String? = null,
) {
    val healthLevel: StreamHealthLevel
        get() = when {
            broadcastState is BroadcastState.Reconnecting || broadcastState is BroadcastState.FatalError -> StreamHealthLevel.CRITICAL
            telemetry.thermalLevel == ThermalLevel.SEVERE || telemetry.dropRatio >= 0.05f -> StreamHealthLevel.WARNING
            else -> StreamHealthLevel.HEALTHY
        }

    val shouldReduceMotion: Boolean
        get() = ThermalPolicyEvaluator.evaluate(telemetry.thermalLevel).shouldReduceMotion

    /** One line shown under the top bar when something needs the creator's attention. */
    val statusMessage: String?
        get() = when (val state = broadcastState) {
            is BroadcastState.Reconnecting -> "Connection lost. Reconnecting (${state.attempt}/${state.maxAttempts})..."
            is BroadcastState.FatalError -> state.error.userMessage
            else -> bannerWarning
        }
}

@HiltViewModel
class BroadcastViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    val streamEngine: LiveStreamEngine,
    val workspaceController: StudioWorkspaceController,
    private val configHolder: ActiveBroadcastConfigHolder,
    private val interactionSourceFactory: InteractionSourceFactory,
    private val authRepository: AuthRepository,
    private val historyRepository: BroadcastHistoryRepository,
    private val endBroadcastUseCase: EndBroadcastUseCase,
    private val calculateHourlyDataUsageUseCase: CalculateHourlyDataUsageUseCase,
    private val processStatsSampler: ProcessStatsSampler,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val stateMachine = BroadcastStateMachine(BroadcastState.Previewing)
    private val _uiState = MutableStateFlow(BroadcastUiState())
    val uiState: StateFlow<BroadcastUiState> = _uiState.asStateFlow()

    private var interactionSource: InteractionSource? = null
    private var timerJob: Job? = null
    private var reconnectJob: Job? = null
    private var startedAtEpochMs: Long = 0L
    private var uniqueViewerSet = mutableSetOf<String>()
    private var totalCommentsCount: Int = 0
    private val timeline = mutableListOf<TelemetryPoint>()
    private var started = false
    private var statsJob: Job? = null

    init {
        observeStateMachine()
        observeEngine()
        observeServiceBus()
    }

    fun startSessionIfNeeded() {
        if (started) return
        started = true
        val config = configHolder.config.value
        val broadcastId = UUID.randomUUID().toString()
        startedAtEpochMs = timeProvider.currentTimeMillis()
        _uiState.update {
            it.copy(
                broadcastId = broadcastId,
                config = config,
                overlayConfig = config.overlayConfig,
                activeProfile = config.streamProfile,
                estimatedMbPerHour = calculateHourlyDataUsageUseCase(config.streamProfile),
            )
        }

        viewModelScope.launch {
            val session = authRepository.getCurrentSession()
            _uiState.update {
                it.copy(creatorName = session?.user?.displayName, creatorAvatarUrl = session?.user?.avatarUrl)
            }
        }

        stateMachine.dispatch(BroadcastEvent.ConnectStream)
        BroadcastForegroundService.startOrUpdate(appContext, config.destination.label, 0L)
        startInteractionSource(broadcastId, config)

        when (val dest = config.destination) {
            is StreamDestination.LocalSimulator -> {
                stateMachine.dispatch(BroadcastEvent.StreamConnected(startedAtEpochMs))
                startTimersAndSnapshots()
            }
            is StreamDestination.TikTokCustomRtmp -> {
                val res = streamEngine.startStream(dest.buildFullIngestUrl(), config.streamProfile)
                if (res is AppResult.Failure) {
                    stateMachine.dispatch(BroadcastEvent.Fail(res.error))
                }
            }
            is StreamDestination.GenericRtmp -> {
                val res = streamEngine.startStream(dest.buildFullIngestUrl(), config.streamProfile)
                if (res is AppResult.Failure) {
                    stateMachine.dispatch(BroadcastEvent.Fail(res.error))
                }
            }
        }
    }

    private fun observeStateMachine() {
        viewModelScope.launch {
            stateMachine.state.collectLatest { st ->
                _uiState.update { it.copy(broadcastState = st) }
            }
        }
    }

    private fun observeEngine() {
        viewModelScope.launch {
            streamEngine.engineState.collectLatest { engineState ->
                when (engineState) {
                    EngineState.STREAMING -> {
                        if (stateMachine.state.value is BroadcastState.Connecting ||
                            stateMachine.state.value is BroadcastState.Reconnecting
                        ) {
                            reconnectJob?.cancel()
                            stateMachine.dispatch(BroadcastEvent.StreamConnected(startedAtEpochMs))
                            startTimersAndSnapshots()
                        }
                    }
                    EngineState.PAUSED_PREEMPTED -> {
                        _uiState.update { it.copy(bannerWarning = "Camera and audio paused") }
                    }
                    else -> Unit
                }
            }
        }

        viewModelScope.launch {
            streamEngine.telemetryFlow.collectLatest { telemetry ->
                val thermalAction = ThermalPolicyEvaluator.evaluate(telemetry.thermalLevel)
                var warning = _uiState.value.bannerWarning
                if (thermalAction.shouldStopStreamForSafety) {
                    stateMachine.dispatch(BroadcastEvent.Fail(AppError.MediaError.ThermalCritical))
                    finishBroadcastNow()
                } else if (thermalAction.shouldFallbackTo540p24fps) {
                    warning = "Device is warm. Stable mode is on."
                } else if (telemetry.onCellularNetwork) {
                    warning = "Streaming over mobile data"
                }
                val micNorm = ((telemetry.audioLevelDb + 60f) / 60f).coerceIn(0f, 1f)
                workspaceController.syncMicMeter(micNorm, _uiState.value.isMicMuted)
                _uiState.update { it.copy(telemetry = telemetry, bannerWarning = warning) }
            }
        }

        viewModelScope.launch {
            streamEngine.errorFlow.collectLatest { error ->
                when (error) {
                    AppError.NetworkError.RtmpAuthFailed -> {
                        // Do not spam reconnect on auth error
                        reconnectJob?.cancel()
                        stateMachine.dispatch(BroadcastEvent.Fail(error))
                    }
                    AppError.NetworkError.RtmpDropped,
                    is AppError.NetworkError.RtmpHandshakeFailed,
                    -> triggerReconnectLoop()
                    else -> _uiState.update { it.copy(bannerWarning = error.userMessage) }
                }
            }
        }

        viewModelScope.launch { streamEngine.isFrontCamera.collectLatest { v -> _uiState.update { it.copy(isFrontCamera = v) } } }
        viewModelScope.launch { streamEngine.isFlashEnabled.collectLatest { v -> _uiState.update { it.copy(isFlashEnabled = v) } } }
        viewModelScope.launch { streamEngine.isMicMuted.collectLatest { v -> _uiState.update { it.copy(isMicMuted = v) } } }
        viewModelScope.launch { streamEngine.zoomRatio.collectLatest { v -> _uiState.update { it.copy(zoomRatio = v) } } }
    }

    private fun observeServiceBus() {
        viewModelScope.launch {
            BroadcastServiceBus.endRequested.collectLatest {
                finishBroadcastNow()
            }
        }
        viewModelScope.launch {
            BroadcastServiceBus.audioFocusChanged.collectLatest { hasFocus ->
                if (!hasFocus) streamEngine.pauseForPreemption() else streamEngine.resumeFromPreemption()
            }
        }
    }

    private fun startInteractionSource(broadcastId: String, config: BroadcastConfig) {
        val source = interactionSourceFactory.create(config.interactionMode)
        interactionSource = source
        val bridgeUrl = when (val d = config.destination) {
            is StreamDestination.TikTokCustomRtmp -> d.bridgeWssUrl
            is StreamDestination.GenericRtmp -> d.bridgeWssUrl
            StreamDestination.LocalSimulator -> null
        }

        viewModelScope.launch { source.connect(broadcastId, bridgeUrl) }
        viewModelScope.launch {
            source.connectionState.collectLatest { conn ->
                _uiState.update { it.copy(interactionConnectionState = conn) }
            }
        }
        viewModelScope.launch {
            source.commentsFlow.collectLatest { comments ->
                totalCommentsCount = maxOf(totalCommentsCount, comments.size)
                _uiState.update { it.copy(comments = comments) }
            }
        }
        viewModelScope.launch {
            source.viewersFlow.collectLatest { viewers ->
                viewers.forEach { uniqueViewerSet.add(it.userId) }
                _uiState.update { it.copy(viewers = viewers) }
            }
        }
        viewModelScope.launch {
            source.eventsFlow.collectLatest { event ->
                when (event) {
                    is InteractionEvent.Gift -> {
                        workspaceController.recordGiftForLeaderboard(
                            senderName = event.senderName,
                            senderHandle = event.senderId.ifBlank { event.senderName.lowercase() },
                            coins = event.coinValue * event.quantity,
                            giftCount = event.quantity,
                        )
                        workspaceController.appendActivity(
                            type = ActivityType.GIFT,
                            actorName = event.senderName,
                            detail = "sent ${event.giftName} x${event.quantity}",
                        )
                        _uiState.update {
                            it.copy(
                                totalGiftCoins = it.totalGiftCoins + (event.coinValue * event.quantity),
                                latestBannerEvent = event,
                            )
                        }
                    }
                    is InteractionEvent.NewFollower -> {
                        workspaceController.appendActivity(
                            type = ActivityType.FOLLOW,
                            actorName = event.displayName,
                            detail = "followed you",
                        )
                        _uiState.update {
                            it.copy(newFollowers = it.newFollowers + 1, latestBannerEvent = event)
                        }
                    }
                    is InteractionEvent.ViewerJoined -> _uiState.update {
                        it.copy(latestBannerEvent = event)
                    }
                    is InteractionEvent.ViewerCountUpdated -> _uiState.update {
                        it.copy(
                            activeViewers = event.activeViewers,
                            peakViewers = maxOf(it.peakViewers, event.activeViewers),
                        )
                    }
                    is InteractionEvent.ForceStoppedByModeration -> {
                        stateMachine.dispatch(
                            BroadcastEvent.Fail(
                                AppError.PolicyError.RemoteForceStopped(event.reason, event.appealUrl),
                            ),
                        )
                        _uiState.update { it.copy(forceStoppedReason = event.reason) }
                        finishBroadcastNow()
                    }
                }
            }
        }
    }

    private fun startTimersAndSnapshots() {
        if (timerJob?.isActive == true) return
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                workspaceController.tickRecordingSecond()
                val elapsed = ((timeProvider.currentTimeMillis() - startedAtEpochMs) / 1000L).coerceAtLeast(1L)
                val st = _uiState.value
                _uiState.update { it.copy(elapsedSeconds = elapsed) }
                if (elapsed % 10L == 0L) {
                    BroadcastForegroundService.startOrUpdate(appContext, st.config.destination.label, elapsed)
                }
                if (elapsed % 15L == 0L || timeline.isEmpty()) {
                    val point = TelemetryPoint(
                        elapsedSeconds = elapsed,
                        viewerCount = st.activeViewers,
                        bitrateKbps = st.telemetry.actualBitrateKbps.takeIf { it > 0 } ?: st.activeProfile.targetBitrateKbps,
                        fps = st.telemetry.actualFps.takeIf { it > 0f } ?: st.activeProfile.fps.toFloat(),
                    )
                    timeline.add(point)
                    if (elapsed % 30L == 0L) {
                        val openId = authRepository.getCurrentSession()?.user?.openId ?: "default"
                        historyRepository.saveTelemetrySnapshot(
                            broadcastId = st.broadcastId,
                            ownerOpenId = openId,
                            title = st.config.title,
                            category = st.config.category,
                            destinationLabel = st.config.destination.label,
                            startedAtEpochMs = startedAtEpochMs,
                            point = point,
                        )
                    }
                }
            }
        }
    }

    private fun triggerReconnectLoop() {
        if (reconnectJob?.isActive == true) return
        val dest = _uiState.value.config.destination
        val fullUrl = when (dest) {
            is StreamDestination.TikTokCustomRtmp -> dest.buildFullIngestUrl()
            is StreamDestination.GenericRtmp -> dest.buildFullIngestUrl()
            StreamDestination.LocalSimulator -> return
        }
        stateMachine.dispatch(BroadcastEvent.ConnectionDropped(maxAttempts = 5))
        reconnectJob = viewModelScope.launch {
            val delays = longArrayOf(2_000L, 4_000L, 8_000L, 12_000L, 15_000L)
            for (attempt in 1..5) {
                if (attempt > 1) {
                    stateMachine.dispatch(BroadcastEvent.RetryReconnect(attempt, 5))
                }
                delay(delays[attempt - 1])
                streamEngine.startStream(fullUrl, _uiState.value.activeProfile)
                delay(2_000L)
                if (stateMachine.state.value is BroadcastState.Live) return@launch
            }
            stateMachine.dispatch(BroadcastEvent.RetryReconnect(6, 5))
        }
    }

    fun switchCamera() = streamEngine.switchCamera()
    fun toggleFlash() = streamEngine.setFlashEnabled(!_uiState.value.isFlashEnabled)
    fun toggleMic() = streamEngine.setMicMuted(!_uiState.value.isMicMuted)
    fun setZoom(ratio: Float) = streamEngine.setZoomRatio(ratio)

    fun onHostCommentDraftChanged(text: String) = _uiState.update { it.copy(hostCommentDraft = text.take(200)) }

    fun sendHostComment() {
        val text = _uiState.value.hostCommentDraft.trim()
        if (text.isEmpty()) return
        _uiState.update { it.copy(hostCommentDraft = "") }
        viewModelScope.launch { interactionSource?.sendHostComment(text) }
    }

    fun pinComment(commentId: String?) {
        viewModelScope.launch { interactionSource?.pinComment(commentId) }
    }

    fun applyLocalModeration(viewerId: String, action: ModerationAction) {
        viewModelScope.launch { interactionSource?.applyLocalModeration(viewerId, action) }
    }

    fun updateStreamBitrate(kbps: Int) = streamEngine.updateBitrate(kbps)

    fun updateOverlayConfig(config: OverlayConfig) {
        _uiState.update { it.copy(overlayConfig = config) }
        streamEngine.updateOverlay(config)
    }

    fun setShowEndConfirmDialog(show: Boolean) = _uiState.update { it.copy(showEndConfirmDialog = show) }
    fun setShowQualitySheet(show: Boolean) = _uiState.update { it.copy(showQualitySheet = show) }
    fun setShowOverlaySheet(show: Boolean) = _uiState.update { it.copy(showOverlaySheet = show) }
    fun setShowModerationSheet(show: Boolean) = _uiState.update { it.copy(showModerationSheet = show) }
    fun setShowStudioConsoleSheet(show: Boolean) = _uiState.update { it.copy(showStudioConsoleSheet = show) }

    /** Starts real CPU/memory sampling while the broadcast screen is visible. */
    fun startPerformanceMonitoring() {
        if (statsJob?.isActive == true) return
        statsJob = viewModelScope.launch {
            processStatsSampler.statsFlow().collect { stats ->
                val st = _uiState.value
                workspaceController.updatePerformance(
                    PerformanceMetrics(
                        cpuUsagePercent = stats.cpuPercent,
                        memoryUsedMb = stats.memoryMb,
                        fps = st.telemetry.actualFps.takeIf { it > 0f } ?: st.activeProfile.fps.toFloat(),
                        droppedFrames = st.telemetry.droppedFrames,
                        bitrateKbps = st.telemetry.actualBitrateKbps,
                        rttMs = st.telemetry.rttMs,
                    ),
                )
            }
        }
    }

    fun stopPerformanceMonitoring() {
        statsJob?.cancel()
        statsJob = null
    }

    fun finishBroadcastNow() {
        viewModelScope.launch {
            timerJob?.cancel()
            reconnectJob?.cancel()
            streamEngine.stopStream()
            interactionSource?.disconnect()
            BroadcastForegroundService.stop(appContext)

            val st = _uiState.value
            val openId = authRepository.getCurrentSession()?.user?.openId ?: "default"
            val summary = endBroadcastUseCase(
                broadcastId = st.broadcastId,
                ownerOpenId = openId,
                config = st.config,
                startedAtEpochMs = startedAtEpochMs.takeIf { it > 0L } ?: timeProvider.currentTimeMillis() - 1_000L,
                endedAtEpochMs = timeProvider.currentTimeMillis(),
                uniqueViewers = maxOf(uniqueViewerSet.size, st.peakViewers),
                peakViewers = st.peakViewers,
                newFollowers = st.newFollowers,
                totalGiftCoins = st.totalGiftCoins,
                totalComments = totalCommentsCount,
                timeline = timeline.toList(),
            )
            stateMachine.dispatch(BroadcastEvent.EndBroadcast(summary.id))
            _uiState.update { it.copy(showEndConfirmDialog = false, endedSummaryId = summary.id) }
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        reconnectJob?.cancel()
        streamEngine.stopStream()
        BroadcastForegroundService.stop(appContext)
        super.onCleared()
    }
}
