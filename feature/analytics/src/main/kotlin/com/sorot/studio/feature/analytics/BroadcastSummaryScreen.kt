package com.sorot.studio.feature.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sorot.studio.core.common.SorotFormatters
import com.sorot.studio.core.designsystem.components.GlassSurface
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.core.designsystem.theme.SorotMonoStyles
import com.sorot.studio.core.domain.model.BroadcastSummary
import java.util.Locale

@Composable
fun BroadcastSummaryScreen(
    summaryId: String,
    onDone: () -> Unit,
    viewModel: AnalyticsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(summaryId) {
        viewModel.loadSummary(summaryId)
    }

    val summary = state.selectedSummary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SorotColors.ObsidianSlate)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Ringkasan Siaran",
            style = MaterialTheme.typography.headlineMedium,
            color = SorotColors.CloudWhite,
        )

        if (summary == null) {
            Text(
                text = "Memuat data ringkasan lokal...",
                style = MaterialTheme.typography.bodyMedium,
                color = SorotColors.MistGray,
            )
        } else {
            GlassSurface(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(summary.title, style = MaterialTheme.typography.titleLarge, color = SorotColors.CloudWhite)
                    Text(
                        text = "${summary.destinationLabel} • ${summary.category}" +
                            if (summary.isPartialRecovery) " • Pemulihan Parsial" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = SorotColors.MistGray,
                    )
                }
            }

            // KPI Monospaced Grid
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Durasi", SorotFormatters.formatDuration(summary.durationSeconds), Modifier.weight(1f))
                KpiCard("Puncak Penonton", summary.peakViewers.toString(), Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Penonton Unik", summary.uniqueViewers.toString(), Modifier.weight(1f))
                KpiCard("Pengikut Baru", "+${summary.newFollowers}", Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Koin Hadiah", summary.totalGiftCoins.toString(), Modifier.weight(1f))
                KpiCard("Komentar", summary.totalComments.toString(), Modifier.weight(1f))
            }

            // Viewer Curve Chart
            GlassSurface(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Kurva Penonton", style = MaterialTheme.typography.titleMedium, color = SorotColors.CloudWhite)
                    ViewerCurveChart(points = summary.timeline)
                }
            }

            // Encoder Health Summary
            GlassSurface(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Kesehatan Siaran", style = MaterialTheme.typography.titleMedium, color = SorotColors.CloudWhite)
                    Text(
                        text = "Bitrate rata-rata: ${SorotFormatters.formatBitrate(summary.averageBitrateKbps)} • FPS rata-rata: ${String.format(Locale.US, "%.1f", summary.averageFps)}",
                        style = SorotMonoStyles.TelemetryCompact,
                        color = SorotColors.MintSignal,
                    )
                }
            }
        }

        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = SorotColors.AmberTerracotta),
        ) {
            Text("Kembali ke Studio")
        }
    }
}

@Composable
fun AnalyticsHistoryScreen(
    onOpenSummary: (String) -> Unit,
    viewModel: AnalyticsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SorotColors.ObsidianSlate)
            .statusBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Riwayat & Analitik",
            style = MaterialTheme.typography.headlineMedium,
            color = SorotColors.CloudWhite,
        )

        if (state.history.isEmpty()) {
            GlassSurface(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Belum ada riwayat siaran. Mulai siaran pertama Anda ke TikTok LIVE atau Simulator untuk melihat grafik performa di sini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SorotColors.MistGray,
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.history, key = { it.id }) { item ->
                    HistoryCard(summary = item, onClick = { onOpenSummary(item.id) })
                }
            }
        }
    }
}

@Composable
private fun KpiCard(label: String, value: String, modifier: Modifier = Modifier) {
    GlassSurface(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = SorotColors.MistGray)
            Text(value, style = SorotMonoStyles.MetricLarge, color = SorotColors.CloudWhite)
        }
    }
}

@Composable
private fun HistoryCard(summary: BroadcastSummary, onClick: () -> Unit) {
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(summary.title, style = MaterialTheme.typography.titleMedium, color = SorotColors.CloudWhite)
            Text(
                text = "${summary.destinationLabel} • ${SorotFormatters.formatDuration(summary.durationSeconds)} • Puncak ${summary.peakViewers} penonton • ${SorotFormatters.formatBitrate(summary.averageBitrateKbps)}",
                style = SorotMonoStyles.TelemetryCompact,
                color = SorotColors.MistGray,
            )
        }
    }
}
