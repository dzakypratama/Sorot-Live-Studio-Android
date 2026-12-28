package com.sorot.studio.feature.auth

import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.sorot.studio.core.designsystem.R as DesignR
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sorot.studio.core.common.SorotFormatters
import com.sorot.studio.core.designsystem.components.GlassSurface
import com.sorot.studio.core.designsystem.theme.SorotColors
import com.sorot.studio.core.designsystem.theme.SorotMonoStyles
import com.sorot.studio.core.domain.model.AuthSession

@Composable
fun TikTokAuthScreen(
    onAuthenticated: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity

    LaunchedEffect(state.session) {
        if (state.session != null) {
            onAuthenticated()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        SorotColors.ObsidianSlate,
                        SorotColors.GraphiteCard,
                        SorotColors.ObsidianSlate,
                    ),
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(SorotColors.BgCanvas)
                        .border(1.5.dp, SorotColors.AccentPrimary.copy(alpha = 0.75f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = DesignR.drawable.ic_brand_logo),
                        contentDescription = "Sorot Studio Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Text(
                    text = "Sorot Studio",
                    style = MaterialTheme.typography.displaySmall,
                    color = SorotColors.CloudWhite,
                )
                Text(
                    text = "Studio live streaming satu tangan untuk menyiarkan langsung ke TikTok LIVE dengan kualitas 9:16 stabil.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = SorotColors.MistGray,
                )

                GlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = SorotColors.MintSignal,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "OAuth 2.0 + PKCE Resmi TikTok",
                                style = MaterialTheme.typography.titleSmall,
                                color = SorotColors.CloudWhite,
                            )
                            Text(
                                text = "Sorot Studio tidak pernah meminta kata sandi TikTok Anda. Token & Stream Key disimpan terenkripsi di Android Keystore.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SorotColors.MistGray,
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Checkbox(
                        checked = state.ageConfirmed18Plus,
                        onCheckedChange = viewModel::toggleAgeConfirmed,
                        colors = CheckboxDefaults.colors(checkedColor = SorotColors.AmberTerracotta),
                    )
                    Text(
                        text = "Saya berusia minimal 18 tahun sesuai syarat kreator LIVE.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SorotColors.CloudWhite,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Checkbox(
                        checked = state.guidelinesAccepted,
                        onCheckedChange = viewModel::toggleGuidelinesAccepted,
                        colors = CheckboxDefaults.colors(checkedColor = SorotColors.AmberTerracotta),
                    )
                    Text(
                        text = "Saya menyetujui Pedoman Komunitas & Kebijakan Konten UGC Sorot Studio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SorotColors.CloudWhite,
                    )
                }

                if (state.errorMessage != null) {
                    Text(
                        text = state.errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = SorotColors.SignalCrimson,
                    )
                }

                Button(
                    onClick = { activity?.let(viewModel::startTikTokLogin) },
                    enabled = !state.isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SorotColors.AmberTerracotta,
                        contentColor = SorotColors.CloudWhite,
                    ),
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = SorotColors.CloudWhite,
                        )
                    } else {
                        Text(
                            text = "Lanjutkan dengan TikTok",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                if (state.isDebugBuild) {
                    OutlinedButton(
                        onClick = viewModel::signInWithDemoAccount,
                        enabled = !state.isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(
                            text = "Demo Akun TikTok (Debug)",
                            color = SorotColors.CloudWhite,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AccountSettingsSection(
    session: AuthSession,
    onSignOut: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(SorotColors.BgSurfaceHover)
                        .border(1.dp, SorotColors.BorderSubtle, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!session.user.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = session.user.avatarUrl,
                            contentDescription = "Foto Profil TikTok",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(
                            text = session.user.displayName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleLarge,
                            color = SorotColors.TextPrimary,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = session.user.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = SorotColors.CloudWhite,
                        )
                        if (session.user.isVerified) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Terverifikasi",
                                tint = SorotColors.MintSignal,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Text(
                        text = "@${session.user.username}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SorotColors.MistGray,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = SorotFormatters.formatCompactCount(session.user.followerCount),
                        style = SorotMonoStyles.MetricMedium,
                        color = SorotColors.CloudWhite,
                    )
                    Text(
                        text = if (session.user.isEstimatedLiveEligible) "Layak LIVE" else "< 1K pengikut",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (session.user.isEstimatedLiveEligible) SorotColors.MintSignal else SorotColors.WarmOchre,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Keluar")
                }
                OutlinedButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SorotColors.SignalCrimson),
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Hapus Akun")
                }
            }
        }
    }
}

@Composable
fun DeleteAccountDialog(
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SorotColors.GraphiteCard,
        titleContentColor = SorotColors.CloudWhite,
        textContentColor = SorotColors.MistGray,
        title = { Text("Hapus Akun & Data Lokal?") },
        text = {
            Text(
                "Tindakan ini akan mencabut sesi TikTok di Sorot Studio, menghapus Stream Key terenkripsi, dan menghapus riwayat siaran lokal secara permanen.",
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(containerColor = SorotColors.SignalCrimson),
            ) {
                Text("Hapus Permanen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = SorotColors.MistGray)
            }
        },
    )
}
