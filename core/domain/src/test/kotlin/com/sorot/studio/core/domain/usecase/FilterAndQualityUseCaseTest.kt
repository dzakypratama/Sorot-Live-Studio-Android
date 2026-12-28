package com.sorot.studio.core.domain.usecase

import com.google.common.truth.Truth.assertThat
import com.sorot.studio.core.domain.model.StreamQualityProfile
import org.junit.jupiter.api.Test

class FilterAndQualityUseCaseTest {

    private val filter = FilterCommentUseCase()
    private val qualityRecommender = RecommendStreamQualityUseCase()
    private val dataCalculator = CalculateHourlyDataUsageUseCase()

    @Test
    fun `filter detects case, spacing, and punctuation variants`() {
        val blocked = listOf("judi online", "scam")
        assertThat(filter.isBlocked("Ayo main JUDI!!!   online sekarang", blocked)).isTrue()
        assertThat(filter.isBlocked("Halo kak keren banget streamnya", blocked)).isFalse()
    }

    @Test
    fun `tiktok portrait presets enforce 9 to 16 aspect, 2s GOP, and 44100 Hz audio`() {
        val p720 = StreamQualityProfile.TikTokPortrait720p
        assertThat(p720.width).isEqualTo(720)
        assertThat(p720.height).isEqualTo(1280)
        assertThat(p720.keyframeIntervalSec).isEqualTo(2)
        assertThat(p720.audioSampleRateHz).isEqualTo(44_100)
        assertThat(p720.isPortrait).isTrue()
    }

    @Test
    fun `hourly data calculator computes realistic MB per hour`() {
        val mbPerHour = dataCalculator(StreamQualityProfile.TikTokPortrait720p)
        // (2800 + 128) * 3600 / 8 / 1024 ~= 1286.7 MB/hour
        assertThat(mbPerHour).isWithin(5.0).of(1286.7)
    }

    @Test
    fun `quality recommender selects eco on low uplink and 1080p only on strong non-midrange`() {
        assertThat(qualityRecommender(estimatedUploadKbps = 1_500, isMidRangeDevice = true))
            .isEqualTo(StreamQualityProfile.EcoPortrait540p)
        assertThat(qualityRecommender(estimatedUploadKbps = 4_000, isMidRangeDevice = true))
            .isEqualTo(StreamQualityProfile.TikTokPortrait720p)
        assertThat(qualityRecommender(estimatedUploadKbps = 7_500, isMidRangeDevice = false))
            .isEqualTo(StreamQualityProfile.TikTokPortrait1080p)
    }
}
