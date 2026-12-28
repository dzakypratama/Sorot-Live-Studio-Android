package com.sorot.studio.core.domain.usecase

import com.sorot.studio.core.common.AppResult
import com.sorot.studio.core.domain.error.AppError
import com.sorot.studio.core.domain.model.BroadcastConfig
import com.sorot.studio.core.domain.model.BroadcastSummary
import com.sorot.studio.core.domain.model.LiveComment
import com.sorot.studio.core.domain.model.ModerationAction
import com.sorot.studio.core.domain.model.StreamDestination
import com.sorot.studio.core.domain.model.StreamQualityProfile
import com.sorot.studio.core.domain.model.TelemetryPoint
import com.sorot.studio.core.domain.model.ViewerMember
import com.sorot.studio.core.domain.repository.BroadcastHistoryRepository
import com.sorot.studio.core.domain.repository.ModerationRepository
import java.net.URI
import java.util.Locale
import javax.inject.Inject

class ValidateTikTokRtmpCredentialsUseCase @Inject constructor() {

    operator fun invoke(
        rawServerUrl: String,
        rawStreamKey: String,
        rawBridgeWssUrl: String? = null,
    ): AppResult<StreamDestination.TikTokCustomRtmp, AppError.NetworkError> {
        var serverUrl = rawServerUrl.trim()
        var streamKey = rawStreamKey.trim()

        if (serverUrl.isBlank()) {
            return AppResult.Failure(AppError.NetworkError.InvalidRtmpUrl("Server URL RTMP/RTMPS wajib diisi."))
        }

        // Support pasting full combined RTMP URL into serverUrl when streamKey is empty
        if (streamKey.isBlank() && serverUrl.count { it == '/' } >= 4) {
            val lastSlash = serverUrl.lastIndexOf('/')
            if (lastSlash > 8 && lastSlash < serverUrl.length - 1) {
                streamKey = serverUrl.substring(lastSlash + 1)
                serverUrl = serverUrl.substring(0, lastSlash)
            }
        }

        val parsed = runCatching { URI(serverUrl) }.getOrNull()
            ?: return AppResult.Failure(AppError.NetworkError.InvalidRtmpUrl("Format Server URL tidak valid."))

        val scheme = parsed.scheme?.lowercase(Locale.US)
        if (scheme != "rtmp" && scheme != "rtmps") {
            return AppResult.Failure(
                AppError.NetworkError.InvalidRtmpUrl("Server URL harus diawali rtmps:// atau rtmp://"),
            )
        }

        if (parsed.host.isNullOrBlank()) {
            return AppResult.Failure(AppError.NetworkError.InvalidRtmpUrl("Host server RTMP tidak ditemukan."))
        }

        if (streamKey.length < 6) {
            return AppResult.Failure(AppError.NetworkError.InvalidRtmpUrl("Stream Key terlalu pendek atau kosong."))
        }

        if (streamKey.any { it.isWhitespace() }) {
            return AppResult.Failure(AppError.NetworkError.InvalidRtmpUrl("Stream Key tidak boleh mengandung spasi."))
        }

        val cleanBridge = rawBridgeWssUrl?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanBridge != null) {
            val bridgeUri = runCatching { URI(cleanBridge) }.getOrNull()
            val bridgeScheme = bridgeUri?.scheme?.lowercase(Locale.US)
            if (bridgeUri == null || (bridgeScheme != "wss" && bridgeScheme != "ws") || bridgeUri.host.isNullOrBlank()) {
                return AppResult.Failure(
                    AppError.NetworkError.InvalidRtmpUrl("URL Bridge WebSocket harus diawali wss:// atau ws://"),
                )
            }
        }

        return AppResult.Success(
            StreamDestination.TikTokCustomRtmp(
                serverUrl = serverUrl.trimEnd('/'),
                streamKey = streamKey.trimStart('/'),
                bridgeWssUrl = cleanBridge,
            ),
        )
    }
}

class FilterCommentUseCase @Inject constructor() {

    fun isBlocked(text: String, blockedKeywords: List<String>): Boolean {
        if (blockedKeywords.isEmpty() || text.isBlank()) return false
        val normalizedText = normalize(text)
        return blockedKeywords.any { raw ->
            val normalizedKeyword = normalize(raw)
            normalizedKeyword.isNotEmpty() && normalizedText.contains(normalizedKeyword)
        }
    }

    fun findMatchedWords(text: String, blockedKeywords: List<String>): List<String> {
        if (blockedKeywords.isEmpty() || text.isBlank()) return emptyList()
        val normalizedText = normalize(text)
        return blockedKeywords.filter { raw ->
            val normalizedKeyword = normalize(raw)
            normalizedKeyword.isNotEmpty() && normalizedText.contains(normalizedKeyword)
        }
    }

    fun filterComments(comments: List<LiveComment>, blockedKeywords: List<String>): List<LiveComment> =
        comments.filterNot { isBlocked(it.body, blockedKeywords) }

    private fun normalize(input: String): String =
        input.lowercase(Locale.US)
            .replace(NON_ALNUM_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

    companion object {
        private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]")
        private val MULTI_SPACE_REGEX = Regex("\\s+")
    }
}

class ValidatePreLiveConfigUseCase @Inject constructor(
    private val filterCommentUseCase: FilterCommentUseCase,
    private val validateTikTokRtmpCredentialsUseCase: ValidateTikTokRtmpCredentialsUseCase,
) {
    operator fun invoke(
        config: BroadcastConfig,
        blockedKeywords: List<String> = emptyList(),
    ): AppResult<BroadcastConfig, AppError> {
        val cleanTitle = config.title.trim()
        if (cleanTitle.length < 3) {
            return AppResult.Failure(
                AppError.PolicyError.ForbiddenWordsInTitle(emptyList()),
            )
        }

        val matched = filterCommentUseCase.findMatchedWords(cleanTitle, blockedKeywords)
        if (matched.isNotEmpty()) {
            return AppResult.Failure(AppError.PolicyError.ForbiddenWordsInTitle(matched))
        }

        when (val dest = config.destination) {
            is StreamDestination.TikTokCustomRtmp -> {
                val validated = validateTikTokRtmpCredentialsUseCase(
                    rawServerUrl = dest.serverUrl,
                    rawStreamKey = dest.streamKey,
                    rawBridgeWssUrl = dest.bridgeWssUrl,
                )
                if (validated is AppResult.Failure) return validated
            }
            is StreamDestination.GenericRtmp -> {
                val validated = validateTikTokRtmpCredentialsUseCase(
                    rawServerUrl = dest.serverUrl,
                    rawStreamKey = dest.streamKey,
                    rawBridgeWssUrl = dest.bridgeWssUrl,
                )
                if (validated is AppResult.Failure) return validated
            }
            StreamDestination.LocalSimulator -> Unit
        }

        return AppResult.Success(config.copy(title = cleanTitle))
    }
}

class RecommendStreamQualityUseCase @Inject constructor() {
    operator fun invoke(
        estimatedUploadKbps: Int,
        isMidRangeDevice: Boolean = true,
        preferLandscape: Boolean = false,
    ): StreamQualityProfile {
        if (preferLandscape && estimatedUploadKbps >= 3_500) {
            return StreamQualityProfile.TikTokLandscape720p
        }
        return when {
            estimatedUploadKbps >= 6_000 && !isMidRangeDevice -> StreamQualityProfile.TikTokPortrait1080p
            estimatedUploadKbps >= 2_600 -> StreamQualityProfile.TikTokPortrait720p
            else -> StreamQualityProfile.EcoPortrait540p
        }
    }
}

class CalculateHourlyDataUsageUseCase @Inject constructor() {
    /**
     * Returns estimated megabytes consumed per hour for video + audio bitrate.
     * Formula: totalKbps * 3600 / 8 / 1024
     */
    operator fun invoke(profile: StreamQualityProfile): Double {
        val totalKbps = profile.targetBitrateKbps + profile.audioBitrateKbps
        return (totalKbps.toDouble() * 3600.0) / 8.0 / 1024.0
    }
}

class StartBroadcastUseCase @Inject constructor(
    private val validatePreLiveConfigUseCase: ValidatePreLiveConfigUseCase,
) {
    operator fun invoke(
        config: BroadcastConfig,
        blockedKeywords: List<String>,
    ): AppResult<BroadcastConfig, AppError> =
        validatePreLiveConfigUseCase(config, blockedKeywords)
}

class EndBroadcastUseCase @Inject constructor(
    private val buildLocalSummaryUseCase: BuildLocalSummaryUseCase,
    private val historyRepository: BroadcastHistoryRepository,
) {
    suspend operator fun invoke(
        broadcastId: String,
        ownerOpenId: String,
        config: BroadcastConfig,
        startedAtEpochMs: Long,
        endedAtEpochMs: Long,
        uniqueViewers: Int,
        peakViewers: Int,
        newFollowers: Int,
        totalGiftCoins: Int,
        totalComments: Int,
        timeline: List<TelemetryPoint>,
    ): BroadcastSummary {
        val summary = buildLocalSummaryUseCase(
            broadcastId = broadcastId,
            ownerOpenId = ownerOpenId,
            title = config.title,
            category = config.category,
            destinationLabel = config.destination.label,
            startedAtEpochMs = startedAtEpochMs,
            endedAtEpochMs = endedAtEpochMs,
            uniqueViewers = uniqueViewers,
            peakViewers = peakViewers,
            newFollowers = newFollowers,
            totalGiftCoins = totalGiftCoins,
            totalComments = totalComments,
            timeline = timeline,
        )
        historyRepository.saveSummary(summary)
        historyRepository.clearUnfinishedSnapshots(broadcastId)
        return summary
    }
}

class ModerateViewerUseCase @Inject constructor(
    private val moderationRepository: ModerationRepository,
) {
    suspend operator fun invoke(
        broadcastId: String,
        viewer: ViewerMember,
        action: ModerationAction,
    ): AppResult<Unit, AppError> =
        moderationRepository.applyViewerAction(broadcastId, viewer, action)
}

class BuildLocalSummaryUseCase @Inject constructor() {
    operator fun invoke(
        broadcastId: String,
        ownerOpenId: String,
        title: String,
        category: String,
        destinationLabel: String,
        startedAtEpochMs: Long,
        endedAtEpochMs: Long,
        uniqueViewers: Int,
        peakViewers: Int,
        newFollowers: Int,
        totalGiftCoins: Int,
        totalComments: Int,
        timeline: List<TelemetryPoint>,
        isPartialRecovery: Boolean = false,
    ): BroadcastSummary {
        val durationSec = ((endedAtEpochMs - startedAtEpochMs) / 1000L).coerceAtLeast(1L)
        val avgBitrate = if (timeline.isEmpty()) 0 else timeline.map { it.bitrateKbps }.average().toInt()
        val avgFps = if (timeline.isEmpty()) 0f else timeline.map { it.fps.toDouble() }.average().toFloat()
        return BroadcastSummary(
            id = broadcastId,
            ownerOpenId = ownerOpenId,
            title = title,
            category = category,
            destinationLabel = destinationLabel,
            startedAtEpochMs = startedAtEpochMs,
            endedAtEpochMs = endedAtEpochMs,
            durationSeconds = durationSec,
            uniqueViewers = uniqueViewers.coerceAtLeast(peakViewers),
            peakViewers = peakViewers,
            newFollowers = newFollowers,
            totalGiftCoins = totalGiftCoins,
            totalComments = totalComments,
            averageBitrateKbps = avgBitrate,
            averageFps = avgFps,
            isPartialRecovery = isPartialRecovery,
            timeline = timeline,
        )
    }
}
