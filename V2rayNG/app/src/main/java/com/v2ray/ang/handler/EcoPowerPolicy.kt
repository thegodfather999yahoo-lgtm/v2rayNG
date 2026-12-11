package com.v2ray.ang.handler

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager

/**
 * Central Eco policy for optional work that can be reduced at low battery.
 *
 * Invalid or unavailable battery readings fail open so normal connectivity is not degraded.
 */
object EcoPowerPolicy {
    private const val LOW_BATTERY_THRESHOLD_PERCENT = 30

    internal fun isAtOrBelowLowBatteryThreshold(level: Int, scale: Int): Boolean {
        if (level < 0 || scale <= 0 || level > scale) return false
        return level.toLong() * 100L <= scale.toLong() * LOW_BATTERY_THRESHOLD_PERCENT
    }

    @SuppressLint("MissingPermission")
    fun isBatterySavingActive(context: Context): Boolean {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return false
        val level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        return isAtOrBelowLowBatteryThreshold(level, scale)
    }

    /**
     * Read the current Android thermal status only when building a configuration.
     * No listener or polling is registered, so this adds no background monitoring.
     */
    fun isThermalSavingActive(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return false
        return powerManager.currentThermalStatus >= PowerManager.THERMAL_STATUS_SEVERE
    }

    internal fun shouldEnableParallelDnsQuery(
        userEnabled: Boolean,
        batterySavingActive: Boolean,
        thermalSavingActive: Boolean = false,
    ): Boolean = userEnabled && !batterySavingActive && !thermalSavingActive
}
