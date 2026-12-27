package com.wavelock.control

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import com.wavelock.BuildConfig
import com.wavelock.shizuku.IWaveLockPrivilegedService
import com.wavelock.shizuku.WaveLockPrivilegedService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.File

enum class ControlBackendMode(val title: String, val badge: String) {
    SHIZUKU_READY("Auto-Pilot Active", "Auto-Pilot"),
    SHIZUKU_PERMISSION_NEEDED("Allow Auto-Pilot", "Allow"),
    ROOT_READY("Root Active", "Root"),
    GUIDED_STANDARD("Manual Mode", "Setup")
}

enum class NetworkModePreset(val code: Int, val label: String, val subtitle: String) {
    AUTO(WaveLockPrivilegedService.PRESET_AUTO, "Auto", "All networks for calls and data"),
    NR_LTE_ONLY(WaveLockPrivilegedService.PRESET_NR_LTE_ONLY, "5G / 4G", "Stops phone dropping to slow 3G"),
    LTE_ONLY(WaveLockPrivilegedService.PRESET_LTE_ONLY, "4G Only", "Keeps 4G locked (turn on VoLTE for calls)")
}

data class BandControlResult(
    val success: Boolean,
    val usedPrivilegedBackend: Boolean,
    val openedOemScreen: Boolean = false,
    val message: String
)

/**
 * Coordinates the 3-Tier WaveLock Radio Control Engine:
 *  1. Shizuku UserService (`UID 2000`, zero root, zero PC) — automatic background band & RAT locking.
 *  2. Root (`su`) fallback for rooted devices.
 *  3. Guided Standard OEM launcher for instant out-of-the-box usage.
 */
class BandLockController(private val context: Context) {

    companion object {
        const val SHIZUKU_PERMISSION_REQUEST_CODE = 4201
    }

    private val _backendMode = MutableStateFlow(ControlBackendMode.GUIDED_STANDARD)
    val backendMode: StateFlow<ControlBackendMode> = _backendMode.asStateFlow()

    @Volatile
    private var privilegedService: IWaveLockPrivilegedService? = null

    @Volatile
    private var bindingRequested = false

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(BuildConfig.APPLICATION_ID, WaveLockPrivilegedService::class.java.name)
        )
            .daemon(true)
            .processNameSuffix("radio")
            .debuggable(BuildConfig.DEBUG)
            .tag("wavelock_radio_priv")
            .version(BuildConfig.VERSION_CODE)
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val bound = IWaveLockPrivilegedService.Stub.asInterface(service)
            privilegedService = bound
            bindingRequested = false
            // Trigger one-time permanent battery whitelist + WRITE_SECURE_SETTINGS self-grant
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { bound?.uid }
            }
            refreshBackendStatus()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            privilegedService = null
            bindingRequested = false
            refreshBackendStatus()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshBackendStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        privilegedService = null
        bindingRequested = false
        refreshBackendStatus()
    }

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_PERMISSION_REQUEST_CODE &&
            grantResult == PackageManager.PERMISSION_GRANTED
        ) {
            bindShizukuServiceIfReady()
        }
        refreshBackendStatus()
    }

    fun registerShizukuListeners() {
        runCatching { Shizuku.addBinderReceivedListenerSticky(binderReceivedListener) }
        runCatching { Shizuku.addBinderDeadListener(binderDeadListener) }
        runCatching { Shizuku.addRequestPermissionResultListener(permissionListener) }
        refreshBackendStatus()
    }

    fun unregisterShizukuListeners() {
        runCatching { Shizuku.removeBinderReceivedListener(binderReceivedListener) }
        runCatching { Shizuku.removeBinderDeadListener(binderDeadListener) }
        runCatching { Shizuku.removeRequestPermissionResultListener(permissionListener) }
    }

    fun isShizukuInstalled(): Boolean = runCatching {
        context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
        true
    }.getOrDefault(false)

    fun getInstalledShizukuVersionCode(): Long = runCatching {
        val info = context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
        else @Suppress("DEPRECATION") info.versionCode.toLong()
    }.getOrDefault(0L)

    fun isShizukuOutdatedForAndroid16(): Boolean {
        val vc = getInstalledShizukuVersionCode()
        return Build.VERSION.SDK_INT >= 36 && vc in 1L..1085L
    }

    fun hasWriteSecureSettings(): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /**
     * If Shizuku stopped after a full phone reboot, enabling `adb_wifi_enabled = 1`
     * while Wi-Fi is connected lets Shizuku's built-in "Start on boot" service wake
     * `shizuku_server` automatically without opening Shizuku.
     */
    fun tryWakeWirelessAdbForShizukuBoot() {
        if (isShizukuBinderAlive() || !hasWriteSecureSettings()) return
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val onWifi = runCatching {
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }.getOrDefault(false)
        if (!onWifi) return
        runCatching {
            val current = Settings.Global.getInt(context.contentResolver, "adb_wifi_enabled", 0)
            if (current == 0) {
                Settings.Global.putInt(context.contentResolver, "adb_wifi_enabled", 1)
            }
        }
    }

    fun refreshBackendStatus(): ControlBackendMode {
        val mode = when {
            isShizukuBinderAlive() -> {
                val granted = runCatching {
                    !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
                }.getOrDefault(false)
                if (granted) {
                    bindShizukuServiceIfReady()
                    ControlBackendMode.SHIZUKU_READY
                } else {
                    ControlBackendMode.SHIZUKU_PERMISSION_NEEDED
                }
            }
            hasRootBinary() -> ControlBackendMode.ROOT_READY
            else -> {
                tryWakeWirelessAdbForShizukuBoot()
                ControlBackendMode.GUIDED_STANDARD
            }
        }
        _backendMode.value = mode
        return mode
    }

    fun requestShizukuPermission(): Boolean {
        if (!isShizukuBinderAlive()) return false
        return runCatching {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                bindShizukuServiceIfReady()
                true
            } else {
                Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
                true
            }
        }.getOrDefault(false)
    }

    private fun isShizukuBinderAlive(): Boolean =
        runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    private fun bindShizukuServiceIfReady() {
        if (privilegedService != null || bindingRequested) return
        if (!isShizukuBinderAlive()) return
        val granted = runCatching {
            !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (!granted) return
        bindingRequested = true
        runCatching {
            Shizuku.bindUserService(userServiceArgs, serviceConnection)
        }.onFailure {
            bindingRequested = false
        }
    }

    private fun hasRootBinary(): Boolean {
        val paths = arrayOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/data/adb/magisk/magisk"
        )
        return paths.any { File(it).exists() }
    }

    suspend fun lockBands(
        subId: Int,
        slotIndex: Int = 0,
        lteBands: List<Int>,
        nrBands: List<Int>,
        networkModePreset: NetworkModePreset,
        allowInteractiveLaunch: Boolean = true
    ): BandControlResult = withContext(Dispatchers.IO) {
        refreshBackendStatus()
        val svc = privilegedService
        if (svc != null) {
            val raw = runCatching {
                svc.lockBands(subId, slotIndex, lteBands.toIntArray(), nrBands.toIntArray(), networkModePreset.code)
            }.getOrElse { "ERROR:${it.message}" }

            if (raw.startsWith("OK:")) {
                return@withContext BandControlResult(
                    success = true,
                    usedPrivilegedBackend = true,
                    message = "Locked to ${formatTarget(lteBands, nrBands)}"
                )
            }
            if (raw.startsWith("PARTIAL:")) {
                return@withContext BandControlResult(
                    success = true,
                    usedPrivilegedBackend = true,
                    message = "Locked to ${networkModePreset.label}"
                )
            }
            return@withContext BandControlResult(
                success = false,
                usedPrivilegedBackend = true,
                message = "Could not lock band directly. Use Radio menu."
            )
        }

        if (_backendMode.value == ControlBackendMode.ROOT_READY) {
            val ok = tryRootBandMenuOrRat(networkModePreset)
            return@withContext BandControlResult(
                success = ok,
                usedPrivilegedBackend = true,
                message = if (ok) {
                    "Locked to ${formatTarget(lteBands, nrBands)}"
                } else {
                    "Root access denied. Enable Auto-Pilot."
                }
            )
        }

        if (hasWriteSecureSettings() && networkModePreset != NetworkModePreset.AUTO && subId > 0) {
            val modeVal = when (networkModePreset) {
                NetworkModePreset.LTE_ONLY -> 11
                NetworkModePreset.NR_LTE_ONLY -> 26
                NetworkModePreset.AUTO -> 9
            }
            runCatching {
                Settings.Global.putInt(context.contentResolver, "preferred_network_mode$subId", modeVal)
            }
        }

        // Guided Standard Mode: only open OEM menu on explicit user tap (never steal focus from background service)
        val opened = if (allowInteractiveLaunch) {
            withContext(Dispatchers.Main) {
                OemBandMenuLauncher.tryOpenNativeRadioInfo(context)
            }
        } else {
            false
        }
        BandControlResult(
            success = opened,
            usedPrivilegedBackend = false,
            openedOemScreen = opened,
            message = if (opened) {
                "Opened radio menu"
            } else {
                "Enable Auto-Pilot for automatic lock"
            }
        )
    }

    suspend fun unlockAllBands(subId: Int, slotIndex: Int = 0): BandControlResult = withContext(Dispatchers.IO) {
        val svc = privilegedService
        if (svc != null) {
            val raw = runCatching { svc.unlockAllBands(subId, slotIndex) }.getOrElse { "ERROR:${it.message}" }
            return@withContext BandControlResult(
                success = raw.startsWith("OK:") || raw.startsWith("PARTIAL:"),
                usedPrivilegedBackend = true,
                message = "Reset to automatic network"
            )
        }
        if (hasWriteSecureSettings() && subId > 0) {
            runCatching {
                Settings.Global.putInt(context.contentResolver, "preferred_network_mode$subId", 9)
            }
        }
        BandControlResult(
            success = true,
            usedPrivilegedBackend = false,
            message = "Reset to automatic network"
        )
    }

    suspend fun launchOemBandScreen(
        strategyId: Int = WaveLockPrivilegedService.STRATEGY_AUTO_DETECT
    ): BandControlResult = withContext(Dispatchers.IO) {
        val svc = privilegedService
        if (svc != null) {
            val res = runCatching { svc.launchOemBandScreen(strategyId) }.getOrDefault("")
            if (res.startsWith("OK:")) {
                return@withContext BandControlResult(
                    success = true,
                    usedPrivilegedBackend = true,
                    openedOemScreen = true,
                    message = "Opened radio menu"
                )
            }
        }
        if (_backendMode.value == ControlBackendMode.ROOT_READY) {
            val rootOk = runCatching {
                val p = Runtime.getRuntime().exec(
                    arrayOf(
                        "su", "-c",
                        "am start -n com.samsung.android.app.telephonyui/com.samsung.android.app.telephonyui.hiddennetworksetting.MainActivity || " +
                            "am start -n com.mediatek.engineermode/.bandselect.BandSelect || " +
                            "am start -n com.android.phone/.settings.RadioInfo"
                    )
                )
                p.waitFor() == 0
            }.getOrDefault(false)
            if (rootOk) {
                return@withContext BandControlResult(
                    success = true,
                    usedPrivilegedBackend = true,
                    openedOemScreen = true,
                    message = "Opened radio menu"
                )
            }
        }
        val opened = withContext(Dispatchers.Main) {
            OemBandMenuLauncher.tryOpenNativeRadioInfo(context)
        }
        if (!opened) {
            withContext(Dispatchers.Main) {
                OemBandMenuLauncher.openMobileNetworkSettings(context)
            }
        }
        BandControlResult(
            success = opened,
            usedPrivilegedBackend = false,
            openedOemScreen = opened,
            message = if (opened) {
                "Opened radio menu"
            } else {
                "Opened mobile network settings"
            }
        )
    }

    suspend fun tryAutoSwitchDataSimSilently(subId: Int): Boolean = withContext(Dispatchers.IO) {
        if (subId <= 0) return@withContext false
        refreshBackendStatus()
        val svc = privilegedService
        if (svc != null) {
            val raw = runCatching { svc.setDefaultDataSubId(subId) }.getOrDefault("")
            if (raw.startsWith("OK:")) return@withContext true
        }
        false
    }

    suspend fun switchDefaultDataSim(subId: Int): BandControlResult = withContext(Dispatchers.IO) {
        if (subId <= 0) {
            return@withContext BandControlResult(false, false, false, "Invalid SIM selection")
        }
        if (tryAutoSwitchDataSimSilently(subId)) {
            return@withContext BandControlResult(
                success = true,
                usedPrivilegedBackend = true,
                message = "Switched mobile data SIM"
            )
        }
        val opened = withContext(Dispatchers.Main) {
            OemBandMenuLauncher.openSimManagerSettings(context)
        }
        BandControlResult(
            success = opened,
            usedPrivilegedBackend = false,
            openedOemScreen = opened,
            message = if (opened) {
                "Select this SIM for Mobile Data"
            } else {
                "Open Settings > SIM Manager to switch Mobile Data"
            }
        )
    }

    private fun tryRootBandMenuOrRat(preset: NetworkModePreset): Boolean {
        val prefVal = when (preset) {
            NetworkModePreset.LTE_ONLY -> 11
            NetworkModePreset.NR_LTE_ONLY -> 26
            NetworkModePreset.AUTO -> 9
        }
        return runCatching {
            val p = Runtime.getRuntime().exec(
                arrayOf("su", "-c", "settings put global preferred_network_mode $prefVal")
            )
            p.waitFor() == 0
        }.getOrDefault(false)
    }

    private fun formatTarget(lteBands: List<Int>, nrBands: List<Int>): String {
        val parts = ArrayList<String>()
        lteBands.forEach { parts.add("B$it") }
        nrBands.forEach { parts.add("n$it") }
        return if (parts.isEmpty()) "Auto" else parts.joinToString(" + ")
    }
}
