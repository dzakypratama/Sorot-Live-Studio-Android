package com.sorot.studio.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.core.designsystem.theme.SorotMonoStyles
import java.util.Locale

@Composable
fun VerticalZoomRail(
    zoomRatio: Float,
    minZoom: Float = 1.0f,
    maxZoom: Float = 5.0f,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeSpan = (maxZoom - minZoom).coerceAtLeast(0.1f)
    val normalized = ((zoomRatio - minZoom) / safeSpan).coerceIn(0f, 1f)
    var trackHeightPx by remember { mutableFloatStateOf(1f) }

    GlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = String.format(Locale.US, "%.1fx", zoomRatio),
                style = SorotMonoStyles.TelemetryCompact,
                color = SorotColors.CloudWhite,
            )
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(112.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(SorotColors.CloudWhite.copy(alpha = 0.22f))
                    .onSizeChanged { trackHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                    .pointerInput(minZoom, maxZoom) {
                        detectVerticalDragGestures { _, dragAmount ->
                            val deltaRatio = (-dragAmount / trackHeightPx) * safeSpan
                            val updated = (zoomRatio + deltaRatio).coerceIn(minZoom, maxZoom)
                            onZoomChange(updated)
                        }
                    },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    modifier = Modifier
                        .width(6.dp)
                        .fillMaxHeight(fraction = normalized.coerceAtLeast(0.08f))
                        .clip(RoundedCornerShape(999.dp))
                        .background(SorotColors.AmberTerracotta),
                )
            }
        }
    }
}
