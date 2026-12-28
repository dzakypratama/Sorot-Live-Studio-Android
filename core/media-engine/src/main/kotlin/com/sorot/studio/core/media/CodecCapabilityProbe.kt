package com.sorot.studio.core.media

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import com.sorot.studio.core.domain.model.StreamQualityProfile
import javax.inject.Inject
import javax.inject.Singleton

data class CodecCapabilityReport(
    val hasHardwareAvcEncoder: Boolean,
    val supportsMainProfile: Boolean,
    val maxSupportedWidth: Int,
    val maxSupportedHeight: Int,
    val codecName: String?,
)

@Singleton
class CodecCapabilityProbe @Inject constructor() {

    fun probeAvcEncoder(): CodecCapabilityReport {
        val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        var bestCodecName: String? = null
        var hasHardware = false
        var supportsMain = false
        var maxWidth = 1280
        var maxHeight = 1920

        for (info in codecList.codecInfos) {
            if (!info.isEncoder) continue
            if (!info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) }) continue

            val caps = runCatching { info.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC) }.getOrNull() ?: continue
            val isSoftware = info.name.startsWith("OMX.google", ignoreCase = true) ||
                info.name.startsWith("c2.android", ignoreCase = true)

            if (!isSoftware) {
                hasHardware = true
                bestCodecName = info.name
            } else if (bestCodecName == null) {
                bestCodecName = info.name
            }

            if (caps.profileLevels.any { it.profile == MediaCodecInfo.CodecProfileLevel.AVCProfileMain }) {
                supportsMain = true
            }
            caps.videoCapabilities?.let { videoCaps ->
                maxWidth = maxOf(maxWidth, videoCaps.supportedWidths.upper)
                maxHeight = maxOf(maxHeight, videoCaps.supportedHeights.upper)
            }
        }

        return CodecCapabilityReport(
            hasHardwareAvcEncoder = hasHardware,
            supportsMainProfile = supportsMain,
            maxSupportedWidth = maxWidth,
            maxSupportedHeight = maxHeight,
            codecName = bestCodecName,
        )
    }

    fun selectSafeFallbackProfile(requested: StreamQualityProfile): StreamQualityProfile {
        val report = probeAvcEncoder()
        return when {
            requested.height > report.maxSupportedHeight || requested.width > report.maxSupportedWidth ->
                StreamQualityProfile.TikTokPortrait720p
            !report.hasHardwareAvcEncoder && requested.height >= 1920 ->
                StreamQualityProfile.TikTokPortrait720p
            else -> requested
        }
    }
}
