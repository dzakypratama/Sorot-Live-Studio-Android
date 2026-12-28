package com.sorot.studio.feature.prelive.studio

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ScreenShare
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import com.sorot.studio.core.designsystem.R as DesignR
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.core.designsystem.theme.SorotMonoStyles
import com.sorot.studio.core.domain.model.CanvasLayoutMode
import com.sorot.studio.core.domain.model.MonetizationGoal
import com.sorot.studio.core.domain.model.SceneSource
import com.sorot.studio.core.domain.model.SceneTransitionType
import com.sorot.studio.core.domain.model.SourceType
import com.sorot.studio.core.domain.model.StudioScene
import com.sorot.studio.core.domain.model.StudioWorkspaceState
import kotlin.math.roundToInt

@Composable
fun InteractiveStudioCanvas(
    workspace: StudioWorkspaceState,
    onSelectSource: (String?) -> Unit,
    onMoveSource: (String, Float, Float) -> Unit,
    onResizeSource: (String, Float) -> Unit = { _, _ -> },
    onDragFinished: () -> Unit = {},
    onToggleMobileView: () -> Unit = {},
    onToggleClearDisplay: () -> Unit = {},
    cameraPreviewSlot: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeScene = workspace.activeScene

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SorotColors.BgCanvas)
            .clickable { onSelectSource(null) },
        contentAlignment = Alignment.Center,
    ) {
        when (workspace.layoutMode) {
            CanvasLayoutMode.PORTRAIT -> {
                StudioStageFrame(
                    aspectRatio = 9f / 16f,
                    scene = activeScene,
                    selectedSourceId = workspace.selectedSourceId,
                    monetizationGoal = workspace.monetizationGoal,
                    liveTopic = workspace.liveTopic,
                    showMobileViewOverlay = workspace.effectiveMobileView,
                    clearDisplay = workspace.clearDisplayEnabled,
                    snapCenterX = workspace.snapCenterXActive,
                    snapCenterY = workspace.snapCenterYActive,
                    directorModeEnabled = workspace.directorModeEnabled,
                    drawModeEnabled = workspace.drawModeEnabled,
                    pollQuestion = workspace.pollActiveQuestion,
                    treasureBoxActive = workspace.treasureBoxActive,
                    onSelectSource = onSelectSource,
                    onMoveSource = onMoveSource,
                    onResizeSource = onResizeSource,
                    onDragFinished = onDragFinished,
                    cameraPreviewSlot = cameraPreviewSlot,
                    modifier = Modifier.fillMaxHeight().padding(vertical = 8.dp),
                )
            }

            CanvasLayoutMode.LANDSCAPE -> {
                StudioStageFrame(
                    aspectRatio = 16f / 9f,
                    scene = activeScene,
                    selectedSourceId = workspace.selectedSourceId,
                    monetizationGoal = workspace.monetizationGoal,
                    liveTopic = workspace.liveTopic,
                    showMobileViewOverlay = workspace.effectiveMobileView,
                    clearDisplay = workspace.clearDisplayEnabled,
                    snapCenterX = workspace.snapCenterXActive,
                    snapCenterY = workspace.snapCenterYActive,
                    directorModeEnabled = workspace.directorModeEnabled,
                    drawModeEnabled = workspace.drawModeEnabled,
                    pollQuestion = workspace.pollActiveQuestion,
                    treasureBoxActive = workspace.treasureBoxActive,
                    onSelectSource = onSelectSource,
                    onMoveSource = onMoveSource,
                    onResizeSource = onResizeSource,
                    onDragFinished = onDragFinished,
                    cameraPreviewSlot = cameraPreviewSlot,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                )
            }

            CanvasLayoutMode.DUAL_LAYOUT -> {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1.35f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "LANDSCAPE 16:9",
                            style = SorotMonoStyles.TelemetryCompact,
                            color = SorotColors.AccentSecondary,
                        )
                        StudioStageFrame(
                            aspectRatio = 16f / 9f,
                            scene = activeScene,
                            selectedSourceId = workspace.selectedSourceId,
                            monetizationGoal = workspace.monetizationGoal,
                            liveTopic = workspace.liveTopic,
                            showMobileViewOverlay = false,
                            clearDisplay = workspace.clearDisplayEnabled,
                            snapCenterX = workspace.snapCenterXActive,
                            snapCenterY = workspace.snapCenterYActive,
                            directorModeEnabled = workspace.directorModeEnabled,
                            drawModeEnabled = workspace.drawModeEnabled,
                            pollQuestion = workspace.pollActiveQuestion,
                            treasureBoxActive = workspace.treasureBoxActive,
                            onSelectSource = onSelectSource,
                            onMoveSource = onMoveSource,
                            onResizeSource = onResizeSource,
                            onDragFinished = onDragFinished,
                            cameraPreviewSlot = cameraPreviewSlot,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(0.85f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "PORTRAIT 9:16",
                            style = SorotMonoStyles.TelemetryCompact,
                            color = SorotColors.AccentPrimary,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .aspectRatio(9f / 16f, matchHeightConstraintsFirst = true)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(SorotColors.BgSurface, SorotColors.BgCanvas),
                                    ),
                                )
                                .border(1.dp, SorotColors.AccentPrimary.copy(alpha = 0.7f), RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(6.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.PhoneAndroid,
                                    contentDescription = null,
                                    tint = SorotColors.AccentPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text("Dual 9:16", style = MaterialTheme.typography.labelSmall, color = SorotColors.TextPrimary)
                                Text(activeScene?.name.orEmpty(), style = SorotMonoStyles.TelemetryCompact, color = SorotColors.TextSecondary)
                            }
                        }
                    }
                }
            }
        }

        // Floating Canvas Toggles (Top-Right): Mobile View & Clear Display
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FloatingCanvasToggle(
                icon = Icons.Rounded.PhoneAndroid,
                label = "Mobile View",
                active = workspace.effectiveMobileView,
                enabled = workspace.isMobileViewAllowed,
                onClick = onToggleMobileView,
            )
            FloatingCanvasToggle(
                icon = Icons.Rounded.CleaningServices,
                label = "Clear Display",
                active = workspace.clearDisplayEnabled,
                enabled = true,
                onClick = onToggleClearDisplay,
            )
        }
    }
}

@Composable
private fun FloatingCanvasToggle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(
                when {
                    active -> SorotColors.AccentSecondary.copy(alpha = 0.22f)
                    !enabled -> SorotColors.BgWorkspace.copy(alpha = 0.72f)
                    else -> SorotColors.BgSurface.copy(alpha = 0.88f)
                },
            )
            .border(
                1.dp,
                when {
                    active -> SorotColors.AccentSecondary
                    else -> SorotColors.BorderSubtle
                },
                RoundedCornerShape(4.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = when {
                active -> SorotColors.AccentSecondary
                !enabled -> SorotColors.SlateMuted
                else -> SorotColors.TextPrimary
            },
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = label,
            style = SorotMonoStyles.TelemetryCompact,
            color = if (enabled) SorotColors.TextPrimary else SorotColors.SlateMuted,
        )
    }
}

@Composable
private fun StudioStageFrame(
    aspectRatio: Float,
    scene: StudioScene?,
    selectedSourceId: String?,
    monetizationGoal: MonetizationGoal,
    liveTopic: String,
    showMobileViewOverlay: Boolean,
    clearDisplay: Boolean,
    snapCenterX: Boolean,
    snapCenterY: Boolean,
    directorModeEnabled: Boolean,
    drawModeEnabled: Boolean = false,
    pollQuestion: String? = null,
    treasureBoxActive: Boolean = false,
    onSelectSource: (String?) -> Unit,
    onMoveSource: (String, Float, Float) -> Unit,
    onResizeSource: (String, Float) -> Unit,
    onDragFinished: () -> Unit,
    cameraPreviewSlot: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val frameShape = if (showMobileViewOverlay) RoundedCornerShape(22.dp) else RoundedCornerShape(4.dp)
    val frameBorder = when {
        showMobileViewOverlay -> BorderStroke(2.dp, SorotColors.TextPrimary.copy(alpha = 0.8f))
        directorModeEnabled -> BorderStroke(1.dp, SorotColors.AccentSecondary)
        else -> BorderStroke(1.dp, SorotColors.BorderSubtle)
    }

    Surface(
        modifier = modifier.aspectRatio(aspectRatio, matchHeightConstraintsFirst = aspectRatio < 1f),
        shape = frameShape,
        color = SorotColors.BgCanvas,
        border = frameBorder,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val canvasWidthPx = with(LocalDensity.current) { maxWidth.toPx().coerceAtLeast(1f) }
            val canvasHeightPx = with(LocalDensity.current) { maxHeight.toPx().coerceAtLeast(1f) }

            val hasVisibleCamera = scene?.sources?.any { it.type == SourceType.CAMERA && it.visible } ?: true
            if (hasVisibleCamera) {
                cameraPreviewSlot()
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SorotColors.BgWorkspace),
                )
            }

            // Magnetic Snap-to-Center Guidelines (hidden when Clear Display is ON)
            if (!clearDisplay && snapCenterX) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(SorotColors.AccentSecondary),
                )
            }
            if (!clearDisplay && snapCenterY) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .height(1.dp)
                        .fillMaxWidth()
                        .background(SorotColors.AccentSecondary),
                )
            }

            // Scene Transition Animated Sources
            AnimatedContent(
                targetState = scene,
                transitionSpec = {
                    when (targetState?.transition ?: SceneTransitionType.FADE) {
                        SceneTransitionType.FADE -> fadeIn() togetherWith fadeOut()
                        SceneTransitionType.SLIDE -> slideInHorizontally { it / 3 } togetherWith slideOutHorizontally { -it / 3 }
                        SceneTransitionType.CUT -> fadeIn(androidx.compose.animation.core.snap()) togetherWith
                            fadeOut(androidx.compose.animation.core.snap())
                    }
                },
                label = "scene_transition",
            ) { currentScene ->
                Box(modifier = Modifier.fillMaxSize()) {
                    currentScene?.sources
                        ?.sortedBy { it.zIndex }
                        ?.filter { it.visible && it.type != SourceType.CAMERA }
                        ?.forEach { source ->
                            DraggableBoundingBoxSource(
                                source = source,
                                selected = !clearDisplay && source.id == selectedSourceId,
                                monetizationGoal = monetizationGoal,
                                canvasWidthPx = canvasWidthPx,
                                canvasHeightPx = canvasHeightPx,
                                onSelect = { onSelectSource(source.id) },
                                onDragDelta = { dxPx, dyPx ->
                                    onMoveSource(source.id, dxPx / canvasWidthPx, dyPx / canvasHeightPx)
                                },
                                onResizeDelta = { deltaScale ->
                                    onResizeSource(source.id, source.scale + deltaScale)
                                },
                                onDragEnd = onDragFinished,
                            )
                        }
                }
            }

            if (showMobileViewOverlay) {
                MobileViewerSafeZoneOverlay(liveTopic = liveTopic)
            }

            // Interactive Poll Overlay Card when Poll tool is active
            if (pollQuestion != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                        .width(175.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(SorotColors.BgSurface.copy(alpha = 0.92f))
                        .border(1.dp, SorotColors.AccentSecondary, RoundedCornerShape(6.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("LIVE POLL", style = SorotMonoStyles.TelemetryCompact, color = SorotColors.AccentSecondary)
                    Text(pollQuestion, style = MaterialTheme.typography.labelSmall, color = SorotColors.TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(SorotColors.AccentPrimary.copy(alpha = 0.25f))
                                .padding(vertical = 3.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text("Ya 68%", style = SorotMonoStyles.TelemetryCompact, color = Color.White) }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(SorotColors.BgSurfaceHover)
                                .padding(vertical = 3.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text("Tidak 32%", style = SorotMonoStyles.TelemetryCompact, color = SorotColors.TextSecondary) }
                    }
                }
            }

            // Treasure Box Countdown Pill when active
            if (treasureBoxActive) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(SorotColors.StatusWarn.copy(alpha = 0.92f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                    Text("Treasure Box 02:59", style = SorotMonoStyles.TelemetryCompact, color = Color.Black)
                }
            }

            // Freehand Draw Mode Layer when Draw tool is active
            if (drawModeEnabled) {
                val drawPoints = remember { mutableStateListOf<List<Offset>>() }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { start -> drawPoints.add(listOf(start)) },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val lastIdx = drawPoints.lastIndex
                                    if (lastIdx >= 0) {
                                        drawPoints[lastIdx] = drawPoints[lastIdx] + change.position
                                    }
                                },
                            )
                        },
                ) {
                    drawPoints.forEach { stroke ->
                        if (stroke.size >= 2) {
                            val path = Path().apply {
                                moveTo(stroke.first().x, stroke.first().y)
                                stroke.drop(1).forEach { pt -> lineTo(pt.x, pt.y) }
                            }
                            drawPath(
                                path = path,
                                color = SorotColors.AccentPrimary,
                                style = Stroke(width = 6f, cap = StrokeCap.Round),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DraggableBoundingBoxSource(
    source: SceneSource,
    selected: Boolean,
    monetizationGoal: MonetizationGoal,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    onSelect: () -> Unit,
    onDragDelta: (Float, Float) -> Unit,
    onResizeDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val offsetX = ((source.posX - 0.5f) * canvasWidthPx * 0.78f).roundToInt()
    val offsetY = ((source.posY - 0.5f) * canvasHeightPx * 0.78f).roundToInt()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX, offsetY) }
                .border(
                    width = if (selected) 1.5.dp else 0.dp,
                    color = if (selected) SorotColors.AccentPrimary else Color.Transparent,
                    shape = RoundedCornerShape(4.dp),
                )
                .clickable { onSelect() }
                .pointerInput(source.id, source.locked) {
                    if (!source.locked) {
                        detectDragGestures(
                            onDragStart = { onSelect() },
                            onDragEnd = { onDragEnd() },
                            onDragCancel = { onDragEnd() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                onDragDelta(dragAmount.x, dragAmount.y)
                            },
                        )
                    }
                }
                .padding(6.dp),
        ) {
            when (source.type) {
                SourceType.TEXT_OVERLAY -> {
                    Box(
                        modifier = Modifier
                            .widthIn(max = (210 * source.scale).coerceIn(130f, 260f).dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xCC101116))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = source.contentText.ifBlank { source.name },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = (12.5f * source.scale).coerceIn(10f, 20f).sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = SorotColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                SourceType.LIVE_GOAL_WIDGET -> {
                    Column(
                        modifier = Modifier
                            .width((178 * source.scale).coerceIn(140f, 230f).dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xD9161822))
                            .border(1.dp, SorotColors.BorderSubtle, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = SorotColors.StatusWarn,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = monetizationGoal.title,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = SorotColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${monetizationGoal.currentCount}/${monetizationGoal.targetCount}",
                                style = SorotMonoStyles.TelemetryCompact,
                                color = SorotColors.AccentSecondary,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { monetizationGoal.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = SorotColors.AccentPrimary,
                            trackColor = Color(0xFF2B2D38),
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                        )
                    }
                }

                SourceType.IMAGE_LOGO -> {
                    val logoSize = (54 * source.scale).coerceIn(32f, 118f).dp
                    Box(
                        modifier = Modifier
                            .size(logoSize)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.42f))
                            .padding(4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = DesignR.drawable.ic_brand_logo_transparent),
                            contentDescription = source.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                SourceType.CHAT_BOX_WIDGET -> {
                    Column(
                        modifier = Modifier
                            .width((155 * source.scale).coerceIn(120f, 220f).dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.56f))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.ChatBubble, contentDescription = null, tint = SorotColors.AccentSecondary, modifier = Modifier.size(11.dp))
                            Text("LIVE Chat Overlay", style = MaterialTheme.typography.labelSmall, color = SorotColors.AccentSecondary)
                        }
                        Text("Dina: Mantap setup-nya!", style = MaterialTheme.typography.bodySmall, color = SorotColors.TextPrimary)
                    }
                }

                SourceType.GAME_CAPTURE -> {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(SorotColors.BgSurfaceHover.copy(alpha = 0.90f))
                            .border(1.dp, SorotColors.BorderSubtle, RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = SorotColors.AccentPrimary, modifier = Modifier.size(16.dp))
                        Text(source.name, style = MaterialTheme.typography.labelSmall, color = SorotColors.TextPrimary)
                    }
                }

                SourceType.SCREEN_CAPTURE -> {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(SorotColors.BgSurfaceHover.copy(alpha = 0.90f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ScreenShare, contentDescription = null, tint = SorotColors.AccentSecondary, modifier = Modifier.size(15.dp))
                        Text(source.name, style = MaterialTheme.typography.labelSmall, color = SorotColors.TextPrimary)
                    }
                }

                SourceType.BROWSER_SOURCE -> {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(SorotColors.BgSurface.copy(alpha = 0.88f))
                            .border(1.dp, SorotColors.AccentSecondary.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Language, contentDescription = null, tint = SorotColors.AccentSecondary, modifier = Modifier.size(15.dp))
                        Text(source.name, style = MaterialTheme.typography.labelSmall, color = SorotColors.TextPrimary)
                    }
                }

                SourceType.FRAME_EFFECT -> {
                    Box(
                        modifier = Modifier
                            .size((110 * source.scale).coerceIn(72f, 180f).dp)
                            .border(2.dp, SorotColors.AccentPrimary, RoundedCornerShape(10.dp)),
                    )
                }

                SourceType.CAMERA -> Unit
            }

            // 8 Interactive Resize Handles (4 Corners + 4 Mid-Edges) when selected
            if (selected) {
                val handleAlignments = listOf(
                    Alignment.TopStart,
                    Alignment.TopCenter,
                    Alignment.TopEnd,
                    Alignment.CenterStart,
                    Alignment.CenterEnd,
                    Alignment.BottomStart,
                    Alignment.BottomCenter,
                    Alignment.BottomEnd,
                )
                handleAlignments.forEach { align ->
                    Box(
                        modifier = Modifier
                            .align(align)
                            .size(8.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(SorotColors.TextPrimary)
                            .border(1.dp, SorotColors.AccentPrimary, RoundedCornerShape(2.dp))
                            .pointerInput(source.id, align, source.locked) {
                                if (!source.locked) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val delta = (dragAmount.x + dragAmount.y) / 280f
                                        onResizeDelta(delta)
                                    }
                                }
                            },
                    )
                }
            }

            if (source.locked) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Terkunci",
                    tint = SorotColors.StatusWarn,
                    modifier = Modifier.align(Alignment.TopEnd).size(12.dp),
                )
            }
        }
    }
}

@Composable
private fun MobileViewerSafeZoneOverlay(liveTopic: String) {
    Box(modifier = Modifier.fillMaxSize().padding(10.dp)) {
        // Top viewer profile safe-zone
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.52f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(SorotColors.BgSurfaceHover),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = "Host Avatar",
                        tint = SorotColors.TextPrimary,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Text(liveTopic.take(16), style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(SorotColors.AccentPrimary.copy(alpha = 0.9f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text("SAFE ZONE", style = SorotMonoStyles.TelemetryCompact, color = Color.White)
            }
        }

        // Bottom-left viewer chat safe-zone + bottom-right like/gift/share buttons
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.42f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text("Zona Chat Penonton (HP)", style = SorotMonoStyles.TelemetryCompact, color = SorotColors.AccentSecondary)
                Text("• Penonton_01: Halo kak!", style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                SafeZoneIconCircle(Icons.Rounded.CardGiftcard, SorotColors.AccentPrimary)
                SafeZoneIconCircle(Icons.Rounded.Share, Color.Black.copy(alpha = 0.55f))
                SafeZoneIconCircle(Icons.Rounded.Favorite, Color.Black.copy(alpha = 0.55f))
            }
        }
    }
}

@Composable
private fun SafeZoneIconCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    bg: Color,
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
    }
}
