package com.sorot.studio.core.designsystem.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.sorot.studio.core.designsystem.theme.SorotColors

/**
 * Modern pro-broadcast segmented LED VU meter (28 glossy capsules:
 * cyan-mint nominal -> amber warm -> neon rose peak, with soft glow halo and peak-hold cap).
 */
class AudioVuMeterView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    private var peakHeld: Float = 0f

    var levelNormalized: Float = 0f
        set(value) {
            val clamped = value.coerceIn(0f, 1f)
            if (clamped >= peakHeld) {
                peakHeld = clamped
            } else {
                peakHeld = (peakHeld - 0.03f).coerceAtLeast(clamped)
            }
            if (field != clamped) {
                field = clamped
                invalidate()
            }
        }

    var isMuted: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                if (value) peakHeld = 0f
                invalidate()
            }
        }

    private val unlitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF282835.toInt()
        style = Paint.Style.FILL
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val litPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val peakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.FILL
    }
    private val rect = RectF()
    private val glowRect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val segments = 28
        val gap = (w * 0.01f).coerceIn(2f, 4.5f)
        val segW = ((w - gap * (segments - 1)) / segments).coerceAtLeast(2f)
        val radius = (h * 0.42f).coerceAtMost(segW / 2f)
        val effective = if (isMuted) 0f else levelNormalized
        val activeCount = (effective * segments).toInt()
        val peakIdx = if (isMuted || peakHeld <= 0.05f) -1 else ((peakHeld * segments).toInt()).coerceIn(0, segments - 1)

        for (i in 0 until segments) {
            val left = i * (segW + gap)
            rect.set(left, 0f, left + segW, h)
            val ratio = (i + 1).toFloat() / segments.toFloat()
            if (i < activeCount) {
                val baseColor = when {
                    ratio > 0.86f -> SorotColors.AccentPrimary
                    ratio > 0.68f -> SorotColors.StatusWarn
                    ratio > 0.45f -> SorotColors.StatusGood
                    else -> SorotColors.AccentSecondary
                }
                // Subtle outer neon halo
                glowPaint.color = (baseColor and 0x00FFFFFF) or 0x38000000
                glowRect.set(rect.left - 1f, rect.top, rect.right + 1f, rect.bottom)
                canvas.drawRoundRect(glowRect, radius, radius, glowPaint)

                litPaint.color = baseColor
                canvas.drawRoundRect(rect, radius, radius, litPaint)
            } else if (i == peakIdx) {
                canvas.drawRoundRect(rect, radius, radius, peakPaint)
            } else {
                canvas.drawRoundRect(rect, radius, radius, unlitPaint)
            }
        }
    }
}
