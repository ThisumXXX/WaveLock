package com.wavelock.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wavelock.BuildConfig
import com.wavelock.UpdateInstallStage
import com.wavelock.ui.theme.WaveColors
import com.wavelock.update.AppUpdateInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateInstallerSheet(
    update: AppUpdateInfo,
    stage: UpdateInstallStage,
    progress: Float,
    downloadedBytes: Long,
    totalBytes: Long,
    errorText: String?,
    onDownloadAndInstall: () -> Unit,
    onGrantInstallPermission: () -> Unit,
    onOpenGitHubFallback: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = WaveColors.CardSurface,
        contentColor = WaveColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(WaveColors.SurfaceCyanTint)
                        .border(1.dp, WaveColors.ElectricCyan.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = WaveColors.ElectricCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "WaveLock v${update.versionName} Update",
                        color = WaveColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Installed: v${BuildConfig.VERSION_NAME} · Direct In-App Update",
                        color = WaveColors.ElectricCyan,
                        fontSize = 12.sp
                    )
                }
            }

            // Release Notes Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(WaveColors.CardSurfaceElevated)
                    .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "What's New",
                        color = WaveColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    if (update.apkSizeBytes > 0L) {
                        Text(
                            text = formatMb(update.apkSizeBytes),
                            color = WaveColors.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
                Text(
                    text = update.notes,
                    color = WaveColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }

            // Progress or Permission Guidance
            when (stage) {
                UpdateInstallStage.DOWNLOADING -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(WaveColors.InnerTileSurface)
                            .border(1.dp, WaveColors.ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Downloading directly in-app...",
                                color = WaveColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${(progress * 100).toInt()}%",
                                color = WaveColors.ElectricCyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = WaveColors.ElectricCyan,
                            trackColor = WaveColors.CardSurfaceElevated
                        )
                        if (totalBytes > 0L) {
                            Text(
                                text = "${formatMb(downloadedBytes)} / ${formatMb(totalBytes)}",
                                color = WaveColors.TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                UpdateInstallStage.NEEDS_INSTALL_PERMISSION -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(WaveColors.AmberWarn.copy(alpha = 0.12f))
                            .border(1.dp, WaveColors.AmberWarn.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Security, null, tint = WaveColors.AmberWarn, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Allow WaveLock to Install Updates",
                                color = WaveColors.AmberWarn,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "APK downloaded! Turn ON 'Allow from this source' once and WaveLock will open the installer automatically.",
                            color = WaveColors.TextPrimary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }

                UpdateInstallStage.FAILED -> {
                    if (!errorText.isNullOrBlank()) {
                        Text(
                            text = errorText,
                            color = WaveColors.CoralAlert,
                            fontSize = 12.sp
                        )
                    }
                }

                else -> Unit
            }

            // Primary Action CTA
            val primaryLabel = when (stage) {
                UpdateInstallStage.IDLE -> "Download & Install Now"
                UpdateInstallStage.DOWNLOADING -> "Downloading ${(progress * 100).toInt()}%..."
                UpdateInstallStage.NEEDS_INSTALL_PERMISSION -> "Allow App Installs"
                UpdateInstallStage.READY_TO_INSTALL -> "Install WaveLock v${update.versionName}"
                UpdateInstallStage.FAILED -> "Retry In-App Download"
            }
            val primaryIcon = when (stage) {
                UpdateInstallStage.NEEDS_INSTALL_PERMISSION -> Icons.Rounded.Security
                UpdateInstallStage.READY_TO_INSTALL -> Icons.Rounded.InstallMobile
                else -> Icons.Rounded.Download
            }

            Button(
                onClick = {
                    if (stage == UpdateInstallStage.NEEDS_INSTALL_PERMISSION) {
                        onGrantInstallPermission()
                    } else {
                        onDownloadAndInstall()
                    }
                },
                enabled = stage != UpdateInstallStage.DOWNLOADING,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(13.dp),
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(WaveColors.PrimaryButtonGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(primaryIcon, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = primaryLabel,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (stage == UpdateInstallStage.FAILED) {
                OutlinedButton(
                    onClick = onOpenGitHubFallback,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, WaveColors.CardBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = WaveColors.TextSecondary)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Release on GitHub", fontSize = 12.sp)
                }
            }
        }
    }
}

private fun formatMb(bytes: Long): String {
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return "%.2f MB".format(mb)
}
