package com.wavelock.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.wavelock.control.BandLockController
import com.wavelock.update.WaveLockUpdateJobService

/**
 * Automatically wakes Wireless Debugging for Shizuku's "Start on boot" (when Wi-Fi
 * is connected and permanent WRITE_SECURE_SETTINGS was granted), keeps background
 * GitHub update checks scheduled, and restores WaveLock's Auto Band Lock foreground
 * guardian after phone reboot or app update.
 */
class WaveLockBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val appCtx = context.applicationContext
        runCatching {
            WaveLockUpdateJobService.schedulePeriodic(
                appCtx,
                forceReschedule = action == Intent.ACTION_MY_PACKAGE_REPLACED
            )
        }
        runCatching {
            BandLockController(appCtx).tryWakeWirelessAdbForShizukuBoot()
        }

        if (WaveLockPrefs.isAutoLockEnabled(appCtx)) {
            val subId = WaveLockPrefs.getSelectedSubId(appCtx)
            val slotIndex = WaveLockPrefs.getSelectedSlotIndex(appCtx)
            val preset = WaveLockPrefs.getNetworkPreset(appCtx)
            runCatching {
                WaveLockGuardianService.start(appCtx, subId, slotIndex, preset)
            }
        }
    }
}
