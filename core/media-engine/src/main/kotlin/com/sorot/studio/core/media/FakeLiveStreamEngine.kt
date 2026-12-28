package com.sorot.studio.core.media

import android.view.View
import com.sorot.studio.core.common.AppResult
import com.sorot.studio.core.domain.error.AppError
import com.sorot.studio.core.domain.model.OverlayConfig
import com.sorot.studio.core.domain.model.StreamQualityProfile
import com.sorot.studio.core.domain.model.StreamTelemetry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

@Singleton
class FakeLiveStreamEngine @Inject constructor() : LiveStreamEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var telemetryJob: Job? = null
    private var activeProfile: StreamQualityProfile = StreamQualityProfile.TikTokPortrait720p

    private val _engineState = MutableStateFlow(EngineState.DETACHED)
    override val engineState: StateFlow<EngineState> = _engineState.asStateFlow()

    private val _telemetryFlow = MutableStateFlow(StreamTelemetry())
    override val telemetryFlow: StateFlow<StreamTelemetry> = _telemetryFlow.asStateFlow()

    private val _errorFlow = MutableSharedFlow<AppError>(extraBufferCapacity = 16)
    override val errorFlow: Flow<AppError> = _errorFlow.asSharedFlow()

    private val _isFrontCamera = MutableStateFlow(true)
    override val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    private val _isFlashEnabled = MutableStateFlow(false)
    override val isFlashEnabled: StateFlow<Boolean> = _isFlashEnabled.asStateFlow()

    private val _isMicMuted = MutableStateFlow(false)
    override val isMicMuted: StateFlow<Boolean> = _isMicMuted.asStateFlow()

    private val _zoomRatio = MutableStateFlow(1.0f)
    override val zoomRatio: StateFlow<Float> = _zoomRatio.asStateFlow()

    override fun attachPreview(previewView: View) {
        _engineState.value = EngineState.PREVIEWING
        startTelemetrySimulation(isStreaming = false)
    }

    override fun detachPreview() {
        stopStream()
        telemetryJob?.cancel()
        _engineState.value = EngineState.DETACHED
    }

    override fun startPreview(profile: StreamQualityProfile) {
        activeProfile = profile
        _engineState.value = EngineState.PREVIEWING
        startTelemetrySimulation(isStreaming = false)
    }

    override fun stopPreview() {
        telemetryJob?.cancel()
        _engineState.value = EngineState.DETACHED
    }

    override fun switchCamera() {
        _isFrontCamera.value = !_isFrontCamera.value
        if (_isFrontCamera.value) _isFlashEnabled.value = false
    }

    override fun setZoomRatio(ratio: Float) {
        _zoomRatio.value = ratio.coerceIn(1.0f, 5.0f)
    }

    override fun setFlashEnabled(enabled: Boolean) {
        _isFlashEnabled.value = if (_isFrontCamera.value) false else enabled
    }

    override fun focusAt(normalizedX: Float, normalizedY: Float) = Unit

    override fun setMicMuted(muted: Boolean) {
        _isMicMuted.value = muted
    }

    override fun updateBitrate(bitrateKbps: Int) {
        _telemetryFlow.value = _telemetryFlow.value.copy(targetBitrateKbps = bitrateKbps)
    }

    override fun updateOverlay(config: OverlayConfig) = Unit

    override fun pauseForPreemption() {
        _engineState.value = EngineState.PAUSED_PREEMPTED
    }

    override fun resumeFromPreemption() {
        _engineState.value = EngineState.STREAMING
    }

    override suspend fun testConnection(
        rtmpUrl: String,
    ): AppResult<ConnectionPreflightResult, AppError.NetworkError> {
        delay(250L)
        return AppResult.Success(
            ConnectionPreflightResult(
                reachable = true,
                latencyMs = 42L,
                message = "Simulasi handshake RTMPS sukses (42 ms).",
            ),
        )
    }

    override fun startStream(
        rtmpUrl: String,
        profile: StreamQualityProfile,
    ): AppResult<Unit, AppError> {
        activeProfile = profile
        _engineState.value = EngineState.STREAMING
        startTelemetrySimulation(isStreaming = true)
        return AppResult.Success(Unit)
    }

    override fun stopStream() {
        _engineState.value = EngineState.PREVIEWING
        startTelemetrySimulation(isStreaming = false)
    }

    private fun startTelemetrySimulation(isStreaming: Boolean) {
        telemetryJob?.cancel()
        telemetryJob = scope.launch {
            var totalFrames = 0
            while (isActive) {
                delay(1_000L)
                val target = activeProfile.targetBitrateKbps
                val actualBitrate = if (isStreaming) {
                    (target + Random.nextInt(-180, 140)).coerceAtLeast(600)
                } else {
                    0
                }
                val fps = if (isStreaming) activeProfile.fps - Random.nextFloat() * 0.6f else activeProfile.fps.toFloat()
                totalFrames += activeProfile.fps
                val audioDb = if (_isMicMuted.value) -60f else -28f + Random.nextFloat() * 20f
                _telemetryFlow.value = StreamTelemetry(
                    actualFps = fps,
                    actualBitrateKbps = actualBitrate,
                    targetBitrateKbps = target,
                    droppedFrames = if (isStreaming) Random.nextInt(0, 2) else 0,
                    totalFrames = totalFrames,
                    audioLevelDb = audioDb,
                    rttMs = 38L + Random.nextLong(0L, 18L),
                )
            }
        }
    }
}
