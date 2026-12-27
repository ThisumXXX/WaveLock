package com.wavelock.service

import android.content.Context
import com.wavelock.control.NetworkModePreset

/**
 * Persists WaveLock's user preferences (Auto-Lock toggle, active SIM, Network Mode,
 * Manual Band selections, and last notified GitHub Release tag) across reboots.
 */
object WaveLockPrefs {

    private const val PREF_NAME = "wavelock_prefs"
    private const val KEY_AUTO_LOCK = "auto_lock_enabled"
    private const val KEY_SUB_ID = "selected_sub_id"
    private const val KEY_SLOT_INDEX = "selected_slot_index"
    private const val KEY_PRESET_CODE = "network_preset_code"
    private const val KEY_MANUAL_LTE = "manual_lte_bands"
    private const val KEY_MANUAL_NR = "manual_nr_bands"
    private const val KEY_LAST_NOTIFIED_UPDATE_TAG = "last_notified_update_tag"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isAutoLockEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_LOCK, false)

    fun setAutoLockEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_LOCK, enabled).apply()
    }

    fun getSelectedSubId(context: Context): Int =
        prefs(context).getInt(KEY_SUB_ID, -1)

    fun getSelectedSlotIndex(context: Context): Int =
        prefs(context).getInt(KEY_SLOT_INDEX, 0)

    fun setSelectedSim(context: Context, subId: Int, slotIndex: Int) {
        prefs(context).edit()
            .putInt(KEY_SUB_ID, subId)
            .putInt(KEY_SLOT_INDEX, slotIndex)
            .apply()
    }

    fun getNetworkPreset(context: Context): NetworkModePreset {
        val code = prefs(context).getInt(KEY_PRESET_CODE, NetworkModePreset.AUTO.code)
        return NetworkModePreset.values().firstOrNull { it.code == code } ?: NetworkModePreset.AUTO
    }

    fun setNetworkPreset(context: Context, preset: NetworkModePreset) {
        prefs(context).edit().putInt(KEY_PRESET_CODE, preset.code).apply()
    }

    fun getManualLteBands(context: Context): Set<Int> =
        prefs(context).getStringSet(KEY_MANUAL_LTE, emptySet())
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?: emptySet()

    fun setManualLteBands(context: Context, bands: Set<Int>) {
        prefs(context).edit()
            .putStringSet(KEY_MANUAL_LTE, bands.map { it.toString() }.toSet())
            .apply()
    }

    fun getManualNrBands(context: Context): Set<Int> =
        prefs(context).getStringSet(KEY_MANUAL_NR, emptySet())
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?: emptySet()

    fun setManualNrBands(context: Context, bands: Set<Int>) {
        prefs(context).edit()
            .putStringSet(KEY_MANUAL_NR, bands.map { it.toString() }.toSet())
            .apply()
    }

    fun getLastNotifiedUpdateTag(context: Context): String? =
        prefs(context).getString(KEY_LAST_NOTIFIED_UPDATE_TAG, null)

    fun setLastNotifiedUpdateTag(context: Context, tag: String) {
        prefs(context).edit().putString(KEY_LAST_NOTIFIED_UPDATE_TAG, tag).apply()
    }
}
