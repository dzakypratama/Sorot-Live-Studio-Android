package com.sorot.studio.feature.prelive.studio

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.core.domain.model.CanvasLayoutMode
import com.sorot.studio.core.domain.model.LiveComment
import com.sorot.studio.core.domain.model.SceneSource
import com.sorot.studio.core.domain.model.SourceType
import com.sorot.studio.core.domain.model.StudioWorkspaceState
import kotlin.math.hypot

/**
 * Flagship broadcast stage monitor combining Cikoo Live Studio ergonomics with high-appeal modern polish:
 * - Subtle studio rule-of-thirds composition grid + pro viewfinder corner brackets.
 * - Live ON AIR / STANDBY broadcast status badge & resolution readout inside the monitor frame.
 * - Broadcast lower-third Text Overlay graphic, frosted neon Goal widget, GPU capture layer badge.
 * - Signature crimson-red (#E11D48) rectangular selection box with outer glow + 8 square resize handles.
 */
class InteractiveStudioCanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    interface Callbacks {
        fun onSelectSource(sourceId: String?)
        fun onMoveSource(sourceId: String, deltaX: Float, deltaY: Float)
        fun onResizeSource(sourceId: String, newScale: Float)
        fun onDragFinished()
    }

    var callbacks: Callbacks? = null

    var canvasZoomPercent: Int = 92
        set(value) {
            val clamped = value.coerceIn(50, 100)
            if (field != clamped) {
                field = clamped
                requestLayout()
            }
        }

    private val stageContainer: FrameLayout = FrameLayout(context).apply {
        setBackgroundColor(0xFF0A0D14.toInt())
    }
    private val overlayView: StageOverlayView = StageOverlayView(context)

    private var workspace: StudioWorkspaceState = StudioWorkspaceState()
    private var chatPreview: List<LiveComment> = emptyList()
    private var hostName: String = "Kreator"
    private var isLiveNow: Boolean = false

    init {
        setBackgroundColor(0x00000000)
        addView(
            stageContainer,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER),
        )
        addView(
            overlayView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER),
        )
    }

    fun setCameraPreviewView(cameraView: View) {
        stageContainer.removeAllViews()
        stageContainer.addView(
            cameraView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
    }

    fun render(
        workspace: StudioWorkspaceState,
        chatPreview: List<LiveComment>,
        hostName: String,
        isLive: Boolean = false,
    ) {
        val layoutChanged = this.workspace.layoutMode != workspace.layoutMode
        this.workspace = workspace
        this.chatPreview = chatPreview
        this.hostName = hostName
        this.isLiveNow = isLive
        if (layoutChanged) {
            requestLayout()
        }
        overlayView.invalidate()
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val pad = (8f * resources.displayMetrics.density).toInt()
        val availW = (right - left - pad * 2).coerceAtLeast(1)
        val availH = (bottom - top - pad * 2).coerceAtLeast(1)
        val targetAspect = when (workspace.layoutMode) {
            CanvasLayoutMode.LANDSCAPE -> 16f / 9f
            CanvasLayoutMode.PORTRAIT -> 9f / 16f
            CanvasLayoutMode.DUAL_LAYOUT -> 4f / 3f
        }
        val availAspect = availW.toFloat() / availH.toFloat()
        var stageW: Int
        var stageH: Int
        if (availAspect > targetAspect) {
            stageH = availH
            stageW = (availH * targetAspect).toInt().coerceIn(1, availW)
        } else {
            stageW = availW
            stageH = (availW / targetAspect).toInt().coerceIn(1, availH)
        }
        val zoomFactor = (canvasZoomPercent / 100f).coerceIn(0.5f, 1.0f)
        stageW = (stageW * zoomFactor).toInt().coerceAtLeast(1)
        stageH = (stageH * zoomFactor).toInt().coerceAtLeast(1)

        val l = pad + (availW - stageW) / 2
        val t = pad + (availH - stageH) / 2
        val r = l + stageW
        val b = t + stageH

        stageContainer.measure(
            MeasureSpec.makeMeasureSpec(stageW, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(stageH, MeasureSpec.EXACTLY),
        )
        stageContainer.layout(l, t, r, b)

        overlayView.measure(
            MeasureSpec.makeMeasureSpec(stageW, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(stageH, MeasureSpec.EXACTLY),
        )
        overlayView.layout(l, t, r, b)
    }

    private inner class StageOverlayView(context: Context) : View(context) {

        private val dp = resources.displayMetrics.density
        private val crimson = 0xFFE11D48.toInt()
        private val cyan = 0xFF1CC5DC.toInt()
        private val indigo = 0xFF6366F1.toInt()
        private val emerald = 0xFF10B981.toInt()

        private val stageBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF394257.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * dp
        }
        private val gridThirdsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x18FFFFFF
            style = Paint.Style.STROKE
            strokeWidth = 1f * dp
        }
        private val bracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x66FFFFFF
            style = Paint.Style.STROKE
            strokeWidth = 1.8f * dp
            strokeCap = Paint.Cap.ROUND
        }
        private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cyan
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * dp
            pathEffect = DashPathEffect(floatArrayOf(6f * dp, 5f * dp), 0f)
        }
        private val safeZonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x771CC5DC
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * dp
            pathEffect = DashPathEffect(floatArrayOf(7f * dp, 6f * dp), 0f)
        }
        private val selectedGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x3CE11D48
            style = Paint.Style.STROKE
            strokeWidth = 5f * dp
        }
        private val selectedStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = crimson
            style = Paint.Style.STROKE
            strokeWidth = 1.8f * dp
        }
        private val handleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.FILL
        }
        private val handleBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = crimson
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * dp
        }
        private val glassBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xDB171C27.toInt()
            style = Paint.Style.FILL
        }
        private val subtleLayerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x45121826
            style = Paint.Style.FILL
        }
        private val glassRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x45FFFFFF
            style = Paint.Style.STROKE
            strokeWidth = 1f * dp
        }
        private val pillDarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCC0D1018.toInt()
            style = Paint.Style.FILL
        }
        private val pillRosePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = crimson
            style = Paint.Style.FILL
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val neonBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val progressTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF283042.toInt()
            style = Paint.Style.FILL
        }
        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF8FAFC.toInt()
            textSize = 11.5f * dp
            isFakeBoldText = true
        }
        private val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF94A3B8.toInt()
            textSize = 9.5f * dp
        }
        private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 8.8f * dp
            isFakeBoldText = true
        }

        private val sourceRects = LinkedHashMap<String, RectF>()
        private var draggingSourceId: String? = null
        private var resizingSourceId: String? = null
        private var lastTouchX = 0f
        private var lastTouchY = 0f
        private var initialScale = 1f
        private var initialDist = 1f

        private fun computeSourceRect(src: SceneSource, w: Float, h: Float): RectF {
            val baseW = when (src.type) {
                SourceType.TEXT_OVERLAY -> w * 0.72f
                SourceType.LIVE_GOAL_WIDGET -> w * 0.76f
                SourceType.CHAT_BOX_WIDGET -> w * 0.66f
                SourceType.IMAGE_LOGO -> (w * 0.24f).coerceAtLeast(46f * dp)
                SourceType.FRAME_EFFECT -> w * 0.92f
                SourceType.SCREEN_CAPTURE, SourceType.GAME_CAPTURE -> w * 0.90f
                else -> w * 0.58f
            } * src.scale
            val baseH = when (src.type) {
                SourceType.TEXT_OVERLAY -> (h * 0.115f).coerceAtLeast(36f * dp)
                SourceType.LIVE_GOAL_WIDGET -> (h * 0.165f).coerceAtLeast(50f * dp)
                SourceType.CHAT_BOX_WIDGET -> (h * 0.24f).coerceAtLeast(66f * dp)
                SourceType.IMAGE_LOGO -> (w * 0.24f).coerceAtLeast(46f * dp)
                SourceType.FRAME_EFFECT -> h * 0.92f
                SourceType.SCREEN_CAPTURE, SourceType.GAME_CAPTURE -> h * 0.86f
                else -> (h * 0.20f).coerceAtLeast(48f * dp)
            } * src.scale
            val cx = src.posX * w
            val cy = src.posY * h
            return RectF(cx - baseW / 2f, cy - baseH / 2f, cx + baseW / 2f, cy + baseH / 2f)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            sourceRects.clear()

            // Subtle Rule-of-Thirds studio framing grid
            canvas.drawLine(w / 3f, 0f, w / 3f, h, gridThirdsPaint)
            canvas.drawLine(w * 2f / 3f, 0f, w * 2f / 3f, h, gridThirdsPaint)
            canvas.drawLine(0f, h / 3f, w, h / 3f, gridThirdsPaint)
            canvas.drawLine(0f, h * 2f / 3f, w, h * 2f / 3f, gridThirdsPaint)

            // Crisp studio monitor bezel + viewfinder corner ticks
            canvas.drawRect(1f, 1f, w - 1f, h - 1f, stageBorderPaint)
            drawViewfinderBrackets(canvas, w, h)

            // Live Top-Right Monitor Spec Pill (ON AIR / STANDBY)
            drawMonitorStatusPill(canvas, w)

            if (workspace.layoutMode == CanvasLayoutMode.DUAL_LAYOUT) {
                canvas.drawLine(w / 2f, 0f, w / 2f, h, stageBorderPaint)
                drawMiniTag(canvas, "16:9", 8f * dp, 8f * dp)
                drawMiniTag(canvas, "9:16", w / 2f + 8f * dp, 8f * dp)
            }

            if (!workspace.clearDisplayEnabled) {
                val activeSources = workspace.activeScene?.sources
                    ?.filter { it.visible && it.type != SourceType.CAMERA }
                    ?.sortedBy { it.zIndex }
                    .orEmpty()

                for (src in activeSources) {
                    val rect = computeSourceRect(src, w, h)
                    sourceRects[src.id] = rect
                    drawSourceOverlay(canvas, src, rect)

                    if (src.id == workspace.selectedSourceId) {
                        drawRedSquareHandleSelection(canvas, src, rect)
                    }
                }
            }

            if (workspace.snapCenterXActive) {
                canvas.drawLine(w / 2f, 0f, w / 2f, h, guidePaint)
            }
            if (workspace.snapCenterYActive) {
                canvas.drawLine(0f, h / 2f, w, h / 2f, guidePaint)
            }

            if (workspace.effectiveMobileView) {
                drawMobileSafeZoneOverlay(canvas, w, h)
            }

            workspace.pollActiveQuestion?.let { q ->
                val pollRect = RectF(10f * dp, 10f * dp, w - 10f * dp, 42f * dp)
                canvas.drawRoundRect(pollRect, 8f * dp, 8f * dp, glassBgPaint)
                canvas.drawRoundRect(pollRect, 8f * dp, 8f * dp, selectedStrokePaint)
                titlePaint.textSize = 10.5f * dp
                canvas.drawText("POLLING · $q", pollRect.left + 10f * dp, pollRect.centerY() + 3.5f * dp, titlePaint)
            }
        }

        private fun drawViewfinderBrackets(canvas: Canvas, w: Float, h: Float) {
            val len = 12f * dp
            val inset = 6f * dp
            canvas.drawLine(inset, inset, inset + len, inset, bracketPaint)
            canvas.drawLine(inset, inset, inset, inset + len, bracketPaint)
            canvas.drawLine(w - inset - len, inset, w - inset, inset, bracketPaint)
            canvas.drawLine(w - inset, inset, w - inset, inset + len, bracketPaint)
            canvas.drawLine(inset, h - inset, inset + len, h - inset, bracketPaint)
            canvas.drawLine(inset, h - inset - len, inset, h - inset, bracketPaint)
            canvas.drawLine(w - inset - len, h - inset, w - inset, h - inset, bracketPaint)
            canvas.drawLine(w - inset, h - inset - len, w - inset, h - inset, bracketPaint)
        }

        private fun drawMonitorStatusPill(canvas: Canvas, w: Float) {
            // Top-Left: Broadcast ON AIR / STANDBY pill
            val statusLabel = if (isLiveNow) "ON AIR" else "STANDBY"
            badgeTextPaint.textSize = 8.5f * dp
            val leftW = badgeTextPaint.measureText(statusLabel) + 20f * dp
            val pillH = 18f * dp
            val leftRect = RectF(10f * dp, 10f * dp, 10f * dp + leftW, 10f * dp + pillH)
            canvas.drawRoundRect(leftRect, 9f * dp, 9f * dp, pillDarkPaint)
            canvas.drawRoundRect(leftRect, 9f * dp, 9f * dp, glassRimPaint)
            dotPaint.color = if (isLiveNow) crimson else emerald
            canvas.drawCircle(leftRect.left + 8f * dp, leftRect.centerY(), 3f * dp, dotPaint)
            canvas.drawText(statusLabel, leftRect.left + 15f * dp, leftRect.centerY() + 3f * dp, badgeTextPaint)

            // Top-Right: Format & Aspect badge (Android Broadcast Spec)
            val aspectLabel = when (workspace.layoutMode) {
                CanvasLayoutMode.PORTRAIT -> "9:16 · 60 FPS"
                CanvasLayoutMode.LANDSCAPE -> "16:9 · 60 FPS"
                CanvasLayoutMode.DUAL_LAYOUT -> "DUAL · 60 FPS"
            }
            val rightW = badgeTextPaint.measureText(aspectLabel) + 14f * dp
            val rightRect = RectF(w - rightW - 10f * dp, 10f * dp, w - 10f * dp, 10f * dp + pillH)
            canvas.drawRoundRect(rightRect, 9f * dp, 9f * dp, pillDarkPaint)
            canvas.drawRoundRect(rightRect, 9f * dp, 9f * dp, glassRimPaint)
            badgeTextPaint.color = cyan
            canvas.drawText(aspectLabel, rightRect.left + 7f * dp, rightRect.centerY() + 3f * dp, badgeTextPaint)
            badgeTextPaint.color = 0xFFFFFFFF.toInt()
        }

        /** Signature Cikoo crimson-red rectangular bounding box with subtle glow + 8 crisp square handles. */
        private fun drawRedSquareHandleSelection(canvas: Canvas, src: SceneSource, rect: RectF) {
            canvas.drawRect(rect, selectedGlowPaint)
            canvas.drawRect(rect, selectedStrokePaint)

            val half = 4.2f * dp
            val midX = rect.centerX()
            val midY = rect.centerY()
            val pts = arrayOf(
                rect.left to rect.top,
                midX to rect.top,
                rect.right to rect.top,
                rect.left to midY,
                rect.right to midY,
                rect.left to rect.bottom,
                midX to rect.bottom,
                rect.right to rect.bottom,
            )
            for ((px, py) in pts) {
                val sq = RectF(px - half, py - half, px + half, py + half)
                canvas.drawRect(sq, handleFillPaint)
                canvas.drawRect(sq, handleBorderPaint)
            }

            val lockTxt = if (src.locked) " · Locked" else ""
            val tagText = "${src.name} · ${(src.scale * 100).toInt()}%$lockTxt"
            badgeTextPaint.textSize = 8.8f * dp
            val tagW = badgeTextPaint.measureText(tagText) + 12f * dp
            val tagH = 17f * dp
            val tagTop = (rect.top - tagH - 4f * dp).coerceAtLeast(32f * dp)
            val tagRect = RectF(rect.left, tagTop, rect.left + tagW, tagTop + tagH)
            canvas.drawRoundRect(tagRect, 4f * dp, 4f * dp, pillRosePaint)
            canvas.drawText(tagText, tagRect.left + 6f * dp, tagRect.centerY() + 3f * dp, badgeTextPaint)
        }

        private fun drawSourceOverlay(canvas: Canvas, src: SceneSource, rect: RectF) {
            val saved = canvas.save()
            canvas.clipRect(rect)
            val responsiveTitle = minOf(11.5f * dp, rect.width() * 0.068f).coerceAtLeast(8.5f * dp)
            when (src.type) {
                SourceType.SCREEN_CAPTURE, SourceType.GAME_CAPTURE -> {
                    canvas.drawRect(rect, subtleLayerBgPaint)
                    canvas.drawRect(rect, glassRimPaint)
                    // Clean bottom-left GPU capture badge (stays out of upper overlays!)
                    val capTag = "${src.name} · GPU Zero-Copy"
                    captionPaint.textSize = (responsiveTitle * 0.78f).coerceAtLeast(7.8f * dp)
                    val tagW = captionPaint.measureText(capTag) + 14f * dp
                    val tagRect = RectF(rect.left + 8f * dp, rect.bottom - 24f * dp, rect.left + 8f * dp + tagW, rect.bottom - 6f * dp)
                    canvas.drawRoundRect(tagRect, 9f * dp, 9f * dp, pillDarkPaint)
                    dotPaint.color = cyan
                    canvas.drawCircle(tagRect.left + 7f * dp, tagRect.centerY(), 2.5f * dp, dotPaint)
                    captionPaint.color = 0xFFE2E8F0.toInt()
                    canvas.drawText(capTag, tagRect.left + 13f * dp, tagRect.centerY() + 2.8f * dp, captionPaint)
                    captionPaint.color = 0xFF94A3B8.toInt()
                }
                SourceType.LIVE_GOAL_WIDGET -> {
                    canvas.drawRoundRect(rect, 10f * dp, 10f * dp, glassBgPaint)
                    canvas.drawRoundRect(rect, 10f * dp, 10f * dp, glassRimPaint)

                    // Neon top strip
                    neonBarPaint.shader = LinearGradient(
                        rect.left, rect.top, rect.right, rect.top,
                        intArrayOf(cyan, indigo, crimson),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                    canvas.drawRect(rect.left, rect.top, rect.right, rect.top + 2.5f * dp, neonBarPaint)

                    val goal = workspace.monetizationGoal
                    val pad = 10f * dp
                    titlePaint.textSize = responsiveTitle
                    val pctText = "${(goal.progress * 100).toInt()}%"
                    canvas.drawText(
                        "${goal.title} · ${goal.currentCount}/${goal.targetCount} ${goal.giftName}",
                        rect.left + pad,
                        rect.top + responsiveTitle + 8f * dp,
                        titlePaint,
                    )
                    captionPaint.textSize = (responsiveTitle * 0.85f).coerceAtLeast(8f * dp)
                    captionPaint.color = cyan
                    val pctW = captionPaint.measureText(pctText)
                    canvas.drawText(pctText, rect.right - pad - pctW, rect.top + responsiveTitle + 8f * dp, captionPaint)
                    captionPaint.color = 0xFF94A3B8.toInt()

                    val barL = rect.left + pad
                    val barR = rect.right - pad
                    val barT = rect.bottom - 13f * dp
                    val barB = rect.bottom - 6.5f * dp
                    canvas.drawRoundRect(RectF(barL, barT, barR, barB), 4f * dp, 4f * dp, progressTrackPaint)
                    val fillR = barL + (barR - barL) * goal.progress.coerceAtLeast(0.10f)
                    canvas.drawRoundRect(RectF(barL, barT, fillR, barB), 4f * dp, 4f * dp, neonBarPaint)
                }
                SourceType.TEXT_OVERLAY -> {
                    // Pro broadcast Lower-Third graphic!
                    canvas.drawRoundRect(rect, 10f * dp, 10f * dp, glassBgPaint)
                    canvas.drawRoundRect(rect, 10f * dp, 10f * dp, glassRimPaint)
                    neonBarPaint.shader = LinearGradient(
                        rect.left, rect.top, rect.left, rect.bottom,
                        crimson, cyan, Shader.TileMode.CLAMP,
                    )
                    canvas.drawRoundRect(
                        RectF(rect.left + 4f * dp, rect.top + 5f * dp, rect.left + 7.5f * dp, rect.bottom - 5f * dp),
                        2f * dp,
                        2f * dp,
                        neonBarPaint,
                    )
                    titlePaint.textSize = minOf(12f * dp * src.scale, rect.width() * 0.072f).coerceIn(8.5f * dp, 19f * dp)
                    val label = src.contentText.ifBlank { src.name }
                    canvas.drawText(label, rect.left + 14f * dp, rect.centerY() + 1f * dp, titlePaint)
                    captionPaint.textSize = (titlePaint.textSize * 0.72f).coerceAtLeast(7.5f * dp)
                    captionPaint.color = cyan
                    canvas.drawText("LIVE BROADCAST · $hostName", rect.left + 14f * dp, rect.bottom - 6f * dp, captionPaint)
                    captionPaint.color = 0xFF94A3B8.toInt()
                }
                SourceType.CHAT_BOX_WIDGET -> {
                    canvas.drawRoundRect(rect, 10f * dp, 10f * dp, glassBgPaint)
                    canvas.drawRoundRect(rect, 10f * dp, 10f * dp, glassRimPaint)
                    var y = rect.top + 15f * dp
                    val recent = chatPreview.takeLast(3)
                    captionPaint.textSize = minOf(10f * dp, rect.width() * 0.06f).coerceAtLeast(8f * dp)
                    if (recent.isEmpty()) {
                        captionPaint.color = cyan
                        canvas.drawText("LIVE Chat Overlay", rect.left + 9f * dp, y, captionPaint)
                    } else {
                        for (c in recent) {
                            captionPaint.color = SorotColors.TextPrimary
                            canvas.drawText("${c.authorName}: ${c.body.take(24)}", rect.left + 9f * dp, y, captionPaint)
                            y += 14f * dp
                        }
                    }
                    captionPaint.color = 0xFF94A3B8.toInt()
                }
                SourceType.FRAME_EFFECT -> {
                    canvas.drawRect(rect, selectedStrokePaint)
                }
                else -> {
                    canvas.drawRoundRect(rect, 8f * dp, 8f * dp, glassBgPaint)
                    canvas.drawRoundRect(rect, 8f * dp, 8f * dp, glassRimPaint)
                    titlePaint.textSize = responsiveTitle
                    canvas.drawText(src.name, rect.left + 10f * dp, rect.centerY() + 4f * dp, titlePaint)
                }
            }
            canvas.restoreToCount(saved)
        }

        private fun drawMobileSafeZoneOverlay(canvas: Canvas, w: Float, h: Float) {
            val safeRect = RectF(w * 0.06f, h * 0.13f, w * 0.94f, h * 0.76f)
            canvas.drawRoundRect(safeRect, 10f * dp, 10f * dp, safeZonePaint)
            drawMiniTag(canvas, "Safe Zone · $hostName", safeRect.left + 6f * dp, safeRect.top + 6f * dp)
        }

        private fun drawMiniTag(canvas: Canvas, text: String, x: Float, y: Float) {
            captionPaint.textSize = 9.5f * dp
            val tw = captionPaint.measureText(text) + 12f * dp
            val rect = RectF(x, y, x + tw, y + 18f * dp)
            canvas.drawRoundRect(rect, 9f * dp, 9f * dp, pillDarkPaint)
            canvas.drawRoundRect(rect, 9f * dp, 9f * dp, glassRimPaint)
            captionPaint.color = 0xFFFFFFFF.toInt()
            canvas.drawText(text, rect.left + 6f * dp, rect.centerY() + 3.2f * dp, captionPaint)
            captionPaint.color = 0xFF94A3B8.toInt()
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (width <= 0 || height <= 0) return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val hit = sourceRects.entries.lastOrNull { (_, r) -> r.contains(event.x, event.y) }
                    if (hit != null) {
                        val source = workspace.activeScene?.sources?.firstOrNull { it.id == hit.key }
                        callbacks?.onSelectSource(hit.key)
                        lastTouchX = event.x
                        lastTouchY = event.y
                        val cornerDist = minOf(
                            hypot((event.x - hit.value.right).toDouble(), (event.y - hit.value.bottom).toDouble()),
                            hypot((event.x - hit.value.left).toDouble(), (event.y - hit.value.top).toDouble()),
                            hypot((event.x - hit.value.right).toDouble(), (event.y - hit.value.top).toDouble()),
                            hypot((event.x - hit.value.left).toDouble(), (event.y - hit.value.bottom).toDouble()),
                        )
                        if (cornerDist < 24.0 * dp && source != null && !source.locked) {
                            resizingSourceId = hit.key
                            initialScale = source.scale
                            initialDist = hypot(
                                (event.x - hit.value.centerX()).toDouble(),
                                (event.y - hit.value.centerY()).toDouble(),
                            ).toFloat().coerceAtLeast(16f * dp)
                        } else {
                            draggingSourceId = hit.key
                        }
                        parent?.requestDisallowInterceptTouchEvent(true)
                        return true
                    } else {
                        callbacks?.onSelectSource(null)
                        return true
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    val resizeId = resizingSourceId
                    if (resizeId != null) {
                        val rect = sourceRects[resizeId]
                        if (rect != null) {
                            val dist = hypot(
                                (event.x - rect.centerX()).toDouble(),
                                (event.y - rect.centerY()).toDouble(),
                            ).toFloat().coerceAtLeast(12f * dp)
                            val newScale = initialScale * (dist / initialDist)
                            callbacks?.onResizeSource(resizeId, newScale)
                        }
                        return true
                    }
                    val dragId = draggingSourceId
                    if (dragId != null) {
                        val dx = (event.x - lastTouchX) / width.toFloat()
                        val dy = (event.y - lastTouchY) / height.toFloat()
                        lastTouchX = event.x
                        lastTouchY = event.y
                        callbacks?.onMoveSource(dragId, dx, dy)
                        return true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    draggingSourceId = null
                    resizingSourceId = null
                    callbacks?.onDragFinished()
                    parent?.requestDisallowInterceptTouchEvent(false)
                }
            }
            return super.onTouchEvent(event)
        }
    }
}
