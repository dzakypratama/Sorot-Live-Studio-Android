package com.sorot.studio.core.media

import com.google.common.truth.Truth.assertThat
import com.sorot.studio.core.domain.model.StreamQualityProfile
import com.sorot.studio.core.domain.model.ThermalLevel
import org.junit.Test

class AbrAndThermalTest {

    @Test
    fun `abr steps down rapidly on high drop rate and respects minBitrate floor`() {
        val abr = AbrController(StreamQualityProfile.TikTokPortrait720p)
        val initial = abr.currentBitrate()

        val firstDrop = abr.evaluate(droppedFramesInWindow = 10, totalFramesInWindow = 60)
        assertThat(firstDrop.changed).isTrue()
        assertThat(firstDrop.nextBitrateKbps).isLessThan(initial)

        repeat(20) {
            abr.evaluate(droppedFramesInWindow = 20, totalFramesInWindow = 60)
        }
        assertThat(abr.currentBitrate()).isAtLeast(StreamQualityProfile.TikTokPortrait720p.minBitrateKbps)
    }

    @Test
    fun `abr recovers slowly after 8 consecutive stable ticks`() {
        val abr = AbrController(StreamQualityProfile.TikTokPortrait720p)
        abr.evaluate(droppedFramesInWindow = 12, totalFramesInWindow = 60)
        val lowered = abr.currentBitrate()

        repeat(7) {
            val res = abr.evaluate(droppedFramesInWindow = 0, totalFramesInWindow = 60)
            assertThat(res.changed).isFalse()
        }

        val recovery = abr.evaluate(droppedFramesInWindow = 0, totalFramesInWindow = 60)
        assertThat(recovery.changed).isTrue()
        assertThat(recovery.nextBitrateKbps).isGreaterThan(lowered)
    }

    @Test
    fun `thermal policy triggers 20 percent cap on moderate and 540p24fps on severe`() {
        val moderate = ThermalPolicyEvaluator.evaluate(ThermalLevel.MODERATE)
        assertThat(moderate.shouldCapBitrateBy20Percent).isTrue()
        assertThat(moderate.shouldReduceMotion).isTrue()
        assertThat(moderate.shouldFallbackTo540p24fps).isFalse()

        val severe = ThermalPolicyEvaluator.evaluate(ThermalLevel.SEVERE)
        assertThat(severe.shouldFallbackTo540p24fps).isTrue()
        assertThat(severe.shouldStopStreamForSafety).isFalse()

        val critical = ThermalPolicyEvaluator.evaluate(ThermalLevel.CRITICAL)
        assertThat(critical.shouldStopStreamForSafety).isTrue()
    }
}
