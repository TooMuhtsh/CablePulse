package io.github.toomuhtsh.cablepulse

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import androidx.core.content.ContextCompat

/** Dernier état diffusé par le système pour cette action. */
internal fun Context.sticky(action: String): Intent? = runCatching {
    ContextCompat.registerReceiver(this, null, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
}.getOrNull()

/** Relevé de la batterie, pour l'écran comme pour le suivi en arrière-plan. */
internal fun Context.readBattery(): BatteryReading {
    val intent = sticky(Intent.ACTION_BATTERY_CHANGED)
    val manager = getSystemService(BatteryManager::class.java)
    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING
    val plugged = when (intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)) {
        0 -> "none"
        BatteryManager.BATTERY_PLUGGED_AC -> "ac"
        BatteryManager.BATTERY_PLUGGED_USB -> "usb"
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> "wireless"
        8 -> "dock" // BATTERY_PLUGGED_DOCK (Android 13)
        else -> null
    }
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val raw = manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: Int.MIN_VALUE
    return BatteryReading(
        plugged = plugged,
        charging = status?.takeIf { it >= 0 }?.let { charging },
        levelPercent = if (level >= 0 && scale > 0) level * 100 / scale else null,
        currentUa = normalizeCurrentUa(raw, charging),
        voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)?.takeIf { it > 0 },
        temperatureC = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            ?.takeIf { it != Int.MIN_VALUE }?.let { it / 10.0 },
    )
}

/** La batterie se dit pleine. */
internal fun Context.batteryFull(): Boolean =
    sticky(Intent.ACTION_BATTERY_CHANGED)?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ==
        BatteryManager.BATTERY_STATUS_FULL

/** Temps restant avant la pleine charge, estimé par Android (9 et plus). */
internal fun Context.timeToFullMs(): Long? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
    return getSystemService(BatteryManager::class.java)?.computeChargeTimeRemaining()?.takeIf { it > 0 }
}
