package com.sorot.studio.core.designsystem.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

enum class MotionTier {
    FULL,
    REDUCED,
}

@Immutable
data class MotionPolicy(
    val tier: MotionTier = MotionTier.FULL,
) {
    val isReduced: Boolean get() = tier == MotionTier.REDUCED

    fun <T> standardSpring(): FiniteAnimationSpec<T> = if (isReduced) {
        snap()
    } else {
        spring(dampingRatio = 0.78f, stiffness = 420f)
    }

    fun <T> microFade(): FiniteAnimationSpec<T> = if (isReduced) {
        snap()
    } else {
        tween(durationMillis = 180)
    }

    fun <T> gentleSpring(): FiniteAnimationSpec<T> = if (isReduced) {
        snap()
    } else {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
    }
}

val LocalMotionPolicy = staticCompositionLocalOf { MotionPolicy(MotionTier.FULL) }
