package com.wavelock.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wavelock.BuildConfig
import com.wavelock.ui.theme.WaveColors
import com.wavelock.update.AppUpdateInfo
import com.wavelock.update.WaveLockUpdateChecker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSheet(
    isCheckingUpdate: Boolean,
    availableUpdate: AppUpdateInfo?,
    updateCheckMessage: String?,
    onCheckForUpdates: () -> Unit,
    onOpenUpdateInstaller: () -> Unit,
    onCopyContact: () -> Unit,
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
                .padding(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // App Identity Hero Banner
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF102447), Color(0xFF0A1429))
                        )
                    )
                    .border(1.dp, WaveColors.ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                    .padding(vertical = 20.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF060E20))
                        .border(1.2.dp, WaveColors.ElectricCyan.copy(alpha = 0.55f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    RisingWLogoMark(
                        modifier = Modifier.size(40.dp),
                        progress = 1f,
                        keyholeColor = Color(0xFF060E20)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "WaveLock",
                    color = WaveColors.TextPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(WaveColors.SurfaceCyanTint)
                        .border(1.dp, WaveColors.ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(WaveColors.StatusDotGreen)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} · 100% Free Edition",
                        color = WaveColors.ElectricCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Smart 4G LTE & 5G Band Stabilizer for Sri Lanka",
                    color = WaveColors.TextSecondary,
                    fontSize = 12.sp
                )
            }

            // Developer & Contact Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(WaveColors.CardSurfaceElevated)
                    .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(WaveColors.SurfaceSelectedBlue)
                            .border(1.dp, WaveColors.AccentBlue.copy(alpha = 0.45f), RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = WaveColors.ElectricCyan,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Developer",
                            color = WaveColors.TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = WaveLockUpdateChecker.DEVELOPER_NAME,
                            color = WaveColors.TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(WaveColors.CardBorder)
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Contact Number",
                                color = WaveColors.TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = WaveLockUpdateChecker.DEVELOPER_CONTACT,
                                color = WaveColors.ElectricCyan,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ContactActionChip(
                            icon = Icons.Rounded.Call,
                            label = "Call",
                            tint = WaveColors.StatusDotGreen,
                            modifier = Modifier.weight(1f),
                            onClick = { WaveLockUpdateChecker.dialDeveloper(ctx) }
                        )
                        ContactActionChip(
                            icon = Icons.AutoMirrored.Rounded.Chat,
                            label = "WhatsApp",
                            tint = WaveColors.ElectricCyan,
                            modifier = Modifier.weight(1f),
                            onClick = { WaveLockUpdateChecker.openWhatsApp(ctx) }
                        )
                        ContactActionChip(
                            icon = Icons.Rounded.ContentCopy,
                            label = "Copy",
                            tint = WaveColors.AccentBlue,
                            modifier = Modifier.weight(1f),
                            onClick = onCopyContact
                        )
                    }
                }
            }

            // Official GitHub & Live In-App Updates Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(WaveColors.CardSurfaceElevated)
                    .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            tint = WaveColors.ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Official GitHub Releases",
                                color = WaveColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "github.com/${WaveLockUpdateChecker.GITHUB_OWNER}/${WaveLockUpdateChecker.GITHUB_REPO}",
                                color = WaveColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                if (!updateCheckMessage.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(WaveColors.InnerTileSurface)
                            .border(1.dp, WaveColors.InnerTileBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (availableUpdate != null) Icons.Rounded.SystemUpdate else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (availableUpdate != null) WaveColors.ElectricCyan else WaveColors.StatusDotGreen,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = updateCheckMessage,
                            color = WaveColors.TextPrimary,
                            fontSize = 12.sp
                        )
                    }
                }

                // Primary In-App Update Button
                Button(
                    onClick = {
                        if (availableUpdate != null) onOpenUpdateInstaller() else onCheckForUpdates()
                    },
                    enabled = !isCheckingUpdate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(WaveColors.PrimaryButtonGradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isCheckingUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Checking GitHub...", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            } else {
                                Icon(Icons.Rounded.SystemUpdate, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (availableUpdate != null) {
                                        "Install WaveLock v${availableUpdate.versionName} In-App"
                                    } else {
                                        "Check for In-App Updates"
                                    },
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            WaveLockUpdateChecker.openUrl(ctx, WaveLockUpdateChecker.GITHUB_RELEASES_URL)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(1.dp, WaveColors.CardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = WaveColors.TextPrimary)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("GitHub", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { WaveLockUpdateChecker.shareApp(ctx) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(1.dp, WaveColors.CardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = WaveColors.TextPrimary)
                    ) {
                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share App", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(WaveColors.InnerTileSurface)
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = WaveColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
