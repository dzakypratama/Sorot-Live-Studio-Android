package com.sorot.studio.feature.onboarding

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sorot.studio.core.common.SorotFormatters
import com.sorot.studio.core.designsystem.components.GlassSurface
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.core.designsystem.theme.SorotMonoStyles

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    fun syncCurrentPermissions(permanentlyDenied: Boolean = false) {
        val cam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val mic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        viewModel.updatePermissions(cam, mic, notif, permanentlyDenied)
    }

    LaunchedEffect(Unit) {
        syncCurrentPermissions()
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val cam = results[Manifest.permission.CAMERA] ?: state.cameraGranted
        val mic = results[Manifest.permission.RECORD_AUDIO] ?: state.micGranted
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            results[Manifest.permission.POST_NOTIFICATIONS] ?: state.notificationGranted
        } else {
            true
        }
        viewModel.updatePermissions(cam, mic, notif, permanentlyDenied = (!cam || !mic))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SorotColors.ObsidianSlate)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Siapkan Studio Anda",
                style = MaterialTheme.typography.headlineMedium,
                color = SorotColors.CloudWhite,
            )
            Text(
                text = "Berikan izin kamera, mikrofon, dan notifikasi layanan latar depan agar siaran ke TikTok LIVE berjalan tanpa jeda.",
                style = MaterialTheme.typography.bodyMedium,
                color = SorotColors.MistGray,
            )

            PermissionStatusRow(
                icon = Icons.Rounded.CameraAlt,
                title = "Kamera (Camera2 + GLES)",
                subtitle = "Menangkap video potret 9:16 & overlay WYSIWYG.",
                granted = state.cameraGranted,
            )
            PermissionStatusRow(
                icon = Icons.Rounded.Mic,
                title = "Mikrofon (AAC-LC 44.1 kHz)",
                subtitle = "Menangkap suara jernih dengan pemantauan VU meter.",
                granted = state.micGranted,
            )
            PermissionStatusRow(
                icon = Icons.Rounded.Notifications,
                title = "Notifikasi Siaran Aktif",
                subtitle = "Menampilkan timer LIVE dan tombol akhiri cepat.",
                granted = state.notificationGranted,
            )

            NetworkProbeCard(
                isProbing = state.isProbingNetwork,
                uploadKbps = state.estimatedUploadKbps,
                recommendedLabel = state.recommendedProfile.label,
                onProbe = viewModel::runNetworkCalibration,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!state.readyToProceed) {
                Button(
                    onClick = {
                        val perms = buildList {
                            add(Manifest.permission.CAMERA)
                            add(Manifest.permission.RECORD_AUDIO)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }.toTypedArray()
                        launcher.launch(perms)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SorotColors.AmberTerracotta),
                ) {
                    Text("Izinkan Kamera & Mikrofon")
                }

                if (state.permanentlyDenied) {
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null),
                            )
                            context.startActivity(intent)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("Buka Pengaturan Aplikasi", color = SorotColors.CloudWhite)
                    }
                }
            } else {
                Button(
                    onClick = { viewModel.completeOnboarding(onFinished) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SorotColors.AmberTerracotta),
                ) {
                    Text("Masuk ke Studio", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun PermissionStatusRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
) {
    GlassSurface(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) SorotColors.MintSignal else SorotColors.AmberTerracotta,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = SorotColors.CloudWhite)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SorotColors.MistGray)
            }
            if (granted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Diizinkan",
                    tint = SorotColors.MintSignal,
                )
            }
        }
    }
}

@Composable
fun NetworkProbeCard(
    isProbing: Boolean,
    uploadKbps: Int?,
    recommendedLabel: String,
    onProbe: () -> Unit,
) {
    GlassSurface(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, tint = SorotColors.IndigoPulse)
                    Text("Kalibrasi Jaringan", style = MaterialTheme.typography.titleSmall, color = SorotColors.CloudWhite)
                }
                OutlinedButton(onClick = onProbe, enabled = !isProbing) {
                    if (isProbing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Uji", color = SorotColors.CloudWhite)
                    }
                }
            }
            if (uploadKbps != null) {
                Text(
                    text = "Estimasi unggah: ${SorotFormatters.formatBitrate(uploadKbps)} • Rekomendasi: $recommendedLabel",
                    style = SorotMonoStyles.TelemetryCompact,
                    color = SorotColors.MintSignal,
                )
            } else {
                Text(
                    text = "Preset default: $recommendedLabel (H.264 GOP 2s, AAC 44.1 kHz)",
                    style = MaterialTheme.typography.bodySmall,
                    color = SorotColors.MistGray,
                )
            }
        }
    }
}
