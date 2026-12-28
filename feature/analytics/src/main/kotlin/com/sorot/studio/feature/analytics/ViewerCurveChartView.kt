package com.sorot.studio.feature.analytics

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.core.domain.model.TelemetryPoint

/**
 * Lightweight native Android Canvas chart rendering the broadcast viewer curve.
 */
class ViewerCurveChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    var points: List<TelemetryPoint> = emptyList()
        set(value) {
            field = value
            invalidate()
        }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = SorotColors.BorderSubtle
        strokeWidth = 2f
        style = Paint.Style.STROKE
    }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = SorotColors.AccentPrimary
        strokeWidth = 6f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val emptyTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = SorotColors.TextSecondary
        textSize = 34f
        textAlign = Paint.Align.CENTER
    }

    private val linePath = Path()
    private val fillPath = Path()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val pad = 16f
        val plotW = (w - pad * 2).coerceAtLeast(1f)
        val plotH = (h - pad * 2).coerceAtLeast(1f)

        // Horizontal reference grid lines
        for (i in 0..3) {
            val y = pad + plotH * (i / 3f)
            canvas.drawLine(pad, y, w - pad, y, gridPaint)
        }

        if (points.size < 2) {
            canvas.drawText("Belum cukup titik telemetri", w / 2f, h / 2f + 10f, emptyTextPaint)
            return
        }

        val maxViewers = points.maxOf { it.viewerCount }.coerceAtLeast(1)
        val stepX = plotW / (points.size - 1)

        linePath.reset()
        fillPath.reset()

        points.forEachIndexed { index, pt ->
            val x = pad + index * stepX
            val normalizedY = pt.viewerCount.toFloat() / maxViewers.toFloat()
            val y = pad + plotH * (1f - normalizedY)
            if (index == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, pad + plotH)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            if (index == points.lastIndex) {
                fillPath.lineTo(x, pad + plotH)
                fillPath.close()
            }
        }

        fillPaint.shader = LinearGradient(
            0f,
            pad,
            0f,
            pad + plotH,
            0x55FE2C55,
            0x00FE2C55,
            Shader.TileMode.CLAMP,
        )
        canvas.drawPath(fillPath, fillPaint)
        canvas.drawPath(linePath, linePaint)
    }
}
