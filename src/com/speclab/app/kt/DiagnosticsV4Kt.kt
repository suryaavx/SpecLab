package com.speclab.app.kt

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.telephony.TelephonyManager
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.speclab.app.HardwareCollector
import com.speclab.app.UiKit
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object DiagnosticsV4Kt {
    private val handler = Handler(Looper.getMainLooper())

    @JvmStatic
    fun recordBootSession(ctx: Context) {
        try {
            val bootTime = System.currentTimeMillis() - SystemClock.elapsedRealtime()
            val prefs = UiKit.prefs(ctx)
            val lastBoot = prefs.getLong("last_boot_ts", 0L)
            if (abs(bootTime - lastBoot) > 60_000L) {
                val arr = JSONArray(prefs.getString("boot_history", "[]"))
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(bootTime))
                arr.put(stamp)
                while (arr.length() > 12) arr.remove(0)
                prefs.edit().putLong("last_boot_ts", bootTime).putString("boot_history", arr.toString()).apply()
            }
        } catch (_: Exception) {}
    }

    @JvmStatic
    fun appendDiagnosticsV4(activity: Activity, container: LinearLayout) {
        recordBootSession(activity)

        // 1. Touch-Ghosting Detector
        val ghostCard = UiKit.card(activity, UiKit.accentSecondary(activity))
        ghostCard.addView(UiKit.cardTitle(activity, "TOUCH-GHOSTING DETECTOR", UiKit.accentSecondary(activity)))
        val ghostBox = TextView(activity).apply {
            text = "Tap Start, then DO NOT touch the screen for 8 seconds. Any phantom touches are flagged."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            setPadding(UiKit.dp(activity, 10), UiKit.dp(activity, 12), UiKit.dp(activity, 10), UiKit.dp(activity, 12))
            background = UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 10, 1, activity)
        }
        ghostCard.addView(ghostBox)
        ghostCard.addView(UiKit.neonButton(activity, "Start 8s Hands-Off Ghost Touch Scan", UiKit.accentSecondary(activity)) {
            var ghostCount = 0
            var active = true
            ghostBox.text = "Hands off! Monitoring for phantom touches (8s)..."
            ghostBox.setTextColor(UiKit.amber())
            ghostBox.setOnTouchListener { _, e ->
                if (active && (e.actionMasked == MotionEvent.ACTION_DOWN || e.actionMasked == MotionEvent.ACTION_POINTER_DOWN)) {
                    ghostCount++
                    ghostBox.text = "Ghost touch detected! Count: $ghostCount"
                    ghostBox.setTextColor(UiKit.red())
                }
                true
            }
            handler.postDelayed({
                active = false
                ghostBox.setOnTouchListener(null)
                if (ghostCount == 0) {
                    ghostBox.text = "PASS — 0 ghost touches detected during 8s idle scan."
                    ghostBox.setTextColor(UiKit.green())
                } else {
                    ghostBox.text = "WARNING — $ghostCount touch event(s) registered while idle."
                    ghostBox.setTextColor(UiKit.red())
                }
            }, 8000)
        })
        container.addView(ghostCard)

        // 2. Charging Health Test (Real Wattage vs Charger Rating)
        val chgCard = UiKit.card(activity, UiKit.green())
        chgCard.addView(UiKit.cardTitle(activity, "CHARGING HEALTH & WATTAGE TEST", UiKit.green()))
        val chgOut = TextView(activity).apply {
            text = "Select your charger's rated wattage to compare real battery input power."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
        }
        chgCard.addView(chgOut)
        chgCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "18W", UiKit.accentPrimary(activity)) { testCharger(activity, 18.0, chgOut) },
            UiKit.neonButton(activity, "33W", UiKit.accentPrimary(activity)) { testCharger(activity, 33.0, chgOut) },
            UiKit.neonButton(activity, "65W", UiKit.green()) { testCharger(activity, 65.0, chgOut) },
            UiKit.neonButton(activity, "100W", UiKit.accentSecondary(activity)) { testCharger(activity, 100.0, chgOut) }
        ))
        container.addView(chgCard)

        // 3. Wi-Fi & Cellular Band Viewer (5G / LTE / Wi-Fi Bands)
        val bandCard = UiKit.card(activity, UiKit.accentPrimary(activity))
        bandCard.addView(UiKit.cardTitle(activity, "WI-FI & CELLULAR BAND VIEWER", UiKit.accentPrimary(activity)))
        val wm = activity.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        @Suppress("DEPRECATION") val freq = try { wm?.connectionInfo?.frequency ?: 0 } catch (_: Exception) { 0 }
        val wifiBand = when {
            freq in 2400..2500 -> "2.4 GHz ($freq MHz)"
            freq in 4900..5900 -> "5 GHz ($freq MHz)"
            freq > 5900 -> "6 GHz Wi-Fi 6E/7 ($freq MHz)"
            else -> "Not connected"
        }
        bandCard.addView(UiKit.kvRow(activity, "Wi-Fi Radio Band", wifiBand, UiKit.accentPrimary(activity)))
        val tm = activity.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val netType = try {
            if (Build.VERSION.SDK_INT >= 30 && activity.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
                when (tm?.dataNetworkType) {
                    TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
                    TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE / LTE-A"
                    TelephonyManager.NETWORK_TYPE_HSPAP, TelephonyManager.NETWORK_TYPE_UMTS -> "3G HSPA/UMTS"
                    else -> "Active Cellular"
                }
            } else {
                val op = tm?.networkOperatorName ?: ""
                if (op.isNotEmpty()) "$op (Active Radio)" else "SIM / Cellular Ready"
            }
        } catch (_: Exception) { "Cellular Restricted" }
        bandCard.addView(UiKit.kvRow(activity, "Cellular Generation", netType, UiKit.green()))
        container.addView(bandCard)

        // 4. Bluetooth BLE Scanner with RSSI Signal Strength
        val btCard = UiKit.card(activity, UiKit.accentPrimary(activity))
        btCard.addView(UiKit.cardTitle(activity, "BLUETOOTH BLE RSSI SCANNER", UiKit.accentPrimary(activity)))
        val btOut = TextView(activity).apply {
            text = "Scans nearby Bluetooth LE devices and shows live dBm signal strength."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
        }
        btCard.addView(btOut)
        btCard.addView(UiKit.neonButton(activity, "Scan Nearby Bluetooth Devices (5s)", UiKit.accentPrimary(activity)) {
            scanBle(activity, btOut)
        })
        container.addView(btCard)

        // 5. Refurbished / Replacement Part Hints
        val partCard = UiKit.card(activity, UiKit.amber())
        partCard.addView(UiKit.cardTitle(activity, "REFURBISHED & PART INTEGRITY HINTS", UiKit.amber()))
        val bi = activity.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val cycles = if (Build.VERSION.SDK_INT >= 34 && bi != null) bi.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1) else -1
        val sysCycle = HardwareCollector.readFirstLine("/sys/class/power_supply/battery/cycle_count")
        val cycleStr = when {
            cycles >= 0 -> "$cycles cycles (Android API)"
            sysCycle.isNotEmpty() -> "$sysCycle cycles (sysfs)"
            else -> "Not exposed by OEM kernel"
        }
        val dispInfo = HardwareCollector.getDisplayInfo(activity)
        val hdr = dispInfo["HDR Support"] ?: "SDR Only"
        val wide = dispInfo["Wide Color Gamut"] ?: "Standard"
        partCard.addView(UiKit.kvRow(activity, "Battery Cycle Count", cycleStr, UiKit.amber()))
        partCard.addView(UiKit.kvRow(activity, "Panel HDR / Gamut", "$hdr • ${if (wide.startsWith("Yes")) "Wide P3" else "sRGB"}"))
        partCard.addView(UiKit.kvRow(activity, "Replacement Screen Hint",
            if (hdr != "SDR Only") "OEM HDR Pipeline Intact" else "Standard Panel (Verify TrueTone/Color)",
            if (hdr != "SDR Only") UiKit.green() else UiKit.amber()))
        container.addView(partCard)

        // 6. Boot, Uptime & Crash/Exit Log
        val bootCard = UiKit.card(activity, UiKit.accentPrimary(activity))
        bootCard.addView(UiKit.cardTitle(activity, "BOOT HISTORY & CRASH LOG", UiKit.accentPrimary(activity)))
        val arr = try { JSONArray(UiKit.prefs(activity).getString("boot_history", "[]")) } catch (_: Exception) { JSONArray() }
        bootCard.addView(UiKit.kvRow(activity, "Logged Boots", "${arr.length()} boot(s) tracked"))
        if (arr.length() > 0) {
            bootCard.addView(UiKit.kvRow(activity, "Last Boot", arr.getString(arr.length() - 1), UiKit.accentPrimary(activity)))
        }
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val exits = am?.getHistoricalProcessExitReasons(activity.packageName, 0, 5) ?: emptyList()
                bootCard.addView(UiKit.kvRow(activity, "Recent App Exits/Crashes",
                    if (exits.isEmpty()) "0 crashes recorded" else "${exits.size} event(s) logged",
                    if (exits.isEmpty()) UiKit.green() else UiKit.amber()))
            } catch (_: Exception) {}
        }
        container.addView(bootCard)
    }

    private fun testCharger(activity: Activity, ratedW: Double, out: TextView) {
        val bi = activity.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val bm = activity.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val mv = bi?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val curUa = bm?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0L
        val curMa = if (abs(curUa) > 10000L) curUa / 1000L else curUa
        val realW = abs((mv / 1000.0) * (curMa / 1000.0))
        val plugged = bi?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        if (plugged == 0) {
            out.text = "Plug in your ${ratedW.toInt()}W charger first to measure live charging wattage."
            out.setTextColor(UiKit.amber())
            return
        }
        val eff = (100.0 * realW / ratedW).coerceIn(0.0, 100.0)
        val verdict = when {
            eff >= 60.0 -> "HEALTHY FAST CHARGE"
            eff >= 30.0 -> "MODERATE (Normal near 80%+ or warm battery)"
            else -> "SLOW — Check cable, adapter, or thermal throttling"
        }
        out.text = String.format(Locale.US, "Rated: %.0fW  |  Measured: %.2fW (%.0f%%)\nVoltage: %dmV • Current: %dmA\nVerdict: %s",
            ratedW, realW, eff, mv, curMa, verdict)
        out.setTextColor(if (eff >= 60.0) UiKit.green() else UiKit.amber())
    }

    private fun scanBle(activity: Activity, out: TextView) {
        if (Build.VERSION.SDK_INT >= 31 && activity.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT), 108)
            out.text = "Grant Bluetooth Scan permission and tap again."
            return
        }
        if (Build.VERSION.SDK_INT in 23..30 && activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 109)
            out.text = "Grant Location permission for BLE scan and tap again."
            return
        }
        try {
            val bm = activity.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = bm?.adapter
            if (adapter == null || !adapter.isEnabled) {
                out.text = "Bluetooth is OFF — Enable Bluetooth first to scan nearby BLE devices."
                out.setTextColor(UiKit.amber())
                return
            }
            val lm = activity.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val locOn = if (Build.VERSION.SDK_INT >= 28) (lm?.isLocationEnabled == true)
                else (lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true || lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true)
            if (Build.VERSION.SDK_INT >= 23 && !locOn) {
                out.text = "System Location (GPS) is OFF — Enable Location so Android delivers BLE scan results."
                out.setTextColor(UiKit.amber())
                return
            }
            val scanner = adapter.bluetoothLeScanner
            if (scanner == null) {
                out.text = "BLE Scanner unavailable on this Bluetooth adapter."
                out.setTextColor(UiKit.amber())
                return
            }
            val found = LinkedHashMap<String, Int>()
            val cb = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    val name = try { result.device.name ?: result.device.address } catch (_: Exception) { result.device.address }
                    found[name] = result.rssi
                    val sb = StringBuilder("Scanning... Found ${found.size} BLE device(s):\n")
                    found.entries.sortedByDescending { it.value }.take(8).forEach { (k, rssi) ->
                        sb.append("• $k : $rssi dBm\n")
                    }
                    handler.post {
                        out.text = sb.toString().trim()
                        out.setTextColor(UiKit.textPrimary(activity))
                    }
                }
                override fun onScanFailed(errorCode: Int) {
                    handler.post {
                        out.text = "BLE scan failed (code $errorCode). Try toggling Bluetooth."
                        out.setTextColor(UiKit.red())
                    }
                }
            }
            out.text = "Scanning nearby Bluetooth LE devices (5s)..."
            out.setTextColor(UiKit.accentPrimary(activity))
            scanner.startScan(cb)
            handler.postDelayed({
                try { scanner.stopScan(cb) } catch (_: Exception) {}
                if (found.isEmpty()) {
                    out.text = "Scan complete — No BLE devices advertising nearby."
                    out.setTextColor(UiKit.textSecondary(activity))
                } else {
                    val sb = StringBuilder("Found ${found.size} BLE device(s):\n")
                    found.entries.sortedByDescending { it.value }.take(8).forEach { (k, rssi) ->
                        sb.append("• $k : $rssi dBm\n")
                    }
                    out.text = sb.toString().trim()
                    out.setTextColor(UiKit.textPrimary(activity))
                }
            }, 5000)
        } catch (e: Exception) {
            out.text = "BLE scan error: ${e.message}"
        }
    }
}
