package com.speclab.app.kt

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.provider.Settings
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.UiKit
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object DevRadioLabKt {

    @JvmStatic
    fun buildDevRadioView(activity: Activity): View {
        val root = LinearLayout(activity)
        root.orientation = LinearLayout.VERTICAL

        // 1. Hidden Android & Vendor Menu Launcher + Deep-Link Runner
        val menuCard = UiKit.card(activity, UiKit.accentPrimary(activity))
        menuCard.addView(UiKit.cardTitle(activity, "HIDDEN MENUS & DEEP-LINK LAUNCHER", UiKit.accentPrimary(activity)))
        menuCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Radio Info (*4636*)", UiKit.green()) {
                launchAny(activity, listOf(
                    Intent().setComponent(ComponentName("com.android.phone", "com.android.phone.settings.RadioInfo")),
                    Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.RadioInfo")),
                    Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.TestingSettings")),
                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode("*#*#4636#*#*")))
                ), "Radio Testing menu")
            },
            UiKit.neonButton(activity, "MTK EngineerMode", UiKit.amber()) {
                launchAny(activity, listOf(
                    Intent().setComponent(ComponentName("com.mediatek.engineermode", "com.mediatek.engineermode.EngineerMode")),
                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode("*#*#3646633#*#*")))
                ), "MTK EngineerMode")
            }
        ))
        menuCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "CIT / Hardware Test", UiKit.accentSecondary(activity)) {
                launchAny(activity, listOf(
                    Intent().setComponent(ComponentName("com.miui.cit", "com.miui.cit.CitLauncherActivity")),
                    Intent().setComponent(ComponentName("com.miui.cit", "com.miui.cit.CitActivity")),
                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode("*#*#6484#*#*")))
                ), "CIT Hardware Test")
            },
            UiKit.neonButton(activity, "Notification Log", UiKit.accentPrimary(activity)) {
                launchAny(activity, listOf(
                    Intent("android.settings.NOTIFICATION_HISTORY"),
                    Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.Settings\$NotificationStationActivity")),
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName)
                ), "Notification History")
            }
        ))

        val uriEt = EditText(activity).apply {
            hint = "Custom URI / Deep-Link (e.g. https://, geo:0,0, tel:123)"
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            val p = UiKit.dp(activity, 10)
            setPadding(p, p, p, p)
            background = UiKit.roundedRect(UiKit.bgColor(activity), UiKit.borderColor(activity), 10, 1, activity)
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.topMargin = UiKit.dp(activity, 8)
            lp.bottomMargin = UiKit.dp(activity, 6)
            layoutParams = lp
        }
        menuCard.addView(uriEt)
        menuCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Fire Intent / URI", UiKit.green()) {
                val u = uriEt.text.toString().trim()
                if (u.isEmpty()) {
                    Toast.makeText(activity, "Enter a URI first", Toast.LENGTH_SHORT).show()
                } else {
                    try {
                        activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
                    } catch (t: Throwable) {
                        Toast.makeText(activity, "No handler for URI: ${t.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        ))
        root.addView(menuCard)

        // 2. Live Logcat Viewer
        val logCard = UiKit.card(activity, UiKit.green())
        logCard.addView(UiKit.cardTitle(activity, "LIVE LOGCAT VIEWER", UiKit.green()))
        var lastLogs = ""
        val logTv = TextView(activity).apply {
            text = "Tap a filter above to snapshot live Android Logcat output."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 10f
            typeface = Typeface.MONOSPACE
            val p = UiKit.dp(activity, 8)
            setPadding(p, p, p, p)
            background = UiKit.roundedRect(UiKit.bgColor(activity), UiKit.borderColor(activity), 10, 1, activity)
        }

        fun loadLogs(levelFlag: String) {
            logTv.text = "Reading logcat ($levelFlag)..."
            Thread {
                val sb = StringBuilder()
                try {
                    val proc = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-v", "brief", "-t", "80", levelFlag))
                    BufferedReader(InputStreamReader(proc.inputStream)).use { br ->
                        var line = br.readLine()
                        while (line != null) {
                            sb.append(line).append('\n')
                            line = br.readLine()
                        }
                    }
                    proc.waitFor()
                } catch (t: Throwable) {
                    sb.append("Logcat error: ").append(t.message)
                }
                val textOut = if (sb.isEmpty()) "(No matching log lines in buffer)" else sb.toString().trim()
                lastLogs = textOut
                activity.runOnUiThread {
                    logTv.text = textOut
                    logTv.setTextColor(UiKit.textPrimary(activity))
                }
            }.start()
        }

        logCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "All", UiKit.accentPrimary(activity)) { loadLogs("*:V") },
            UiKit.neonButton(activity, "Warn+", UiKit.amber()) { loadLogs("*:W") },
            UiKit.neonButton(activity, "Error", UiKit.red()) { loadLogs("*:E") },
            UiKit.neonButton(activity, "Copy", UiKit.green()) {
                if (lastLogs.isNotEmpty()) {
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("SpecLab Logcat", lastLogs))
                    Toast.makeText(activity, "Logcat copied!", Toast.LENGTH_SHORT).show()
                }
            }
        ))
        logCard.addView(logTv)
        root.addView(logCard)

        // 3. RF & Electronics Engineering Calculator
        val calcCard = UiKit.card(activity, UiKit.amber())
        calcCard.addView(UiKit.cardTitle(activity, "RF & ELECTRONICS CALCULATOR", UiKit.amber()))

        val rfIn = EditText(activity).apply {
            hint = "Enter dBm (e.g. 23) OR 'freqMHz,distMeters' (e.g. 3500,50)"
            setText("23")
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            val p = UiKit.dp(activity, 10)
            setPadding(p, p, p, p)
            background = UiKit.roundedRect(UiKit.bgColor(activity), UiKit.borderColor(activity), 10, 1, activity)
        }
        calcCard.addView(rfIn)

        val rfOut = TextView(activity).apply {
            setTextColor(UiKit.green())
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setPadding(0, UiKit.dp(activity, 8), 0, UiKit.dp(activity, 8))
        }
        calcCard.addView(rfOut)

        fun calcRf() {
            val raw = rfIn.text.toString().trim()
            if (raw.contains(",")) {
                val parts = raw.split(",")
                val fMHz = parts.getOrNull(0)?.trim()?.toDoubleOrNull()
                val distM = parts.getOrNull(1)?.trim()?.toDoubleOrNull()
                if (fMHz != null && distM != null && fMHz > 0 && distM > 0) {
                    val distKm = distM / 1000.0
                    val fspl = 20.0 * log10(distKm) + 20.0 * log10(fMHz) + 32.44
                    val wlCm = 29979.2458 / fMHz
                    rfOut.text = String.format(
                        Locale.US,
                        "FSPL @ %.0f MHz, %.1f m:\nPath Loss: %.2f dB  •  Wavelength: %.2f cm",
                        fMHz, distM, fspl, wlCm
                    )
                    return
                }
            }
            val dbm = raw.toDoubleOrNull()
            if (dbm != null) {
                val mw = 10.0.pow(dbm / 10.0)
                val watts = mw / 1000.0
                val vRms50 = kotlin.math.sqrt(watts * 50.0)
                rfOut.text = String.format(
                    Locale.US,
                    "%.1f dBm = %.3f mW (%.5f W)\n50Ω RMS Voltage: %.3f V",
                    dbm, mw, watts, vRms50
                )
            } else {
                rfOut.text = "Enter a number (dBm) or freqMHz,distMeters"
            }
        }
        calcRf()

        calcCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Compute", UiKit.amber()) { calcRf() },
            UiKit.neonButton(activity, "20 dBm (100mW)", UiKit.accentPrimary(activity)) { rfIn.setText("20"); calcRf() }
        ))
        calcCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "5G n78 (50m)", UiKit.green()) { rfIn.setText("3500,50"); calcRf() },
            UiKit.neonButton(activity, "Wi-Fi 5G (20m)", UiKit.accentSecondary(activity)) { rfIn.setText("5180,20"); calcRf() }
        ))

        // Battery mAh <-> Wh quick converter
        val batIn = EditText(activity).apply {
            hint = "Battery mAh,Voltage (e.g. 5000,3.87)"
            setText("5000,3.87")
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            val p = UiKit.dp(activity, 10)
            setPadding(p, p, p, p)
            background = UiKit.roundedRect(UiKit.bgColor(activity), UiKit.borderColor(activity), 10, 1, activity)
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.topMargin = UiKit.dp(activity, 8)
            layoutParams = lp
        }
        calcCard.addView(batIn)
        val batOut = TextView(activity).apply {
            setTextColor(UiKit.accentPrimary(activity))
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setPadding(0, UiKit.dp(activity, 6), 0, UiKit.dp(activity, 6))
        }
        calcCard.addView(batOut)
        fun calcBat() {
            val parts = batIn.text.toString().split(",")
            val mah = parts.getOrNull(0)?.trim()?.toDoubleOrNull() ?: 5000.0
            val v = parts.getOrNull(1)?.trim()?.toDoubleOrNull() ?: 3.87
            val wh = (mah * v) / 1000.0
            val airlineOk = if (wh <= 100.0) "Airline Carry-On OK (<100 Wh)" else "Exceeds 100 Wh Flight Limit!"
            batOut.text = String.format(Locale.US, "%.0f mAh @ %.2f V = %.2f Wh  •  %s", mah, v, wh, airlineOk)
        }
        calcBat()
        calcCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Convert mAh → Wh", UiKit.accentPrimary(activity)) { calcBat() }
        ))
        root.addView(calcCard)

        return root
    }

    private fun launchAny(activity: Activity, intents: List<Intent>, label: String) {
        for (i in intents) {
            try {
                activity.startActivity(i)
                return
            } catch (_: Throwable) {}
        }
        Toast.makeText(activity, "$label is blocked or unavailable on this ROM", Toast.LENGTH_LONG).show()
    }
}
