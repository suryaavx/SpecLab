package com.speclab.app.kt

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.HardwareCollector
import com.speclab.app.UiKit
import java.util.Locale
import kotlin.math.abs

object BatteryProKt {

    private var peakWatts = 0.0


    @JvmStatic
    fun getLivePowerLabel(ctx: Context): String {
        val w = getLiveBatteryWatts(ctx)
        return String.format(Locale.US, "%.1f W", w)
    }

    @JvmStatic
    fun getBatteryProDetails(ctx: Context): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        val bi = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val lvl = HardwareCollector.getBatteryLevel(ctx)
        val status = bi?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val plugged = bi?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val plugStr = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Fast / Wall"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB Port"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "On Battery"
        }
        val mv = bi?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val tempC = HardwareCollector.getBatteryTempCelsius(ctx)
        val curUa = bm?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0L
        val curMa = if (abs(curUa) > 10000L) curUa / 1000L else curUa
        val watts = getLiveBatteryWatts(ctx).toDouble()
        val tech = bi?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "Li-ion"
        map["Power State"] = (if (charging) "Charging" else "Discharging") + " ($plugStr)"
        map["Live Power Draw"] = String.format(Locale.US, "%.2f W  (%d mA • %d mV)", watts, curMa, mv)
        map["Session Peak Power"] = String.format(Locale.US, "%.2f W", peakWatts)
        map["Battery Temp"] = UiKit.formatTemp(ctx, tempC) + if (tempC <= 37f) " (Optimal)" else if (tempC <= 42f) " (Warm)" else " (Hot!)"
        map["Chemistry / Level"] = "$tech • $lvl%"
        val target = UiKit.prefs(ctx).getInt("charge_alarm_pct", 85)
        map["Charge Limit Alarm"] = if (target > 0) "Active at $target%" else "Off"
        return map
    }

    @JvmStatic
    fun getLiveBatteryWatts(ctx: Context): Float {
        val bi = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val mv = bi?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val curUa = bm?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0L
        val curMa = if (abs(curUa) > 10000L) curUa / 1000L else curUa
        val w = abs((mv / 1000.0) * (curMa / 1000.0))
        if (w > peakWatts && w < 240.0) peakWatts = w
        return w.toFloat()
    }

    @JvmStatic
    fun appendBatteryProCards(activity: Activity, container: LinearLayout) {
        val bi = activity.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val bm = activity.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val lvl = HardwareCollector.getBatteryLevel(activity)
        val status = bi?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val mv = bi?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val tempC = HardwareCollector.getBatteryTempCelsius(activity)
        val curUa = bm?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0L
        val curMa = if (abs(curUa) > 10000L) curUa / 1000L else curUa
        val watts = getLiveBatteryWatts(activity).toDouble()
        val cc = bm?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) ?: 0L
        val remMah = if (cc > 0) cc / 1000L else (lvl * 45L) // fallback ~4500mAh nominal
        val estFullMah = if (cc > 0 && lvl > 5) (cc / 1000L) * 100L / lvl else 4500L

        val timeEst = if (charging) {
            if (Build.VERSION.SDK_INT >= 28 && bm != null) {
                val ms = bm.computeChargeTimeRemaining()
                if (ms > 0) formatTime(ms / 60000L) else estimateChargeMin(estFullMah - remMah, abs(curMa))
            } else {
                estimateChargeMin(estFullMah - remMah, abs(curMa))
            }
        } else {
            val drainMa = abs(curMa).coerceAtLeast(180L)
            formatTime((remMah * 60L) / drainMa)
        }

        // 1. Live Power, Wattage & Time Remaining Card
        val pwrCard = UiKit.card(activity, UiKit.green())
        pwrCard.addView(UiKit.cardTitle(activity, "POWER DRAW & TIME ESTIMATE", UiKit.green()))
        pwrCard.addView(UiKit.buttonRow(activity,
            UiKit.kpiTile(activity, if (charging) "Charge Power" else "Discharge Draw",
                String.format(Locale.US, "%.2f W", watts), if (charging) UiKit.green() else UiKit.accentSecondary(activity)),
            UiKit.kpiTile(activity, if (charging) "Est. Time to Full" else "Est. Active Left", timeEst, UiKit.accentPrimary(activity))
        ))
        pwrCard.addView(UiKit.kvRow(activity, "Live Current", "$curMa mA (${mv} mV)", UiKit.accentPrimary(activity)))
        pwrCard.addView(UiKit.kvRow(activity, "Session Peak Power", String.format(Locale.US, "%.2f W", peakWatts)))
        val zone = when {
            tempC < 20f -> "COLD (<20°C)"
            tempC <= 37f -> "OPTIMAL (Safe)"
            tempC <= 42f -> "WARM (Monitor)"
            else -> "HOT (>42°C — Let Cool!)"
        }
        val zoneCol = when {
            tempC <= 37f -> UiKit.green()
            tempC <= 42f -> UiKit.amber()
            else -> UiKit.red()
        }
        pwrCard.addView(UiKit.kvRow(activity, "Thermal Safety Zone", zone, zoneCol))
        val cycles = if (Build.VERSION.SDK_INT >= 34 && bi != null) bi.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1) else -1
        if (cycles >= 0) {
            pwrCard.addView(UiKit.kvRow(activity, "Battery Charge Cycles", "$cycles cycles", UiKit.amber()))
        }
        container.addView(pwrCard)

        // 2. Charge Limit Alarm (80% / 85% / 90% / 100% / Off)
        val alarmCard = UiKit.card(activity, UiKit.amber())
        alarmCard.addView(UiKit.cardTitle(activity, "BATTERY LONGEVITY CHARGE ALARM", UiKit.amber()))
        val target = UiKit.prefs(activity).getInt("charge_alarm_pct", 85)
        val hint = TextView(activity).apply {
            text = if (target > 0) "Alert set at $target% (keeps Li-ion wear low when Notification Monitor is active)."
            else "Charge limit alarm is OFF. Select a target % to protect battery health."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
        }
        alarmCard.addView(hint)
        alarmCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "80%", if (target == 80) UiKit.green() else UiKit.textSecondary(activity)) { setAlarm(activity, 80, hint) },
            UiKit.neonButton(activity, "85%", if (target == 85) UiKit.green() else UiKit.textSecondary(activity)) { setAlarm(activity, 85, hint) },
            UiKit.neonButton(activity, "90%", if (target == 90) UiKit.amber() else UiKit.textSecondary(activity)) { setAlarm(activity, 90, hint) },
            UiKit.neonButton(activity, "Off", if (target == 0) UiKit.red() else UiKit.textSecondary(activity)) { setAlarm(activity, 0, hint) }
        ))
        container.addView(alarmCard)

        // 3. One-Tap System Battery & Power Shortcuts
        val sysCard = UiKit.card(activity, UiKit.accentPrimary(activity))
        sysCard.addView(UiKit.cardTitle(activity, "QUICK SYSTEM SHORTCUTS", UiKit.accentPrimary(activity)))
        sysCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Battery Usage", UiKit.green()) { openAction(activity, Intent.ACTION_POWER_USAGE_SUMMARY) },
            UiKit.neonButton(activity, "Display Settings", UiKit.accentPrimary(activity)) { openAction(activity, Settings.ACTION_DISPLAY_SETTINGS) }
        ))
        sysCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Developer Opts", UiKit.accentSecondary(activity)) { openAction(activity, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS) },
            UiKit.neonButton(activity, "Device Info", UiKit.amber()) { openAction(activity, Settings.ACTION_DEVICE_INFO_SETTINGS) }
        ))
        container.addView(sysCard)
    }

    private fun setAlarm(activity: Activity, pct: Int, hint: TextView) {
        UiKit.prefs(activity).edit().putInt("charge_alarm_pct", pct).apply()
        hint.text = if (pct > 0) "Charge limit alert updated to $pct%!" else "Charge limit alert disabled."
        Toast.makeText(activity, if (pct > 0) "Battery alert set to $pct%" else "Battery alert off", Toast.LENGTH_SHORT).show()
    }

    private fun openAction(activity: Activity, action: String) {
        try {
            activity.startActivity(Intent(action))
        } catch (_: Exception) {
            Toast.makeText(activity, "Setting screen unavailable on this ROM", Toast.LENGTH_SHORT).show()
        }
    }

    private fun estimateChargeMin(remMah: Long, curMa: Long): String {
        if (remMah <= 0 || curMa < 50) return "Calculating..."
        return formatTime((remMah * 60L) / curMa)
    }

    private fun formatTime(totalMin: Long): String {
        val m = totalMin.coerceIn(1L, 99 * 60L)
        val h = m / 60L
        val rem = m % 60L
        return if (h > 0) "${h}h ${rem}m" else "${rem}m"
    }
}
