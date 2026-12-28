package com.sorot.studio.core.media

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.view.SurfaceHolder
import android.view.View
import com.pedro.common.ConnectChecker
import com.pedro.encoder.input.video.CameraHelper
import com.pedro.library.rtmp.RtmpCamera2
import com.pedro.library.view.OpenGlView
import com.sorot.studio.core.common.AppResult
import com.sorot.studio.core.domain.error.AppError
import com.sorot.studio.core.domain.model.OverlayConfig
import com.sorot.studio.core.domain.model.StreamQualityProfile
import com.sorot.studio.core.domain.model.StreamTelemetry
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.SSLSocketFactory

@Singleton
class RootEncoderStreamEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val codecProbe: CodecCapabilityProbe,
    private val overlayManager: GlOverlayManager,
    private val thermalMonitor: ThermalMonitor,
) : LiveStreamEngine, ConnectChecker {

    private var openGlView: OpenGlView? = null
    private var rtmpCamera: RtmpCamera2? = null
    private var activeProfile: StreamQualityProfile = StreamQualityProfile.TikTokPortrait720p
    private var pendingOverlay: OverlayConfig = OverlayConfig()
    private val abrController = AbrController(StreamQualityProfile.TikTokPortrait720p)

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

    private val surfaceCallback = object : SurfaceHolder.Callback {
        override fun surfaceCreated(holder: SurfaceHolder) {
            startPreview(activeProfile)
        }

        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

        override fun surfaceDestroyed(holder: SurfaceHolder) {
            stopPreview()
        }
    }

    override fun attachPreview(previewView: View) {
        val glView = previewView as? OpenGlView ?: return
        if (openGlView === glView && rtmpCamera != null) return
        detachPreview()
        openGlView = glView
        glView.holder.addCallback(surfaceCallback)
        rtmpCamera = RtmpCamera2(glView, this)
        thermalMonitor.startMonitoring()
        if (glView.holder.surface?.isValid == true) {
            startPreview(activeProfile)
        }
    }

    override fun detachPreview() {
        stopStream()
        stopPreview()
        openGlView?.holder?.removeCallback(surfaceCallback)
        overlayManager.release()
        thermalMonitor.stopMonitoring()
        rtmpCamera = null
        openGlView = null
        _engineState.value = EngineState.DETACHED
    }

    override fun startPreview(profile: StreamQualityProfile) {
        activeProfile = profile
        val camera = rtmpCamera ?: return
        runCatching {
            if (!camera.isOnPreview) {
                val facing = if (_isFrontCamera.value) CameraHelper.Facing.FRONT else CameraHelper.Facing.BACK
                camera.startPreview(facing, profile.width, profile.height)
            }
            overlayManager.applyOverlay(camera, pendingOverlay)
            _engineState.value = EngineState.PREVIEWING
        }.onFailure {
            _engineState.value = EngineState.ERROR
            _errorFlow.tryEmit(AppError.MediaError.CameraUnavailable)
        }
    }

    override fun stopPreview() {
        val camera = rtmpCamera ?: return
        runCatching {
            if (camera.isOnPreview) camera.stopPreview()
        }
        if (_engineState.value == EngineState.PREVIEWING) {
            _engineState.value = EngineState.DETACHED
        }
    }

    override fun switchCamera() {
        val camera = rtmpCamera ?: return
        runCatching {
            camera.switchCamera()
            _isFrontCamera.value = !_isFrontCamera.value
            if (_isFrontCamera.value) {
                _isFlashEnabled.value = false
            }
        }.onFailure {
            _errorFlow.tryEmit(AppError.MediaError.CameraUnavailable)
        }
    }

    override fun setZoomRatio(ratio: Float) {
        val clamped = ratio.coerceIn(1.0f, 5.0f)
        _zoomRatio.value = clamped
        runCatching { rtmpCamera?.setZoom(clamped) }
    }

    override fun setFlashEnabled(enabled: Boolean) {
        val camera = rtmpCamera ?: return
        if (_isFrontCamera.value) {
            _isFlashEnabled.value = false
            return
        }
        runCatching {
            if (enabled) camera.enableLantern() else camera.disableLantern()
            _isFlashEnabled.value = enabled
        }
    }

    override fun focusAt(normalizedX: Float, normalizedY: Float) {
        // Focus point hook for Camera2 tap-to-focus telemetry
        _telemetryFlow.value = _telemetryFlow.value.copy(
            onCellularNetwork = isCellularActive(),
            thermalLevel = thermalMonitor.thermalLevel.value,
        )
    }

    override fun setMicMuted(muted: Boolean) {
        val camera = rtmpCamera ?: return
        runCatching {
            if (muted) camera.disableAudio() else camera.enableAudio()
            _isMicMuted.value = muted
        }
    }

    override fun updateBitrate(bitrateKbps: Int) {
        val safeKbps = bitrateKbps.coerceIn(activeProfile.minBitrateKbps, activeProfile.maxBitrateKbps)
        runCatching {
            rtmpCamera?.setVideoBitrateOnFly(safeKbps * 1000)
            _telemetryFlow.value = _telemetryFlow.value.copy(targetBitrateKbps = safeKbps)
        }
    }

    override fun updateOverlay(config: OverlayConfig) {
        pendingOverlay = config
        rtmpCamera?.let { overlayManager.applyOverlay(it, config) }
    }

    override fun pauseForPreemption() {
        val camera = rtmpCamera ?: return
        runCatching {
            camera.disableAudio()
            _engineState.value = EngineState.PAUSED_PREEMPTED
        }
    }

    override fun resumeFromPreemption() {
        val camera = rtmpCamera ?: return
        runCatching {
            if (!_isMicMuted.value) camera.enableAudio()
            _engineState.value = if (camera.isStreaming) EngineState.STREAMING else EngineState.PREVIEWING
        }
    }

    override suspend fun testConnection(
        rtmpUrl: String,
    ): AppResult<ConnectionPreflightResult, AppError.NetworkError> = withContext(Dispatchers.IO) {
        val uri = runCatching { URI(rtmpUrl) }.getOrNull()
            ?: return@withContext AppResult.Failure(
                AppError.NetworkError.InvalidRtmpUrl("URL RTMP/RTMPS tidak dapat diparsing."),
            )
        val host = uri.host ?: return@withContext AppResult.Failure(
            AppError.NetworkError.InvalidRtmpUrl("Host RTMP kosong."),
        )
        val isTls = uri.scheme.equals("rtmps", ignoreCase = true)
        val port = if (uri.port > 0) uri.port else if (isTls) 443 else 1935
        val startMs = System.currentTimeMillis()
        runCatching {
            if (isTls) {
                val sslSocket = SSLSocketFactory.getDefault().createSocket()
                sslSocket.connect(InetSocketAddress(host, port), 5_000)
                sslSocket.close()
            } else {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, port), 5_000)
                }
            }
            val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            AppResult.Success(
                ConnectionPreflightResult(
                    reachable = true,
                    latencyMs = latency,
                    message = "Server ${if (isTls) "RTMPS" else "RTMP"} TikTok terjangkau (${latency} ms).",
                ),
            )
        }.getOrElse { ex ->
            AppResult.Failure(
                AppError.NetworkError.RtmpHandshakeFailed(ex.localizedMessage ?: "Host tidak merespons"),
            )
        }
    }

    override fun startStream(
        rtmpUrl: String,
        profile: StreamQualityProfile,
    ): AppResult<Unit, AppError> {
        val camera = rtmpCamera ?: return AppResult.Failure(AppError.MediaError.CameraUnavailable)
        val safeProfile = codecProbe.selectSafeFallbackProfile(profile)
        activeProfile = safeProfile
        abrController.reset(safeProfile)

        val videoReady = prepareVideoWithFallback(camera, safeProfile)
        if (!videoReady) {
            return AppResult.Failure(AppError.MediaError.EncoderInitFailed("Tidak ada profil H.264 yang cocok"))
        }

        val audioReady = runCatching {
            camera.prepareAudio(
                safeProfile.audioBitrateKbps * 1000,
                safeProfile.audioSampleRateHz,
                safeProfile.stereoAudio,
            )
        }.getOrDefault(false)

        if (!audioReady) {
            return AppResult.Failure(AppError.MediaError.EncoderInitFailed("Gagal inisialisasi encoder audio AAC-LC"))
        }

        _engineState.value = EngineState.CONNECTING
        overlayManager.applyOverlay(camera, pendingOverlay)
        camera.startStream(rtmpUrl)
        return AppResult.Success(Unit)
    }

    private fun prepareVideoWithFallback(camera: RtmpCamera2, requested: StreamQualityProfile): Boolean {
        val candidates = listOf(
            requested,
            StreamQualityProfile.TikTokPortrait720p,
            StreamQualityProfile.EcoPortrait540p,
        ).distinctBy { "${it.width}x${it.height}@${it.fps}" }

        for (candidate in candidates) {
            val rotation = if (candidate.isPortrait) 90 else 0
            val prepared = runCatching {
                camera.prepareVideo(
                    candidate.width,
                    candidate.height,
                    candidate.fps,
                    candidate.targetBitrateKbps * 1000,
                    candidate.keyframeIntervalSec,
                    rotation,
                )
            }.getOrDefault(false)
            if (prepared) {
                activeProfile = candidate
                return true
            }
        }
        return false
    }

    override fun stopStream() {
        val camera = rtmpCamera ?: return
        runCatching {
            if (camera.isStreaming) {
                camera.stopStream()
            }
        }
        _engineState.value = if (camera.isOnPreview) EngineState.PREVIEWING else EngineState.DETACHED
    }

    // --- RootEncoder ConnectChecker callbacks ---
    override fun onConnectionStarted(url: String) {
        _engineState.value = EngineState.CONNECTING
    }

    override fun onConnectionSuccess() {
        _engineState.value = EngineState.STREAMING
    }

    override fun onConnectionFailed(reason: String) {
        _engineState.value = EngineState.ERROR
        if (reason.contains("auth", ignoreCase = true) || reason.contains("403")) {
            _errorFlow.tryEmit(AppError.NetworkError.RtmpAuthFailed)
        } else {
            _errorFlow.tryEmit(AppError.NetworkError.RtmpHandshakeFailed(reason))
        }
    }

    override fun onNewBitrate(bitrate: Long) {
        val kbps = (bitrate / 1000L).toInt().coerceAtLeast(0)
        val decision = abrController.evaluate(
            droppedFramesInWindow = 0,
            totalFramesInWindow = activeProfile.fps * 2,
            thermalLevel = thermalMonitor.thermalLevel.value,
        )
        if (decision.changed) {
            updateBitrate(decision.nextBitrateKbps)
        }
        _telemetryFlow.value = _telemetryFlow.value.copy(
            actualBitrateKbps = kbps,
            actualFps = activeProfile.fps.toFloat(),
            targetBitrateKbps = abrController.currentBitrate(),
            thermalLevel = thermalMonitor.thermalLevel.value,
            onCellularNetwork = isCellularActive(),
        )
    }

    override fun onDisconnect() {
        if (_engineState.value == EngineState.STREAMING) {
            _errorFlow.tryEmit(AppError.NetworkError.RtmpDropped)
        }
    }

    override fun onAuthError() {
        _engineState.value = EngineState.ERROR
        _errorFlow.tryEmit(AppError.NetworkError.RtmpAuthFailed)
    }

    override fun onAuthSuccess() = Unit

    private fun isCellularActive(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
            !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }
}
