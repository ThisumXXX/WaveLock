package com.wavelock.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wavelock.BuildConfig
import com.wavelock.WaveLockTab
import com.wavelock.WaveLockUiState
import com.wavelock.control.ControlBackendMode
import com.wavelock.control.NetworkModePreset
import com.wavelock.radio.BandInfo
import com.wavelock.radio.CarrierProfile
import com.wavelock.radio.RankedBandCandidate
import com.wavelock.radio.SimSlotInfo
import com.wavelock.radio.SriLankaCarrierDb
import com.wavelock.service.AutoLockStateMachine
import com.wavelock.ui.theme.WaveColors
import com.wavelock.update.AppUpdateInfo
import com.wavelock.update.WaveLockUpdateChecker
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: WaveLockUiState,
    onRequestPermissions: () -> Unit,
    onSelectSim: (Int) -> Unit,
    onToggleAutoLock: (Boolean) -> Unit,
    onUnlockAll: () -> Unit,
    onRescanNow: () -> Unit,
    onSelectTab: (WaveLockTab) -> Unit,
    onSelectNetworkPreset: (NetworkModePreset) -> Unit,
    onToggleManualLteBand: (Int) -> Unit,
    onToggleManualNrBand: (Int) -> Unit,
    onApplyComboPreset: (List<Int>, List<Int>) -> Unit,
    onApplyManualLock: () -> Unit,
    onOpenOemBandMenu: () -> Unit,
    onOpenShizukuSetup: () -> Unit,
    onAuthorizeShizuku: () -> Unit,
    onDismissBanner: () -> Unit,
    onRunSpeedCheck: () -> Unit,
    onOpenVoLteGuide: () -> Unit,
    onOpenAbout: () -> Unit,
    onShareApp: () -> Unit,
    onOpenUpdateInstaller: () -> Unit,
    onDismissUpdate: () -> Unit
) {
    val ctx = LocalContext.current
    val snap = state.snapshot
    val carrier = snap.activeSim?.profile ?: SriLankaCarrierDb.GENERIC
    val isLockedOrActive = state.guardian.isRunning ||
        state.guardian.state == AutoLockStateMachine.State.LOCKED
    val isScanning = state.isPinging ||
        state.guardian.state == AutoLockStateMachine.State.SCANNING ||
        state.guardian.state == AutoLockStateMachine.State.RECOVERING_NO_SERVICE
    val isPrivileged = state.backendMode == ControlBackendMode.SHIZUKU_READY ||
        state.backendMode == ControlBackendMode.ROOT_READY

    var showIntro by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        if (showIntro) {
            delay(1000L)
            showIntro = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WaveColors.PureBlack)
    ) {
        // Subtle Ambient Aurora Background Glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0E3A63).copy(alpha = 0.42f),
                        Color(0xFF1E1B4B).copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.04f),
                    radius = size.width * 0.95f
                ),
                center = Offset(size.width * 0.5f, size.height * 0.04f),
                radius = size.width * 0.95f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF065F46).copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.9f, size.height * 0.42f),
                    radius = size.width * 0.65f
                ),
                center = Offset(size.width * 0.9f, size.height * 0.42f),
                radius = size.width * 0.65f
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Vibrant Executive Top Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF0D2042), Color(0xFF071126))
                                    )
                                )
                                .border(1.dp, WaveColors.ElectricCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            RisingWLogoMark(
                                modifier = Modifier.size(25.dp),
                                progress = 1f,
                                keyholeColor = Color(0xFF09152B)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "WaveLock",
                                color = WaveColors.TextPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp
                            )
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} · Free",
                                color = WaveColors.ElectricCyan,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val dotColor = when (state.backendMode) {
                            ControlBackendMode.SHIZUKU_READY,
                            ControlBackendMode.ROOT_READY -> WaveColors.StatusDotGreen
                            ControlBackendMode.SHIZUKU_PERMISSION_NEEDED -> WaveColors.AmberWarn
                            ControlBackendMode.GUIDED_STANDARD -> WaveColors.TextMuted
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(WaveColors.CardSurfaceElevated)
                                .border(
                                    width = 1.dp,
                                    color = if (isPrivileged) WaveColors.StatusDotGreen.copy(alpha = 0.45f) else WaveColors.CardBorder,
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .clickable {
                                    if (state.backendMode == ControlBackendMode.SHIZUKU_PERMISSION_NEEDED) {
                                        onAuthorizeShizuku()
                                    } else {
                                        onOpenShizukuSetup()
                                    }
                                }
                                .padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = state.backendMode.badge,
                                color = WaveColors.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }

                        HeaderIconButton(
                            icon = Icons.Rounded.Share,
                            contentDescription = "Share",
                            tint = WaveColors.AccentBlue,
                            onClick = onShareApp
                        )
                        HeaderIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "Refresh",
                            tint = WaveColors.ElectricCyan,
                            onClick = onRescanNow
                        )
                        HeaderIconButton(
                            icon = Icons.Rounded.Info,
                            contentDescription = "About",
                            tint = WaveColors.TextPrimary,
                            onClick = onOpenAbout
                        )
                    }
                }
            }

            // 1b. Live In-App GitHub Update Banner
            val updateInfo = state.availableUpdate
            if (updateInfo != null) {
                item {
                    InAppUpdateBanner(
                        update = updateInfo,
                        onUpdateClick = onOpenUpdateInstaller,
                        onDismiss = onDismissUpdate
                    )
                }
            }

            // 2. Permission Request Card
            if (!snap.hasPermissions) {
                item {
                    PermissionCard(onGrantClick = onRequestPermissions)
                }
            }

            // 3. Feedback Toast Strip
            if (!state.statusBanner.isNullOrBlank()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(WaveColors.SurfaceCyanTint)
                            .border(1.dp, WaveColors.ElectricCyan.copy(alpha = 0.45f), RoundedCornerShape(13.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = WaveColors.ElectricCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = state.statusBanner,
                            color = WaveColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissBanner, modifier = Modifier.size(22.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss",
                                tint = WaveColors.TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            // 4. Dual-SIM Segmented Bar
            if (snap.sims.size > 1) {
                item {
                    DualSimSegmentedBar(
                        sims = snap.sims,
                        activeSubId = snap.activeSim?.subId,
                        onSelectSim = onSelectSim
                    )
                }
            }

            // 5. Signal-Reactive Aurora Hero Card
            item {
                HeroSignalCard(
                    state = state,
                    carrier = carrier,
                    isActive = isLockedOrActive,
                    isScanning = isScanning,
                    onToggleAutoLock = onToggleAutoLock,
                    onUnlockAll = onUnlockAll,
                    onRunSpeedCheck = onRunSpeedCheck
                )
            }

            // 6. Auto-Pilot Prompt Row
            if (!isPrivileged) {
                item {
                    AutoPilotPromptRow(
                        needsPermission = state.backendMode == ControlBackendMode.SHIZUKU_PERMISSION_NEEDED,
                        onActionClick = {
                            if (state.backendMode == ControlBackendMode.SHIZUKU_PERMISSION_NEEDED) {
                                onAuthorizeShizuku()
                            } else {
                                onOpenShizukuSetup()
                            }
                        }
                    )
                }
            }

            // 7. Gradient 2-Segment Mode Bar
            item {
                ModeSegmentedBar(
                    selectedTab = state.selectedTab,
                    onSelectTab = onSelectTab
                )
            }

            // 8. Active Mode Card
            item {
                AnimatedContent(
                    targetState = state.selectedTab,
                    transitionSpec = {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                    },
                    label = "tab_content"
                ) { tab ->
                    when (tab) {
                        WaveLockTab.AUTO_LOCK -> AutoModeCard(
                            selectedPreset = state.selectedNetworkPreset,
                            isVoLteRegistered = snap.isVoLteRegistered,
                            onSelectPreset = onSelectNetworkPreset,
                            onOpenVoLteGuide = onOpenVoLteGuide
                        )

                        WaveLockTab.MANUAL_BANDS -> ManualLockCard(
                            carrier = carrier,
                            selectedLte = state.manualLteBands,
                            selectedNr = state.manualNrBands,
                            isApplying = state.isApplyingLock,
                            onToggleLte = onToggleManualLteBand,
                            onToggleNr = onToggleManualNrBand,
                            onApplyCombo = onApplyComboPreset,
                            onApplyLock = onApplyManualLock,
                            onUnlockAll = onUnlockAll,
                            onOpenRadioMenu = onOpenOemBandMenu
                        )
                    }
                }
            }

            // 9. Nearby Bands Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Nearby Bands",
                        color = WaveColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    if (snap.hasPermissions && !snap.isLocationEnabled) {
                        Text(
                            text = "Turn on Location",
                            color = WaveColors.ElectricCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(WaveColors.SurfaceCyanTint)
                                .clickable {
                                    runCatching {
                                        ctx.startActivity(
                                            Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    } else {
                        Text(
                            text = "${snap.rankedBands.size} active",
                            color = WaveColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            if (snap.rankedBands.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(WaveColors.CardSurface)
                            .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (snap.hasPermissions) {
                                "No 4G/5G bands detected yet. Tap refresh to scan."
                            } else {
                                "Allow signal access above to view available bands."
                            },
                            color = WaveColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                itemsIndexed(snap.rankedBands, key = { _, c -> c.cell.bandInfo.code }) { idx, cand ->
                    DetectedBandRow(
                        candidate = cand,
                        showBestTag = idx == 0 && snap.rankedBands.size > 1,
                        onQuickLock = {
                            val b = cand.cell.bandInfo
                            if (b.is5gNr) {
                                onApplyComboPreset(emptyList(), listOf(b.band))
                            } else {
                                onApplyComboPreset(listOf(b.band), emptyList())
                            }
                        }
                    )
                }
            }

            // 10. Sleek Developer & About Footer Card
            item {
                AboutFooterCard(onClick = onOpenAbout)
            }
        }

        // Launch Reveal Overlay
        WaveLockLaunchIntroOverlay(visible = showIntro)
    }
}

@Composable
private fun InAppUpdateBanner(
    update: AppUpdateInfo,
    onUpdateClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF0E294D), Color(0xFF14214C))
                )
            )
            .border(1.dp, WaveColors.ElectricCyan.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
            .clickable(onClick = onUpdateClick)
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(WaveColors.ElectricCyan.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = WaveColors.ElectricCyan,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "WaveLock v${update.versionName} Available",
                color = WaveColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
            Text(
                text = "Install directly in-app · ${update.notes}",
                color = WaveColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(9.dp))
                .background(WaveColors.PrimaryButtonGradient)
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text("Update", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss",
                tint = WaveColors.TextMuted,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun HeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(35.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(WaveColors.CardSurfaceElevated)
            .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun PermissionCard(onGrantClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WaveColors.CardSurface)
            .border(1.dp, WaveColors.ElectricCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Allow Signal Access",
                color = WaveColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Text(
                text = "Needed to read SIM, live band & update alerts.",
                color = WaveColors.TextSecondary,
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.width(10.dp))
        Button(
            onClick = onGrantClick,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = WaveColors.PrimaryBlue,
                contentColor = Color.White
            )
        ) {
            Text("Allow", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
    }
}

@Composable
private fun DualSimSegmentedBar(
    sims: List<SimSlotInfo>,
    activeSubId: Int?,
    onSelectSim: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(WaveColors.CardSurface)
            .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(15.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        for (sim in sims) {
            val selected = sim.subId == activeSubId
            val bg by animateColorAsState(
                targetValue = if (selected) WaveColors.SurfaceSelectedBlue else Color.Transparent,
                animationSpec = tween(220),
                label = "sim_bg"
            )
            val border by animateColorAsState(
                targetValue = if (selected) WaveColors.ElectricCyan.copy(alpha = 0.7f) else Color.Transparent,
                animationSpec = tween(220),
                label = "sim_border"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(bg)
                    .border(1.dp, border, RoundedCornerShape(11.dp))
                    .clickable { onSelectSim(sim.subId) }
                    .padding(vertical = 10.dp, horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "SIM ${sim.slotIndex + 1} · ${sim.carrierName}",
                    color = if (selected) WaveColors.TextPrimary else WaveColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HeroSignalCard(
    state: WaveLockUiState,
    carrier: CarrierProfile,
    isActive: Boolean,
    isScanning: Boolean,
    onToggleAutoLock: (Boolean) -> Unit,
    onUnlockAll: () -> Unit,
    onRunSpeedCheck: () -> Unit
) {
    val snap = state.snapshot
    val serving = snap.servingCell
    val activeBand = state.guardian.lockedBand ?: serving?.bandInfo
    val bestRanked = snap.rankedBands.firstOrNull { it.cell.bandInfo.code == activeBand?.code }
        ?: snap.rankedBands.firstOrNull()

    val signalBars = when (serving?.rsrpDbm) {
        null -> 0
        in -85..0 -> 4
        in -98..-86 -> 3
        in -108..-99 -> 2
        else -> 1
    }

    val qualityColor = when (bestRanked?.qualityLabel) {
        "Strong", "Excellent" -> WaveColors.StatusDotGreen
        "Good" -> WaveColors.ElectricCyan
        "Fair" -> WaveColors.AmberWarn
        "Weak" -> WaveColors.AmberWarn
        else -> WaveColors.TextPrimary
    }

    val pingColor = when (snap.livePingMs) {
        null -> WaveColors.TextPrimary
        in 0..65 -> WaveColors.StatusDotGreen
        in 66..140 -> WaveColors.ElectricCyan
        else -> WaveColors.AmberWarn
    }

    val statusText = when (state.guardian.state) {
        AutoLockStateMachine.State.LOCKED -> "Locked"
        AutoLockStateMachine.State.SCANNING,
        AutoLockStateMachine.State.RECOVERING_NO_SERVICE -> "Scanning"
        AutoLockStateMachine.State.UNLOCKED -> "Auto"
    }
    val statusHighlighted = state.guardian.state != AutoLockStateMachine.State.UNLOCKED
    val showResetButton = isActive || state.selectedNetworkPreset != NetworkModePreset.AUTO

    val cardBorder by animateColorAsState(
        targetValue = when {
            isActive -> WaveColors.ElectricCyan.copy(alpha = 0.72f)
            signalBars >= 3 -> WaveColors.AccentBlue.copy(alpha = 0.45f)
            else -> WaveColors.CardBorder
        },
        animationSpec = tween(280),
        label = "hero_border"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF102042),
                        Color(0xFF0A1328),
                        Color(0xFF070E1F)
                    )
                )
            )
            .border(1.2.dp, cardBorder, RoundedCornerShape(24.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Carrier + vibrant status pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (snap.inService) WaveColors.StatusDotGreen else WaveColors.CoralAlert)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "${snap.activeSim?.carrierName ?: carrier.displayName} · ${snap.networkBadge}",
                    color = WaveColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (statusHighlighted) WaveColors.SurfaceCyanTint else WaveColors.CardSurfaceElevated)
                    .border(
                        width = 1.dp,
                        color = if (statusHighlighted) WaveColors.ElectricCyan.copy(alpha = 0.7f) else WaveColors.CardBorder,
                        shape = RoundedCornerShape(9.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = statusText,
                    color = if (statusHighlighted) WaveColors.ElectricCyan else WaveColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Main Band Display + Animated Lock Orb + Signal Bars
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedLockOrb(
                isActive = isActive,
                isScanning = isScanning
            )

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        activeBand == null -> "No Signal"
                        activeBand.is5gNr -> "5G ${activeBand.code}"
                        activeBand.band > 0 -> "Band ${activeBand.band}"
                        else -> "4G LTE"
                    },
                    color = WaveColors.TextPrimary,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = when {
                        activeBand == null -> "Waiting for signal"
                        activeBand.frequencyMhz > 0 -> "${activeBand.frequencyMhz} MHz"
                        else -> "Connected"
                    },
                    color = WaveColors.ElectricCyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            AnimatedSignalBarsMeter(
                bars = signalBars,
                isScanning = isScanning,
                isLocked = isActive
            )
        }

        // Dual-Harmonic Aurora RF Wave
        LiveRfWaveStrip(
            isActive = isActive,
            isScanning = isScanning,
            signalBars = signalBars
        )

        // 3 Color-Accented Metric Tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CleanMetricTile(
                icon = Icons.Rounded.SignalCellularAlt,
                iconTint = WaveColors.ElectricCyan,
                label = "Signal",
                value = serving?.let { "${it.rsrpDbm} dBm" } ?: "--",
                valueColor = WaveColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            CleanMetricTile(
                icon = Icons.Rounded.AutoAwesome,
                iconTint = qualityColor,
                label = "Quality",
                value = bestRanked?.qualityLabel ?: "--",
                valueColor = qualityColor,
                modifier = Modifier.weight(1f)
            )
            CleanMetricTile(
                icon = Icons.Rounded.Bolt,
                iconTint = pingColor,
                label = "Ping",
                value = snap.livePingMs?.let { "$it ms" } ?: if (state.isPinging) "..." else "--",
                valueColor = pingColor,
                modifier = Modifier.weight(1f)
            )
        }

        // Inline Live Speed & Gaming Ping Check Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(WaveColors.InnerTileSurface)
                .border(1.dp, WaveColors.ElectricCyan.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                .clickable(enabled = !state.isTestingSpeed) { onRunSpeedCheck() }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(WaveColors.SurfaceCyanTint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = WaveColors.ElectricCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    when {
                        state.isTestingSpeed -> {
                            val liveText = state.liveSpeedMbps?.let { "%.1f Mbps".format(it) } ?: "Measuring..."
                            Text(
                                text = "Speed Check · $liveText",
                                color = WaveColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        state.lastSpeedResult != null -> {
                            val res = state.lastSpeedResult
                            val bandTag = res.bandCode?.let { " ($it)" }.orEmpty()
                            Text(
                                text = "${"%.1f".format(res.downloadMbps)} Mbps",
                                color = WaveColors.ElectricCyan,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "· Jitter ${res.jitterMs} ms$bandTag",
                                color = WaveColors.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        else -> {
                            Text(
                                text = "Speed & Gaming Ping Check",
                                color = WaveColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(WaveColors.SurfaceCyanTint)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = when {
                            state.isTestingSpeed -> "${(state.speedProgress * 100).toInt()}%"
                            state.lastSpeedResult != null -> "Re-test"
                            else -> "Test"
                        },
                        color = WaveColors.ElectricCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (state.isTestingSpeed) {
                LinearProgressIndicator(
                    progress = { state.speedProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = WaveColors.ElectricCyan,
                    trackColor = WaveColors.CardSurfaceElevated
                )
            }
        }

        // Auto Band Lock Toggle Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(15.dp))
                .background(if (state.guardian.isRunning) WaveColors.SurfaceCyanTint.copy(alpha = 0.55f) else WaveColors.InnerTileSurface)
                .border(
                    width = 1.dp,
                    color = if (state.guardian.isRunning) WaveColors.ElectricCyan.copy(alpha = 0.55f) else WaveColors.InnerTileBorder,
                    shape = RoundedCornerShape(15.dp)
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Auto Band Lock",
                    color = WaveColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = if (state.guardian.isRunning) {
                        state.guardian.lockedBand?.let { "Keeping ${it.code} locked" } ?: "Finding best band..."
                    } else {
                        "Keeps best signal automatically"
                    },
                    color = if (state.guardian.isRunning) WaveColors.ElectricCyan else WaveColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Switch(
                checked = state.guardian.isRunning,
                onCheckedChange = onToggleAutoLock,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Color(0xFF0EA5E9),
                    uncheckedThumbColor = WaveColors.TextSecondary,
                    uncheckedTrackColor = WaveColors.CardSurfaceElevated,
                    uncheckedBorderColor = WaveColors.CardBorder
                )
            )
        }

        // Conditional Reset Button
        AnimatedVisibility(
            visible = showResetButton,
            enter = fadeIn(tween(220)) + expandVertically(tween(220)),
            exit = fadeOut(tween(180)) + shrinkVertically(tween(180))
        ) {
            OutlinedButton(
                onClick = onUnlockAll,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, WaveColors.CardBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = WaveColors.CardSurfaceElevated,
                    contentColor = WaveColors.TextPrimary
                )
            ) {
                Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("Reset to Default", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun CleanMetricTile(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(WaveColors.InnerTileSurface)
            .border(1.dp, WaveColors.InnerTileBorder, RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                color = WaveColors.TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun AutoPilotPromptRow(
    needsPermission: Boolean,
    onActionClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF0E1B36), Color(0xFF0B152A))
                )
            )
            .border(1.dp, WaveColors.AccentBlue.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(WaveColors.SurfaceCyanTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = WaveColors.ElectricCyan,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = if (needsPermission) "Allow Auto-Pilot" else "Auto-Pilot Off",
                    color = WaveColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Text(
                    text = "Enable Shizuku once for automatic lock",
                    color = WaveColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(WaveColors.PrimaryButtonGradient)
                .clickable(onClick = onActionClick)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = if (needsPermission) "Allow" else "Setup",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun ModeSegmentedBar(
    selectedTab: WaveLockTab,
    onSelectTab: (WaveLockTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(WaveColors.CardSurface)
            .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(15.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        ModeSegmentItem(
            title = "Auto Mode",
            selected = selectedTab == WaveLockTab.AUTO_LOCK,
            modifier = Modifier.weight(1f),
            onClick = { onSelectTab(WaveLockTab.AUTO_LOCK) }
        )
        ModeSegmentItem(
            title = "Manual Lock",
            selected = selectedTab == WaveLockTab.MANUAL_BANDS,
            modifier = Modifier.weight(1f),
            onClick = { onSelectTab(WaveLockTab.MANUAL_BANDS) }
        )
    }
}

@Composable
private fun ModeSegmentItem(
    title: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val modifierWithBg = if (selected) {
        modifier
            .clip(RoundedCornerShape(11.dp))
            .background(WaveColors.ActiveSegmentGradient)
    } else {
        modifier
            .clip(RoundedCornerShape(11.dp))
            .background(Color.Transparent)
    }
    Box(
        modifier = modifierWithBg
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            color = if (selected) Color.White else WaveColors.TextSecondary,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun AutoModeCard(
    selectedPreset: NetworkModePreset,
    isVoLteRegistered: Boolean,
    onSelectPreset: (NetworkModePreset) -> Unit,
    onOpenVoLteGuide: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(WaveColors.CardSurface)
            .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.NetworkCheck,
                contentDescription = null,
                tint = WaveColors.ElectricCyan,
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = "Network Mode",
                color = WaveColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (preset in NetworkModePreset.values()) {
                val active = selectedPreset == preset
                val bg by animateColorAsState(
                    targetValue = if (active) WaveColors.SurfaceSelectedBlue else WaveColors.CardSurfaceElevated,
                    animationSpec = tween(200),
                    label = "preset_bg"
                )
                val border by animateColorAsState(
                    targetValue = if (active) WaveColors.ElectricCyan else WaveColors.CardBorder,
                    animationSpec = tween(200),
                    label = "preset_border"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .border(1.dp, border, RoundedCornerShape(12.dp))
                        .clickable { onSelectPreset(preset) }
                        .padding(vertical = 11.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = preset.label,
                        color = if (active) WaveColors.TextPrimary else WaveColors.TextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
            }
        }

        Text(
            text = selectedPreset.subtitle,
            color = WaveColors.TextSecondary,
            fontSize = 12.sp
        )

        // VoLTE Call-Safety Guard Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (isVoLteRegistered) WaveColors.SurfaceEmeraldTint else WaveColors.InnerTileSurface)
                .border(
                    width = 1.dp,
                    color = if (isVoLteRegistered) WaveColors.StatusDotGreen.copy(alpha = 0.4f) else WaveColors.AmberWarn.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(12.dp)
                )
                .clickable(onClick = onOpenVoLteGuide)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isVoLteRegistered) WaveColors.StatusDotGreen else WaveColors.AmberWarn)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isVoLteRegistered) "VoLTE Calls: Ready" else "VoLTE Calls: Check before 4G Only",
                    color = WaveColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                text = "Guide",
                color = WaveColors.ElectricCyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualLockCard(
    carrier: CarrierProfile,
    selectedLte: Set<Int>,
    selectedNr: Set<Int>,
    isApplying: Boolean,
    onToggleLte: (Int) -> Unit,
    onToggleNr: (Int) -> Unit,
    onApplyCombo: (List<Int>, List<Int>) -> Unit,
    onApplyLock: () -> Unit,
    onUnlockAll: () -> Unit,
    onOpenRadioMenu: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(WaveColors.CardSurface)
            .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Select Bands",
                    color = WaveColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = "Pick 1 band, or 2 for 4G+",
                    color = WaveColors.TextMuted,
                    fontSize = 11.sp
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(WaveColors.SurfaceCyanTint)
                    .border(1.dp, WaveColors.ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(9.dp))
                    .clickable(onClick = onOpenRadioMenu)
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Tune, null, tint = WaveColors.ElectricCyan, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text("Radio Menu", color = WaveColors.ElectricCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (b in carrier.lteBands) {
                BandSelectChip(
                    band = b,
                    selected = b.band in selectedLte,
                    onClick = { onToggleLte(b.band) }
                )
            }
        }

        if (carrier.nrBands.isNotEmpty()) {
            Text(
                text = "5G Bands",
                color = WaveColors.TextSecondary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (b in carrier.nrBands) {
                    BandSelectChip(
                        band = b,
                        selected = b.band in selectedNr,
                        onClick = { onToggleNr(b.band) }
                    )
                }
            }
        }

        if (carrier.recommendedCombos.isNotEmpty()) {
            Text(
                text = "Quick 4G+",
                color = WaveColors.TextSecondary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp
            )
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                for (combo in carrier.recommendedCombos) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(WaveColors.CardSurfaceElevated)
                            .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(12.dp))
                            .clickable { onApplyCombo(combo.lteBands, combo.nrBands) }
                            .padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = combo.label,
                                color = WaveColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = combo.description,
                                color = WaveColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = WaveColors.ElectricCyan,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onApplyLock,
                enabled = !isApplying,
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isApplying) "Locking..." else "Lock Band",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = onUnlockAll,
                modifier = Modifier.height(44.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, WaveColors.CardBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = WaveColors.TextPrimary)
            ) {
                Text("Reset", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun BandSelectChip(band: BandInfo, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        targetValue = if (selected) WaveColors.SurfaceSelectedBlue else WaveColors.CardSurfaceElevated,
        animationSpec = tween(180),
        label = "chip_bg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) WaveColors.ElectricCyan else WaveColors.CardBorder,
        animationSpec = tween(180),
        label = "chip_border"
    )
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = band.code,
            color = WaveColors.TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
        Text(
            text = "${band.frequencyMhz} MHz",
            color = if (selected) WaveColors.ElectricCyan else WaveColors.TextMuted,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun DetectedBandRow(
    candidate: RankedBandCandidate,
    showBestTag: Boolean,
    onQuickLock: () -> Unit
) {
    val c = candidate.cell

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WaveColors.CardSurface)
            .border(
                width = 1.dp,
                color = if (showBestTag) WaveColors.ElectricCyan.copy(alpha = 0.5f) else WaveColors.CardBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onQuickLock)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(WaveColors.SurfaceCyanTint)
                    .border(1.dp, WaveColors.ElectricCyan.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = c.bandInfo.code,
                    color = WaveColors.ElectricCyan,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${c.bandInfo.frequencyMhz} MHz",
                        color = WaveColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    if (showBestTag) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(WaveColors.SurfaceEmeraldTint)
                                .border(1.dp, WaveColors.StatusDotGreen.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Best",
                                color = WaveColors.StatusDotGreen,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Text(
                    text = "${c.rsrpDbm} dBm · ${candidate.qualityLabel}",
                    color = WaveColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(WaveColors.SurfaceSelectedBlue)
                .border(1.dp, WaveColors.ElectricCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                .padding(horizontal = 13.dp, vertical = 7.dp)
        ) {
            Text(
                text = "Lock",
                color = WaveColors.ElectricCyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AboutFooterCard(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WaveColors.CardSurface)
            .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(WaveColors.SurfaceCyanTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = WaveColors.ElectricCyan,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "About WaveLock · v${BuildConfig.VERSION_NAME}",
                    color = WaveColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "By ${WaveLockUpdateChecker.DEVELOPER_NAME} · ${WaveLockUpdateChecker.DEVELOPER_CONTACT}",
                    color = WaveColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = "Open About",
            tint = WaveColors.ElectricCyan,
            modifier = Modifier.size(20.dp)
        )
    }
}
