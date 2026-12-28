package com.sorot.studio.core.domain.model

import com.sorot.studio.core.common.SorotFormatters

enum class InteractionMode {
    RTMP_ONLY,
    RELAY_BRIDGE_WSS,
    LOCAL_SIMULATOR,
}

sealed interface StreamDestination {
    val label: String

    data class TikTokCustomRtmp(
        val serverUrl: String,
        val streamKey: String,
        val bridgeWssUrl: String? = null,
    ) : StreamDestination {
        override val label: String = "TikTok LIVE"

        fun buildFullIngestUrl(): String {
            val cleanServer = serverUrl.trim().trimEnd('/')
            val cleanKey = streamKey.trim().trimStart('/')
            return "$cleanServer/$cleanKey"
        }

        override fun toString(): String =
            "TikTokCustomRtmp(serverUrl=$serverUrl, streamKey=${SorotFormatters.maskSecret(streamKey)}, hasBridge=${!bridgeWssUrl.isNullOrBlank()})"
    }

    data class GenericRtmp(
        val serverUrl: String,
        val streamKey: String,
        val bridgeWssUrl: String? = null,
    ) : StreamDestination {
        override val label: String = "Custom RTMP"

        fun buildFullIngestUrl(): String {
            val cleanServer = serverUrl.trim().trimEnd('/')
            val cleanKey = streamKey.trim().trimStart('/')
            return "$cleanServer/$cleanKey"
        }

        override fun toString(): String =
            "GenericRtmp(serverUrl=$serverUrl, streamKey=${SorotFormatters.maskSecret(streamKey)})"
    }

    data object LocalSimulator : StreamDestination {
        override val label: String = "Simulator Lokal"
    }
}

enum class BroadcastPrivacy {
    PUBLIC,
    FOLLOWERS_ONLY,
    PRIVATE_TEST,
}

enum class OverlayLayoutMode {
    FULL,
    EDITORIAL_FRAME,
    SPLIT_INFO,
}

enum class WatermarkCorner {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
}

data class OverlayConfig(
    val layoutMode: OverlayLayoutMode = OverlayLayoutMode.FULL,
    val titleText: String = "",
    val titleEnabled: Boolean = false,
    val titlePositionY: Float = 0.14f,
    val renderCommentsInVideo: Boolean = false,
    val watermarkUri: String? = null,
    val watermarkCorner: WatermarkCorner = WatermarkCorner.TOP_RIGHT,
    val watermarkAlpha: Float = 0.78f,
)

data class StreamQualityProfile(
    val id: String,
    val label: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val keyframeIntervalSec: Int = 2,
    val targetBitrateKbps: Int,
    val minBitrateKbps: Int,
    val maxBitrateKbps: Int,
    val audioBitrateKbps: Int = 128,
    val audioSampleRateHz: Int = 44_100,
    val stereoAudio: Boolean = true,
    val ecoMode: Boolean = false,
) {
    val isPortrait: Boolean get() = height > width

    companion object {
        val TikTokPortrait720p = StreamQualityProfile(
            id = "tiktok_720p_30",
            label = "TikTok 720p • 30 FPS (Disarankan)",
            width = 720,
            height = 1280,
            fps = 30,
            keyframeIntervalSec = 2,
            targetBitrateKbps = 2_800,
            minBitrateKbps = 800,
            maxBitrateKbps = 3_500,
            audioBitrateKbps = 128,
            audioSampleRateHz = 44_100,
        )

        val TikTokPortrait1080p = StreamQualityProfile(
            id = "tiktok_1080p_30",
            label = "TikTok 1080p • 30 FPS (HD)",
            width = 1080,
            height = 1920,
            fps = 30,
            keyframeIntervalSec = 2,
            targetBitrateKbps = 4_500,
            minBitrateKbps = 1_500,
            maxBitrateKbps = 5_500,
            audioBitrateKbps = 128,
            audioSampleRateHz = 44_100,
        )

        val TikTokLandscape720p = StreamQualityProfile(
            id = "tiktok_landscape_720p_30",
            label = "Lanskap 720p • 30 FPS (16:9)",
            width = 1280,
            height = 720,
            fps = 30,
            keyframeIntervalSec = 2,
            targetBitrateKbps = 3_000,
            minBitrateKbps = 1_000,
            maxBitrateKbps = 4_000,
            audioBitrateKbps = 128,
            audioSampleRateHz = 44_100,
        )

        val EcoPortrait540p = StreamQualityProfile(
            id = "tiktok_eco_540p_24",
            label = "Hemat & Stabil 540p • 24 FPS",
            width = 540,
            height = 960,
            fps = 24,
            keyframeIntervalSec = 2,
            targetBitrateKbps = 1_400,
            minBitrateKbps = 800,
            maxBitrateKbps = 2_000,
            audioBitrateKbps = 96,
            audioSampleRateHz = 44_100,
            ecoMode = true,
        )

        val AllPresets = listOf(
            TikTokPortrait720p,
            TikTokPortrait1080p,
            TikTokLandscape720p,
            EcoPortrait540p,
        )
    }
}

data class BroadcastConfig(
    val title: String,
    val category: String,
    val thumbnailUri: String? = null,
    val privacy: BroadcastPrivacy = BroadcastPrivacy.PUBLIC,
    val ageRestricted18Plus: Boolean = false,
    val destination: StreamDestination,
    val interactionMode: InteractionMode = InteractionMode.RTMP_ONLY,
    val streamProfile: StreamQualityProfile = StreamQualityProfile.TikTokPortrait720p,
    val overlayConfig: OverlayConfig = OverlayConfig(),
)

enum class ThermalLevel {
    NONE,
    LIGHT,
    MODERATE,
    SEVERE,
    CRITICAL,
}

data class StreamTelemetry(
    val actualFps: Float = 0f,
    val actualBitrateKbps: Int = 0,
    val targetBitrateKbps: Int = 2_800,
    val droppedFrames: Int = 0,
    val totalFrames: Int = 0,
    val audioLevelDb: Float = -60f,
    val rttMs: Long = 0L,
    val thermalLevel: ThermalLevel = ThermalLevel.NONE,
    val onCellularNetwork: Boolean = false,
) {
    val dropRatio: Float
        get() = if (totalFrames <= 0) 0f else droppedFrames.toFloat() / totalFrames.toFloat()
}
