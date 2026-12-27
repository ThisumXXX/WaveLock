package com.wavelock.shizuku

import android.annotation.SuppressLint
import android.os.Build
import android.os.IBinder
import android.os.Process
import android.telephony.AccessNetworkConstants
import android.telephony.RadioAccessSpecifier
import android.telephony.TelephonyManager
import androidx.annotation.Keep
import java.util.concurrent.ConcurrentHashMap
import kotlin.system.exitProcess

/**
 * Runs inside Shizuku's privileged `shell` (`UID 2000`) process via
 * `Shizuku.bindUserService`. Resolves the phone's own runtime
 * `com.android.internal.telephony.ITelephony$Stub` directly from the device's
 * bootclasspath by method name so OEM/Android 11–16 AIDL transaction-code
 * shifts never corrupt calls.
 */
@Keep
class WaveLockPrivilegedService : IWaveLockPrivilegedService.Stub() {

    companion object {
        const val PRESET_AUTO = 0
        const val PRESET_LTE_ONLY = 1
        const val PRESET_NR_LTE_ONLY = 2

        const val STRATEGY_AUTO_DETECT = 0
        const val STRATEGY_SAMSUNG_BAND = 1
        const val STRATEGY_MTK_BAND = 2
        const val STRATEGY_ANDROID_RADIO_INFO = 3

        private const val ALLOWED_NETWORK_TYPES_REASON_USER = 0
        private const val ACCESS_NETWORK_NGRAN = 6 // AccessNetworkType.NGRAN (API 30+)
        private const val BITMASK_LTE: Long = 1L shl 12 // TelephonyManager.NETWORK_TYPE_BITMASK_LTE
        private const val BITMASK_LTE_CA: Long = 1L shl 18 // NETWORK_TYPE_BITMASK_LTE_CA
        private const val BITMASK_NR: Long = 1L shl 19 // TelephonyManager.NETWORK_TYPE_BITMASK_NR
        private const val BITMASK_ALL_STANDARD: Long =
            (1L shl 0) or (1L shl 1) or (1L shl 2) or (1L shl 7) or (1L shl 8) or
                (1L shl 9) or (1L shl 14) or (1L shl 15) or BITMASK_LTE or BITMASK_LTE_CA or BITMASK_NR
    }

    private val originalAllowedTypes = ConcurrentHashMap<Int, Long>()
    private val originalCmdPhoneTypes = ConcurrentHashMap<Int, String>()

    @Volatile
    private var hardenedOnce = false

    override fun getUid(): Int {
        ensurePermanentHardening()
        return Process.myUid()
    }

    /**
     * Runs once inside Shizuku's UID 2000 process to permanently exempt both
     * WaveLock and Shizuku from OEM battery killers / Doze and grant persistent
     * WRITE_SECURE_SETTINGS (survives reboots) so Wireless Debugging boot-start
     * works hands-free.
     */
    private fun ensurePermanentHardening() {
        if (hardenedOnce) return
        hardenedOnce = true
        val cmds = listOf(
            arrayOf("pm", "grant", "com.wavelock", "android.permission.WRITE_SECURE_SETTINGS"),
            arrayOf("pm", "grant", "moe.shizuku.privileged.api", "android.permission.WRITE_SECURE_SETTINGS"),
            arrayOf("dumpsys", "deviceidle", "whitelist", "+com.wavelock"),
            arrayOf("dumpsys", "deviceidle", "whitelist", "+moe.shizuku.privileged.api"),
            arrayOf("cmd", "appops", "set", "com.wavelock", "RUN_IN_BACKGROUND", "allow"),
            arrayOf("cmd", "appops", "set", "com.wavelock", "RUN_ANY_IN_BACKGROUND", "allow"),
            arrayOf("cmd", "appops", "set", "moe.shizuku.privileged.api", "RUN_IN_BACKGROUND", "allow"),
            arrayOf("cmd", "appops", "set", "moe.shizuku.privileged.api", "RUN_ANY_IN_BACKGROUND", "allow")
        )
        for (cmd in cmds) {
            runCatching {
                val p = Runtime.getRuntime().exec(cmd)
                p.waitFor()
            }
        }
    }

    override fun destroy() {
        exitProcess(0)
    }

    @SuppressLint("PrivateApi", "DiscouragedPrivateApi")
    private fun obtainITelephony(): Any? {
        val smClass = Class.forName("android.os.ServiceManager")
        val getService = smClass.getMethod("getService", String::class.java)
        val binder = getService.invoke(null, "phone") as? IBinder ?: return null
        val stubClass = Class.forName("com.android.internal.telephony.ITelephony\$Stub")
        val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
        return asInterface.invoke(null, binder)
    }

    override fun lockBands(
        subId: Int,
        slotIndex: Int,
        lteBands: IntArray?,
        nrBands: IntArray?,
        networkModePreset: Int
    ): String {
        val lte = lteBands?.filter { it in 1..256 }?.distinct()?.toIntArray() ?: IntArray(0)
        val nr = nrBands?.filter { it in 1..261 }?.distinct()?.toIntArray() ?: IntArray(0)
        ensurePermanentHardening()
        val notes = ArrayList<String>()
        var channelOk = false
        var ratOk = false

        try {
            val iTelephony = obtainITelephony()
                ?: return "ERROR:Could not obtain Android telephony binder"

            backupOriginalNetworkTypes(iTelephony, subId)
            if (slotIndex >= 0) backupCmdPhoneNetworkTypes(slotIndex)

            // 1. Apply network mode preset (4G LTE Only / 5G+4G Only / Auto)
            if (networkModePreset != PRESET_AUTO) {
                val mask = when (networkModePreset) {
                    PRESET_LTE_ONLY -> BITMASK_LTE or BITMASK_LTE_CA
                    PRESET_NR_LTE_ONLY -> BITMASK_LTE or BITMASK_LTE_CA or BITMASK_NR
                    else -> originalAllowedTypes[subId] ?: BITMASK_ALL_STANDARD
                }
                val ratRes = applyAllowedNetworkTypes(iTelephony, subId, mask)
                if (ratRes.first) {
                    ratOk = true
                    notes.add(ratRes.second)
                } else {
                    notes.add(ratRes.second)
                    if (slotIndex >= 0) {
                        val cmdRes = applyNetworkTypesViaCmdPhone(slotIndex, mask)
                        ratOk = cmdRes.first
                        notes.add(cmdRes.second)
                    }
                }
            }

            // 2. Apply Radio HAL channel/band selection via setSystemSelectionChannels
            if ((lte.isNotEmpty() || nr.isNotEmpty()) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val specifiers = ArrayList<RadioAccessSpecifier>()
                if (lte.isNotEmpty()) {
                    specifiers.add(
                        RadioAccessSpecifier(
                            AccessNetworkConstants.AccessNetworkType.EUTRAN,
                            lte,
                            null
                        )
                    )
                }
                if (nr.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    specifiers.add(
                        RadioAccessSpecifier(
                            ACCESS_NETWORK_NGRAN,
                            nr,
                            null
                        )
                    )
                }
                val chRes = invokeSetSystemSelectionChannels(iTelephony, subId, specifiers)
                channelOk = chRes.first
                notes.add(chRes.second)
            }

            return when {
                channelOk && ratOk -> "OK:BAND+RAT|${notes.joinToString("; ")}"
                channelOk -> "OK:BAND|${notes.joinToString("; ")}"
                ratOk -> "PARTIAL:RAT_ONLY|${notes.joinToString("; ")}"
                else -> "UNSUPPORTED:${notes.joinToString("; ")}"
            }
        } catch (t: Throwable) {
            return "ERROR:${t.cause?.message ?: t.message ?: t.javaClass.simpleName}"
        }
    }

    override fun unlockAllBands(subId: Int, slotIndex: Int): String {
        val notes = ArrayList<String>()
        var anyOk = false
        try {
            val iTelephony = obtainITelephony()
                ?: return "ERROR:Could not obtain Android telephony binder"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val chRes = invokeSetSystemSelectionChannels(iTelephony, subId, emptyList())
                if (chRes.first) anyOk = true
                notes.add(chRes.second)
            }

            val restoreMask = originalAllowedTypes[subId] ?: BITMASK_ALL_STANDARD
            val ratRes = applyAllowedNetworkTypes(iTelephony, subId, restoreMask)
            if (ratRes.first) {
                anyOk = true
                notes.add(ratRes.second)
            } else {
                notes.add(ratRes.second)
                if (slotIndex >= 0) {
                    val cmdMask = originalCmdPhoneTypes[slotIndex]
                        ?.let { parseCmdPhoneMask(it) }
                        ?: restoreMask
                    val cmdRes = applyNetworkTypesViaCmdPhone(slotIndex, cmdMask)
                    if (cmdRes.first) anyOk = true
                    notes.add(cmdRes.second)
                }
            }

            return if (anyOk) {
                "OK:UNLOCKED|${notes.joinToString("; ")}"
            } else {
                "PARTIAL:RESET_ATTEMPTED|${notes.joinToString("; ")}"
            }
        } catch (t: Throwable) {
            return "ERROR:${t.cause?.message ?: t.message ?: t.javaClass.simpleName}"
        }
    }

    override fun launchOemBandScreen(strategyId: Int): String {
        val brand = Build.MANUFACTURER.lowercase()
        val isSamsung = strategyId == STRATEGY_SAMSUNG_BAND ||
            (strategyId == STRATEGY_AUTO_DETECT && brand.contains("samsung"))

        if (isSamsung) {
            val actionProc = runCatching {
                Runtime.getRuntime().exec(
                    arrayOf(
                        "am", "start", "--user", "0",
                        "-a", "com.samsung.android.app.telephonyui.action.HiddenNetworkSetting"
                    )
                )
            }.getOrNull()
            if (actionProc != null) {
                val out = runCatching { actionProc.inputStream.bufferedReader().readText() }.getOrDefault("")
                val err = runCatching { actionProc.errorStream.bufferedReader().readText() }.getOrDefault("")
                val exit = runCatching { actionProc.waitFor() }.getOrDefault(-1)
                if (exit == 0 && !err.contains("Error", ignoreCase = true) && !out.contains("Error", ignoreCase = true)) {
                    return "OK:LAUNCHED:com.samsung.android.app.telephonyui.action.HiddenNetworkSetting"
                }
            }
        }

        val samsungComponents = listOf(
            "com.samsung.android.app.telephonyui/com.samsung.android.app.telephonyui.hiddennetworksetting.MainActivity",
            "com.samsung.android.app.telephonyui/.hiddennetworksetting.MainActivity"
        )
        val mtkComponents = listOf(
            "com.mediatek.engineermode/.bandselect.BandSelect",
            "com.mediatek.engineermode/.EngineerMode"
        )
        val oplusVivoXiaomiComponents = listOf(
            "com.oplus.engineermode/.bandselect.BandSelect",
            "com.oplus.engineermode/.EngineerMode",
            "com.oppo.engineermode/.EngineerMode",
            "com.vivo.engineermode/.EngineerMode",
            "com.iqoo.engineermode/.EngineerMode",
            "com.xiaomi.mtb/.MtbMainActivity",
            "com.zte.engineer/.EngineerMode"
        )
        val radioInfoComponents = listOf(
            "com.android.phone/.settings.RadioInfo",
            "com.android.settings/.RadioInfo"
        )

        val candidates = when (strategyId) {
            STRATEGY_SAMSUNG_BAND -> samsungComponents + radioInfoComponents
            STRATEGY_MTK_BAND -> mtkComponents + radioInfoComponents
            STRATEGY_ANDROID_RADIO_INFO -> radioInfoComponents
            else -> {
                when {
                    brand.contains("samsung") -> samsungComponents + mtkComponents + radioInfoComponents
                    brand.contains("oppo") || brand.contains("realme") || brand.contains("oneplus") ||
                        brand.contains("vivo") || brand.contains("iqoo") || brand.contains("xiaomi") ||
                        brand.contains("redmi") || brand.contains("poco") || brand.contains("zte") ->
                        oplusVivoXiaomiComponents + mtkComponents + radioInfoComponents
                    else -> mtkComponents + oplusVivoXiaomiComponents + samsungComponents + radioInfoComponents
                }
            }
        }

        for (comp in candidates) {
            val proc = runCatching {
                Runtime.getRuntime().exec(arrayOf("am", "start", "--user", "0", "-n", comp))
            }.getOrNull() ?: continue
            val out = runCatching { proc.inputStream.bufferedReader().readText() }.getOrDefault("")
            val err = runCatching { proc.errorStream.bufferedReader().readText() }.getOrDefault("")
            val exit = runCatching { proc.waitFor() }.getOrDefault(-1)
            if (exit == 0 && !err.contains("Error", ignoreCase = true) && !out.contains("Error", ignoreCase = true)) {
                return "OK:LAUNCHED:$comp"
            }
        }
        return "UNAVAILABLE:No OEM band activity accepted privileged launch on this firmware"
    }

    @SuppressLint("PrivateApi", "DiscouragedPrivateApi")
    override fun setDefaultDataSubId(subId: Int): String {
        if (subId <= 0) return "ERROR:Invalid subscription ID"
        ensurePermanentHardening()

        // 1. Try Android ISub binder directly (works on Android 8-16 where shell holds permission)
        val iSubResult = runCatching {
            val smClass = Class.forName("android.os.ServiceManager")
            val getService = smClass.getMethod("getService", String::class.java)
            val binder = getService.invoke(null, "isub") as? IBinder ?: return@runCatching null
            val stubClass = Class.forName("com.android.internal.telephony.ISub\$Stub")
            val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
            val iSub = asInterface.invoke(null, binder) ?: return@runCatching null
            val method = iSub.javaClass.methods.firstOrNull {
                it.name == "setDefaultDataSubId" && it.parameterTypes.size == 1 &&
                    it.parameterTypes[0] == Int::class.javaPrimitiveType
            } ?: return@runCatching null
            method.invoke(iSub, subId)
            "OK:ISUB:$subId"
        }.getOrNull()
        if (iSubResult != null) return iSubResult

        // 2. Fallback: update global multi_sim_data_call setting via UID 2000 shell
        val settingsOk = runCatching {
            val p = Runtime.getRuntime().exec(
                arrayOf("settings", "put", "global", "multi_sim_data_call", subId.toString())
            )
            p.waitFor() == 0
        }.getOrDefault(false)
        if (settingsOk) return "PARTIAL:SETTINGS:$subId"

        return "UNAVAILABLE:OS requires interactive SIM Manager confirmation"
    }

    private fun backupOriginalNetworkTypes(iTelephony: Any, subId: Int) {
        if (originalAllowedTypes.containsKey(subId)) return
        runCatching {
            val m = iTelephony.javaClass.methods.firstOrNull {
                it.name == "getAllowedNetworkTypesForReason" && it.parameterTypes.size == 2
            } ?: return
            val existing = m.invoke(iTelephony, subId, ALLOWED_NETWORK_TYPES_REASON_USER) as? Long
            if (existing != null && existing > 0L) {
                originalAllowedTypes[subId] = existing
            }
        }
    }

    private fun backupCmdPhoneNetworkTypes(slotIndex: Int) {
        if (originalCmdPhoneTypes.containsKey(slotIndex)) return
        runCatching {
            val p = Runtime.getRuntime().exec(
                arrayOf("cmd", "phone", "get-allowed-network-types-for-users", "-s", slotIndex.toString())
            )
            val out = p.inputStream.bufferedReader().readText().trim()
            if (p.waitFor() == 0 && out.isNotEmpty() && !out.contains("error", ignoreCase = true)) {
                originalCmdPhoneTypes[slotIndex] = out
            }
        }
    }

    private fun parseCmdPhoneMask(raw: String): Long {
        var mask = 0L
        for (token in raw.split('|').map { it.trim().uppercase() }) {
            when (token) {
                "GPRS" -> mask = mask or (1L shl 0)
                "EDGE" -> mask = mask or (1L shl 1)
                "UMTS" -> mask = mask or (1L shl 2)
                "HSDPA" -> mask = mask or (1L shl 7)
                "HSUPA" -> mask = mask or (1L shl 8)
                "HSPA" -> mask = mask or (1L shl 9)
                "LTE" -> mask = mask or BITMASK_LTE
                "HSPA+" -> mask = mask or (1L shl 14)
                "GSM" -> mask = mask or (1L shl 15)
                "LTE_CA" -> mask = mask or BITMASK_LTE_CA
                "NR" -> mask = mask or BITMASK_NR
            }
        }
        return if (mask > 0L) mask else BITMASK_ALL_STANDARD
    }

    private fun applyNetworkTypesViaCmdPhone(slotIndex: Int, bitmask: Long): Pair<Boolean, String> {
        return runCatching {
            val binaryMask = java.lang.Long.toBinaryString(bitmask)
            val p = Runtime.getRuntime().exec(
                arrayOf("cmd", "phone", "set-allowed-network-types-for-users", "-s", slotIndex.toString(), binaryMask)
            )
            val err = p.errorStream.bufferedReader().readText().trim()
            val exit = p.waitFor()
            if (exit == 0) {
                true to "cmd phone RAT updated (slot=$slotIndex)"
            } else {
                false to "cmd phone rejected (${err.ifBlank { "exit=$exit" }})"
            }
        }.getOrElse { false to "cmd phone failed (${it.message})" }
    }

    private fun applyAllowedNetworkTypes(
        iTelephony: Any,
        subId: Int,
        bitmask: Long
    ): Pair<Boolean, String> {
        val methods = iTelephony.javaClass.methods.filter { it.name == "setAllowedNetworkTypesForReason" }
        for (m in methods) {
            val p = m.parameterTypes
            try {
                when (p.size) {
                    3 -> {
                        // (int subId, int reason, long allowedNetworkTypes)
                        if (p[0] == Int::class.javaPrimitiveType &&
                            p[1] == Int::class.javaPrimitiveType &&
                            p[2] == Long::class.javaPrimitiveType
                        ) {
                            m.invoke(iTelephony, subId, ALLOWED_NETWORK_TYPES_REASON_USER, bitmask)
                            return true to "RAT updated (mask=$bitmask)"
                        }
                    }
                    4 -> {
                        // Some OEMs add callingPackage: (int subId, int reason, long mask, String pkg)
                        if (p[0] == Int::class.javaPrimitiveType &&
                            p[1] == Int::class.javaPrimitiveType &&
                            p[2] == Long::class.javaPrimitiveType &&
                            p[3] == String::class.java
                        ) {
                            m.invoke(iTelephony, subId, ALLOWED_NETWORK_TYPES_REASON_USER, bitmask, "com.android.shell")
                            return true to "RAT updated (oem4 mask=$bitmask)"
                        }
                    }
                    else -> {
                        // Android 17+ / future OEM extensions starting with (int subId, int reason, long mask, ...)
                        if (p.size >= 5 &&
                            p[0] == Int::class.javaPrimitiveType &&
                            p[1] == Int::class.javaPrimitiveType &&
                            p[2] == Long::class.javaPrimitiveType
                        ) {
                            val args = arrayOfNulls<Any>(p.size)
                            args[0] = subId
                            args[1] = ALLOWED_NETWORK_TYPES_REASON_USER
                            args[2] = bitmask
                            for (idx in 3 until p.size) {
                                args[idx] = when (p[idx]) {
                                    String::class.java -> "com.android.shell"
                                    Boolean::class.javaPrimitiveType -> false
                                    Int::class.javaPrimitiveType -> 0
                                    else -> null
                                }
                            }
                            m.invoke(iTelephony, *args)
                            return true to "RAT updated (ext${p.size} mask=$bitmask)"
                        }
                    }
                }
            } catch (t: Throwable) {
                val msg = t.cause?.message ?: t.message ?: t.javaClass.simpleName
                return false to "RAT rejected ($msg)"
            }
        }
        return false to "setAllowedNetworkTypesForReason unavailable"
    }

    private fun invokeSetSystemSelectionChannels(
        iTelephony: Any,
        subId: Int,
        specifiers: List<RadioAccessSpecifier>
    ): Pair<Boolean, String> {
        val methods = iTelephony.javaClass.methods.filter { it.name == "setSystemSelectionChannels" }
        if (methods.isEmpty()) return false to "Radio HAL channel lock not exposed on this ROM"

        for (m in methods) {
            val p = m.parameterTypes
            try {
                when (p.size) {
                    2 -> {
                        // (List<RadioAccessSpecifier>, int subId) OR (int subId, List<RadioAccessSpecifier>)
                        if (List::class.java.isAssignableFrom(p[0]) && p[1] == Int::class.javaPrimitiveType) {
                            val r = m.invoke(iTelephony, specifiers, subId)
                            return (r != false) to "Channel lock sent (${specifiers.size} specifiers)"
                        }
                        if (p[0] == Int::class.javaPrimitiveType && List::class.java.isAssignableFrom(p[1])) {
                            val r = m.invoke(iTelephony, subId, specifiers)
                            return (r != false) to "Channel lock sent (${specifiers.size} specifiers)"
                        }
                    }
                    3 -> {
                        // (List<RadioAccessSpecifier>, int subId, IBooleanConsumer/callback)
                        if (List::class.java.isAssignableFrom(p[0]) && p[1] == Int::class.javaPrimitiveType) {
                            m.invoke(iTelephony, specifiers, subId, null)
                            return true to "Channel lock dispatched (async3)"
                        }
                        if (p[0] == Int::class.javaPrimitiveType && List::class.java.isAssignableFrom(p[1])) {
                            m.invoke(iTelephony, subId, specifiers, null)
                            return true to "Channel lock dispatched (async3b)"
                        }
                    }
                    4 -> {
                        // (List, int subId, String pkg, callback) or (int subId, List, String pkg, callback)
                        if (List::class.java.isAssignableFrom(p[0]) && p[1] == Int::class.javaPrimitiveType) {
                            val arg2: Any? = if (p[2] == String::class.java) "com.android.shell" else null
                            val arg3: Any? = if (p[3] == String::class.java) "com.android.shell" else null
                            m.invoke(iTelephony, specifiers, subId, arg2, arg3)
                            return true to "Channel lock dispatched (async4)"
                        }
                    }
                }
            } catch (t: Throwable) {
                val msg = t.cause?.message ?: t.message ?: t.javaClass.simpleName
                return false to "Modem HAL refused channel lock ($msg)"
            }
        }
        return false to "No compatible setSystemSelectionChannels signature"
    }
}
