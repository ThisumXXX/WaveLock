package com.wavelock.control

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

data class OemDeviceHint(
    val brandLabel: String,
    val chipsetLabel: String,
    val recommendedMenuLabel: String,
    val dialerCode: String,
    val guideSteps: List<String>,
    val devOptionsExtraTip: String? = null
)

/**
 * Standard non-Shizuku / guided OEM helper that detects the phone's brand and
 * chipset (Samsung One UI, MediaTek, Qualcomm, Xiaomi, Vivo, Oppo, ZTE) and
 * opens supported native radio/band menus in 1 tap.
 */
object OemBandMenuLauncher {

    fun detectDeviceHint(): OemDeviceHint {
        val brand = Build.MANUFACTURER.trim()
        val lowerBrand = brand.lowercase()
        val hw = "${Build.HARDWARE} ${Build.BOARD}".lowercase()
        val isMediaTek = hw.contains("mt") || hw.contains("mediatek") || hw.contains("helio") || hw.contains("dimensity")
        val isQualcomm = hw.contains("qcom") || hw.contains("qualcomm") || hw.contains("snapdragon") || hw.contains("sm")
        val isExynos = hw.contains("exynos") || hw.contains("s5e") || hw.contains("universal")

        val chipset = when {
            isMediaTek -> "MediaTek"
            isQualcomm -> "Qualcomm Snapdragon"
            isExynos -> "Samsung Exynos"
            else -> Build.HARDWARE.ifBlank { "Android Modem" }
        }

        val isXiaomi = lowerBrand.contains("xiaomi") || lowerBrand.contains("redmi") || lowerBrand.contains("poco")
        val isOplus = lowerBrand.contains("oppo") || lowerBrand.contains("realme") || lowerBrand.contains("oneplus")
        val isVivo = lowerBrand.contains("vivo") || lowerBrand.contains("iqoo")

        return when {
            lowerBrand.contains("samsung") -> OemDeviceHint(
                brandLabel = "Samsung ${Build.MODEL}",
                chipsetLabel = chipset,
                recommendedMenuLabel = "Open Samsung Band Selection",
                dialerCode = "*#2263#",
                guideSteps = listOf(
                    "Connect Shizuku Auto-Pilot for 1-tap automatic band lock & Samsung Hidden Band Selection.",
                    "In Samsung Band Selection, tap the menu icon -> Band Selection -> select only your winning LTE/5G band(s).",
                    "Tap 'Unlock All Bands' or re-enable 'Automatic' anytime to return to carrier default."
                )
            )
            isXiaomi -> OemDeviceHint(
                brandLabel = "$brand ${Build.MODEL}",
                chipsetLabel = chipset,
                recommendedMenuLabel = "Open Radio Info / Band Mode",
                dialerCode = "*#*#4636#*#*",
                guideSteps = listOf(
                    "Open Developer Options and turn ON both Wireless Debugging and 'USB debugging (Security settings)'.",
                    "Start Shizuku once for automatic 4G/5G band locking on MIUI & HyperOS."
                ),
                devOptionsExtraTip = "Xiaomi / Redmi / POCO: also enable 'USB debugging (Security settings)' inside Developer Options."
            )
            isOplus -> OemDeviceHint(
                brandLabel = "$brand ${Build.MODEL}",
                chipsetLabel = chipset,
                recommendedMenuLabel = "Open Engineer / Radio Mode",
                dialerCode = "*#*#4636#*#*",
                guideSteps = listOf(
                    "In Developer Options, scroll down and turn ON 'Disable permission monitoring'.",
                    "Start Shizuku once for automatic 4G/5G band locking on ColorOS / Realme UI / OxygenOS."
                ),
                devOptionsExtraTip = "Oppo / Realme / OnePlus: turn ON 'Disable permission monitoring' at the bottom of Developer Options."
            )
            isVivo -> OemDeviceHint(
                brandLabel = "$brand ${Build.MODEL}",
                chipsetLabel = chipset,
                recommendedMenuLabel = "Open Vivo Radio Info",
                dialerCode = "*#*#4636#*#*",
                guideSteps = listOf(
                    "Turn ON Wireless Debugging in Developer Options and start Shizuku for Auto-Pilot lock.",
                    "Allow background high power usage for WaveLock in Battery settings."
                )
            )
            isMediaTek -> OemDeviceHint(
                brandLabel = "$brand ${Build.MODEL}",
                chipsetLabel = "MediaTek",
                recommendedMenuLabel = "Open MediaTek BandMode",
                dialerCode = "*#*#3646633#*#*",
                guideSteps = listOf(
                    "Open MediaTek EngineerMode -> Telephony -> BandMode -> pick SIM 1 or SIM 2.",
                    "Keep only your top LTE band(s) checked (e.g. Band 3 or Band 40) and tap SET.",
                    "Or enable Shizuku Auto-Pilot for automatic switching while travelling."
                )
            )
            else -> OemDeviceHint(
                brandLabel = "$brand ${Build.MODEL}",
                chipsetLabel = chipset,
                recommendedMenuLabel = "Open LTE / 5G Radio Info",
                dialerCode = "*#*#4636#*#*",
                guideSteps = listOf(
                    "Open Phone Information -> Set Preferred Network Type -> select 'LTE only' or 'NR/LTE' to stop drops to 3G/H+.",
                    "For individual frequency band locking (B1/B3/B40/n78), activate Shizuku Auto-Pilot in 60 seconds without root."
                )
            )
        }
    }

    fun tryOpenNativeRadioInfo(context: Context): Boolean {
        if (Build.MANUFACTURER.lowercase().contains("samsung")) {
            val actionOk = runCatching {
                context.startActivity(
                    Intent("com.samsung.android.app.telephonyui.action.HiddenNetworkSetting").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                true
            }.getOrDefault(false)
            if (actionOk) return true
        }
        val candidates = listOf(
            ComponentName("com.android.phone", "com.android.phone.settings.RadioInfo"),
            ComponentName("com.android.settings", "com.android.settings.RadioInfo"),
            ComponentName("com.samsung.android.app.telephonyui", "com.samsung.android.app.telephonyui.hiddennetworksetting.MainActivity"),
            ComponentName("com.mediatek.engineermode", "com.mediatek.engineermode.bandselect.BandSelect"),
            ComponentName("com.mediatek.engineermode", "com.mediatek.engineermode.EngineerMode"),
            ComponentName("com.oplus.engineermode", "com.oplus.engineermode.bandselect.BandSelect"),
            ComponentName("com.oplus.engineermode", "com.oplus.engineermode.EngineerMode"),
            ComponentName("com.oppo.engineermode", "com.oppo.engineermode.EngineerMode"),
            ComponentName("com.vivo.engineermode", "com.vivo.engineermode.EngineerMode"),
            ComponentName("com.iqoo.engineermode", "com.iqoo.engineermode.EngineerMode"),
            ComponentName("com.xiaomi.mtb", "com.xiaomi.mtb.MtbMainActivity"),
            ComponentName("com.zte.engineer", "com.zte.engineer.EngineerMode")
        )
        for (cn in candidates) {
            val ok = runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_MAIN).apply {
                        component = cn
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        return false
    }

    fun openMobileNetworkSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    fun openSimManagerSettings(context: Context): Boolean {
        val simActivities = listOf(
            ComponentName("com.samsung.android.app.telephonyui", "com.samsung.android.app.telephonyui.netsettings.ui.simcardmanager.SimCardMgrActivity"),
            ComponentName("com.sec.android.app.simsettingmgr", "com.sec.android.app.simsettingmgr.NetworkManagement"),
            ComponentName("com.android.settings", "com.android.settings.Settings\$SimSettingsActivity"),
            ComponentName("com.android.settings", "com.android.settings.sim.SimSettings")
        )
        for (cn in simActivities) {
            val ok = runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_MAIN).apply {
                        component = cn
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        val actions = listOf(
            "android.settings.SIM_SETTINGS",
            "com.samsung.settings.SIMCARD_MGT",
            Settings.ACTION_DATA_ROAMING_SETTINGS,
            Settings.ACTION_NETWORK_OPERATOR_SETTINGS,
            Settings.ACTION_WIRELESS_SETTINGS
        )
        for (act in actions) {
            val ok = runCatching {
                context.startActivity(Intent(act).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        return false
    }

    fun openDeveloperOptions(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_DEVICE_INFO_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    fun openShizukuOrStore(context: Context) {
        val launch = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(launch) }
            return
        }
        runCatching {
            context.startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openShizukuAndroid16Releases(context: Context) {
        runCatching {
            context.startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/RikkaApps/Shizuku/releases/latest")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
