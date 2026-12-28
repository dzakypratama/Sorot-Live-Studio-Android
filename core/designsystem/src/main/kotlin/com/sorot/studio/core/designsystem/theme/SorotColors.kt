package com.sorot.studio.core.designsystem.theme

import androidx.compose.ui.graphics.Color

object SorotColors {
    // Core TikTok LIVE Studio Layered Dark Mode Tokens
    val BgCanvas = Color(0xFF000000)
    val BgWorkspace = Color(0xFF121212)
    val BgSurface = Color(0xFF1E1E1E)
    val BgSurfaceHover = Color(0xFF252525)
    val BgChatFeed = Color(0xFF181818)
    val BorderSubtle = Color(0xFF2F2F2F)

    val AccentPrimary = Color(0xFFFE2C55)
    val AccentPrimaryHover = Color(0xFFE02449)
    val AccentSecondary = Color(0xFF25F4EE)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF8A8B91)
    val StatusGood = Color(0xFF00D26A)
    val StatusWarn = Color(0xFFFFB800)

    // Semantic aliases preserved for designsystem compatibility
    val ObsidianSlate = BgWorkspace
    val GraphiteCard = BgSurface
    val GraphiteElevated = BgSurfaceHover
    val FrostedCharcoal = Color(0xCC1E1E1E)
    val HairlineBorder = BorderSubtle

    val AmberTerracotta = AccentPrimary
    val AmberTerracottaDark = AccentPrimaryHover
    val IndigoPulse = Color(0xFF6366F1)

    val SignalCrimson = AccentPrimary
    val MintSignal = StatusGood
    val WarmOchre = StatusWarn

    val CloudWhite = TextPrimary
    val MistGray = TextSecondary
    val SlateMuted = Color(0xFF64666C)

    val StudioCanvasBg = BgCanvas
    val StudioPanelBg = BgSurface
    val StudioPanelElevated = BgSurfaceHover
    val TikTokRose = AccentPrimary
    val TikTokCyan = AccentSecondary
}
