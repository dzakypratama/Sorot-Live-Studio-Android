package com.sorot.studio.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sorot.studio.core.designsystem.theme.SorotColors

enum class InteractionBannerStyle {
    GIFT,
    FOLLOWER,
    JOINED,
    WARNING,
}

@Composable
fun InteractionBannerPill(
    title: String,
    subtitle: String,
    style: InteractionBannerStyle,
    modifier: Modifier = Modifier,
) {
    val accent: Color = when (style) {
        InteractionBannerStyle.GIFT -> SorotColors.IndigoPulse
        InteractionBannerStyle.FOLLOWER -> SorotColors.MintSignal
        InteractionBannerStyle.JOINED -> SorotColors.MistGray
        InteractionBannerStyle.WARNING -> SorotColors.WarmOchre
    }

    GlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        containerColor = accent.copy(alpha = 0.24f),
        borderColor = accent.copy(alpha = 0.55f),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = SorotColors.CloudWhite,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = accent,
                )
            }
        }
    }
}
