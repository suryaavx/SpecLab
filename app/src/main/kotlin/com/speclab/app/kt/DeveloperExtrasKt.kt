package com.speclab.app.kt

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.HardwareCollector
import com.speclab.app.UiKit
import java.io.BufferedReader
import java.io.InputStreamReader

object DeveloperExtrasKt {

    @JvmStatic
    fun appendDeveloperAndAlerts(activity: Activity, container: LinearLayout) {
        // 1. Smart Alerts (High Temp / Full Charge / Low Health)
        val alertCard = UiKit.card(activity, UiKit.amber())
        alertCard.addView(UiKit.cardTitle(activity, "SMART HARDWARE ALERTS", UiKit.amber()))
        val highTempOn = UiKit.prefs(activity).getBoolean("alert_high_temp", true)
        val fullChargeOn = UiKit.prefs(activity).getBoolean("alert_full_charge", false)
        alertCard.addView(UiKit.kvRow(activity, "High Temp Alert (>45°C)", if (highTempOn) "ENABLED" else "OFF", if (highTempOn) UiKit.green() else UiKit.textSecondary()))
        alertCard.addView(UiKit.kvRow(activity, "Full Charge (100%) Alert", if (fullChargeOn) "ENABLED" else "OFF", if (fullChargeOn) UiKit.green() else UiKit.textSecondary()))
        alertCard.addView(UiKit.neonButton(activity, "Toggle High Temp Alert", UiKit.amber()) {
            UiKit.prefs(activity).edit().putBoolean("alert_high_temp", !highTempOn).apply()
            Toast.makeText(activity, "High temp alert ${if (!highTempOn) "enabled" else "disabled"}", Toast.LENGTH_SHORT).show()
        })
        alertCard.addView(UiKit.neonButton(activity, "Toggle Full Charge Alert", UiKit.accentPrimary(activity)) {
            UiKit.prefs(activity).edit().putBoolean("alert_full_charge", !fullChargeOn).apply()
            Toast.makeText(activity, "Full charge alert ${if (!fullChargeOn) "enabled" else "disabled"}", Toast.LENGTH_SHORT).show()
        })
        container.addView(alertCard)

        // 2. Developer Tools (ADB-over-Wi-Fi, build.prop, Logcat, Optional Root)
        val devCard = UiKit.card(activity, UiKit.accentPrimary(activity))
        devCard.addView(UiKit.cardTitle(activity, "DEVELOPER TOOLS", UiKit.accentPrimary(activity)))
        val adbEnabled = try {
            Settings.Global.getInt(activity.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        } catch (_: Exception) { false }
        val adbPort = HardwareCollector.getProp("service.adb.tcp.port")
        devCard.addView(UiKit.kvRow(activity, "USB Debugging (ADB)", if (adbEnabled) "ON" else "OFF"))
        devCard.addView(UiKit.kvRow(activity, "ADB over Wi-Fi Port", adbPort.ifEmpty { "Disabled (standard)" }))

        devCard.addView(UiKit.neonButton(activity, "Inspect build.prop / System Properties", UiKit.accentPrimary(activity)) {
            showCommandOutput(activity, "System Properties (getprop)", arrayOf("getprop"), 120)
        })
        devCard.addView(UiKit.neonButton(activity, "View App Logcat (Non-Root)", UiKit.accentPrimary(activity)) {
            showCommandOutput(activity, "SpecLab Logcat (Last 80 lines)", arrayOf("logcat", "-d", "-t", "80"), 80)
        })

        val rootOptIn = UiKit.prefs(activity).getBoolean("root_opt_in", false)
        devCard.addView(UiKit.kvRow(activity, "Optional Root Mode", if (rootOptIn) "OPTED IN" else "OFF (Play-Safe Default)", if (rootOptIn) UiKit.amber() else UiKit.green()))
        devCard.addView(UiKit.neonButton(activity, if (rootOptIn) "Disable Optional Root Mode" else "Enable Optional Root Mode (Opt-In)", UiKit.accentSecondary(activity)) {
            if (!rootOptIn) {
                AlertDialog.Builder(activity)
                    .setTitle("Optional Root Mode")
                    .setMessage("Root mode is strictly optional and disabled by default to remain Google Play compliant. Enabling it attempts read-only sysfs queries (GPU clocks, exact voltages) on rooted devices only.")
                    .setPositiveButton("Enable") { _, _ ->
                        UiKit.prefs(activity).edit().putBoolean("root_opt_in", true).apply()
                        Toast.makeText(activity, "Optional root mode enabled", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            } else {
                UiKit.prefs(activity).edit().putBoolean("root_opt_in", false).apply()
                Toast.makeText(activity, "Root mode disabled", Toast.LENGTH_SHORT).show()
            }
        })

        // Save to Google Drive via Android SAF
        devCard.addView(UiKit.neonButton(activity, "Save Report to Google Drive / Cloud (SAF)", UiKit.green()) {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/json"
                putExtra(Intent.EXTRA_TITLE, "SpecLab_Hardware_Report.json")
            }
            try {
                activity.startActivityForResult(intent, 204)
            } catch (_: Exception) {
                Toast.makeText(activity, "Use Export & Share in Tools to send to Drive", Toast.LENGTH_SHORT).show()
            }
        })
        container.addView(devCard)
    }

    private fun showCommandOutput(activity: Activity, title: String, cmd: Array<String>, maxLines: Int) {
        Thread {
            val sb = StringBuilder()
            try {
                val p = Runtime.getRuntime().exec(cmd)
                BufferedReader(InputStreamReader(p.inputStream)).use { br ->
                    var count = 0
                    var line = br.readLine()
                    while (line != null && count < maxLines) {
                        sb.append(line).append('\n')
                        count++
                        line = br.readLine()
                    }
                }
            } catch (e: Exception) {
                sb.append("Command restricted: ").append(e.message)
            }
            val text = sb.toString().ifEmpty { "No output returned." }
            activity.runOnUiThread {
                val sv = ScrollView(activity)
                val tv = TextView(activity).apply {
                    this.text = text
                    setPadding(32, 24, 32, 24)
                    textSize = 11f
                }
                sv.addView(tv)
                AlertDialog.Builder(activity)
                    .setTitle(title)
                    .setView(sv)
                    .setPositiveButton("Close", null)
                    .show()
            }
        }.start()
    }
}
