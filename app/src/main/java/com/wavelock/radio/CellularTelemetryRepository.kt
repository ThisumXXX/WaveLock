package com.wavelock.radio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.SystemClock
import android.telephony.CellIdentityLte
import android.telephony.CellIdentityNr
import android.telephony.CellInfo
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.ServiceState
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume

data class SimSlotInfo(
    val subId: Int,
    val slotIndex: Int,
    val carrierName: String,
    val mccMnc: String,
    val profile: CarrierProfile,
    val isDefaultData: Boolean
)

data class RadioSnapshot(
    val timestampMs: Long = 0L,
    val sims: List<SimSlotInfo> = emptyList(),
    val activeSim: SimSlotInfo? = null,
    val inService: Boolean = false,
    val networkBadge: String = "4G LTE",
    val isVoLteLikelyAvailable: Boolean = true,
    val isVoLteRegistered: Boolean = false,
    val servingCell: ObservedBandCell? = null,
    val rankedBands: List<RankedBandCandidate> = emptyList(),
    val livePingMs: Int? = null,
    val hasPermissions: Boolean = false,
    val isLocationEnabled: Boolean = true,
    val fallbackSignalOnly: Boolean = false
)

class CellularTelemetryRepository(private val context: Context) {

    fun isSystemLocationEnabled(): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return runCatching { LocationManagerCompat.isLocationEnabled(lm) }.getOrDefault(false)
    }

    fun hasRequiredPermissions(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val phone = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        return fine && phone
    }

    @SuppressLint("MissingPermission")
    fun listActiveSims(): List<SimSlotInfo> {
        if (!hasRequiredPermissions()) return emptyList()
        val subMgr = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
            ?: return emptyList()
        val defaultDataSubId = SubscriptionManager.getDefaultDataSubscriptionId()
        val list = runCatching { subMgr.activeSubscriptionInfoList }.getOrNull().orEmpty()
        return list.map { info ->
            val mcc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                info.mccString.orEmpty()
            } else {
                @Suppress("DEPRECATION")
                info.mcc.takeIf { it > 0 }?.toString().orEmpty()
            }
            val mnc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                info.mncString.orEmpty()
            } else {
                @Suppress("DEPRECATION")
                info.mnc.takeIf { it > 0 }?.toString()?.padStart(2, '0').orEmpty()
            }
            val mccMnc = "$mcc$mnc"
            val rawName = info.carrierName?.toString()?.takeIf { it.isNotBlank() }
                ?: info.displayName?.toString().orEmpty()
            val profile = SriLankaCarrierDb.detect(mccMnc, rawName)
            val cleanName = if (profile.id != SriLankaCarrierId.GENERIC) {
                profile.displayName
            } else {
                rawName.ifBlank { profile.displayName }
            }
            SimSlotInfo(
                subId = info.subscriptionId,
                slotIndex = info.simSlotIndex,
                carrierName = cleanName,
                mccMnc = mccMnc,
                profile = profile,
                isDefaultData = info.subscriptionId == defaultDataSubId
            )
        }.sortedBy { it.slotIndex }
    }

    @SuppressLint("MissingPermission")
    suspend fun readSnapshot(
        preferredSubId: Int?,
        includePingProbe: Boolean = false,
        knownPingMs: Int? = null
    ): RadioSnapshot = withContext(Dispatchers.IO) {
        if (!hasRequiredPermissions()) {
            return@withContext RadioSnapshot(timestampMs = SystemClock.elapsedRealtime(), hasPermissions = false)
        }
        val sims = listActiveSims()
        val activeSim = sims.firstOrNull { it.subId == preferredSubId }
            ?: sims.firstOrNull { it.isDefaultData }
            ?: sims.firstOrNull()

        val baseTm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: return@withContext RadioSnapshot(timestampMs = SystemClock.elapsedRealtime(), hasPermissions = true)

        val tm = if (activeSim != null) {
            runCatching { baseTm.createForSubscriptionId(activeSim.subId) }.getOrDefault(baseTm)
        } else {
            baseTm
        }

        // Trigger a fresh modem cell sweep on API 29+ (capped to 1.6s so UI stays snappy)
        val freshCells: List<CellInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            withTimeoutOrNull(1600L) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        tm.requestCellInfoUpdate(
                            context.mainExecutor,
                            object : TelephonyManager.CellInfoCallback() {
                                override fun onCellInfo(cellInfo: MutableList<CellInfo>) {
                                    if (cont.isActive) cont.resume(cellInfo)
                                }

                                override fun onError(errorCode: Int, detail: Throwable?) {
                                    if (cont.isActive) cont.resume(runCatching { tm.allCellInfo }.getOrNull().orEmpty())
                                }
                            }
                        )
                    }.onFailure {
                        if (cont.isActive) cont.resume(runCatching { tm.allCellInfo }.getOrNull().orEmpty())
                    }
                }
            } ?: runCatching { tm.allCellInfo }.getOrNull().orEmpty()
        } else {
            runCatching { tm.allCellInfo }.getOrNull().orEmpty()
        }

        val locationOn = isSystemLocationEnabled()
        val observedFromCellInfo = parseObservedCells(freshCells)
        val serviceState = runCatching { tm.serviceState }.getOrNull()
        val fallbackCell = if (observedFromCellInfo.isEmpty()) {
            buildServingCellFallback(tm, serviceState)
        } else {
            null
        }
        val observed = if (observedFromCellInfo.isNotEmpty()) {
            observedFromCellInfo
        } else {
            listOfNotNull(fallbackCell)
        }
        val serving = observed.firstOrNull { it.isRegistered } ?: observed.firstOrNull()
        val inService = when {
            serviceState != null -> serviceState.state == ServiceState.STATE_IN_SERVICE
            serving != null -> true
            else -> false
        }

        val networkBadge = resolveNetworkBadge(tm, serving)
        val pingMs = if (includePingProbe && inService) measureLatencyMs() else knownPingMs
        val pingMap = if (pingMs != null && serving != null) {
            mapOf(serving.bandInfo.code to pingMs)
        } else {
            emptyMap()
        }
        val ranked = WaveScoreCalculator.rankBands(observed, pingMap)

        val fallbackSim = activeSim ?: run {
            val opNumeric = runCatching { tm.networkOperator }.getOrNull().orEmpty()
            val opName = runCatching { tm.networkOperatorName }.getOrNull().orEmpty()
            val profile = SriLankaCarrierDb.detect(opNumeric, opName)
            SimSlotInfo(
                subId = SubscriptionManager.getDefaultDataSubscriptionId(),
                slotIndex = 0,
                carrierName = opName.ifBlank { profile.displayName },
                mccMnc = opNumeric,
                profile = profile,
                isDefaultData = true
            )
        }

        RadioSnapshot(
            timestampMs = SystemClock.elapsedRealtime(),
            sims = sims.ifEmpty { listOf(fallbackSim) },
            activeSim = fallbackSim,
            inService = inService,
            networkBadge = networkBadge,
            isVoLteLikelyAvailable = isVoLteLikely(tm, fallbackSim),
            isVoLteRegistered = isVoLteHardwareRegistered(tm, serviceState),
            servingCell = serving,
            rankedBands = ranked,
            livePingMs = pingMs,
            hasPermissions = true,
            isLocationEnabled = locationOn,
            fallbackSignalOnly = observedFromCellInfo.isEmpty() && fallbackCell != null
        )
    }

    /**
     * Works EVEN when Android's system Location toggle is OFF (`location_mode = 0`),
     * reading live `RSRP / RSRQ / SINR` from `TelephonyManager.signalStrength` and
     * active Band / EARFCN from `ServiceState.channelNumber` (and `cellBandwidths`).
     */
    @SuppressLint("MissingPermission")
    private fun buildServingCellFallback(
        tm: TelephonyManager,
        serviceState: ServiceState?
    ): ObservedBandCell? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        val ss = runCatching { tm.signalStrength }.getOrNull()
        val channel = runCatching { serviceState?.channelNumber ?: -1 }.getOrDefault(-1)
        val bwKhz = runCatching { serviceState?.cellBandwidths?.firstOrNull()?.takeIf { it > 0 } }.getOrNull()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && ss != null) {
            val nrSig = ss.getCellSignalStrengths(CellSignalStrengthNr::class.java).firstOrNull()
            if (nrSig != null) {
                val rsrp = nrSig.ssRsrp.takeIf { it in -140..-44 }
                    ?: nrSig.csiRsrp.takeIf { it in -140..-44 }
                    ?: nrSig.dbm.takeIf { it in -140..-44 }
                if (rsrp != null) {
                    val band = EarfcnBandResolver.resolveNrArfcn(channel) ?: EarfcnBandResolver.N78
                    return ObservedBandCell(
                        bandInfo = band,
                        earfcn = channel.takeIf { it > 0 && it != Int.MAX_VALUE } ?: 0,
                        pci = -1,
                        cellId = 0L,
                        tac = 0,
                        rsrpDbm = rsrp,
                        rsrqDb = nrSig.ssRsrq.takeIf { it in -34..-1 },
                        sinrDb = nrSig.ssSinr.takeIf { it in -23..40 },
                        isRegistered = true,
                        bandwidthKhz = bwKhz
                    )
                }
            }

            val lteSig = ss.getCellSignalStrengths(CellSignalStrengthLte::class.java).firstOrNull()
            if (lteSig != null) {
                val rsrp = lteSig.rsrp.takeIf { it in -140..-44 }
                    ?: lteSig.dbm.takeIf { it in -140..-44 }
                if (rsrp != null) {
                    val band = EarfcnBandResolver.resolveLteEarfcn(channel)
                        ?: resolveBandFromServiceStateReflection(serviceState)
                        ?: BandInfo(
                            band = 0,
                            is5gNr = false,
                            code = "LTE",
                            name = "4G LTE (Turn ON Location for Band ID)",
                            frequencyMhz = 0,
                            duplex = "LTE",
                            tier = BandTier.BALANCED_CORE,
                            capacityScore = 72
                        )
                    return ObservedBandCell(
                        bandInfo = band,
                        earfcn = channel.takeIf { it > 0 && it != Int.MAX_VALUE } ?: 0,
                        pci = -1,
                        cellId = 0L,
                        tac = 0,
                        rsrpDbm = rsrp,
                        rsrqDb = lteSig.rsrq.takeIf { it in -34..-1 },
                        sinrDb = lteSig.rssnr.takeIf { it in -20..40 },
                        isRegistered = true,
                        bandwidthKhz = bwKhz
                    )
                }
            }
        }
        return null
    }

    /**
     * Reads `CellIdentityLte.bands` from `ServiceState` registration info when
     * `channelNumber` is redacted by Android 12–16 while Location is OFF.
     */
    private fun resolveBandFromServiceStateReflection(serviceState: ServiceState?): BandInfo? {
        if (serviceState == null) return null
        return runCatching {
            val s = serviceState.toString()
            // ServiceState.toString() exposes mBands=[8] or mChannelNumber=3738 on many OEM ROMs
            val bandMatch = Regex("""mBands=\[(\d+)""").find(s)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (bandMatch != null && bandMatch in 1..256) {
                return@runCatching EarfcnBandResolver.resolveByBandNumber(bandMatch, is5gNr = false)
            }
            val chMatch = Regex("""mChannelNumber=(\d+)""").find(s)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (chMatch != null && chMatch > 0) {
                return@runCatching EarfcnBandResolver.resolveLteEarfcn(chMatch)
            }
            null
        }.getOrNull()
    }

    private fun parseObservedCells(raw: List<CellInfo>): List<ObservedBandCell> {
        val out = ArrayList<ObservedBandCell>(raw.size)
        for (info in raw) {
            when {
                info is CellInfoLte -> {
                    val id: CellIdentityLte = info.cellIdentity
                    val sig: CellSignalStrengthLte = info.cellSignalStrength
                    val earfcn = id.earfcn
                    val bands = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) id.bands else null
                    val bandInfo = EarfcnBandResolver.resolveLte(bands, earfcn) ?: continue
                    val rsrp = sig.rsrp.takeIf { it in -140..-44 } ?: sig.dbm.takeIf { it in -140..-44 } ?: continue
                    val rsrq = sig.rsrq.takeIf { it in -34..-1 }
                    val sinr = sig.rssnr.takeIf { it in -20..40 }
                    val bwKhz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        id.bandwidth.takeIf { it > 0 && it != Int.MAX_VALUE }
                    } else null
                    out.add(
                        ObservedBandCell(
                            bandInfo = bandInfo,
                            earfcn = earfcn.takeIf { it >= 0 && it != Int.MAX_VALUE } ?: 0,
                            pci = id.pci.takeIf { it in 0..503 } ?: -1,
                            cellId = id.ci.takeIf { it > 0 && it != Int.MAX_VALUE }?.toLong() ?: 0L,
                            tac = id.tac.takeIf { it > 0 && it != Int.MAX_VALUE } ?: 0,
                            rsrpDbm = rsrp,
                            rsrqDb = rsrq,
                            sinrDb = sinr,
                            isRegistered = info.isRegistered,
                            bandwidthKhz = bwKhz
                        )
                    )
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && info is CellInfoNr -> {
                    val id = info.cellIdentity as? CellIdentityNr ?: continue
                    val sig = info.cellSignalStrength as? CellSignalStrengthNr ?: continue
                    val nrarfcn = id.nrarfcn
                    val bands = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) id.bands else null
                    val bandInfo = EarfcnBandResolver.resolveNr(bands, nrarfcn) ?: continue
                    val rsrp = sig.ssRsrp.takeIf { it in -140..-44 }
                        ?: sig.csiRsrp.takeIf { it in -140..-44 }
                        ?: sig.dbm.takeIf { it in -140..-44 }
                        ?: continue
                    val rsrq = sig.ssRsrq.takeIf { it in -34..-1 }
                    val sinr = sig.ssSinr.takeIf { it in -23..40 }
                    out.add(
                        ObservedBandCell(
                            bandInfo = bandInfo,
                            earfcn = nrarfcn.takeIf { it >= 0 && it != Int.MAX_VALUE } ?: 0,
                            pci = id.pci.takeIf { it in 0..1007 } ?: -1,
                            cellId = id.nci.takeIf { it > 0L && it != Long.MAX_VALUE } ?: 0L,
                            tac = id.tac.takeIf { it > 0 && it != Int.MAX_VALUE } ?: 0,
                            rsrpDbm = rsrp,
                            rsrqDb = rsrq,
                            sinrDb = sinr,
                            isRegistered = info.isRegistered
                        )
                    )
                }
            }
        }
        return out
    }

    @SuppressLint("MissingPermission")
    private fun resolveNetworkBadge(tm: TelephonyManager, serving: ObservedBandCell?): String {
        if (serving?.bandInfo?.is5gNr == true) return "5G NR"
        val dataType = runCatching { tm.dataNetworkType }.getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)
        val isCa = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { (tm.serviceState?.cellBandwidths?.size ?: 0) > 1 }.getOrDefault(false)
        } else false
        return when (dataType) {
            TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
            TelephonyManager.NETWORK_TYPE_LTE -> if (isCa) "4G+ LTE-CA" else "4G LTE"
            TelephonyManager.NETWORK_TYPE_HSPAP,
            TelephonyManager.NETWORK_TYPE_HSPA,
            TelephonyManager.NETWORK_TYPE_HSDPA,
            TelephonyManager.NETWORK_TYPE_HSUPA,
            TelephonyManager.NETWORK_TYPE_UMTS -> "3G H+"
            TelephonyManager.NETWORK_TYPE_EDGE,
            TelephonyManager.NETWORK_TYPE_GPRS -> "2G EDGE"
            else -> if (serving != null) "4G LTE" else "No Signal"
        }
    }

    @SuppressLint("MissingPermission")
    private fun isVoLteHardwareRegistered(tm: TelephonyManager, serviceState: ServiceState?): Boolean {
        val voiceType = runCatching { tm.voiceNetworkType }.getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)
        if (voiceType == TelephonyManager.NETWORK_TYPE_LTE || voiceType == TelephonyManager.NETWORK_TYPE_NR) {
            return true
        }
        val raw = runCatching { serviceState?.toString().orEmpty() }.getOrDefault("")
        if (raw.contains("mVopsSupport = 2") || raw.contains("mVopsSupport = 3")) {
            return true
        }
        if (raw.contains("accessNetworkTechnology=LTE") && raw.contains("VOICE")) {
            return true
        }
        return false
    }

    @SuppressLint("MissingPermission")
    private fun isVoLteLikely(tm: TelephonyManager, sim: SimSlotInfo): Boolean {
        val voiceType = runCatching { tm.voiceNetworkType }.getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)
        if (voiceType == TelephonyManager.NETWORK_TYPE_LTE || voiceType == TelephonyManager.NETWORK_TYPE_NR) {
            return true
        }
        // In Sri Lanka, Dialog, SLT-Mobitel, and Hutch support VoLTE on modern 4G SIMs when enabled.
        return sim.profile.id != SriLankaCarrierId.GENERIC &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    }

    suspend fun measureLatencyMs(): Int? = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val t0 = SystemClock.elapsedRealtime()
            conn = (URL("https://connectivitycheck.gstatic.com/generate_204").openConnection() as HttpURLConnection).apply {
                connectTimeout = 2500
                readTimeout = 2500
                requestMethod = "HEAD"
                useCaches = false
                setRequestProperty("Connection", "close")
            }
            val code = conn.responseCode
            val dt = (SystemClock.elapsedRealtime() - t0).toInt()
            if (code in 200..399 && dt in 1..4000) dt else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
