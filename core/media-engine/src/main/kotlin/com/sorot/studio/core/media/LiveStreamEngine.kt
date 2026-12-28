package com.sorot.studio.core.media

import android.view.View
import com.sorot.studio.core.common.AppResult
import com.sorot.studio.core.domain.error.AppError
import com.sorot.studio.core.domain.model.OverlayConfig
import com.sorot.studio.core.domain.model.StreamQualityProfile
import com.sorot.studio.core.domain.model.StreamTelemetry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

enum class EngineState {
    DETACHED,
    PREVIEWING,
    CONNECTING,
    STREAMING,
    PAUSED_PREEMPTED,
    ERROR,
}

data class ConnectionPreflightResult(
    val reachable: Boolean,
    val latencyMs: Long,
    val message: String,
)

interface LiveStreamEngine {
    val engineState: StateFlow<EngineState>
    val telemetryFlow: StateFlow<StreamTelemetry>
    val errorFlow: Flow<AppError>
    val isFrontCamera: StateFlow<Boolean>
    val isFlashEnabled: StateFlow<Boolean>
    val isMicMuted: StateFlow<Boolean>
    val zoomRatio: StateFlow<Float>

    fun attachPreview(previewView: View)
    fun detachPreview()
    fun startPreview(profile: StreamQualityProfile = StreamQualityProfile.TikTokPortrait720p)
    fun stopPreview()
    fun switchCamera()
    fun setZoomRatio(ratio: Float)
    fun setFlashEnabled(enabled: Boolean)
    fun focusAt(normalizedX: Float, normalizedY: Float)
    fun setMicMuted(muted: Boolean)
    fun updateBitrate(bitrateKbps: Int)
    fun updateOverlay(config: OverlayConfig)
    fun pauseForPreemption()
    fun resumeFromPreemption()
    suspend fun testConnection(rtmpUrl: String): AppResult<ConnectionPreflightResult, AppError.NetworkError>
    fun startStream(rtmpUrl: String, profile: StreamQualityProfile): AppResult<Unit, AppError>
    fun stopStream()
}
