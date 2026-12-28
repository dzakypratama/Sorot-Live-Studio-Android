package com.sorot.studio.feature.prelive

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.PasswordVisualTransformation
import coil.compose.AsyncImage
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pedro.library.view.OpenGlView
import com.sorot.studio.core.designsystem.components.GlassSurface
import com.sorot.studio.core.designsystem.components.SorotModalBottomSheet
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.core.designsystem.theme.SorotMonoStyles
import com.sorot.studio.core.domain.model.BroadcastPrivacy
import com.sorot.studio.core.domain.model.LiveComment
import com.sorot.studio.core.domain.model.StreamQualityProfile
import com.sorot.studio.feature.prelive.studio.TikTokLiveStudioShell
import java.util.UUID

private val StudioCategories = listOf(
    "Just Chatting",
    "Gaming",
    "Music",
    "Education",
    "Product Review",
    "Cooking",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreLiveStudioScreen(
    onGoLive: () -> Unit,
    onRecoverUnfinished: (String) -> Unit,
    viewModel: PreLiveViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val workspace by viewModel.workspaceController.state.collectAsStateWithLifecycle()
    var showEditInfoSheet by remember { mutableStateOf(false) }
    var preLiveChatDraft by remember { mutableStateOf("") }
    val previewComments = remember {
        mutableStateListOf(
            LiveComment("p-1", "u1", "Dina Pratama", "dinaprt", "Siap nonton LIVE hari ini kak!", 1L),
            LiveComment("p-2", "u2", "Raka Gaming", "rakagm", "Layout 16:9 / 9:16-nya clean banget", 2L, isModerator = true),
        )
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        viewModel.onThumbnailSelected(uri?.toString())
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.cancelCountdown() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        TikTokLiveStudioShell(
            workspace = workspace,
            controller = viewModel.workspaceController,
            isLive = false,
            elapsedSeconds = 0L,
            title = state.title,
            category = state.category,
            thumbnailUri = state.thumbnailUri,
            isMicMuted = state.isMicMuted,
            comments = previewComments,
            chatDraft = preLiveChatDraft,
            onChatDraftChanged = { preLiveChatDraft = it.take(160) },
            onSendChat = {
                val msg = preLiveChatDraft.trim()
                if (msg.isNotEmpty()) {
                    previewComments.add(
                        LiveComment(
                            id = UUID.randomUUID().toString(),
                            authorId = "host",
                            authorName = "Host",
                            authorHandle = "host",
                            body = msg,
                            timestampEpochMs = System.currentTimeMillis(),
                            isModerator = true,
                        ),
                    )
                    preLiveChatDraft = ""
                }
            },
            onSwitchCamera = viewModel::switchCamera,
            onToggleMic = viewModel::toggleMic,
            onEditLiveInfo = { showEditInfoSheet = true },
            onOpenSettings = { viewModel.openDestinationSheet(true) },
            onPrimaryLiveCta = { viewModel.startGoLiveCountdown(onGoLive) },
            cameraPreviewSlot = {
                AndroidView(
                    factory = { ctx ->
                        OpenGlView(ctx).also { viewModel.streamEngine.attachPreview(it) }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            },
        )

        // Crash recovery floating chip if an unfinished session exists
        state.unfinishedBroadcast?.let { unfinished ->
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 52.dp),
            ) {
                Button(
                    onClick = { onRecoverUnfinished(unfinished.id) },
                    colors = ButtonDefaults.buttonColors(containerColor = SorotColors.StatusWarn),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text("Pulihkan Sesi: ${unfinished.title}", color = Color.Black, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        if (showEditInfoSheet) {
            SorotModalBottomSheet(
                onDismissRequest = { showEditInfoSheet = false },
                liveModeMaxHeightFraction = 0.82f,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Edit LIVE Info", style = MaterialTheme.typography.titleLarge, color = SorotColors.TextPrimary)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassSurface(
                            modifier = Modifier
                                .size(54.dp)
                                .clickable {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                if (!state.thumbnailUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = state.thumbnailUri,
                                        contentDescription = "Preview Sampul",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Image,
                                        contentDescription = "Pilih Cover",
                                        tint = SorotColors.TextSecondary,
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = state.title,
                            onValueChange = viewModel::onTitleChanged,
                            label = { Text("Topik / Judul LIVE") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    OutlinedTextField(
                        value = workspace.liveDescription,
                        onValueChange = viewModel::onDescriptionChanged,
                        label = { Text("Deskripsi LIVE") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(StudioCategories) { cat ->
                            FilterChip(
                                selected = state.category == cat,
                                onClick = { viewModel.onCategoryChanged(cat) },
                                label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(StreamQualityProfile.AllPresets) { profile ->
                            FilterChip(
                                selected = state.selectedProfile.id == profile.id,
                                onClick = { viewModel.onProfileSelected(profile) },
                                label = { Text("${profile.height}p • ${profile.fps}fps", style = SorotMonoStyles.TelemetryCompact) },
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BroadcastPrivacy.entries.forEach { privacy ->
                            val label = when (privacy) {
                                BroadcastPrivacy.PUBLIC -> "Publik"
                                BroadcastPrivacy.FOLLOWERS_ONLY -> "Pengikut"
                                BroadcastPrivacy.PRIVATE_TEST -> "Privat"
                            }
                            FilterChip(
                                selected = state.privacy == privacy,
                                onClick = { viewModel.onPrivacyChanged(privacy) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                showEditInfoSheet = false
                                viewModel.openDestinationSheet(true)
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text("Target TikTok RTMP")
                        }
                        Button(
                            onClick = { showEditInfoSheet = false },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SorotColors.AccentPrimary),
                        ) {
                            Text("Simpan")
                        }
                    }
                }
            }
        }

        if (state.showDestinationSheet) {
            TikTokDestinationSheet(
                state = state,
                onServerUrlChanged = viewModel::onServerUrlChanged,
                onStreamKeyChanged = viewModel::onStreamKeyChanged,
                onBridgeWssChanged = viewModel::onBridgeWssChanged,
                onUseSimulatorToggled = viewModel::onUseSimulatorToggled,
                onTestConnection = viewModel::testTikTokRtmpConnection,
                onSave = viewModel::saveTikTokDestination,
                onDismiss = { viewModel.openDestinationSheet(false) },
            )
        }

        state.countdownSeconds?.let { sec ->
            CountdownOverlay(
                secondsRemaining = sec,
                onCancel = viewModel::cancelCountdown,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TikTokDestinationSheet(
    state: PreLiveUiState,
    onServerUrlChanged: (String) -> Unit,
    onStreamKeyChanged: (String) -> Unit,
    onBridgeWssChanged: (String) -> Unit,
    onUseSimulatorToggled: (Boolean) -> Unit,
    onTestConnection: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    var revealKey by remember { mutableStateOf(false) }

    SorotModalBottomSheet(
        onDismissRequest = onDismiss,
        liveModeMaxHeightFraction = 0.85f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Target Siaran: TikTok LIVE (RTMP/RTMPS)",
                style = MaterialTheme.typography.titleLarge,
                color = SorotColors.TextPrimary,
            )
            Text(
                text = "Tempel Server URL & Stream Key dari TikTok LIVE Center -> Custom RTMP. Kredensial disimpan terenkripsi via Android Keystore.",
                style = MaterialTheme.typography.bodySmall,
                color = SorotColors.TextSecondary,
            )

            OutlinedTextField(
                value = state.serverUrlInput,
                onValueChange = onServerUrlChanged,
                label = { Text("Server URL (rtmps:// atau rtmp://)") },
                placeholder = { Text("rtmps://push-rtmp-f5-tt01.tiktokcdn.com/game") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = state.streamKeyInput,
                onValueChange = onStreamKeyChanged,
                label = { Text("Stream Key TikTok LIVE") },
                singleLine = true,
                visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { revealKey = !revealKey }) {
                        Icon(
                            imageVector = if (revealKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Tampilkan atau sembunyikan kunci",
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = state.bridgeWssUrlInput,
                onValueChange = onBridgeWssChanged,
                label = { Text("URL Bridge Interaksi WSS (Opsional)") },
                placeholder = { Text("wss://relay.kreator.anda/live") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (state.isDebugBuild) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mode Simulator Lokal (Debug)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Uji UI 5-zona, adegan, mixer, dan mock chat tanpa server RTMP fisik.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SorotColors.TextSecondary,
                        )
                    }
                    Switch(
                        checked = state.useLocalSimulator,
                        onCheckedChange = onUseSimulatorToggled,
                    )
                }
            }

            if (state.destinationValidationError != null) {
                Text(
                    text = state.destinationValidationError,
                    style = MaterialTheme.typography.bodySmall,
                    color = SorotColors.AccentPrimary,
                )
            }

            if (state.connectionTestFeedback != null) {
                Text(
                    text = state.connectionTestFeedback,
                    style = MaterialTheme.typography.bodySmall,
                    color = SorotColors.StatusGood,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onTestConnection,
                    enabled = !state.isTestingConnection,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    if (state.isTestingConnection) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Uji Koneksi")
                    }
                }
                Button(
                    onClick = onSave,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SorotColors.AccentPrimary),
                ) {
                    Text("Simpan Terenkripsi")
                }
            }
        }
    }
}

@Composable
fun CountdownOverlay(
    secondsRemaining: Int,
    onCancel: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                text = "GOING LIVE IN",
                style = MaterialTheme.typography.labelLarge,
                color = SorotColors.TextSecondary,
            )
            Text(
                text = secondsRemaining.toString(),
                style = SorotMonoStyles.MetricLarge.copy(fontSize = 84.sp, lineHeight = 90.sp),
                color = SorotColors.AccentPrimary,
            )
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(6.dp),
            ) {
                Text("Cancel", color = SorotColors.TextPrimary)
            }
        }
    }
}
