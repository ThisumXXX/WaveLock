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
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
    onSwitchDataSim: () -> Unit,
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
    val activeBand = state.guardian.lockedBand ?: snap.servingCell?.bandInfo
    val activeBandTag = when {
        activeBand == null -> null
        activeBand.frequencyMhz > 0 -> "${activeBand.code} · ${activeBand.frequencyMhz} MHz"
        else -> activeBand.code
    }

    val activeSim = snap.activeSim
    val currentDataSim = snap.sims.firstOrNull { it.isDefaultData }
    val showDataSimSwitchPrompt = snap.sims.size > 1 &&
        activeSim != null &&
        !activeSim.isDefaultData

    var showIntro by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        if (showIntro) {
            delay(950L)
            showIntro = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF071022),
                            WaveColors.PureBlack,
                            WaveColors.PureBlack
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Classic Pure Black + Deep Dark Blue Top Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(Color(0xFF060E1F))
                                .border(1.dp, Color(0xFF1D3562), RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            RisingWLogoMark(
                                modifier = Modifier.size(23.dp),
                                progress = 1f,
                                keyholeColor = Color(0xFF060E1F)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "WaveLock",
                                color = WaveColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp
                            )
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} · Free",
                                color = WaveColors.AccentBlue,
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
                                .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(20.dp))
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
                            tint = WaveColors.TextSecondary,
                            onClick = onShareApp
                        )
                        HeaderIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "Refresh",
                            tint = WaveColors.TextSecondary,
                            onClick = onRescanNow
                        )
                        HeaderIconButton(
                            icon = Icons.Rounded.Info,
                            contentDescription = "About",
                            tint = WaveColors.AccentBlue,
                            onClick = onOpenAbout
                        )
                    }
                }
            }

            // 1b. Live In-App Update Banner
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

            // 1c. Top Dual-SIM Data Switch Alert Card (shown whenever selected SIM != active mobile data SIM)
            if (showDataSimSwitchPrompt && activeSim != null) {
                item {
                    SwitchDataSimTopCard(
                        targetSim = activeSim,
                        currentDataSim = currentDataSim,
                        onSwitchClick = onSwitchDataSim
                    )
                }
            }

            // 2. Permission Card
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
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0B1933))
                            .border(1.dp, WaveColors.PrimaryBlue.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = WaveColors.AccentBlue,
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
                                tint = WaveColors.TextMuted,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            // 4. Dual-SIM Carrier Switcher with REAL Official Sri Lanka Operator Logos
            if (snap.sims.isNotEmpty()) {
                item {
                    DualSimCarrierBar(
                        sims = snap.sims,
                        activeSubId = snap.activeSim?.subId,
                        onSelectSim = onSelectSim
                    )
                }
            }

            // 5. Classic Dark-Blue Signal & Band Lock Hero Card
            item {
                HeroSignalCard(
                    state = state,
                    carrier = carrier,
                    isActive = isLockedOrActive,
                    isScanning = isScanning,
                    onToggleAutoLock = onToggleAutoLock,
                    onUnlockAll = onUnlockAll
                )
            }

            // 6. Modern Live Radial Speedometer Card (Dark Blue Theme + Auto Zero Reset)
            item {
                ModernSpeedTestCard(
                    isTesting = state.isTestingSpeed,
                    phase = state.speedTestPhase,
                    progress = state.speedProgress,
                    liveMbps = state.liveSpeedMbps,
                    livePingMs = state.liveTestPingMs,
                    liveJitterMs = state.liveTestJitterMs,
                    liveSamples = state.speedSamples,
                    lastResult = state.lastSpeedResult,
                    activeBandLabel = activeBandTag,
                    onStartTest = onRunSpeedCheck
                )
            }

            // 7. Auto-Pilot Setup Prompt (hidden once connected)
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

            // 8. Classic Dark-Blue Segmented Mode Bar
            item {
                ModeSegmentedBar(
                    selectedTab = state.selectedTab,
                    onSelectTab = onSelectTab
                )
            }

            // 9. Active Mode Card
            item {
                AnimatedContent(
                    targetState = state.selectedTab,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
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

            // 10. Nearby Bands Header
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
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    if (snap.hasPermissions && !snap.isLocationEnabled) {
                        Text(
                            text = "Turn on Location",
                            color = WaveColors.AccentBlue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    runCatching {
                                        ctx.startActivity(
                                            Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    } else {
                        Text(
                            text = "${snap.rankedBands.size} active",
                            color = WaveColors.TextMuted,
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
                            .clip(RoundedCornerShape(14.dp))
                            .background(WaveColors.CardSurface)
                            .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(14.dp))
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

            // 11. Developer & About Footer Card
            item {
                AboutFooterCard(onClick = onOpenAbout)
            }
        }

        WaveLockLaunchIntroOverlay(visible = showIntro)
    }
}

@Composable
private fun SwitchDataSimTopCard(
    targetSim: SimSlotInfo,
    currentDataSim: SimSlotInfo?,
    onSwitchClick: () -> Unit
) {
    val currentLabel = currentDataSim?.let { "SIM ${it.slotIndex + 1} (${it.carrierName})" } ?: "other SIM"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0A1B38))
            .border(1.dp, WaveColors.BorderSelectedBlue.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
            .clickable(onClick = onSwitchClick)
            .padding(horizontal = 13.dp, vertical = 12.dp),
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
                    .background(WaveColors.SurfaceSelectedBlue)
                    .border(1.dp, WaveColors.BorderSelectedBlue.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = null,
                    tint = WaveColors.AccentBlue,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "Switch Mobile Data to SIM ${targetSim.slotIndex + 1}",
                    color = WaveColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Text(
                    text = "Data is on $currentLabel. Switch to ${targetSim.carrierName} for internet & lock.",
                    color = WaveColors.TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Button(
            onClick = onSwitchClick,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = WaveColors.PrimaryBlue,
                contentColor = Color.White
            )
        ) {
            Text("Switch", fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
        }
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
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0A1A36))
            .border(1.dp, WaveColors.BorderSelectedBlue.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .clickable(onClick = onUpdateClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.SystemUpdate,
            contentDescription = null,
            tint = WaveColors.AccentBlue,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "WaveLock v${update.versionName} Update Ready",
                color = WaveColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp
            )
            Text(
                text = "Tap to update directly inside app",
                color = WaveColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Button(
            onClick = onUpdateClick,
            shape = RoundedCornerShape(9.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = WaveColors.PrimaryBlue,
                contentColor = Color.White
            )
        ) {
            Text("Update", fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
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
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(WaveColors.CardSurfaceElevated)
            .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(10.dp))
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
            .border(1.dp, Color(0xFF1E3A6E), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Allow Signal Access",
                color = WaveColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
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
private fun DualSimCarrierBar(
    sims: List<SimSlotInfo>,
    activeSubId: Int?,
    onSelectSim: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        for (sim in sims) {
            val selected = sim.subId == activeSubId
            val bg by animateColorAsState(
                targetValue = if (selected) WaveColors.SurfaceSelectedBlue else WaveColors.CardSurface,
                animationSpec = tween(200),
                label = "sim_bg"
            )
            val border by animateColorAsState(
                targetValue = if (selected) WaveColors.BorderSelectedBlue else WaveColors.CardBorder,
                animationSpec = tween(200),
                label = "sim_border"
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(bg)
                    .border(if (selected) 1.4.dp else 1.dp, border, RoundedCornerShape(16.dp))
                    .clickable { onSelectSim(sim.subId) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) WaveColors.PrimaryBlue else WaveColors.CardSurfaceElevated)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "SIM ${sim.slotIndex + 1}",
                                color = if (selected) Color.White else WaveColors.TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (sim.isDefaultData) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "DATA",
                                color = WaveColors.AccentBlue,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (selected) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(WaveColors.AccentBlue)
                        )
                    }
                }

                CarrierLogoPill(
                    carrierId = sim.profile.id,
                    fallbackName = sim.carrierName,
                    height = 28.dp,
                    maxWidth = 108.dp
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
    onUnlockAll: () -> Unit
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

    val statusText = when (state.guardian.state) {
        AutoLockStateMachine.State.LOCKED -> "Locked"
        AutoLockStateMachine.State.SCANNING,
        AutoLockStateMachine.State.RECOVERING_NO_SERVICE -> "Scanning"
        AutoLockStateMachine.State.UNLOCKED -> "Auto"
    }
    val statusHighlighted = state.guardian.state != AutoLockStateMachine.State.UNLOCKED
    val showResetButton = isActive || state.selectedNetworkPreset != NetworkModePreset.AUTO

    val cardBorder by animateColorAsState(
        targetValue = if (isActive) WaveColors.BorderSelectedBlue.copy(alpha = 0.65f) else WaveColors.CardBorder,
        animationSpec = tween(250),
        label = "hero_border"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0B162C), Color(0xFF060B16))
                )
            )
            .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Real Carrier Logo + Network Type + Status Badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CarrierLogoPill(
                    carrierId = carrier.id,
                    fallbackName = snap.activeSim?.carrierName ?: carrier.displayName,
                    height = 24.dp,
                    maxWidth = 84.dp
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (snap.inService) WaveColors.StatusDotGreen else WaveColors.CoralAlert)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = snap.networkBadge,
                    color = WaveColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (statusHighlighted) WaveColors.SurfaceSelectedBlue else WaveColors.CardSurfaceElevated)
                    .border(
                        width = 1.dp,
                        color = if (statusHighlighted) WaveColors.BorderSelectedBlue.copy(alpha = 0.7f) else WaveColors.CardBorder,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) {
                Text(
                    text = statusText,
                    color = if (statusHighlighted) WaveColors.AccentBlue else WaveColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Main Band Display + Lock Orb + Animated Blue Signal Bars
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
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                )
                Text(
                    text = when {
                        activeBand == null -> "Waiting for signal"
                        activeBand.frequencyMhz > 0 -> "${activeBand.frequencyMhz} MHz"
                        else -> "Connected"
                    },
                    color = WaveColors.TextSecondary,
                    fontSize = 13.sp
                )
            }

            AnimatedSignalBarsMeter(
                bars = signalBars,
                isScanning = isScanning,
                isLocked = isActive
            )
        }

        // Classic Dark-Blue RF Wave Strip
        LiveRfWaveStrip(
            isActive = isActive,
            isScanning = isScanning,
            signalBars = signalBars
        )

        // 3 Classic Metric Tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CleanMetricTile(
                icon = Icons.Rounded.SignalCellularAlt,
                iconTint = WaveColors.AccentBlue,
                label = "Signal",
                value = serving?.let { "${it.rsrpDbm} dBm" } ?: "--",
                modifier = Modifier.weight(1f)
            )
            CleanMetricTile(
                icon = Icons.Rounded.AutoAwesome,
                iconTint = WaveColors.AccentBlue,
                label = "Quality",
                value = bestRanked?.qualityLabel ?: "--",
                modifier = Modifier.weight(1f)
            )
            CleanMetricTile(
                icon = Icons.Rounded.Bolt,
                iconTint = WaveColors.AccentBlue,
                label = "Ping",
                value = snap.livePingMs?.let { "$it ms" } ?: if (state.isPinging) "..." else "--",
                modifier = Modifier.weight(1f)
            )
        }

        // Auto Band Lock Toggle Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(WaveColors.InnerTileSurface)
                .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Auto Band Lock",
                    color = WaveColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
                Text(
                    text = if (state.guardian.isRunning) {
                        state.guardian.lockedBand?.let { "Keeping ${it.code} locked" } ?: "Finding best band..."
                    } else {
                        "Keeps best signal automatically"
                    },
                    color = WaveColors.TextSecondary,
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
                    checkedTrackColor = WaveColors.PrimaryBlue,
                    uncheckedThumbColor = WaveColors.TextSecondary,
                    uncheckedTrackColor = WaveColors.CardSurfaceElevated,
                    uncheckedBorderColor = WaveColors.CardBorder
                )
            )
        }

        // Conditional Reset Button
        AnimatedVisibility(
            visible = showResetButton,
            enter = fadeIn(tween(200)) + expandVertically(tween(200)),
            exit = fadeOut(tween(160)) + shrinkVertically(tween(160))
        ) {
            OutlinedButton(
                onClick = onUnlockAll,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFF1E3354)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0xFF0A1324),
                    contentColor = Color(0xFFCBD5E1)
                )
            ) {
                Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("Reset to Default", fontWeight = FontWeight.Medium, fontSize = 13.sp)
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
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(WaveColors.InnerTileSurface)
            .border(1.dp, WaveColors.InnerTileBorder, RoundedCornerShape(12.dp))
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
            color = WaveColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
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
            .clip(RoundedCornerShape(14.dp))
            .background(WaveColors.CardSurface)
            .border(1.dp, WaveColors.PrimaryBlue.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = WaveColors.AccentBlue,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = if (needsPermission) "Allow Auto-Pilot" else "Auto-Pilot Off",
                    color = WaveColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                Text(
                    text = "Connect Shizuku once for auto lock",
                    color = WaveColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Button(
            onClick = onActionClick,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = WaveColors.PrimaryBlue,
                contentColor = Color.White
            )
        ) {
            Text(
                text = if (needsPermission) "Allow" else "Setup",
                fontWeight = FontWeight.SemiBold,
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
            .clip(RoundedCornerShape(14.dp))
            .background(WaveColors.CardSurface)
            .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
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
    val bg by animateColorAsState(
        targetValue = if (selected) WaveColors.PrimaryBlue else Color.Transparent,
        animationSpec = tween(220),
        label = "mode_bg"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            color = if (selected) Color.White else WaveColors.TextSecondary,
            fontWeight = FontWeight.SemiBold,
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
            .clip(RoundedCornerShape(18.dp))
            .background(WaveColors.CardSurface)
            .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.NetworkCheck,
                contentDescription = null,
                tint = WaveColors.AccentBlue,
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = "Network Mode",
                color = WaveColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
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
                    targetValue = if (active) WaveColors.BorderSelectedBlue else WaveColors.CardBorder,
                    animationSpec = tween(200),
                    label = "preset_border"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(bg)
                        .border(1.dp, border, RoundedCornerShape(11.dp))
                        .clickable { onSelectPreset(preset) }
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = preset.label,
                        color = if (active) WaveColors.TextPrimary else WaveColors.TextSecondary,
                        fontWeight = FontWeight.SemiBold,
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(WaveColors.InnerTileSurface)
                .border(1.dp, WaveColors.InnerTileBorder, RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenVoLteGuide)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (isVoLteRegistered) WaveColors.StatusDotGreen else WaveColors.AmberWarn)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isVoLteRegistered) "VoLTE Calls: Ready" else "VoLTE Calls: Check before 4G Only",
                    color = WaveColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
            Text(
                text = "Guide",
                color = WaveColors.AccentBlue,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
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
            .clip(RoundedCornerShape(18.dp))
            .background(WaveColors.CardSurface)
            .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(18.dp))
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
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
                Text(
                    text = "1 band, or 2 for 4G+",
                    color = WaveColors.TextMuted,
                    fontSize = 11.sp
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(WaveColors.SurfaceSelectedBlue)
                    .border(1.dp, Color(0xFF1E3A6E), RoundedCornerShape(9.dp))
                    .clickable(onClick = onOpenRadioMenu)
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Tune, null, tint = WaveColors.AccentBlue, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text("Radio Menu", color = WaveColors.AccentBlue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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
                fontWeight = FontWeight.Medium,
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
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (combo in carrier.recommendedCombos) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(WaveColors.CardSurfaceElevated)
                            .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(11.dp))
                            .clickable { onApplyCombo(combo.lteBands, combo.nrBands) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = combo.label,
                                color = WaveColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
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
                            tint = WaveColors.AccentBlue,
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
                colors = ButtonDefaults.buttonColors(
                    containerColor = WaveColors.PrimaryBlue,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isApplying) "Locking..." else "Lock Band",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
            OutlinedButton(
                onClick = onUnlockAll,
                modifier = Modifier.height(44.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFF1E3354)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFCBD5E1))
            ) {
                Text("Reset", fontSize = 13.sp, fontWeight = FontWeight.Medium)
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
        targetValue = if (selected) WaveColors.BorderSelectedBlue else WaveColors.CardBorder,
        animationSpec = tween(180),
        label = "chip_border"
    )
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(11.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = band.code,
            color = if (selected) WaveColors.TextPrimary else WaveColors.TextPrimary.copy(alpha = 0.88f),
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
        Text(
            text = "${band.frequencyMhz} MHz",
            color = if (selected) WaveColors.AccentBlue else WaveColors.TextMuted,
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
            .clip(RoundedCornerShape(14.dp))
            .background(WaveColors.CardSurface)
            .border(
                width = 1.dp,
                color = if (showBestTag) WaveColors.BorderSelectedBlue.copy(alpha = 0.45f) else WaveColors.CardBorder,
                shape = RoundedCornerShape(14.dp)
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
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF10203D)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = c.bandInfo.code,
                    color = WaveColors.AccentBlue,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${c.bandInfo.frequencyMhz} MHz",
                        color = WaveColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    if (showBestTag) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(WaveColors.SurfaceSelectedBlue)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Best",
                                color = WaveColors.AccentBlue,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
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
                .clip(RoundedCornerShape(9.dp))
                .background(WaveColors.SurfaceSelectedBlue)
                .border(1.dp, Color(0xFF1E3A6E), RoundedCornerShape(9.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = "Lock",
                color = WaveColors.AccentBlue,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun AboutFooterCard(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(WaveColors.CardSurface)
            .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(14.dp))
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
                    .background(WaveColors.SurfaceSelectedBlue),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SimCard,
                    contentDescription = null,
                    tint = WaveColors.AccentBlue,
                    modifier = Modifier.size(17.dp)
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
            tint = WaveColors.AccentBlue,
            modifier = Modifier.size(20.dp)
        )
    }
}
