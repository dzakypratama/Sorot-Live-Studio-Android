package com.sorot.studio.feature.moderation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sorot.studio.core.designsystem.components.SorotModalBottomSheet
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.core.domain.model.ModerationAction
import com.sorot.studio.core.domain.model.ReportReason
import com.sorot.studio.core.domain.model.ViewerMember

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AudienceModerationSheet(
    broadcastId: String,
    viewers: List<ViewerMember>,
    onAppliedLocally: (String, ModerationAction) -> Unit,
    onDismiss: () -> Unit,
    viewModel: ModerationViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    var reportingViewer by remember { mutableStateOf<ViewerMember?>(null) }

    LaunchedEffect(viewers) {
        viewModel.syncViewers(viewers)
    }

    SorotModalBottomSheet(
        onDismissRequest = onDismiss,
        liveModeMaxHeightFraction = 0.45f,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = SorotColors.GraphiteCard,
                contentColor = SorotColors.AmberTerracotta,
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Penonton") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Mod & Blokir") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Privasi & Filter") })
            }

            state.feedbackMessage?.let { msg ->
                Text(msg, style = MaterialTheme.typography.bodySmall, color = SorotColors.MintSignal)
            }

            when (selectedTab) {
                0 -> {
                    val active = state.viewers.filterNot { it.isBlocked }
                    if (active.isEmpty()) {
                        Text(
                            text = "Daftar penonton muncul saat terhubung ke Relay Bridge WSS atau Simulator.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SorotColors.MistGray,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(active, key = { it.userId }) { viewer ->
                                ViewerRow(
                                    viewer = viewer,
                                    onMuteToggle = {
                                        val act = if (viewer.isMuted) ModerationAction.UNMUTE else ModerationAction.MUTE
                                        viewModel.applyViewerAction(broadcastId, viewer, act, onAppliedLocally)
                                    },
                                    onBlock = {
                                        viewModel.applyViewerAction(broadcastId, viewer, ModerationAction.BLOCK, onAppliedLocally)
                                    },
                                    onModToggle = {
                                        val act = if (viewer.isModerator) {
                                            ModerationAction.DEMOTE_MODERATOR
                                        } else {
                                            ModerationAction.PROMOTE_MODERATOR
                                        }
                                        viewModel.applyViewerAction(broadcastId, viewer, act, onAppliedLocally)
                                    },
                                    onReport = { reportingViewer = viewer },
                                )
                            }
                        }
                    }
                }

                1 -> {
                    val managed = state.viewers.filter { it.isModerator || it.isBlocked || it.isMuted }
                    if (managed.isEmpty()) {
                        Text(
                            text = "Belum ada moderator atau penonton yang dibatasi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SorotColors.MistGray,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(managed, key = { it.userId }) { viewer ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(viewer.displayName, style = MaterialTheme.typography.titleSmall)
                                        val status = buildList {
                                            if (viewer.isModerator) add("Moderator")
                                            if (viewer.isMuted) add("Dibisukan")
                                            if (viewer.isBlocked) add("Diblokir")
                                        }.joinToString(" • ")
                                        Text(status, style = MaterialTheme.typography.bodySmall, color = SorotColors.MistGray)
                                    }
                                    if (viewer.isBlocked) {
                                        TextButton(
                                            onClick = {
                                                viewModel.applyViewerAction(
                                                    broadcastId,
                                                    viewer,
                                                    ModerationAction.UNBLOCK,
                                                    onAppliedLocally,
                                                )
                                            },
                                        ) {
                                            Text("Buka Blokir")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Chat Pengikut Saja", style = MaterialTheme.typography.titleSmall)
                            Switch(
                                checked = state.rule.followersOnlyChat,
                                onCheckedChange = viewModel::toggleFollowersOnlyChat,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0, 5, 15, 30).forEach { sec ->
                                FilterChip(
                                    selected = state.rule.slowModeSeconds == sec,
                                    onClick = { viewModel.updateSlowMode(sec) },
                                    label = { Text(if (sec == 0) "Normal" else "Lambat ${sec}d") },
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = state.newKeywordInput,
                                onValueChange = viewModel::onKeywordInputChanged,
                                label = { Text("Tambah kata terlarang") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = viewModel::addBlockedKeyword,
                                colors = ButtonDefaults.buttonColors(containerColor = SorotColors.AmberTerracotta),
                            ) {
                                Text("Blokir")
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.rule.blockedKeywords.forEach { word ->
                                InputChip(
                                    selected = false,
                                    onClick = { viewModel.removeBlockedKeyword(word) },
                                    label = { Text(word) },
                                    trailingIcon = {
                                        Icon(Icons.Rounded.Close, contentDescription = "Hapus kata")
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    reportingViewer?.let { target ->
        ReportContentDialog(
            targetName = target.displayName,
            onDismiss = { reportingViewer = null },
            onSubmit = { reason, notes ->
                viewModel.submitReport(broadcastId, target.userId, null, reason, notes)
                reportingViewer = null
            },
        )
    }
}

@Composable
private fun ViewerRow(
    viewer: ViewerMember,
    onMuteToggle: () -> Unit,
    onBlock: () -> Unit,
    onModToggle: () -> Unit,
    onReport: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(viewer.displayName, style = MaterialTheme.typography.titleSmall, color = SorotColors.CloudWhite)
            Text(
                text = "@${viewer.username}" + if (viewer.isModerator) " • MOD" else "",
                style = MaterialTheme.typography.bodySmall,
                color = SorotColors.MistGray,
            )
        }
        Row {
            IconButton(onClick = onModToggle) {
                Icon(
                    Icons.Rounded.Shield,
                    contentDescription = "Moderator",
                    tint = if (viewer.isModerator) SorotColors.MintSignal else SorotColors.MistGray,
                )
            }
            IconButton(onClick = onMuteToggle) {
                Icon(
                    Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = "Bisukan",
                    tint = if (viewer.isMuted) SorotColors.WarmOchre else SorotColors.MistGray,
                )
            }
            IconButton(onClick = onBlock) {
                Icon(Icons.Rounded.Block, contentDescription = "Blokir", tint = SorotColors.SignalCrimson)
            }
            IconButton(onClick = onReport) {
                Icon(Icons.Rounded.Flag, contentDescription = "Laporkan UGC", tint = SorotColors.MistGray)
            }
        }
    }
}

@Composable
fun ReportContentDialog(
    targetName: String,
    onDismiss: () -> Unit,
    onSubmit: (ReportReason, String) -> Unit,
) {
    var selectedReason by remember { mutableStateOf(ReportReason.HARASSMENT) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SorotColors.GraphiteCard,
        title = { Text("Laporkan $targetName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ReportReason.entries.forEach { reason ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason },
                        )
                        Text(reason.label, style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(180) },
                    label = { Text("Catatan tambahan (opsional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedReason, notes) },
                colors = ButtonDefaults.buttonColors(containerColor = SorotColors.SignalCrimson),
            ) {
                Text("Kirim Laporan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}
