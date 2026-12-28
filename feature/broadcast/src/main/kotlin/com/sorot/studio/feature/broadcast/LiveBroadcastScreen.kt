package com.sorot.studio.feature.broadcast

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pedro.library.view.OpenGlView
import com.sorot.studio.core.common.SorotFormatters
import com.sorot.studio.core.designsystem.components.SorotModalBottomSheet
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.core.designsystem.theme.SorotMonoStyles
import com.sorot.studio.core.domain.model.StreamQualityProfile
import com.sorot.studio.core.domain.state.BroadcastState
import com.sorot.studio.feature.moderation.AudienceModerationSheet
import com.sorot.studio.feature.prelive.studio.TikTokLiveStudioShell

@Composable
fun LiveBroadcastScreen(
    onBroadcastEnded: (String) -> Unit,
    viewModel: BroadcastViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val workspace by viewModel.workspaceController.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.startSessionIfNeeded()
    }

    LaunchedEffect(state.endedSummaryId) {
        state.endedSummaryId?.let { summaryId ->
            if (state.forceStoppedReason == null) {
                onBroadcastEnded(summaryId)
            }
        }
    }

    BackHandler(enabled = true) {
        viewModel.setShowEndConfirmDialog(true)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        TikTokLiveStudioShell(
            workspace = workspace,
            controller = viewModel.workspaceController,
            isLive = state.broadcastState is BroadcastState.Live || state.broadcastState is BroadcastState.Reconnecting,
            elapsedSeconds = state.elapsedSeconds,
            title = state.config.title,
            category = state.config.category,
            hasThumbnail = state.config.thumbnailUri != null,
            isMicMuted = state.isMicMuted,
            comments = state.comments,
            chatDraft = state.hostCommentDraft,
            onChatDraftChanged = viewModel::onHostCommentDraftChanged,
            onSendChat = viewModel::sendHostComment,
            onSwitchCamera = viewModel::switchCamera,
            onToggleMic = viewModel::toggleMic,
            onEditLiveInfo = { viewModel.setShowQualitySheet(true) },
            onOpenSettings = { viewModel.setShowModerationSheet(true) },
            onPrimaryLiveCta = { viewModel.setShowEndConfirmDialog(true) },
            cameraPreviewSlot = {
                AndroidView(
                    factory = { ctx ->
                        OpenGlView(ctx).also { viewModel.streamEngine.attachPreview(it) }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            },
        )

        if (state.showQualitySheet) {
            StreamQualitySheet(
                currentProfile = state.activeProfile,
                currentTargetBitrateKbps = state.telemetry.targetBitrateKbps,
                onBitrateAdjusted = viewModel::updateStreamBitrate,
                onDismiss = { viewModel.setShowQualitySheet(false) },
            )
        }

        if (state.showModerationSheet) {
            AudienceModerationSheet(
                broadcastId = state.broadcastId,
                viewers = state.viewers,
                onAppliedLocally = viewModel::applyLocalModeration,
                onDismiss = { viewModel.setShowModerationSheet(false) },
            )
        }

        if (state.showEndConfirmDialog) {
            AlertDialog(
                onDismissRequest = { viewModel.setShowEndConfirmDialog(false) },
                containerColor = SorotColors.BgSurface,
                title = { Text("End LIVE Broadcast?", color = SorotColors.TextPrimary) },
                text = {
                    Text(
                        "Koneksi ke ${state.config.destination.label} akan ditutup dan ringkasan analitik sesi ini akan disimpan.",
                        color = SorotColors.TextSecondary,
                    )
                },
                confirmButton = {
                    Button(
                        onClick = viewModel::finishBroadcastNow,
                        colors = ButtonDefaults.buttonColors(containerColor = SorotColors.AccentPrimary),
                    ) {
                        Text("End LIVE")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.setShowEndConfirmDialog(false) }) {
                        Text("Lanjut LIVE", color = SorotColors.TextSecondary)
                    }
                },
            )
        }

        state.forceStoppedReason?.let { reason ->
            AlertDialog(
                onDismissRequest = {},
                containerColor = SorotColors.BgSurface,
                title = { Text("Siaran Dihentikan Moderasi", color = SorotColors.TextPrimary) },
                text = { Text("Alasan: $reason. Anda dapat meninjau Pedoman Komunitas atau mengajukan banding.", color = SorotColors.TextSecondary) },
                confirmButton = {
                    Button(
                        onClick = { state.endedSummaryId?.let(onBroadcastEnded) },
                        colors = ButtonDefaults.buttonColors(containerColor = SorotColors.AccentPrimary),
                    ) {
                        Text("Lihat Ringkasan")
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreamQualitySheet(
    currentProfile: StreamQualityProfile,
    currentTargetBitrateKbps: Int,
    onBitrateAdjusted: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var sliderKbps by remember(currentTargetBitrateKbps) {
        mutableFloatStateOf(
            currentTargetBitrateKbps.toFloat()
                .coerceIn(currentProfile.minBitrateKbps.toFloat(), currentProfile.maxBitrateKbps.toFloat()),
        )
    }

    SorotModalBottomSheet(
        onDismissRequest = onDismiss,
        liveModeMaxHeightFraction = 0.45f,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Kualitas Siaran Aktif", style = MaterialTheme.typography.titleLarge, color = SorotColors.TextPrimary)
            Text(
                text = "${currentProfile.label} • GOP ${currentProfile.keyframeIntervalSec}s • AAC ${currentProfile.audioSampleRateHz / 1000}kHz",
                style = SorotMonoStyles.TelemetryCompact,
                color = SorotColors.StatusGood,
            )
            Text(
                text = "Bitrate Target: ${SorotFormatters.formatBitrate(sliderKbps.toInt())}",
                style = SorotMonoStyles.MetricMedium,
                color = SorotColors.TextPrimary,
            )
            Slider(
                value = sliderKbps,
                onValueChange = { sliderKbps = it },
                onValueChangeFinished = { onBitrateAdjusted(sliderKbps.toInt()) },
                valueRange = currentProfile.minBitrateKbps.toFloat()..currentProfile.maxBitrateKbps.toFloat(),
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
