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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Settings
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
import com.wavelock.radio.SriLankaCarrierId
import com.wavelock.radio.VoLteHelper
import com.wavelock.ui.theme.WaveColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoLteGuideSheet(
    carrierId: SriLankaCarrierId,
    isVoLteRegistered: Boolean,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val guide = VoLteHelper.guideFor(carrierId)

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
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                        imageVector = Icons.Rounded.Call,
                        contentDescription = null,
                        tint = WaveColors.ElectricCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "VoLTE Call Safety",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = WaveColors.TextPrimary
                    )
                    Text(
                        text = "${guide.carrierName} SIM",
                        fontSize = 12.sp,
                        color = WaveColors.ElectricCyan
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isVoLteRegistered) WaveColors.SurfaceEmeraldTint else WaveColors.CardSurfaceElevated)
                    .border(
                        width = 1.dp,
                        color = if (isVoLteRegistered) {
                            WaveColors.StatusDotGreen.copy(alpha = 0.55f)
                        } else {
                            WaveColors.AmberWarn.copy(alpha = 0.55f)
                        },
                        shape = RoundedCornerShape(14.dp)
                    )
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            (if (isVoLteRegistered) WaveColors.StatusDotGreen else WaveColors.AmberWarn)
                                .copy(alpha = 0.2f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isVoLteRegistered) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = if (isVoLteRegistered) WaveColors.StatusDotGreen else WaveColors.AmberWarn,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (isVoLteRegistered) {
                        "VoLTE Active — Normal calls work safely on 4G Only."
                    } else {
                        "Check VoLTE before using strict 4G Only so voice calls still ring."
                    },
                    color = WaveColors.TextPrimary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }

            Text(
                text = guide.stepsSummary,
                color = WaveColors.TextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { VoLteHelper.openSimSettings(ctx) },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, WaveColors.CardBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = WaveColors.TextPrimary)
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SIM Settings", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }

                if (!guide.actionLabel.isNullOrBlank()) {
                    Button(
                        onClick = { VoLteHelper.launchCarrierAction(ctx, guide) },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(WaveColors.PrimaryButtonGradient),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = guide.actionLabel,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
