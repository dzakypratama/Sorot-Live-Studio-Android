package com.sorot.studio.feature.prelive.studio

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sorot.studio.core.common.SorotFormatters
import com.sorot.studio.core.designsystem.R as DesignR
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.core.designsystem.theme.SorotMonoStyles
import com.sorot.studio.core.domain.model.AudioChannelId
import com.sorot.studio.core.domain.model.CanvasLayoutMode
import com.sorot.studio.core.domain.model.LiveComment
import com.sorot.studio.core.domain.model.MultiGuestLayout
import com.sorot.studio.core.domain.model.SourceType
import com.sorot.studio.core.domain.model.StudioScene
import com.sorot.studio.core.domain.model.StudioWorkspaceState
import com.sorot.studio.core.domain.state.StudioWorkspaceController
import java.util.Locale

private enum class QuickToolModal {
    NONE,
    SOUND_EFFECTS,
    WIDGETS,
    CO_HOST,
    AUDIO_MIXER_FULL,
}

@Composable
fun TikTokLiveStudioShell(
    workspace: StudioWorkspaceState,
    controller: StudioWorkspaceController,
    isLive: Boolean,
    elapsedSeconds: Long,
    title: String,
    category: String,
    thumbnailUri: String? = null,
    isMicMuted: Boolean,
    comments: List<LiveComment>,
    chatDraft: String,
    onChatDraftChanged: (String) -> Unit,
    onSendChat: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleMic: () -> Unit,
    onEditLiveInfo: () -> Unit,
    onOpenSettings: () -> Unit,
    onPrimaryLiveCta: () -> Unit,
    cameraPreviewSlot: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    var leftPanelOpen by remember { mutableStateOf(true) }
    var rightPanelOpen by remember { mutableStateOf(true) }
    var activeModal by remember { mutableStateOf(QuickToolModal.NONE) }
    var rightTopSplitRatio by remember { mutableFloatStateOf(0.42f) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(SorotColors.BgWorkspace)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val isWideWorkstation = maxWidth >= 720.dp
        var mobileLeftDrawer by remember { mutableStateOf(false) }
        var mobileRightDrawer by remember { mutableStateOf(false) }

        Column(modifier = Modifier.fillMaxSize()) {
            // [A] TOP NAVIGATION BAR (44dp)
            StudioTopNavBar(
                isLive = isLive,
                drawModeEnabled = workspace.drawModeEnabled,
                pollActive = workspace.pollActiveQuestion != null,
                treasureBoxActive = workspace.treasureBoxActive,
                onToggleLeftPanel = {
                    if (isWideWorkstation) leftPanelOpen = !leftPanelOpen else {
                        mobileLeftDrawer = !mobileLeftDrawer
                        if (mobileLeftDrawer) mobileRightDrawer = false
                    }
                },
                onToggleRightPanel = {
                    if (isWideWorkstation) rightPanelOpen = !rightPanelOpen else {
                        mobileRightDrawer = !mobileRightDrawer
                        if (mobileRightDrawer) mobileLeftDrawer = false
                    }
                },
                onOpenSoundEffects = { activeModal = QuickToolModal.SOUND_EFFECTS },
                onOpenWidgets = { activeModal = QuickToolModal.WIDGETS },
                onOpenCoHost = { activeModal = QuickToolModal.CO_HOST },
                onTogglePoll = { controller.togglePoll() },
                onToggleTreasureBox = { controller.toggleTreasureBox() },
                onToggleDraw = { controller.toggleDrawMode() },
                onOpenSettings = onOpenSettings,
            )
            HorizontalDivider(thickness = 1.dp, color = SorotColors.BorderSubtle)

            // Optional studio notice banner
            workspace.noticeBanner?.let { msg ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SorotColors.BgSurfaceHover)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(msg, style = SorotMonoStyles.TelemetryCompact, color = SorotColors.AccentSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    IconButton(onClick = controller::dismissNotice, modifier = Modifier.size(20.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = SorotColors.TextSecondary, modifier = Modifier.size(13.dp))
                    }
                }
            }

            // MIDDLE 3-COLUMN WORKSPACE ([B] LEFT | [C] CENTER | [D] RIGHT)
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // [B] LEFT PRODUCTION PANEL (Desktop / Landscape / Tablet)
                    if (isWideWorkstation && leftPanelOpen) {
                        LeftProductionPanel(
                            workspace = workspace,
                            controller = controller,
                            onToggleMic = onToggleMic,
                            modifier = Modifier.width(276.dp).fillMaxHeight(),
                        )
                        VerticalDivider(thickness = 1.dp, color = SorotColors.BorderSubtle)
                    }

                    // [C] CENTER WORKSPACE (LIVE Info Header + Canvas Viewport + Bottom Control Bar)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(SorotColors.BgWorkspace),
                    ) {
                        // C1: LIVE Info Header (56dp)
                        LiveInfoHeaderBar(
                            title = title,
                            category = category,
                            thumbnailUri = thumbnailUri,
                            onEditClick = onEditLiveInfo,
                        )
                        HorizontalDivider(thickness = 1.dp, color = SorotColors.BorderSubtle)

                        // C2: Canvas Viewport (#000000)
                        InteractiveStudioCanvas(
                            workspace = workspace,
                            onSelectSource = controller::selectSource,
                            onMoveSource = controller::moveSource,
                            onResizeSource = controller::resizeSource,
                            onDragFinished = controller::clearSnapGuides,
                            onToggleMobileView = { controller.toggleMobileView() },
                            onToggleClearDisplay = controller::toggleClearDisplay,
                            cameraPreviewSlot = cameraPreviewSlot,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        )

                        HorizontalDivider(thickness = 1.dp, color = SorotColors.BorderSubtle)

                        // C3: Bottom Control Bar (60dp)
                        BottomBroadcastControlBar(
                            isLive = isLive,
                            isMicMuted = isMicMuted,
                            isRecording = workspace.recording.isRecording,
                            onSwitchCamera = onSwitchCamera,
                            onToggleMic = onToggleMic,
                            onOpenMixer = { activeModal = QuickToolModal.AUDIO_MIXER_FULL },
                            onToggleRecord = controller::toggleRecording,
                            onScreenshot = controller::takeScreenshot,
                            onHighlight = { controller.captureHighlight(elapsedSeconds) },
                            onPrimaryCta = onPrimaryLiveCta,
                        )
                    }

                    // [D] RIGHT AUDIENCE & INTERACTION PANEL (Desktop / Landscape / Tablet)
                    if (isWideWorkstation && rightPanelOpen) {
                        VerticalDivider(thickness = 1.dp, color = SorotColors.BorderSubtle)
                        RightAudiencePanel(
                            workspace = workspace,
                            comments = comments,
                            chatDraft = chatDraft,
                            topSplitRatio = rightTopSplitRatio,
                            onSplitRatioChange = { rightTopSplitRatio = it.coerceIn(0.22f, 0.72f) },
                            onChatDraftChanged = onChatDraftChanged,
                            onSendChat = onSendChat,
                            modifier = Modifier.width(308.dp).fillMaxHeight(),
                        )
                    }
                }

                // Collapsible Slide-Over Drawers for Narrow Portrait Phones
                if (!isWideWorkstation && mobileLeftDrawer) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        LeftProductionPanel(
                            workspace = workspace,
                            controller = controller,
                            onToggleMic = onToggleMic,
                            modifier = Modifier
                                .width(284.dp)
                                .fillMaxHeight()
                                .border(1.dp, SorotColors.BorderSubtle),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Color.Black.copy(alpha = 0.55f))
                                .clickable { mobileLeftDrawer = false },
                        )
                    }
                }
                if (!isWideWorkstation && mobileRightDrawer) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Color.Black.copy(alpha = 0.55f))
                                .clickable { mobileRightDrawer = false },
                        )
                        RightAudiencePanel(
                            workspace = workspace,
                            comments = comments,
                            chatDraft = chatDraft,
                            topSplitRatio = rightTopSplitRatio,
                            onSplitRatioChange = { rightTopSplitRatio = it.coerceIn(0.22f, 0.72f) },
                            onChatDraftChanged = onChatDraftChanged,
                            onSendChat = onSendChat,
                            modifier = Modifier
                                .width(296.dp)
                                .fillMaxHeight()
                                .border(1.dp, SorotColors.BorderSubtle),
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = SorotColors.BorderSubtle)

            // [E] BOTTOM STATUS BAR (28dp)
            BottomTelemetryStatusBar(
                isLive = isLive,
                workspace = workspace,
                elapsedSeconds = elapsedSeconds,
            )
        }

        // Quick Tool Modals (Sound Effects, Widgets, Co-Host, Full Audio Mixer)
        when (activeModal) {
            QuickToolModal.NONE -> Unit
            QuickToolModal.SOUND_EFFECTS -> QuickStudioDialog(
                title = "Sound Effects",
                onDismiss = { activeModal = QuickToolModal.NONE },
            ) {
                SoundboardGrid(workspace = workspace, onTrigger = controller::triggerSoundEffect)
            }

            QuickToolModal.WIDGETS -> QuickStudioDialog(
                title = "Add LIVE Widgets",
                onDismiss = { activeModal = QuickToolModal.NONE },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        SourceType.LIVE_GOAL_WIDGET,
                        SourceType.CHAT_BOX_WIDGET,
                        SourceType.TEXT_OVERLAY,
                        SourceType.BROWSER_SOURCE,
                    ).forEach { srcType ->
                        OutlinedButton(
                            onClick = {
                                controller.addSourceToActiveScene(srcType)
                                activeModal = QuickToolModal.NONE
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text("+ ${srcType.label}", color = SorotColors.TextPrimary)
                        }
                    }
                }
            }

            QuickToolModal.CO_HOST -> QuickStudioDialog(
                title = "Co-host / Multi-Guest",
                onDismiss = { activeModal = QuickToolModal.NONE },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        MultiGuestLayout.entries.forEach { grid ->
                            FilterChip(
                                selected = workspace.multiGuestLayout == grid,
                                onClick = { controller.setMultiGuestLayout(grid) },
                                label = { Text(grid.label, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                    ChatGiftInteractionPanel(
                        workspace = workspace,
                        controller = controller,
                        recentComments = comments,
                    )
                }
            }

            QuickToolModal.AUDIO_MIXER_FULL -> QuickStudioDialog(
                title = "Audio Mixer & Effects",
                onDismiss = { activeModal = QuickToolModal.NONE },
            ) {
                AudioMixerPanel(
                    workspace = workspace,
                    controller = controller,
                    onMicMuteToggle = onToggleMic,
                )
            }
        }
    }
}

@Composable
private fun StudioTopNavBar(
    isLive: Boolean,
    drawModeEnabled: Boolean,
    pollActive: Boolean,
    treasureBoxActive: Boolean,
    onToggleLeftPanel: () -> Unit,
    onToggleRightPanel: () -> Unit,
    onOpenSoundEffects: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenCoHost: () -> Unit,
    onTogglePoll: () -> Unit,
    onToggleTreasureBox: () -> Unit,
    onToggleDraw: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(SorotColors.BgWorkspace)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left: Sidebar toggle + TikTok LIVE Studio Brand + Red Badge
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconButton(onClick = onToggleLeftPanel, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.ViewSidebar, contentDescription = "Panel Kiri", tint = SorotColors.TextSecondary, modifier = Modifier.size(18.dp))
            }
            Image(
                painter = painterResource(id = DesignR.drawable.ic_brand_logo),
                contentDescription = "Brand Logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .border(1.dp, SorotColors.BorderSubtle, RoundedCornerShape(4.dp)),
            )
            Text(
                text = "LIVE Studio",
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = SorotColors.TextPrimary,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isLive) SorotColors.AccentPrimary else SorotColors.AccentPrimary.copy(alpha = 0.24f))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
                Text(
                    text = if (isLive) "ON AIR" else "LIVE",
                    style = SorotMonoStyles.TelemetryCompact.copy(fontSize = 10.sp),
                    color = Color.White,
                )
            }
        }

        // Center: Quick Action Toolbar (scrollable on narrow screens)
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopQuickActionButton(Icons.Rounded.GraphicEq, "SFX", false, onOpenSoundEffects)
            TopQuickActionButton(Icons.Rounded.Widgets, "Widgets", false, onOpenWidgets)
            TopQuickActionButton(Icons.Rounded.GroupAdd, "Co-host", false, onOpenCoHost)
            TopQuickActionButton(Icons.Rounded.Poll, "Poll", pollActive, onTogglePoll)
            TopQuickActionButton(Icons.Rounded.CardGiftcard, "Box", treasureBoxActive, onToggleTreasureBox)
            TopQuickActionButton(Icons.Rounded.Draw, "Draw", drawModeEnabled, onToggleDraw)
        }

        // Right: Creator Profile Badge + Notification + Settings + Right Panel Toggle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(SorotColors.BgSurfaceHover)
                    .border(1.dp, SorotColors.BorderSubtle, CircleShape)
                    .clickable(onClick = onOpenSettings),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = "Profil Kreator",
                    tint = SorotColors.TextPrimary,
                    modifier = Modifier.size(15.dp),
                )
            }
            IconButton(onClick = onOpenSettings, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Notifications, contentDescription = "Notifikasi", tint = SorotColors.TextSecondary, modifier = Modifier.size(17.dp))
            }
            IconButton(onClick = onOpenSettings, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Settings, contentDescription = "Pengaturan", tint = SorotColors.TextSecondary, modifier = Modifier.size(17.dp))
            }
            IconButton(onClick = onToggleRightPanel, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.ViewSidebar, contentDescription = "Panel Kanan", tint = SorotColors.AccentSecondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun TopQuickActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) SorotColors.AccentSecondary.copy(alpha = 0.2f) else SorotColors.BgSurface)
            .border(1.dp, if (active) SorotColors.AccentSecondary else SorotColors.BorderSubtle, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) SorotColors.AccentSecondary else SorotColors.TextSecondary,
            modifier = Modifier.size(14.dp),
        )
        Text(label, style = SorotMonoStyles.TelemetryCompact.copy(fontSize = 11.sp), color = SorotColors.TextPrimary)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LeftProductionPanel(
    workspace: StudioWorkspaceState,
    controller: StudioWorkspaceController,
    onToggleMic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddSourcePicker by remember { mutableStateOf(false) }
    val activeScene = workspace.activeScene
    val sources = activeScene?.sources.orEmpty()

    Column(
        modifier = modifier
            .background(SorotColors.BgSurface)
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Orientation Switcher (16:9 | 9:16 | Dual)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(SorotColors.BgWorkspace)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            listOf(
                CanvasLayoutMode.LANDSCAPE to "16:9",
                CanvasLayoutMode.PORTRAIT to "9:16",
                CanvasLayoutMode.DUAL_LAYOUT to "Dual",
            ).forEach { (mode, shortLabel) ->
                val selected = workspace.layoutMode == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (selected) SorotColors.BgSurfaceHover else Color.Transparent)
                        .border(
                            1.dp,
                            if (selected) SorotColors.AccentPrimary else Color.Transparent,
                            RoundedCornerShape(4.dp),
                        )
                        .clickable { controller.setLayoutMode(mode) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (selected) SorotColors.TextPrimary else SorotColors.TextSecondary,
                    )
                }
            }
        }

        // 2. Scenes Manager (with #FE2C55 left accent line on active scene)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Scenes", style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp), color = SorotColors.TextSecondary)
            workspace.scenes.forEach { scene ->
                val active = scene.id == activeScene?.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) SorotColors.BgSurfaceHover else SorotColors.BgWorkspace)
                        .clickable { controller.selectScene(scene.id) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(34.dp)
                            .background(if (active) SorotColors.AccentPrimary else Color.Transparent),
                    )
                    Text(
                        text = scene.name,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (active) SorotColors.TextPrimary else SorotColors.TextSecondary,
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                    IconButton(onClick = { controller.duplicateScene(scene.id) }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplikat", tint = SorotColors.TextSecondary, modifier = Modifier.size(13.dp))
                    }
                    if (workspace.scenes.size > 1) {
                        IconButton(onClick = { controller.deleteScene(scene.id) }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus Scene", tint = SorotColors.AccentPrimary, modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(SorotColors.BgSurfaceHover)
                    .border(1.dp, SorotColors.BorderSubtle, RoundedCornerShape(6.dp))
                    .clickable { controller.addScene("Scene ${workspace.scenes.size + 1}") }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = SorotColors.TextPrimary, modifier = Modifier.size(14.dp))
                    Text("Add scene", style = MaterialTheme.typography.labelSmall, color = SorotColors.TextPrimary)
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = SorotColors.BorderSubtle)

        // 3. Sources Stack (up to 20 per scene)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Sources", style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp), color = SorotColors.TextSecondary)
                Text("${sources.size}/${StudioScene.MAX_SOURCES_PER_SCENE}", style = SorotMonoStyles.TelemetryCompact, color = SorotColors.TextSecondary)
            }

            sources.sortedByDescending { it.zIndex }.forEach { src ->
                val selected = src.id == workspace.selectedSourceId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) SorotColors.BgSurfaceHover else SorotColors.BgWorkspace)
                        .border(1.dp, if (selected) SorotColors.AccentPrimary else Color.Transparent, RoundedCornerShape(6.dp))
                        .clickable { controller.selectSource(src.id) }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = iconForSource(src.type),
                        contentDescription = null,
                        tint = if (selected) SorotColors.AccentSecondary else SorotColors.TextSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = src.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = SorotColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { controller.reorderSource(src.id, true) }, modifier = Modifier.size(22.dp)) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Naik", tint = SorotColors.TextSecondary, modifier = Modifier.size(12.dp))
                    }
                    IconButton(onClick = { controller.reorderSource(src.id, false) }, modifier = Modifier.size(22.dp)) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Turun", tint = SorotColors.TextSecondary, modifier = Modifier.size(12.dp))
                    }
                    IconButton(onClick = { controller.toggleSourceVisibility(src.id) }, modifier = Modifier.size(22.dp)) {
                        Icon(
                            imageVector = if (src.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = "Tampilkan",
                            tint = if (src.visible) SorotColors.StatusGood else SorotColors.SlateMuted,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    IconButton(onClick = { controller.toggleSourceLock(src.id) }, modifier = Modifier.size(22.dp)) {
                        Icon(
                            imageVector = if (src.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = "Kunci",
                            tint = if (src.locked) SorotColors.StatusWarn else SorotColors.TextSecondary,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    if (src.type != SourceType.CAMERA) {
                        IconButton(onClick = { controller.removeSource(src.id) }, modifier = Modifier.size(22.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus", tint = SorotColors.AccentPrimary, modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }

            if (showAddSourcePicker) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SourceType.entries.forEach { st ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                controller.addSourceToActiveScene(st)
                                showAddSourcePicker = false
                            },
                            label = { Text("+ ${st.label}", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(SorotColors.BgSurfaceHover)
                    .border(1.dp, SorotColors.BorderSubtle, RoundedCornerShape(6.dp))
                    .clickable(enabled = sources.size < StudioScene.MAX_SOURCES_PER_SCENE) {
                        showAddSourcePicker = !showAddSourcePicker
                    }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = SorotColors.TextPrimary, modifier = Modifier.size(14.dp))
                    Text("Add source", style = MaterialTheme.typography.labelSmall, color = SorotColors.TextPrimary)
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = SorotColors.BorderSubtle)

        // 4. Mini Audio Mixer (3 Channels: Mic, System Audio, Alerts/Widgets + Gradient VU Meter)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Audio Mixer", style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp), color = SorotColors.TextSecondary)
            workspace.audioChannels.forEach { ch ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(ch.label, style = MaterialTheme.typography.labelSmall, color = SorotColors.TextPrimary)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (ch.muted) "0%" else "${(ch.volume * 100).toInt()}%",
                                style = SorotMonoStyles.TelemetryCompact,
                                color = SorotColors.TextSecondary,
                            )
                            IconButton(
                                onClick = {
                                    if (ch.id == AudioChannelId.MIC) onToggleMic() else controller.toggleChannelMute(ch.id)
                                },
                                modifier = Modifier.size(22.dp),
                            ) {
                                Icon(
                                    imageVector = if (ch.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Mute",
                                    tint = if (ch.muted) SorotColors.AccentPrimary else SorotColors.StatusGood,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                    // Thin real-time gradient VU Meter
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(SorotColors.BgWorkspace),
                    ) {
                        val level = if (ch.muted) 0f else ch.levelNormalized.coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(level)
                                .fillMaxHeight()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(SorotColors.StatusGood, SorotColors.StatusWarn, SorotColors.AccentPrimary),
                                    ),
                                ),
                        )
                    }
                    Slider(
                        value = ch.volume,
                        onValueChange = { controller.setChannelVolume(ch.id, it) },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = SorotColors.TextPrimary,
                            activeTrackColor = SorotColors.AccentSecondary,
                            inactiveTrackColor = SorotColors.BorderSubtle,
                        ),
                        modifier = Modifier.height(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveInfoHeaderBar(
    title: String,
    category: String,
    thumbnailUri: String?,
    onEditClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .background(SorotColors.BgSurface)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 42x42dp Creator Stream Cover Thumbnail (shows creator's chosen photo, or clean placeholder)
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(SorotColors.BgSurfaceHover)
                .border(
                    width = 1.dp,
                    color = if (!thumbnailUri.isNullOrBlank()) SorotColors.StatusGood.copy(alpha = 0.6f) else SorotColors.BorderSubtle,
                    shape = RoundedCornerShape(6.dp),
                )
                .clickable(onClick = onEditClick),
            contentAlignment = Alignment.Center,
        ) {
            if (!thumbnailUri.isNullOrBlank()) {
                AsyncImage(
                    model = thumbnailUri,
                    contentDescription = "Sampul Siaran",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = "Pilih Sampul Siaran",
                    tint = SorotColors.TextSecondary,
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title.ifBlank { "Untitled TikTok LIVE" },
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = SorotColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(SorotColors.BgSurfaceHover)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            ) {
                Text(category, style = SorotMonoStyles.TelemetryCompact, color = SorotColors.TextSecondary)
            }
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(SorotColors.BgSurfaceHover)
                .border(1.dp, SorotColors.BorderSubtle, RoundedCornerShape(6.dp))
                .clickable(onClick = onEditClick)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Rounded.Edit, contentDescription = "Edit LIVE Info", tint = SorotColors.TextPrimary, modifier = Modifier.size(14.dp))
            Text("Edit", style = MaterialTheme.typography.labelSmall, color = SorotColors.TextPrimary)
        }
    }
}

@Composable
private fun BottomBroadcastControlBar(
    isLive: Boolean,
    isMicMuted: Boolean,
    isRecording: Boolean,
    onSwitchCamera: () -> Unit,
    onToggleMic: () -> Unit,
    onOpenMixer: () -> Unit,
    onToggleRecord: () -> Unit,
    onScreenshot: () -> Unit,
    onHighlight: () -> Unit,
    onPrimaryCta: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .background(SorotColors.BgWorkspace)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left: Device toggles (Camera, Mic, Audio Mixer, Record, Screenshot, Highlight)
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ControlBarIconTile(Icons.Rounded.CameraAlt, "Cam", false, onSwitchCamera)
            ControlBarIconTile(
                icon = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                label = "Mic",
                danger = isMicMuted,
                onClick = onToggleMic,
            )
            ControlBarIconTile(Icons.Rounded.Tune, "Mixer", false, onOpenMixer)
            ControlBarIconTile(
                icon = Icons.Rounded.FiberManualRecord,
                label = if (isRecording) "REC" else "Record",
                danger = isRecording,
                tintOverride = SorotColors.AccentPrimary,
                onClick = onToggleRecord,
            )
            ControlBarIconTile(Icons.Rounded.Screenshot, "Snap", false, onScreenshot)
            ControlBarIconTile(Icons.Rounded.AutoAwesome, "Clip", false, onHighlight)
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Right: Primary Go LIVE / End LIVE CTA (#FE2C55, radius 6dp)
        Button(
            onClick = onPrimaryCta,
            shape = RoundedCornerShape(6.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isLive) SorotColors.BgSurfaceHover else SorotColors.AccentPrimary,
                contentColor = SorotColors.TextPrimary,
            ),
            border = if (isLive) androidx.compose.foundation.BorderStroke(1.dp, SorotColors.AccentPrimary) else null,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
        ) {
            Text(
                text = if (isLive) "End LIVE" else "Go LIVE",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
private fun ControlBarIconTile(
    icon: ImageVector,
    label: String,
    danger: Boolean,
    onClick: () -> Unit,
    tintOverride: Color? = null,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (danger) SorotColors.AccentPrimary.copy(alpha = 0.22f) else SorotColors.BgSurface)
            .border(1.dp, if (danger) SorotColors.AccentPrimary else SorotColors.BorderSubtle, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tintOverride ?: if (danger) SorotColors.AccentPrimary else SorotColors.TextPrimary,
            modifier = Modifier.size(16.dp),
        )
        Text(label, style = SorotMonoStyles.TelemetryCompact.copy(fontSize = 10.sp), color = SorotColors.TextSecondary)
    }
}

@Composable
private fun RightAudiencePanel(
    workspace: StudioWorkspaceState,
    comments: List<LiveComment>,
    chatDraft: String,
    topSplitRatio: Float,
    onSplitRatioChange: (Float) -> Unit,
    onChatDraftChanged: (String) -> Unit,
    onSendChat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var topTab by remember { mutableIntStateOf(0) }
    var panelHeightPx by remember { mutableFloatStateOf(1f) }

    Column(
        modifier = modifier
            .background(SorotColors.BgSurface)
            .onSizeChanged { panelHeightPx = it.height.toFloat().coerceAtLeast(1f) },
    ) {
        // Top Panel: LIVE Rank & Activity / Gifts (resizable)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(topSplitRatio)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(SorotColors.BgWorkspace)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("LIVE Rank", "Activity / Gifts").forEachIndexed { idx, label ->
                    val selected = topTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (selected) SorotColors.BgSurfaceHover else Color.Transparent)
                            .clickable { topTab = idx }
                            .padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) SorotColors.TextPrimary else SorotColors.TextSecondary,
                        )
                    }
                }
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (topTab == 0) {
                    items(workspace.gifterRankings, key = { it.username }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(SorotColors.BgSurfaceHover)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "#${entry.rank}",
                                    style = SorotMonoStyles.TelemetryCompact,
                                    color = if (entry.rank == 1) SorotColors.StatusWarn else SorotColors.AccentSecondary,
                                )
                                Text(entry.displayName, style = MaterialTheme.typography.labelSmall, color = SorotColors.TextPrimary)
                            }
                            Text("${entry.coins} coins", style = SorotMonoStyles.TelemetryCompact, color = SorotColors.TextSecondary)
                        }
                    }
                } else {
                    items(workspace.activityFeed, key = { it.id }) { act ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(SorotColors.BgSurfaceHover)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${act.actorName} ${act.detail}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SorotColors.TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(act.timestampLabel, style = SorotMonoStyles.TelemetryCompact, color = SorotColors.TextSecondary)
                        }
                    }
                }
            }
        }

        // Horizontal Resizable Splitter (4dp draggable handle)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(SorotColors.BgWorkspace)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        onSplitRatioChange(topSplitRatio + (dragAmount / panelHeightPx))
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(SorotColors.BorderSubtle),
            )
        }

        // Bottom Panel: LIVE Chat (#181818) + "Say something..." input
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f - topSplitRatio)
                .background(SorotColors.BgChatFeed)
                .padding(8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("LIVE Chat", style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp), color = SorotColors.TextSecondary)

            LazyColumn(
                modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (comments.isEmpty()) {
                    item {
                        Text(
                            text = "Menunggu pesan penonton... Kirim pesan atau aktifkan mode Simulator / Relay WSS.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SorotColors.TextSecondary,
                        )
                    }
                } else {
                    items(comments, key = { it.id }) { comment ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (comment.isModerator) SorotColors.AccentSecondary.copy(alpha = 0.25f) else SorotColors.BgSurfaceHover)
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = if (comment.isModerator) "MOD" else "Lv.5",
                                    style = SorotMonoStyles.TelemetryCompact.copy(fontSize = 10.sp),
                                    color = if (comment.isModerator) SorotColors.AccentSecondary else SorotColors.StatusWarn,
                                )
                            }
                            Text(
                                text = "${comment.authorName}: ${comment.body}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = SorotColors.TextPrimary,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OutlinedTextField(
                    value = chatDraft,
                    onValueChange = onChatDraftChanged,
                    placeholder = { Text("Say something...", style = MaterialTheme.typography.labelSmall, color = SorotColors.TextSecondary) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    trailingIcon = {
                        IconButton(onClick = { onChatDraftChanged(chatDraft + " 🔥") }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.EmojiEmotions, contentDescription = "Emoji", tint = SorotColors.TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    },
                )
                IconButton(
                    onClick = onSendChat,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(SorotColors.AccentPrimary),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
private fun BottomTelemetryStatusBar(
    isLive: Boolean,
    workspace: StudioWorkspaceState,
    elapsedSeconds: Long,
) {
    val perf = workspace.performance
    val dropPct = if (perf.fps > 0f) (perf.droppedFrames.toFloat() / (perf.fps * 60f)).coerceIn(0f, 99f) else 0f
    val statusColor = when {
        perf.droppedFrames > 15 -> SorotColors.AccentPrimary
        perf.cpuUsagePercent > 75 -> SorotColors.StatusWarn
        else -> SorotColors.StatusGood
    }
    val hh = elapsedSeconds / 3600
    val mm = (elapsedSeconds % 3600) / 60
    val ss = elapsedSeconds % 60
    val timerText = String.format(Locale.US, "%02d:%02d:%02d", hh, mm, ss)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .background(SorotColors.BgWorkspace)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(statusColor))
            Text(
                text = if (isLive) "Excellent • ${SorotFormatters.formatBitrate(perf.bitrateKbps)}" else "Standby • 0 kbps",
                style = SorotMonoStyles.TelemetryCompact.copy(fontSize = 11.sp),
                color = SorotColors.TextPrimary,
            )
        }

        Text(
            text = "CPU: ${perf.cpuUsagePercent}% | RAM: ${perf.memoryUsedMb} MB | FPS: ${perf.fps.toInt()} | Drop: ${perf.droppedFrames} (${String.format(Locale.US, "%.1f", dropPct)}%)",
            style = SorotMonoStyles.TelemetryCompact.copy(fontSize = 11.sp),
            color = SorotColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        )

        Text(
            text = timerText,
            style = SorotMonoStyles.TelemetryCompact.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = if (isLive) SorotColors.AccentPrimary else SorotColors.TextPrimary,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoundboardGrid(
    workspace: StudioWorkspaceState,
    onTrigger: (String) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        workspace.soundEffects.forEach { sfx ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(SorotColors.BgSurfaceHover)
                    .border(1.dp, SorotColors.BorderSubtle, RoundedCornerShape(6.dp))
                    .clickable { onTrigger(sfx.id) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text("${sfx.emoji} ${sfx.label}", style = MaterialTheme.typography.labelMedium, color = SorotColors.TextPrimary)
            }
        }
    }
}

@Composable
private fun QuickStudioDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SorotColors.BgSurface,
        titleContentColor = SorotColors.TextPrimary,
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = content,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = SorotColors.AccentSecondary)
            }
        },
    )
}

private fun iconForSource(type: SourceType): ImageVector = when (type) {
    SourceType.CAMERA -> Icons.Rounded.Videocam
    SourceType.GAME_CAPTURE -> Icons.Rounded.SportsEsports
    SourceType.SCREEN_CAPTURE -> Icons.Rounded.Screenshot
    SourceType.IMAGE_LOGO -> Icons.Rounded.Image
    SourceType.TEXT_OVERLAY -> Icons.Rounded.TextFields
    SourceType.BROWSER_SOURCE -> Icons.Rounded.Language
    SourceType.LIVE_GOAL_WIDGET -> Icons.Rounded.CardGiftcard
    SourceType.CHAT_BOX_WIDGET -> Icons.Rounded.AutoAwesome
    SourceType.FRAME_EFFECT -> Icons.Rounded.Widgets
}
