package com.wavelock.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.wavelock.control.BandLockController
import com.wavelock.control.NetworkModePreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Native Android Quick Settings Pull-Down Tile ("WaveLock") working across
 * Android 8.0 (API 26) through Android 17 (API 37) for 1-tap Auto Band Lock
 * toggle straight from the notification shade without opening the app.
 */
class WaveLockTileService : TileService() {

    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        val appCtx = applicationContext
        val serviceRunning = WaveLockGuardianService.status.value.isRunning
        val currentlyActive = serviceRunning || WaveLockPrefs.isAutoLockEnabled(appCtx)

        val subId = WaveLockPrefs.getSelectedSubId(appCtx)
        val slotIndex = WaveLockPrefs.getSelectedSlotIndex(appCtx)

        if (currentlyActive) {
            WaveLockPrefs.setAutoLockEnabled(appCtx, false)
            if (serviceRunning) {
                // Guardian service owns an active Shizuku binding and unlocks cleanly on STOP
                WaveLockGuardianService.stop(appCtx)
            } else {
                // Fallback unlock if the guardian process had already been killed by OS
                tileScope.launch {
                    val ctrl = BandLockController(appCtx)
                    try {
                        ctrl.registerShizukuListeners()
                        delay(350L)
                        ctrl.unlockAllBands(subId, slotIndex)
                    } catch (_: Exception) {
                        // Best effort unlock
                    } finally {
                        ctrl.unregisterShizukuListeners()
                    }
                }
            }
            updateTileUi(active = false, subtitleText = "Off")
        } else {
            val savedPreset = WaveLockPrefs.getNetworkPreset(appCtx)
            val effectivePreset = if (savedPreset == NetworkModePreset.AUTO) {
                NetworkModePreset.NR_LTE_ONLY
            } else {
                savedPreset
            }
            WaveLockPrefs.setAutoLockEnabled(appCtx, true)
            WaveLockPrefs.setNetworkPreset(appCtx, effectivePreset)
            runCatching {
                WaveLockGuardianService.start(appCtx, subId, slotIndex, effectivePreset)
            }
            updateTileUi(active = true, subtitleText = effectivePreset.label)
        }
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }

    private fun refreshTileState() {
        val gs = WaveLockGuardianService.status.value
        val active = gs.isRunning || WaveLockPrefs.isAutoLockEnabled(applicationContext)
        val sub = if (active) {
            gs.lockedBand?.code ?: WaveLockPrefs.getNetworkPreset(applicationContext).label
        } else {
            "Off"
        }
        updateTileUi(active = active, subtitleText = sub)
    }

    private fun updateTileUi(active: Boolean, subtitleText: String) {
        val tile = qsTile ?: return
        tile.label = "WaveLock"
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitleText
        }
        runCatching { tile.updateTile() }
    }
}
