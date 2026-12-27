package com.wavelock.ui

import android.os.Build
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wavelock.control.ControlBackendMode
import com.wavelock.control.OemBandMenuLauncher
import com.wavelock.control.OemDeviceHint
import com.wavelock.ui.theme.WaveColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupShizukuSheet(
    backendMode: ControlBackendMode,
    shizukuInstalled: Boolean,
    shizukuOutdatedForAndroid16: Boolean = false,
    deviceHint: OemDeviceHint = OemBandMenuLauncher.detectDeviceHint(),
    onAuthorizeClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(WaveColors.SurfaceCyanTint)
                        .border(1.dp, WaveColors.ElectricCyan.copy(alpha = 0.45f), RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = WaveColors.ElectricCyan,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Auto-Pilot Setup",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = WaveColors.TextPrimary
                    )
                    Text(
                        text = "No root or PC needed",
                        fontSize = 12.sp,
                        color = WaveColors.ElectricCyan
                    )
                }
            }

            Text(
                text = "Connect Shizuku once so WaveLock can lock bands automatically.",
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = WaveColors.TextSecondary
            )

            if (shizukuOutdatedForAndroid16) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(WaveColors.AmberWarn.copy(alpha = 0.12f))
                        .border(1.dp, WaveColors.AmberWarn.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WarningAmber, null, tint = WaveColors.AmberWarn, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Update Shizuku",
                            color = WaveColors.AmberWarn,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                    Text(
                        text = "Android ${Build.VERSION.RELEASE} requires Shizuku v13.6.0 or newer.",
                        color = WaveColors.TextPrimary,
                        fontSize = 12.sp
                    )
                    Button(
                        onClick = { OemBandMenuLauncher.openShizukuAndroid16Releases(ctx) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WaveColors.AmberWarn,
                            contentColor = WaveColors.PureBlack
                        )
                    ) {
                        Text("Download Update", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }

            SetupStepRow(
                step = "1",
                title = if (shizukuInstalled) "Shizuku Installed" else "Install Shizuku",
                body = "Open or install the free Shizuku app.",
                done = shizukuInstalled
            )
            SetupStepRow(
                step = "2",
                title = "Pair Wireless Debugging",
                body = "Turn on Wireless Debugging in Developer Options and pair with code.",
                done = backendMode == ControlBackendMode.SHIZUKU_READY ||
                    backendMode == ControlBackendMode.SHIZUKU_PERMISSION_NEEDED
            )
            SetupStepRow(
                step = "3",
                title = "Start & Enable Boot Auto-Start",
                body = "Tap Start in Shizuku (and turn on 'Start on boot' once), then allow WaveLock below.",
                done = backendMode == ControlBackendMode.SHIZUKU_READY
            )

            if (!deviceHint.devOptionsExtraTip.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(WaveColors.SurfaceCyanTint.copy(alpha = 0.7f))
                        .border(1.dp, WaveColors.ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeveloperMode,
                        contentDescription = null,
                        tint = WaveColors.ElectricCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = deviceHint.devOptionsExtraTip,
                        color = WaveColors.TextPrimary,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }

            Spacer(Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { OemBandMenuLauncher.openShizukuOrStore(ctx) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, WaveColors.CardBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = WaveColors.TextPrimary)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (shizukuInstalled) "Open Shizuku" else "Get Shizuku", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { OemBandMenuLauncher.openDeveloperOptions(ctx) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, WaveColors.CardBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = WaveColors.TextPrimary)
                ) {
                    Icon(Icons.Rounded.DeveloperMode, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Dev Options", fontSize = 12.sp)
                }
            }

            Button(
                onClick = {
                    if (backendMode == ControlBackendMode.SHIZUKU_PERMISSION_NEEDED) {
                        onAuthorizeClick()
                    } else {
                        onRefreshClick()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(WaveColors.PrimaryButtonGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (backendMode) {
                            ControlBackendMode.SHIZUKU_READY -> "Connected"
                            ControlBackendMode.SHIZUKU_PERMISSION_NEEDED -> "Allow WaveLock"
                            else -> "Check Status"
                        },
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupStepRow(
    step: String,
    title: String,
    body: String,
    done: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(WaveColors.CardSurfaceElevated)
            .border(
                width = 1.dp,
                color = if (done) WaveColors.StatusDotGreen.copy(alpha = 0.5f) else WaveColors.CardBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (done) WaveColors.EmeraldGlow else WaveColors.SurfaceCyanTint),
            contentAlignment = Alignment.Center
        ) {
            if (done) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            } else {
                Text(step, color = WaveColors.ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = WaveColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(body, color = WaveColors.TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
}
