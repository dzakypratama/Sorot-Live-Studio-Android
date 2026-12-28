package com.sorot.studio.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

private val SorotDarkColorScheme = darkColorScheme(
    primary = SorotColors.AmberTerracotta,
    onPrimary = SorotColors.CloudWhite,
    primaryContainer = SorotColors.AmberTerracottaDark,
    onPrimaryContainer = SorotColors.CloudWhite,
    secondary = SorotColors.IndigoPulse,
    onSecondary = SorotColors.CloudWhite,
    tertiary = SorotColors.MintSignal,
    onTertiary = SorotColors.ObsidianSlate,
    background = SorotColors.ObsidianSlate,
    onBackground = SorotColors.CloudWhite,
    surface = SorotColors.GraphiteCard,
    onSurface = SorotColors.CloudWhite,
    surfaceVariant = SorotColors.GraphiteElevated,
    onSurfaceVariant = SorotColors.MistGray,
    error = SorotColors.SignalCrimson,
    onError = SorotColors.CloudWhite,
    outline = SorotColors.HairlineBorder,
)

@Composable
fun SorotStudioTheme(
    motionTier: MotionTier = MotionTier.FULL,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalMotionPolicy provides MotionPolicy(motionTier),
    ) {
        MaterialTheme(
            colorScheme = SorotDarkColorScheme,
            typography = SorotTypography,
            content = content,
        )
    }
}
