package com.sorot.studio.feature.prelive.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sorot.studio.core.common.SorotFormatters
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.core.designsystem.theme.SorotMonoStyles
import com.sorot.studio.core.domain.model.AudioChannelId
import com.sorot.studio.core.domain.model.CanvasLayoutMode
import com.sorot.studio.core.domain.model.CoHostStatus
import com.sorot.studio.core.domain.model.LiveComment
import com.sorot.studio.core.domain.model.SceneTransitionType
import com.sorot.studio.core.domain.model.SourceType
import com.sorot.studio.core.domain.model.StudioScene
import com.sorot.studio.core.domain.model.StudioWorkspaceState
import com.sorot.studio.core.domain.state.StudioWorkspaceController
import java.util.Locale

enum class StudioDockTab(val title: String) {
    SCENES("Adegan"),
    AUDIO("Mixer"),
    INTERACTION("Interaksi"),
    PERFORMANCE("Performa"),
    LIVE_INFO("Info LIVE"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScenesAndSourcesPanel(
    workspace: StudioWorkspaceState,
    controller: StudioWorkspaceController,
    modifier: Modifier = Modifier,
) {
    var showAddSourcePicker by remember { mutableStateOf(false) }
    val activeScene = workspace.activeScene
    val sources = activeScene?.sources.orEmpty()
    val selectedSource = sources.firstOrNull { it.id == workspace.selectedSourceId }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Orientation & Dual Layout selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CanvasLayoutMode.entries.forEach { mode ->
                FilterChip(
                    selected = workspace.layoutMode == mode,
                    onClick = { controller.setLayoutMode(mode) },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        // Scenes Row + Add Scene
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Adegan (${workspace.scenes.size})",
                style = MaterialTheme.typography.titleSmall,
                color = SorotColors.CloudWhite,
            )
            OutlinedButton(
                onClick = { controller.addScene("Adegan ${workspace.scenes.size + 1}") },
                shape = RoundedCornerShape(10.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Adegan", style = MaterialTheme.typography.labelSmall)
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(workspace.scenes, key = { it.id }) { scene ->
                val isSelected = scene.id == activeScene?.id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) SorotColors.TikTokRose else SorotColors.StudioPanelElevated)
                        .clickable { controller.selectScene(scene.id) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = scene.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = SorotColors.CloudWhite,
                    )
                }
            }
        }

        // Transition selector
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Transisi:", style = MaterialTheme.typography.labelSmall, color = SorotColors.MistGray)
            SceneTransitionType.entries.forEach { tr ->
                FilterChip(
                    selected = activeScene?.transition == tr,
                    onClick = { controller.updateSceneTransition(tr) },
                    label = { Text(tr.label, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        // Sources Header (x / 20)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Sumber (${sources.size}/${StudioScene.MAX_SOURCES_PER_SCENE})",
                style = MaterialTheme.typography.titleSmall,
                color = SorotColors.CloudWhite,
            )
            Button(
                onClick = { showAddSourcePicker = !showAddSourcePicker },
                enabled = sources.size < StudioScene.MAX_SOURCES_PER_SCENE,
                colors = ButtonDefaults.buttonColors(containerColor = SorotColors.TikTokRose),
                shape = RoundedCornerShape(10.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Tambah Sumber", style = MaterialTheme.typography.labelSmall)
            }
        }

        if (showAddSourcePicker) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SourceType.entries.forEach { type ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            controller.addSourceToActiveScene(type)
                            showAddSourcePicker = false
                        },
                        label = { Text("+ ${type.label}", style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
        }

        // Selected source direct size slider
        if (selectedSource != null && selectedSource.type != SourceType.CAMERA) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SorotColors.StudioPanelElevated)
                    .padding(10.dp),
            ) {
                Text(
                    text = "Ukuran \"${selectedSource.name}\": ${(selectedSource.scale * 100).toInt()}% (Seret langsung di kanvas)",
                    style = SorotMonoStyles.TelemetryCompact,
                    color = SorotColors.TikTokCyan,
                )
                Slider(
                    value = selectedSource.scale,
                    onValueChange = { controller.resizeSource(selectedSource.id, it) },
                    valueRange = 0.4f..1.8f,
                    enabled = !selectedSource.locked,
                    colors = SliderDefaults.colors(thumbColor = SorotColors.TikTokCyan, activeTrackColor = SorotColors.TikTokCyan),
                )
            }
        }

        // Source layer list
        sources.sortedByDescending { it.zIndex }.forEach { src ->
            val isSelected = src.id == workspace.selectedSourceId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) SorotColors.StudioPanelElevated else SorotColors.ObsidianSlate)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) SorotColors.TikTokCyan else SorotColors.HairlineBorder,
                        shape = RoundedCornerShape(10.dp),
                    )
                    .clickable { controller.selectSource(src.id) }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(src.name, style = MaterialTheme.typography.labelMedium, color = SorotColors.CloudWhite)
                    Text(src.type.label, style = MaterialTheme.typography.labelSmall, color = SorotColors.MistGray)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { controller.reorderSource(src.id, moveUp = true) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Naikkan", tint = SorotColors.MistGray, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { controller.reorderSource(src.id, moveUp = false) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Turunkan", tint = SorotColors.MistGray, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { controller.toggleSourceVisibility(src.id) }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = if (src.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = "Tampilkan",
                            tint = if (src.visible) SorotColors.MintSignal else SorotColors.SlateMuted,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    IconButton(onClick = { controller.toggleSourceLock(src.id) }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = if (src.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = "Kunci",
                            tint = if (src.locked) SorotColors.WarmOchre else SorotColors.MistGray,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    if (src.type != SourceType.CAMERA) {
                        IconButton(onClick = { controller.removeSource(src.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus", tint = SorotColors.SignalCrimson, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioMixerPanel(
    workspace: StudioWorkspaceState,
    controller: StudioWorkspaceController,
    onMicMuteToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Audio Mixer", style = MaterialTheme.typography.titleSmall, color = SorotColors.CloudWhite)

        workspace.audioChannels.forEach { channel ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SorotColors.StudioPanelElevated)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(channel.label, style = MaterialTheme.typography.labelMedium, color = SorotColors.CloudWhite)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (channel.muted) "MUTE" else "${(channel.volume * 100).toInt()}%",
                            style = SorotMonoStyles.TelemetryCompact,
                            color = if (channel.muted) SorotColors.SignalCrimson else SorotColors.TikTokCyan,
                        )
                        IconButton(
                            onClick = {
                                if (channel.id == AudioChannelId.MIC) {
                                    onMicMuteToggle()
                                } else {
                                    controller.toggleChannelMute(channel.id)
                                }
                            },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                imageVector = if (channel.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Bisukan ${channel.label}",
                                tint = if (channel.muted) SorotColors.SignalCrimson else SorotColors.MintSignal,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { if (channel.muted) 0f else channel.levelNormalized },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
                    color = if (channel.levelNormalized > 0.85f) SorotColors.WarmOchre else SorotColors.MintSignal,
                    trackColor = SorotColors.ObsidianSlate,
                )

                Slider(
                    value = channel.volume,
                    onValueChange = { controller.setChannelVolume(channel.id, it) },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = SorotColors.TikTokRose,
                        activeTrackColor = SorotColors.TikTokRose,
                    ),
                )

                if (channel.id == AudioChannelId.MIC) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Peredam Kebisingan (Noise Suppression)", style = MaterialTheme.typography.labelSmall, color = SorotColors.MistGray)
                        Switch(
                            checked = channel.noiseSuppression,
                            onCheckedChange = { controller.toggleMicNoiseSuppression() },
                        )
                    }
                }
            }
        }

        // Sound Effects Soundboard
        Text("Efek Suara (Soundboard)", style = MaterialTheme.typography.titleSmall, color = SorotColors.CloudWhite)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            workspace.soundEffects.forEach { sfx ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(SorotColors.StudioPanelElevated)
                        .border(1.dp, SorotColors.HairlineBorder, RoundedCornerShape(10.dp))
                        .clickable { controller.triggerSoundEffect(sfx.id) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "${sfx.emoji} ${sfx.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SorotColors.CloudWhite,
                    )
                }
            }
        }
    }
}

@Composable
fun ChatGiftInteractionPanel(
    workspace: StudioWorkspaceState,
    controller: StudioWorkspaceController,
    recentComments: List<LiveComment>,
    modifier: Modifier = Modifier,
) {
    var subTab by remember { mutableIntStateOf(0) }
    var inviteInput by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Chat & Gift", "Co-Host", "Ranking", "Monetisasi").forEachIndexed { idx, title ->
                FilterChip(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    label = { Text(title, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        when (subTab) {
            0 -> {
                if (recentComments.isEmpty()) {
                    Text(
                        text = "Komentar real-time dan notifikasi Gift akan mengalir di sini saat siaran aktif (Relay WSS / Simulator).",
                        style = MaterialTheme.typography.bodySmall,
                        color = SorotColors.MistGray,
                    )
                } else {
                    recentComments.takeLast(8).forEach { c ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(SorotColors.StudioPanelElevated)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "${c.authorName}: ${c.body}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SorotColors.CloudWhite,
                            )
                        }
                    }
                }
            }

            1 -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = inviteInput,
                        onValueChange = { inviteInput = it.take(30) },
                        label = { Text("Undang @username Co-Host") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            controller.inviteCoHost(inviteInput)
                            inviteInput = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SorotColors.TikTokRose),
                    ) {
                        Text("Undang")
                    }
                }

                workspace.coHosts.forEach { guest ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SorotColors.StudioPanelElevated)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(guest.displayName, style = MaterialTheme.typography.labelLarge, color = SorotColors.CloudWhite)
                            Text("@${guest.username} • ${guest.status.name}", style = MaterialTheme.typography.labelSmall, color = SorotColors.MistGray)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (guest.status == CoHostStatus.REQUESTING) {
                                Button(
                                    onClick = { controller.acceptCoHost(guest.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = SorotColors.MintSignal),
                                ) {
                                    Text("Terima", color = Color.Black, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            OutlinedButton(onClick = { controller.disconnectCoHost(guest.id) }) {
                                Text("Hapus", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            2 -> {
                Text("Peringkat Top Gifter Sesi Ini", style = MaterialTheme.typography.titleSmall, color = SorotColors.CloudWhite)
                workspace.gifterRankings.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SorotColors.StudioPanelElevated)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("#${entry.rank}", style = SorotMonoStyles.MetricMedium, color = SorotColors.WarmOchre)
                            Column {
                                Text(entry.displayName, style = MaterialTheme.typography.labelLarge, color = SorotColors.CloudWhite)
                                Text("@${entry.username}", style = MaterialTheme.typography.labelSmall, color = SorotColors.MistGray)
                            }
                        }
                        Text("${entry.coins} koin", style = SorotMonoStyles.TelemetryCompact, color = SorotColors.TikTokCyan)
                    }
                }
            }

            3 -> {
                val goal = workspace.monetizationGoal
                Text("Alat Monetisasi & Target LIVE", style = MaterialTheme.typography.titleSmall, color = SorotColors.CloudWhite)
                OutlinedTextField(
                    value = goal.title,
                    onValueChange = { controller.updateMonetizationGoal(goal.copy(title = it.take(40))) },
                    label = { Text("Judul Target LIVE") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LinearProgressIndicator(
                    progress = { goal.progress },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
                    color = SorotColors.TikTokRose,
                    trackColor = SorotColors.StudioPanelElevated,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${goal.currentCount} / ${goal.targetCount} ${goal.giftName}",
                        style = SorotMonoStyles.TelemetryCompact,
                        color = SorotColors.TikTokCyan,
                    )
                    OutlinedButton(
                        onClick = {
                            controller.recordGiftForLeaderboard("Penonton VIP", "vip_fan", 50)
                        },
                    ) {
                        Text("+ Simulasi Gift", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
fun PerformanceRecordPanel(
    workspace: StudioWorkspaceState,
    controller: StudioWorkspaceController,
    currentStreamSeconds: Long,
    modifier: Modifier = Modifier,
) {
    val perf = workspace.performance
    val rec = workspace.recording

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Monitor Performa Sistem & Jaringan", style = MaterialTheme.typography.titleSmall, color = SorotColors.CloudWhite)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PerfMetricTile("CPU", "${perf.cpuUsagePercent}%", perf.cpuUsagePercent < 75, Modifier.weight(1f))
            PerfMetricTile("RAM", "${perf.memoryUsedMb} MB", perf.memoryUsagePercent < 80, Modifier.weight(1f))
            PerfMetricTile("FPS", String.format(Locale.US, "%.1f", perf.fps), perf.fps >= 24f, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PerfMetricTile("Jaringan", SorotFormatters.formatBitrate(perf.bitrateKbps), perf.bitrateKbps >= 800, Modifier.weight(1f))
            PerfMetricTile("RTT", "${perf.rttMs} ms", perf.rttMs < 150L, Modifier.weight(1f))
            PerfMetricTile("Frame Drop", "${perf.droppedFrames}", perf.droppedFrames < 10, Modifier.weight(1f))
        }

        // Recording & Highlight Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = controller::toggleRecording,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (rec.isRecording) SorotColors.SignalCrimson else SorotColors.StudioPanelElevated,
                ),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(
                    imageVector = if (rec.isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                    contentDescription = null,
                    tint = if (rec.isRecording) Color.White else SorotColors.TikTokRose,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = if (rec.isRecording) "REC ${SorotFormatters.formatDuration(rec.recordedSeconds)}" else "Rekam Lokal",
                    style = SorotMonoStyles.TelemetryCompact,
                    color = Color.White,
                )
            }

            Button(
                onClick = { controller.captureHighlight(currentStreamSeconds) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = SorotColors.TikTokCyan),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Sorot Momen", style = MaterialTheme.typography.labelMedium, color = Color.Black)
            }
        }

        if (rec.highlights.isNotEmpty()) {
            Text("Sorotan Tersimpan (${rec.highlights.size})", style = MaterialTheme.typography.labelLarge, color = SorotColors.CloudWhite)
            rec.highlights.take(5).forEach { clip ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(SorotColors.StudioPanelElevated)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(clip.label, style = MaterialTheme.typography.bodySmall, color = SorotColors.CloudWhite)
                    Text(
                        text = SorotFormatters.formatDuration(clip.timestampSeconds),
                        style = SorotMonoStyles.TelemetryCompact,
                        color = SorotColors.TikTokCyan,
                    )
                }
            }
        }
    }
}

@Composable
private fun PerfMetricTile(
    label: String,
    value: String,
    healthy: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SorotColors.StudioPanelElevated)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (healthy) SorotColors.MintSignal else SorotColors.WarmOchre),
            )
            Text(label, style = MaterialTheme.typography.labelSmall, color = SorotColors.MistGray)
        }
        Text(value, style = SorotMonoStyles.MetricMedium, color = SorotColors.CloudWhite)
    }
}
