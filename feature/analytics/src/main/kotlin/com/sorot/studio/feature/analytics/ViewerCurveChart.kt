package com.sorot.studio.feature.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.core.domain.model.TelemetryPoint

@Composable
fun ViewerCurveChart(
    points: List<TelemetryPoint>,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(160.dp),
    ) {
        val safePoints = if (points.size >= 2) points else listOf(
            TelemetryPoint(0, 0, 0, 0f),
            TelemetryPoint(1, 0, 0, 0f),
        )
        val maxViewer = (safePoints.maxOfOrNull { it.viewerCount } ?: 1).coerceAtLeast(1)
        val stepX = size.width / (safePoints.size - 1).coerceAtLeast(1)

        // Subtle horizontal grid lines
        for (i in 0..3) {
            val y = size.height * (i / 3f)
            drawLine(
                color = SorotColors.HairlineBorder,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f,
            )
        }

        val linePath = Path()
        val fillPath = Path()
        var peakOffset = Offset.Zero
        var peakVal = -1

        safePoints.forEachIndexed { idx, pt ->
            val x = idx * stepX
            val normalizedY = pt.viewerCount.toFloat() / maxViewer.toFloat()
            val y = size.height - (normalizedY * size.height * 0.85f) - (size.height * 0.08f)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            if (pt.viewerCount > peakVal) {
                peakVal = pt.viewerCount
                peakOffset = Offset(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(
                    SorotColors.AmberTerracotta.copy(alpha = 0.35f),
                    SorotColors.AmberTerracotta.copy(alpha = 0.02f),
                ),
            ),
        )
        drawPath(
            path = linePath,
            color = SorotColors.AmberTerracotta,
            style = Stroke(width = 4f, cap = StrokeCap.Round),
        )
        if (peakVal > 0) {
            drawCircle(
                color = SorotColors.MintSignal,
                radius = 7f,
                center = peakOffset,
            )
        }
    }
}
