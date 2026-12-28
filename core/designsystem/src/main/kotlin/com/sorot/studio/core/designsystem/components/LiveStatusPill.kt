package com.sorot.studio.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.core.designsystem.theme.SorotMonoStyles

enum class StreamHealthLevel {
    HEALTHY,
    WARNING,
    CRITICAL,
}

@Composable
fun LiveStatusPill(
    isLive: Boolean,
    durationText: String,
    viewerCountText: String,
    healthLevel: StreamHealthLevel,
    modifier: Modifier = Modifier,
    destinationTag: String = "TikTok",
) {
    val healthColor: Color = when (healthLevel) {
        StreamHealthLevel.HEALTHY -> SorotColors.MintSignal
        StreamHealthLevel.WARNING -> SorotColors.WarmOchre
        StreamHealthLevel.CRITICAL -> SorotColors.SignalCrimson
    }

    GlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isLive) SorotColors.SignalCrimson else SorotColors.MistGray),
            )
            Text(
                text = if (isLive) "LIVE • $destinationTag" else "PRATINJAU",
                style = SorotMonoStyles.TelemetryCompact,
                color = SorotColors.CloudWhite,
            )
            if (isLive) {
                Text(
                    text = durationText,
                    style = SorotMonoStyles.TelemetryCompact,
                    color = SorotColors.CloudWhite,
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(healthColor),
                )
                Text(
                    text = viewerCountText,
                    style = SorotMonoStyles.TelemetryCompact,
                    color = SorotColors.MistGray,
                )
            }
        }
    }
}
