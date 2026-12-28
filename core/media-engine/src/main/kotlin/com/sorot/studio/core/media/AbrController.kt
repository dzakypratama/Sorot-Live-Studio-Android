package com.sorot.studio.core.media

import com.sorot.studio.core.domain.model.StreamQualityProfile
import com.sorot.studio.core.domain.model.ThermalLevel

data class AbrDecision(
    val nextBitrateKbps: Int,
    val changed: Boolean,
    val reason: String,
)

class AbrController(
    private var profile: StreamQualityProfile,
) {
    private var currentBitrateKbps: Int = profile.targetBitrateKbps
    private var consecutiveStableTicks: Int = 0

    fun reset(newProfile: StreamQualityProfile) {
        profile = newProfile
        currentBitrateKbps = newProfile.targetBitrateKbps
        consecutiveStableTicks = 0
    }

    fun currentBitrate(): Int = currentBitrateKbps

    /**
     * Evaluated every 2 seconds during active streaming.
     * Drops bitrate quickly under packet loss / dropped frames or thermal throttling,
     * and recovers gently after 15 seconds (~8 consecutive stable ticks).
     */
    fun evaluate(
        droppedFramesInWindow: Int,
        totalFramesInWindow: Int,
        thermalLevel: ThermalLevel = ThermalLevel.NONE,
    ): AbrDecision {
        val thermalCap = when (thermalLevel) {
            ThermalLevel.MODERATE -> (profile.targetBitrateKbps * 0.80f).toInt()
            ThermalLevel.SEVERE, ThermalLevel.CRITICAL -> (profile.minBitrateKbps * 1.25f).toInt()
            else -> profile.maxBitrateKbps
        }.coerceAtLeast(profile.minBitrateKbps)

        val dropRate = if (totalFramesInWindow <= 0) 0f else {
            droppedFramesInWindow.toFloat() / totalFramesInWindow.toFloat()
        }

        if (currentBitrateKbps > thermalCap) {
            currentBitrateKbps = thermalCap
            consecutiveStableTicks = 0
            return AbrDecision(currentBitrateKbps, changed = true, reason = "Thermal throttle cap")
        }

        if (dropRate >= 0.08f) {
            consecutiveStableTicks = 0
            val reduced = (currentBitrateKbps * 0.78f).toInt().coerceAtLeast(profile.minBitrateKbps)
            val changed = reduced != currentBitrateKbps
            currentBitrateKbps = reduced
            return AbrDecision(currentBitrateKbps, changed = changed, reason = "High frame drop (${(dropRate * 100).toInt()}%)")
        }

        if (dropRate >= 0.03f) {
            consecutiveStableTicks = 0
            val reduced = (currentBitrateKbps * 0.90f).toInt().coerceAtLeast(profile.minBitrateKbps)
            val changed = reduced != currentBitrateKbps
            currentBitrateKbps = reduced
            return AbrDecision(currentBitrateKbps, changed = changed, reason = "Moderate congestion")
        }

        consecutiveStableTicks++
        if (consecutiveStableTicks >= 8 && currentBitrateKbps < minOf(profile.targetBitrateKbps, thermalCap)) {
            consecutiveStableTicks = 0
            val raised = (currentBitrateKbps + 250).coerceAtMost(minOf(profile.targetBitrateKbps, thermalCap))
            val changed = raised != currentBitrateKbps
            currentBitrateKbps = raised
            return AbrDecision(currentBitrateKbps, changed = changed, reason = "Network stable recovery")
        }

        return AbrDecision(currentBitrateKbps, changed = false, reason = "Steady")
    }
}
