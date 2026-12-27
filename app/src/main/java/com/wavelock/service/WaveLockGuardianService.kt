package com.wavelock.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.wavelock.MainActivity
import com.wavelock.R
import com.wavelock.control.BandLockController
import com.wavelock.control.NetworkModePreset
import com.wavelock.radio.BandInfo
import com.wavelock.radio.CellularTelemetryRepository
import com.wavelock.radio.RadioSnapshot
import com.wavelock.update.WaveLockUpdateChecker
import com.wavelock.update.WaveLockUpdateNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class GuardianStatus(
    val isRunning: Boolean = false,
    val state: AutoLockStateMachine.State = AutoLockStateMachine.State.UNLOCKED,
    val lockedBand: BandInfo? = null,
    val lastEventMessage: String = "Ready",
    val lastSnapshot: RadioSnapshot? = null
)

class WaveLockGuardianService : Service() {

    companion object {
        const val ACTION_START = "com.wavelock.ACTION_START_GUARDIAN"
        const val ACTION_STOP = "com.wavelock.ACTION_STOP_GUARDIAN"
        const val ACTION_RESCAN = "com.wavelock.ACTION_RESCAN_GUARDIAN"
        const val EXTRA_SUB_ID = "extra_sub_id"
        const val EXTRA_SLOT_INDEX = "extra_slot_index"
        const val EXTRA_NETWORK_PRESET = "extra_network_preset"

        private const val CHANNEL_ID = "wavelock_guardian_v1"
        private const val NOTIF_ID = 8101

        private val _status = MutableStateFlow(GuardianStatus())
        val status: StateFlow<GuardianStatus> = _status.asStateFlow()

        fun start(context: Context, subId: Int, slotIndex: Int, preset: NetworkModePreset) {
            val i = Intent(context, WaveLockGuardianService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SUB_ID, subId)
                putExtra(EXTRA_SLOT_INDEX, slotIndex)
                putExtra(EXTRA_NETWORK_PRESET, preset.code)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(i)
            } else {
                context.startService(i)
            }
        }

        fun triggerRescan(context: Context) {
            val i = Intent(context, WaveLockGuardianService::class.java).apply {
                action = ACTION_RESCAN
            }
            runCatching { context.startService(i) }
        }

        fun stop(context: Context) {
            val i = Intent(context, WaveLockGuardianService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(i) }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var telemetryRepo: CellularTelemetryRepository
    private lateinit var bandController: BandLockController
    private val stateMachine = AutoLockStateMachine()

    private var watchJob: Job? = null
    private var activeSubId: Int = -1
    private var activeSlotIndex: Int = 0
    private var networkPreset: NetworkModePreset = NetworkModePreset.AUTO
    private var lastBgUpdateCheckMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        telemetryRepo = CellularTelemetryRepository(applicationContext)
        bandController = BandLockController(applicationContext)
        bandController.registerShizukuListeners()
        ensureChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                scope.launch {
                    stateMachine.stopAndUnlock()
                    if (activeSubId >= 0) bandController.unlockAllBands(activeSubId, activeSlotIndex)
                    _status.value = GuardianStatus(
                        isRunning = false,
                        state = AutoLockStateMachine.State.UNLOCKED,
                        lockedBand = null,
                        lastEventMessage = "Reset to automatic"
                    )
                    watchJob?.cancel()
                    stopForegroundCompat()
                    stopSelf()
                }
                return START_NOT_STICKY
            }

            ACTION_RESCAN -> {
                scope.launch {
                    val d = stateMachine.triggerManualRescan(SystemClock.elapsedRealtime())
                    if (activeSubId >= 0) bandController.unlockAllBands(activeSubId, activeSlotIndex)
                    _status.value = _status.value.copy(
                        state = d.state,
                        lockedBand = null,
                        lastEventMessage = "Scanning signal..."
                    )
                    updateNotification("Scanning signal...", "Finding best band")
                }
                return START_STICKY
            }

            else -> {
                activeSubId = intent?.getIntExtra(EXTRA_SUB_ID, -1) ?: activeSubId
                activeSlotIndex = intent?.getIntExtra(EXTRA_SLOT_INDEX, activeSlotIndex) ?: activeSlotIndex
                val presetCode = intent?.getIntExtra(EXTRA_NETWORK_PRESET, NetworkModePreset.AUTO.code)
                    ?: NetworkModePreset.AUTO.code
                networkPreset = NetworkModePreset.values().firstOrNull { it.code == presetCode }
                    ?: NetworkModePreset.AUTO

                promoteForeground(
                    buildNotification(
                        title = "WaveLock Auto Lock",
                        body = "Keeping best signal locked"
                    )
                )
                startWatchLoop()
                return START_STICKY
            }
        }
    }

    private fun startWatchLoop() {
        watchJob?.cancel()
        stateMachine.startAutoPilot()
        _status.value = _status.value.copy(
            isRunning = true,
            state = AutoLockStateMachine.State.SCANNING,
            lastEventMessage = "Scanning signal..."
        )
        watchJob = scope.launch {
            while (isActive) {
                runCatching {
                    val snap = telemetryRepo.readSnapshot(
                        preferredSubId = activeSubId.takeIf { it >= 0 },
                        includePingProbe = false
                    )
                    val targetSubId = snap.activeSim?.subId ?: activeSubId
                    val targetSlotIndex = snap.activeSim?.slotIndex ?: activeSlotIndex
                    if (targetSubId >= 0) activeSubId = targetSubId
                    activeSlotIndex = targetSlotIndex

                    val serving = snap.servingCell
                    val servingRanked = snap.rankedBands.firstOrNull {
                        it.cell.bandInfo.code == serving?.bandInfo?.code
                    }

                    val decision = stateMachine.onTick(
                        nowMs = SystemClock.elapsedRealtime(),
                        inService = snap.inService,
                        currentBand = serving?.bandInfo,
                        currentRsrpDbm = serving?.rsrpDbm,
                        currentScore = servingRanked?.waveScore,
                        rankedCandidates = snap.rankedBands
                    )

                    var msg = _status.value.lastEventMessage
                    when (val act = decision.action) {
                        is AutoLockStateMachine.Action.LockBand -> {
                            val lte = if (!act.band.is5gNr) listOf(act.band.band) else emptyList()
                            val nr = if (act.band.is5gNr) listOf(act.band.band) else emptyList()
                            val res = bandController.lockBands(
                                subId = targetSubId,
                                slotIndex = targetSlotIndex,
                                lteBands = lte,
                                nrBands = nr,
                                networkModePreset = networkPreset,
                                allowInteractiveLaunch = false
                            )
                            msg = if (res.usedPrivilegedBackend) {
                                "Keeping ${act.band.code} locked"
                            } else {
                                "Best band: ${act.band.code}"
                            }
                        }

                        is AutoLockStateMachine.Action.EmergencyUnlockAndRescan -> {
                            bandController.unlockAllBands(targetSubId, targetSlotIndex)
                            msg = act.reason
                        }

                        AutoLockStateMachine.Action.None -> Unit
                    }

                    _status.value = GuardianStatus(
                        isRunning = true,
                        state = decision.state,
                        lockedBand = decision.lockedBand,
                        lastEventMessage = msg,
                        lastSnapshot = snap
                    )

                    val carrier = snap.activeSim?.carrierName ?: "Mobile"
                    val title = when (decision.state) {
                        AutoLockStateMachine.State.LOCKED -> {
                            val b = decision.lockedBand ?: serving?.bandInfo
                            if (b != null) "Locked: $carrier · ${b.code} (${b.frequencyMhz} MHz)"
                            else "WaveLock Active · $carrier"
                        }
                        AutoLockStateMachine.State.RECOVERING_NO_SERVICE -> "Recovering Signal · Sweeping All Bands"
                        AutoLockStateMachine.State.SCANNING -> "Scanning $carrier Bands..."
                        AutoLockStateMachine.State.UNLOCKED -> "WaveLock Standby"
                    }
                    val detail = if (serving != null) {
                        val sinrText = serving.sinrDb?.let { " · SINR ${it} dB" }.orEmpty()
                        "${snap.networkBadge} · ${serving.rsrpDbm} dBm$sinrText · Travel Watchdog ON"
                    } else {
                        "Waiting for cellular signal · Travel Watchdog ON"
                    }
                    updateNotification(title, detail)

                    // Check GitHub Releases every 15 minutes while guardian runs so update notification fires immediately
                    val nowClock = SystemClock.elapsedRealtime()
                    if (nowClock - lastBgUpdateCheckMs >= 15L * 60L * 1000L) {
                        lastBgUpdateCheckMs = nowClock
                        runCatching {
                            val upd = WaveLockUpdateChecker.checkForUpdate()
                            if (upd != null) {
                                val lastTag = WaveLockPrefs.getLastNotifiedUpdateTag(applicationContext)
                                if (lastTag != upd.tagName) {
                                    WaveLockPrefs.setLastNotifiedUpdateTag(applicationContext, upd.tagName)
                                    WaveLockUpdateNotifier.notifyUpdateAvailable(applicationContext, upd)
                                }
                            }
                        }
                    }
                }
                delay(2500L)
            }
        }
    }

    private fun promoteForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "WaveLock Signal Guardian",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Shows currently locked cellular band and quick unlock controls"
                    setShowBadge(false)
                }
            )
        }
    }

    private fun updateNotification(title: String, body: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(NOTIF_ID, buildNotification(title, body))
    }

    private fun buildNotification(title: String, body: String): Notification {
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            piFlags
        )
        val rescanIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, WaveLockGuardianService::class.java).apply { action = ACTION_RESCAN },
            piFlags
        )
        val unlockIntent = PendingIntent.getService(
            this,
            12,
            Intent(this, WaveLockGuardianService::class.java).apply { action = ACTION_STOP },
            piFlags
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_wavelock)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(0, "Re-Scan", rescanIntent)
            .addAction(0, "Unlock All", unlockIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        watchJob?.cancel()
        bandController.unregisterShizukuListeners()
        scope.cancel()
        super.onDestroy()
    }
}
