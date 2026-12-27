package com.wavelock

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import com.wavelock.radio.SriLankaCarrierId
import com.wavelock.ui.AboutSheet
import com.wavelock.ui.DashboardScreen
import com.wavelock.ui.SetupShizukuSheet
import com.wavelock.ui.UpdateInstallerSheet
import com.wavelock.ui.VoLteGuideSheet
import com.wavelock.ui.theme.WaveLockTheme
import com.wavelock.update.WaveLockUpdateChecker
import com.wavelock.update.WaveLockUpdateNotifier

class MainActivity : ComponentActivity() {

    private val viewModel: WaveLockViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshNow(includePing = true)
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // Notification channel stays ready for instant GitHub update alerts
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        @Suppress("DEPRECATION")
        run {
            window.statusBarColor = 0xFF020409.toInt()
            window.navigationBarColor = 0xFF020409.toInt()
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        handleUpdateIntent(intent)
        requestNotificationPermissionIfNeeded()

        setContent {
            WaveLockTheme {
                val state by viewModel.uiState.collectAsState()

                DashboardScreen(
                    state = state,
                    onRequestPermissions = { requestRadioPermissions() },
                    onSelectSim = { viewModel.selectSim(it) },
                    onSwitchDataSim = { viewModel.switchDataSimToSelected() },
                    onToggleAutoLock = { enable ->
                        if (enable && !state.snapshot.hasPermissions) {
                            requestRadioPermissions()
                        } else {
                            viewModel.toggleAutoLock(enable)
                        }
                    },
                    onUnlockAll = { viewModel.unlockAllBands() },
                    onRescanNow = { viewModel.triggerAutoRescan() },
                    onSelectTab = { viewModel.selectTab(it) },
                    onSelectNetworkPreset = { viewModel.selectNetworkPreset(it) },
                    onToggleManualLteBand = { viewModel.toggleManualLteBand(it) },
                    onToggleManualNrBand = { viewModel.toggleManualNrBand(it) },
                    onApplyComboPreset = { lte, nr -> viewModel.applyComboPreset(lte, nr) },
                    onApplyManualLock = { viewModel.applyManualBandLock() },
                    onOpenOemBandMenu = { viewModel.openOemBandMenu() },
                    onOpenShizukuSetup = { viewModel.setShizukuSheetVisible(true) },
                    onAuthorizeShizuku = { viewModel.authorizeShizuku() },
                    onDismissBanner = { viewModel.clearStatusBanner() },
                    onRunSpeedCheck = { viewModel.runSpeedCheck() },
                    onOpenVoLteGuide = { viewModel.setVoLteSheetVisible(true) },
                    onOpenAbout = { viewModel.setAboutSheetVisible(true) },
                    onShareApp = { WaveLockUpdateChecker.shareApp(this) },
                    onOpenUpdateInstaller = { viewModel.setUpdateSheetVisible(true) },
                    onDismissUpdate = { viewModel.dismissUpdateBanner() }
                )

                if (state.showShizukuSheet) {
                    SetupShizukuSheet(
                        backendMode = state.backendMode,
                        shizukuInstalled = state.shizukuInstalled,
                        shizukuOutdatedForAndroid16 = state.shizukuOutdatedForAndroid16,
                        deviceHint = state.deviceHint,
                        onAuthorizeClick = { viewModel.authorizeShizuku() },
                        onRefreshClick = { viewModel.refreshNow(includePing = false) },
                        onDismiss = { viewModel.setShizukuSheetVisible(false) }
                    )
                }

                if (state.showVoLteSheet) {
                    VoLteGuideSheet(
                        carrierId = state.snapshot.activeSim?.profile?.id ?: SriLankaCarrierId.GENERIC,
                        isVoLteRegistered = state.snapshot.isVoLteRegistered,
                        onDismiss = { viewModel.setVoLteSheetVisible(false) }
                    )
                }

                if (state.showAboutSheet) {
                    AboutSheet(
                        isCheckingUpdate = state.isCheckingUpdate,
                        availableUpdate = state.availableUpdate,
                        updateCheckMessage = state.updateCheckMessage,
                        onCheckForUpdates = { viewModel.checkForGitHubUpdate(userInitiated = true) },
                        onOpenUpdateInstaller = {
                            viewModel.setAboutSheetVisible(false)
                            viewModel.setUpdateSheetVisible(true)
                        },
                        onCopyContact = {
                            if (WaveLockUpdateChecker.copyDeveloperContact(this)) {
                                viewModel.showQuickBanner("Copied ${WaveLockUpdateChecker.DEVELOPER_CONTACT}")
                            }
                        },
                        onDismiss = { viewModel.setAboutSheetVisible(false) }
                    )
                }

                val pendingUpdate = state.availableUpdate
                if (state.showUpdateSheet && pendingUpdate != null) {
                    UpdateInstallerSheet(
                        update = pendingUpdate,
                        stage = state.updateStage,
                        progress = state.updateDownloadProgress,
                        downloadedBytes = state.updateDownloadedBytes,
                        totalBytes = state.updateTotalBytes,
                        errorText = state.updateErrorText,
                        onDownloadAndInstall = { viewModel.startInAppUpdateDownload() },
                        onGrantInstallPermission = {
                            WaveLockUpdateChecker.openUnknownSourcesSettings(this)
                        },
                        onOpenGitHubFallback = {
                            WaveLockUpdateChecker.openUrl(this, pendingUpdate.releasePageUrl)
                        },
                        onDismiss = { viewModel.setUpdateSheetVisible(false) }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleUpdateIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshNow(includePing = false)
        viewModel.checkForUpdatesIfDue()
        viewModel.resumePendingApkInstallIfAllowed()
    }

    private fun handleUpdateIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(WaveLockUpdateNotifier.EXTRA_OPEN_UPDATE, false) == true) {
            viewModel.openUpdateInstallerFromNotification()
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun requestRadioPermissions() {
        val perms = ArrayList<String>().apply {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.READ_PHONE_STATE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        permissionLauncher.launch(perms.toTypedArray())
    }
}
