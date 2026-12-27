package com.wavelock

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wavelock.control.BandLockController
import com.wavelock.control.ControlBackendMode
import com.wavelock.control.NetworkModePreset
import com.wavelock.control.OemBandMenuLauncher
import com.wavelock.control.OemDeviceHint
import com.wavelock.radio.CellularTelemetryRepository
import com.wavelock.radio.RadioSnapshot
import com.wavelock.radio.SpeedCheckEngine
import com.wavelock.radio.SpeedCheckResult
import com.wavelock.radio.SpeedTestPhase
import com.wavelock.service.AutoLockStateMachine
import com.wavelock.service.GuardianStatus
import com.wavelock.service.WaveLockGuardianService
import com.wavelock.service.WaveLockPrefs
import com.wavelock.update.AppUpdateInfo
import com.wavelock.update.InstallLaunchResult
import com.wavelock.update.WaveLockUpdateChecker
import com.wavelock.update.WaveLockUpdateJobService
import com.wavelock.update.WaveLockUpdateNotifier
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

enum class WaveLockTab {
    AUTO_LOCK,
    MANUAL_BANDS
}

enum class UpdateInstallStage {
    IDLE,
    DOWNLOADING,
    NEEDS_INSTALL_PERMISSION,
    READY_TO_INSTALL,
    FAILED
}

data class WaveLockUiState(
    val snapshot: RadioSnapshot = RadioSnapshot(),
    val guardian: GuardianStatus = GuardianStatus(),
    val backendMode: ControlBackendMode = ControlBackendMode.GUIDED_STANDARD,
    val shizukuInstalled: Boolean = false,
    val shizukuOutdatedForAndroid16: Boolean = false,
    val deviceHint: OemDeviceHint = OemBandMenuLauncher.detectDeviceHint(),
    val selectedTab: WaveLockTab = WaveLockTab.AUTO_LOCK,
    val selectedSubId: Int? = null,
    val selectedNetworkPreset: NetworkModePreset = NetworkModePreset.AUTO,
    val manualLteBands: Set<Int> = emptySet(),
    val manualNrBands: Set<Int> = emptySet(),
    val statusBanner: String? = null,
    val isPinging: Boolean = false,
    val isApplyingLock: Boolean = false,
    val showShizukuSheet: Boolean = false,
    val isTestingSpeed: Boolean = false,
    val speedTestPhase: SpeedTestPhase = SpeedTestPhase.IDLE,
    val speedProgress: Float = 0f,
    val liveSpeedMbps: Double? = null,
    val liveTestPingMs: Int? = null,
    val liveTestJitterMs: Int? = null,
    val speedSamples: List<Double> = emptyList(),
    val lastSpeedResult: SpeedCheckResult? = null,
    val showVoLteSheet: Boolean = false,
    val showAboutSheet: Boolean = false,
    val availableUpdate: AppUpdateInfo? = null,
    val isCheckingUpdate: Boolean = false,
    val updateCheckMessage: String? = null,
    val showUpdateSheet: Boolean = false,
    val updateStage: UpdateInstallStage = UpdateInstallStage.IDLE,
    val updateDownloadProgress: Float = 0f,
    val updateDownloadedBytes: Long = 0L,
    val updateTotalBytes: Long = 0L,
    val updateErrorText: String? = null
)

class WaveLockViewModel(application: Application) : AndroidViewModel(application) {

    private val appCtx: Context
        get() = getApplication<Application>().applicationContext

    private val telemetryRepo = CellularTelemetryRepository(application.applicationContext)
    val bandController = BandLockController(application.applicationContext)

    private val _uiState = MutableStateFlow(
        WaveLockUiState(
            shizukuInstalled = bandController.isShizukuInstalled(),
            shizukuOutdatedForAndroid16 = bandController.isShizukuOutdatedForAndroid16(),
            deviceHint = OemBandMenuLauncher.detectDeviceHint(),
            selectedSubId = WaveLockPrefs.getSelectedSubId(application.applicationContext).takeIf { it > 0 },
            selectedNetworkPreset = WaveLockPrefs.getNetworkPreset(application.applicationContext),
            manualLteBands = WaveLockPrefs.getManualLteBands(application.applicationContext),
            manualNrBands = WaveLockPrefs.getManualNrBands(application.applicationContext)
        )
    )
    val uiState: StateFlow<WaveLockUiState> = _uiState.asStateFlow()

    private var pollJob: Job? = null
    private var downloadJob: Job? = null
    private var downloadedApkFile: File? = null
    private var lastUpdateCheckElapsedMs: Long = 0L

    init {
        bandController.registerShizukuListeners()
        WaveLockUpdateNotifier.ensureChannel(appCtx)
        WaveLockUpdateJobService.schedulePeriodic(appCtx)

        viewModelScope.launch {
            bandController.backendMode.collect { mode ->
                _uiState.update {
                    it.copy(
                        backendMode = mode,
                        shizukuInstalled = bandController.isShizukuInstalled(),
                        shizukuOutdatedForAndroid16 = bandController.isShizukuOutdatedForAndroid16()
                    )
                }
            }
        }
        viewModelScope.launch {
            WaveLockGuardianService.status.collect { gs ->
                _uiState.update { st ->
                    st.copy(
                        guardian = gs,
                        snapshot = gs.lastSnapshot ?: st.snapshot
                    )
                }
            }
        }
        startLivePolling()
        checkForGitHubUpdate(userInitiated = false)
    }

    fun checkForUpdatesIfDue() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastUpdateCheckElapsedMs >= 60_000L) {
            checkForGitHubUpdate(userInitiated = false)
        }
    }

    fun checkForGitHubUpdate(userInitiated: Boolean = true, autoOpenSheetIfFound: Boolean = false) {
        if (_uiState.value.isCheckingUpdate) return
        lastUpdateCheckElapsedMs = SystemClock.elapsedRealtime()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCheckingUpdate = true,
                    updateCheckMessage = if (userInitiated) "Checking GitHub Releases..." else it.updateCheckMessage
                )
            }
            val upd = WaveLockUpdateChecker.checkForUpdate()
            if (upd != null) {
                val lastTag = WaveLockPrefs.getLastNotifiedUpdateTag(appCtx)
                if (lastTag != upd.tagName) {
                    WaveLockPrefs.setLastNotifiedUpdateTag(appCtx, upd.tagName)
                    WaveLockUpdateNotifier.notifyUpdateAvailable(appCtx, upd)
                }
                _uiState.update {
                    it.copy(
                        isCheckingUpdate = false,
                        availableUpdate = upd,
                        updateCheckMessage = "WaveLock v${upd.versionName} is ready to install",
                        showUpdateSheet = it.showUpdateSheet || userInitiated || autoOpenSheetIfFound,
                        showAboutSheet = if (userInitiated) false else it.showAboutSheet
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isCheckingUpdate = false,
                        updateCheckMessage = if (userInitiated) {
                            "You're on the latest version (v${BuildConfig.VERSION_NAME})"
                        } else {
                            null
                        }
                    )
                }
            }
        }
    }

    fun openUpdateInstallerFromNotification() {
        val existing = _uiState.value.availableUpdate
        if (existing != null) {
            _uiState.update { it.copy(showUpdateSheet = true) }
        } else {
            checkForGitHubUpdate(userInitiated = false, autoOpenSheetIfFound = true)
        }
    }

    fun setUpdateSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showUpdateSheet = visible) }
    }

    fun startInAppUpdateDownload() {
        val update = _uiState.value.availableUpdate ?: return
        if (_uiState.value.updateStage == UpdateInstallStage.DOWNLOADING) return

        val cached = downloadedApkFile
        if (cached != null && cached.exists() && cached.length() > 100_000L) {
            triggerInstallFromFile(cached)
            return
        }

        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    showUpdateSheet = true,
                    updateStage = UpdateInstallStage.DOWNLOADING,
                    updateDownloadProgress = 0.02f,
                    updateDownloadedBytes = 0L,
                    updateTotalBytes = update.apkSizeBytes,
                    updateErrorText = null
                )
            }

            val file = WaveLockUpdateChecker.downloadApkToCache(
                context = appCtx,
                update = update
            ) { downloaded, total, progress ->
                _uiState.update {
                    it.copy(
                        updateDownloadedBytes = downloaded,
                        updateTotalBytes = total,
                        updateDownloadProgress = progress
                    )
                }
            }

            if (file == null) {
                _uiState.update {
                    it.copy(
                        updateStage = UpdateInstallStage.FAILED,
                        updateErrorText = "Download failed. Check internet and tap Retry."
                    )
                }
                return@launch
            }

            downloadedApkFile = file
            triggerInstallFromFile(file)
        }
    }

    fun resumePendingApkInstallIfAllowed() {
        val file = downloadedApkFile ?: return
        if (_uiState.value.updateStage == UpdateInstallStage.NEEDS_INSTALL_PERMISSION &&
            WaveLockUpdateChecker.canInstallPackages(appCtx)
        ) {
            triggerInstallFromFile(file)
        }
    }

    private fun triggerInstallFromFile(file: File) {
        when (WaveLockUpdateChecker.launchApkInstall(appCtx, file)) {
            InstallLaunchResult.LAUNCHED -> {
                _uiState.update {
                    it.copy(
                        updateStage = UpdateInstallStage.READY_TO_INSTALL,
                        updateDownloadProgress = 1f,
                        updateErrorText = null,
                        statusBanner = "Installer opened — tap Update to finish"
                    )
                }
            }
            InstallLaunchResult.NEEDS_PERMISSION -> {
                _uiState.update {
                    it.copy(
                        updateStage = UpdateInstallStage.NEEDS_INSTALL_PERMISSION,
                        updateDownloadProgress = 1f,
                        updateErrorText = null
                    )
                }
            }
            InstallLaunchResult.FAILED -> {
                _uiState.update {
                    it.copy(
                        updateStage = UpdateInstallStage.FAILED,
                        updateErrorText = "Could not open Android installer. Tap Retry or open GitHub."
                    )
                }
            }
        }
    }

    fun setAboutSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showAboutSheet = visible) }
    }

    fun showQuickBanner(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    fun runSpeedCheck() {
        if (_uiState.value.isTestingSpeed) return
        val currentBand = _uiState.value.guardian.lockedBand?.code
            ?: _uiState.value.snapshot.servingCell?.bandInfo?.code
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isTestingSpeed = true,
                    speedTestPhase = SpeedTestPhase.PINGING,
                    speedProgress = 0.04f,
                    liveSpeedMbps = 0.0,
                    liveTestPingMs = null,
                    liveTestJitterMs = null,
                    speedSamples = emptyList()
                )
            }
            val result = SpeedCheckEngine.runQuickTest(currentBand) { tick ->
                _uiState.update {
                    it.copy(
                        speedTestPhase = tick.phase,
                        speedProgress = tick.progress,
                        liveSpeedMbps = tick.liveMbps ?: it.liveSpeedMbps,
                        liveTestPingMs = tick.pingMs ?: it.liveTestPingMs,
                        liveTestJitterMs = tick.jitterMs ?: it.liveTestJitterMs,
                        speedSamples = if (tick.samples.isNotEmpty()) tick.samples else it.speedSamples
                    )
                }
            }
            _uiState.update { st ->
                if (result != null) {
                    st.copy(
                        isTestingSpeed = false,
                        speedTestPhase = SpeedTestPhase.DONE,
                        speedProgress = 1f,
                        liveSpeedMbps = result.downloadMbps,
                        liveTestPingMs = result.pingMs,
                        liveTestJitterMs = result.jitterMs,
                        speedSamples = result.samples,
                        lastSpeedResult = result,
                        snapshot = st.snapshot.copy(livePingMs = result.pingMs)
                    )
                } else {
                    st.copy(
                        isTestingSpeed = false,
                        speedTestPhase = SpeedTestPhase.IDLE,
                        speedProgress = 0f,
                        statusBanner = "Speed test failed — check mobile data"
                    )
                }
            }
        }
    }

    fun setVoLteSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showVoLteSheet = visible) }
    }

    fun dismissUpdateBanner() {
        _uiState.update { it.copy(availableUpdate = null, showUpdateSheet = false) }
    }

    fun refreshNow(includePing: Boolean = false) {
        bandController.refreshBackendStatus()
        viewModelScope.launch {
            if (includePing) _uiState.update { it.copy(isPinging = true) }
            val snap = telemetryRepo.readSnapshot(
                preferredSubId = _uiState.value.selectedSubId,
                includePingProbe = includePing,
                knownPingMs = _uiState.value.snapshot.livePingMs
            )
            _uiState.update { st ->
                val resolvedSubId = st.selectedSubId ?: snap.activeSim?.subId
                val initialBands = if (st.manualLteBands.isEmpty() && snap.servingCell != null && !snap.servingCell.bandInfo.is5gNr) {
                    setOf(snap.servingCell.bandInfo.band)
                } else {
                    st.manualLteBands
                }
                st.copy(
                    snapshot = snap,
                    selectedSubId = resolvedSubId,
                    manualLteBands = initialBands,
                    shizukuInstalled = bandController.isShizukuInstalled(),
                    shizukuOutdatedForAndroid16 = bandController.isShizukuOutdatedForAndroid16(),
                    isPinging = false
                )
            }
        }
    }

    private fun startLivePolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            var tick = 0
            while (isActive) {
                val shouldPing = (tick % 6 == 0)
                val snap = telemetryRepo.readSnapshot(
                    preferredSubId = _uiState.value.selectedSubId,
                    includePingProbe = shouldPing,
                    knownPingMs = _uiState.value.snapshot.livePingMs
                )
                _uiState.update { st ->
                    val resolvedSubId = st.selectedSubId ?: snap.activeSim?.subId
                    st.copy(
                        snapshot = snap,
                        selectedSubId = resolvedSubId
                    )
                }
                tick++
                delay(3000L)
            }
        }
    }

    fun selectTab(tab: WaveLockTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectSim(subId: Int) {
        val targetSim = _uiState.value.snapshot.sims.firstOrNull { it.subId == subId }
        val slot = targetSim?.slotIndex ?: 0
        WaveLockPrefs.setSelectedSim(appCtx, subId, slot)
        WaveLockPrefs.setManualLteBands(appCtx, emptySet())
        WaveLockPrefs.setManualNrBands(appCtx, emptySet())
        _uiState.update { it.copy(selectedSubId = subId, manualLteBands = emptySet(), manualNrBands = emptySet()) }

        // If user switched to a SIM that isn't currently the mobile data SIM, try auto-switch via Shizuku
        if (targetSim != null && !targetSim.isDefaultData && _uiState.value.snapshot.sims.size > 1) {
            viewModelScope.launch {
                val switched = bandController.tryAutoSwitchDataSimSilently(subId)
                if (switched) {
                    _uiState.update {
                        it.copy(statusBanner = "Switched Mobile Data to SIM ${slot + 1} · ${targetSim.carrierName}")
                    }
                    delay(800L)
                }
                refreshNow(includePing = true)
            }
        } else {
            refreshNow(includePing = true)
        }
    }

    fun switchDataSimToSelected() {
        val activeSim = _uiState.value.snapshot.activeSim ?: return
        val subId = _uiState.value.selectedSubId ?: activeSim.subId
        viewModelScope.launch {
            val res = bandController.switchDefaultDataSim(subId)
            _uiState.update {
                it.copy(
                    statusBanner = if (res.usedPrivilegedBackend && res.success) {
                        "Switched Mobile Data to SIM ${activeSim.slotIndex + 1} · ${activeSim.carrierName}"
                    } else {
                        res.message
                    }
                )
            }
            if (res.usedPrivilegedBackend && res.success) {
                delay(800L)
                refreshNow(includePing = true)
            }
        }
    }

    fun selectNetworkPreset(preset: NetworkModePreset) {
        WaveLockPrefs.setNetworkPreset(appCtx, preset)
        _uiState.update { it.copy(selectedNetworkPreset = preset) }
        if (_uiState.value.guardian.isRunning) {
            val activeSim = _uiState.value.snapshot.activeSim
            val subId = _uiState.value.selectedSubId ?: activeSim?.subId ?: -1
            val slotIndex = activeSim?.slotIndex ?: 0
            WaveLockGuardianService.start(appCtx, subId, slotIndex, preset)
        }
    }

    fun toggleAutoLock(enable: Boolean) {
        val activeSim = _uiState.value.snapshot.activeSim
        val subId = _uiState.value.selectedSubId ?: activeSim?.subId ?: -1
        val slotIndex = activeSim?.slotIndex ?: 0
        if (enable) {
            WaveLockPrefs.setAutoLockEnabled(appCtx, true)
            if (subId > 0) WaveLockPrefs.setSelectedSim(appCtx, subId, slotIndex)
            WaveLockPrefs.setNetworkPreset(appCtx, _uiState.value.selectedNetworkPreset)
            WaveLockGuardianService.start(appCtx, subId, slotIndex, _uiState.value.selectedNetworkPreset)
            _uiState.update {
                it.copy(
                    guardian = it.guardian.copy(
                        isRunning = true,
                        state = AutoLockStateMachine.State.SCANNING
                    ),
                    statusBanner = "Auto Lock enabled"
                )
            }
        } else {
            unlockAllBands()
        }
    }

    fun triggerAutoRescan() {
        if (_uiState.value.guardian.isRunning) {
            WaveLockGuardianService.triggerRescan(appCtx)
            _uiState.update { it.copy(statusBanner = "Scanning signal...") }
        } else {
            refreshNow(includePing = true)
            _uiState.update { it.copy(statusBanner = "Signal updated") }
        }
    }

    fun toggleManualLteBand(band: Int) {
        _uiState.update { st ->
            val next = st.manualLteBands.toMutableSet()
            if (!next.add(band)) next.remove(band)
            WaveLockPrefs.setManualLteBands(appCtx, next)
            st.copy(manualLteBands = next)
        }
    }

    fun toggleManualNrBand(band: Int) {
        _uiState.update { st ->
            val next = st.manualNrBands.toMutableSet()
            if (!next.add(band)) next.remove(band)
            WaveLockPrefs.setManualNrBands(appCtx, next)
            st.copy(manualNrBands = next)
        }
    }

    fun applyComboPreset(lteBands: List<Int>, nrBands: List<Int>) {
        val lteSet = lteBands.toSet()
        val nrSet = nrBands.toSet()
        WaveLockPrefs.setManualLteBands(appCtx, lteSet)
        WaveLockPrefs.setManualNrBands(appCtx, nrSet)
        _uiState.update {
            it.copy(
                manualLteBands = lteSet,
                manualNrBands = nrSet
            )
        }
        applyManualBandLock()
    }

    fun applyManualBandLock() {
        val st = _uiState.value
        val lte = st.manualLteBands.sorted()
        val nr = st.manualNrBands.sorted()
        if (lte.isEmpty() && nr.isEmpty() && st.selectedNetworkPreset == NetworkModePreset.AUTO) {
            _uiState.update { it.copy(statusBanner = "Select at least one band") }
            return
        }
        val activeSim = st.snapshot.activeSim
        val subId = st.selectedSubId ?: activeSim?.subId ?: -1
        val slotIndex = activeSim?.slotIndex ?: 0
        viewModelScope.launch {
            _uiState.update { it.copy(isApplyingLock = true) }
            val result = bandController.lockBands(subId, slotIndex, lte, nr, st.selectedNetworkPreset)
            _uiState.update {
                it.copy(
                    isApplyingLock = false,
                    statusBanner = result.message
                )
            }
            delay(1200L)
            refreshNow(includePing = true)
        }
    }

    fun unlockAllBands() {
        val activeSim = _uiState.value.snapshot.activeSim
        val subId = _uiState.value.selectedSubId ?: activeSim?.subId ?: -1
        val slotIndex = activeSim?.slotIndex ?: 0
        WaveLockPrefs.setAutoLockEnabled(appCtx, false)
        WaveLockPrefs.setNetworkPreset(appCtx, NetworkModePreset.AUTO)
        WaveLockGuardianService.stop(appCtx)
        viewModelScope.launch {
            _uiState.update { it.copy(isApplyingLock = true) }
            val result = bandController.unlockAllBands(subId, slotIndex)
            _uiState.update {
                it.copy(
                    isApplyingLock = false,
                    selectedNetworkPreset = NetworkModePreset.AUTO,
                    guardian = it.guardian.copy(
                        isRunning = false,
                        state = AutoLockStateMachine.State.UNLOCKED,
                        lockedBand = null
                    ),
                    statusBanner = result.message
                )
            }
            delay(1000L)
            refreshNow(includePing = false)
        }
    }

    fun openOemBandMenu() {
        viewModelScope.launch {
            val res = bandController.launchOemBandScreen()
            _uiState.update { it.copy(statusBanner = res.message) }
        }
    }

    fun authorizeShizuku() {
        if (!bandController.requestShizukuPermission()) {
            _uiState.update { it.copy(showShizukuSheet = true) }
        }
    }

    fun setShizukuSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showShizukuSheet = visible) }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    override fun onCleared() {
        pollJob?.cancel()
        downloadJob?.cancel()
        bandController.unregisterShizukuListeners()
        super.onCleared()
    }
}
