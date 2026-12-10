package com.speclab.app.kt

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.HardwareCollector
import com.speclab.app.ReportContentProvider
import com.speclab.app.UiKit
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object SmartToolsKt {

    @JvmStatic
    fun computeHealthScore(ctx: Context): Triple<Int, String, String> {
        var score = 100
        val notes = mutableListOf<String>()
        val tempC = HardwareCollector.getCpuTempCelsius(ctx)
        if (tempC > 48f) { score -= 18; notes.add("High temp (${UiKit.formatTemp(ctx, tempC)})") }
        else if (tempC > 42f) { score -= 8; notes.add("Warm (${UiKit.formatTemp(ctx, tempC)})") }

        val sf = StatFs(Environment.getDataDirectory().path)
        val freePct = (100.0 * sf.availableBytes / sf.totalBytes.coerceAtLeast(1L))
        if (freePct < 10.0) { score -= 18; notes.add("Storage almost full") }
        else if (freePct < 20.0) { score -= 8; notes.add("Low free storage") }

        val ramPct = HardwareCollector.getRamUsedPercent(ctx)
        if (ramPct > 90) { score -= 10; notes.add("High RAM pressure") }

        val bat = HardwareCollector.getBatteryInfo(ctx)["Health"] ?: "Good"
        if (bat != "Good" && bat != "Normal") { score -= 20; notes.add("Battery health: $bat") }

        val clamped = score.coerceIn(0, 100)
        val grade = when {
            clamped >= 85 -> "EXCELLENT"
            clamped >= 70 -> "GOOD"
            clamped >= 50 -> "FAIR"
            else -> "NEEDS ATTENTION"
        }
        val summary = if (notes.isEmpty()) "Thermals, battery, RAM & storage look healthy." else notes.joinToString(" • ")
        return Triple(clamped, grade, summary)
    }

    @JvmStatic
    fun logBatterySnapshot(ctx: Context) {
        try {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val raw = UiKit.prefs(ctx).getString("bat_wear_log", "[]")
            val arr = JSONArray(raw)
            if (arr.length() > 0 && arr.getJSONObject(arr.length() - 1).optString("d") == today) return
            val obj = JSONObject()
            obj.put("d", today)
            obj.put("t", HardwareCollector.getBatteryTempCelsius(ctx).toDouble())
            obj.put("l", HardwareCollector.getBatteryLevel(ctx))
            arr.put(obj)
            while (arr.length() > 30) arr.remove(0)
            UiKit.prefs(ctx).edit().putString("bat_wear_log", arr.toString()).apply()
        } catch (_: Exception) {}
    }

    @JvmStatic
    fun appendSmartTools(activity: Activity, container: LinearLayout) {
        logBatterySnapshot(activity)

        // 1. Phone Health Score Hero Card with Radial Gauge
        val (score, grade, summary) = computeHealthScore(activity)
        val healthCol = if (score >= 80) UiKit.green() else if (score >= 60) UiKit.amber() else UiKit.red()
        val healthCard = UiKit.card(activity, healthCol)
        healthCard.addView(UiKit.cardTitle(activity, "PHONE HEALTH SCORE", healthCol))

        val heroRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val gauge = UiKit.RadialGaugeView(activity, score.toFloat(), "$score", grade, healthCol).apply {
            layoutParams = LinearLayout.LayoutParams(UiKit.dp(activity, 112), UiKit.dp(activity, 112))
        }
        val rightCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(UiKit.dp(activity, 14), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        rightCol.addView(UiKit.badgePill(activity, grade, healthCol))
        val hNote = TextView(activity).apply {
            text = summary
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12.5f
            setPadding(0, UiKit.dp(activity, 8), 0, 0)
        }
        rightCol.addView(hNote)
        heroRow.addView(gauge)
        heroRow.addView(rightCol)
        healthCard.addView(heroRow)
        container.addView(healthCard)

        // 2. Used-Phone Buyer Mode
        val buyerCard = UiKit.card(activity, UiKit.accentSecondary(activity))
        buyerCard.addView(UiKit.cardTitle(activity, "USED-PHONE BUYER MODE", UiKit.accentSecondary(activity)))
        val buyerBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val buyerHint = TextView(activity).apply {
            text = "Runs hardware integrity, sensor array, battery health, and fake-spec checks for a quick buyer PASS/FAIL verdict."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
        }
        buyerBox.addView(buyerHint)
        buyerCard.addView(buyerBox)
        buyerCard.addView(UiKit.neonButton(activity, "Run Guided Buyer Inspection", UiKit.accentSecondary(activity)) {
            buyerBox.removeAllViews()
            val audit = HardwareCollector.runFakeHardwareAudit(activity)
            var fails = 0
            for (c in audit) {
                val ok = c[2] == "PASS"
                if (!ok) fails++
                buyerBox.addView(UiKit.kvRow(activity, c[0], "${c[2]} • ${c[1]}", if (ok) UiKit.green() else UiKit.amber()))
            }
            val batInfo = HardwareCollector.getBatteryInfo(activity)
            val batOk = (batInfo["Health"] ?: "Good") == "Good"
            if (!batOk) fails++
            buyerBox.addView(UiKit.kvRow(activity, "Battery Health", if (batOk) "PASS • Good" else "WARN", if (batOk) UiKit.green() else UiKit.amber()))
            val verdict = if (fails == 0) "ALL CHECKS PASSED" else "$fails WARNING(S) FOUND"
            buyerBox.addView(UiKit.kvRow(activity, "Buyer Verdict", verdict, if (fails == 0) UiKit.green() else UiKit.amber()))
        })
        container.addView(buyerCard)

        // 3. Battery Cycle & Wear Tracker
        val wearCard = UiKit.card(activity, UiKit.green())
        wearCard.addView(UiKit.cardTitle(activity, "BATTERY WEAR TRACKER", UiKit.green()))
        try {
            val arr = JSONArray(UiKit.prefs(activity).getString("bat_wear_log", "[]"))
            wearCard.addView(UiKit.kvRow(activity, "Tracked Days", "${arr.length()} day(s) logged", UiKit.green()))
            for (i in (arr.length() - 1) downTo (arr.length() - 4).coerceAtLeast(0)) {
                val o = arr.getJSONObject(i)
                wearCard.addView(UiKit.kvRow(activity, o.optString("d"), "Lvl ${o.optInt("l")}% • ${UiKit.formatTemp(activity, o.optDouble("t").toFloat())}"))
            }
        } catch (_: Exception) {}
        container.addView(wearCard)

        // 4. Sensor Logger to CSV
        val csvCard = UiKit.card(activity, UiKit.accentPrimary(activity))
        csvCard.addView(UiKit.cardTitle(activity, "SENSOR LOGGER (CSV)", UiKit.accentPrimary(activity)))
        val csvStatus = TextView(activity).apply {
            text = "Records 5 seconds of live Accelerometer samples to CSV for analysis."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
        }
        csvCard.addView(csvStatus)
        csvCard.addView(UiKit.neonButton(activity, "Record 5s Sensor CSV & Share", UiKit.accentPrimary(activity)) {
            recordSensorCsv(activity, csvStatus)
        })
        container.addView(csvCard)

        // 5. QR / Spec Card Generator
        val qrCard = UiKit.card(activity, UiKit.accentSecondary(activity))
        qrCard.addView(UiKit.cardTitle(activity, "SPEC BADGE & QR SHARE", UiKit.accentSecondary(activity)))
        val payload = "SpecLab|${Build.MANUFACTURER} ${Build.MODEL}|Android ${Build.VERSION.RELEASE}|RAM:${HardwareCollector.getMemoryInfo(activity)["Total RAM"]}|Score:$score/100"
        val qrRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val badgeView = SpecQrMatrixView(activity, payload).apply {
            layoutParams = LinearLayout.LayoutParams(UiKit.dp(activity, 96), UiKit.dp(activity, 96))
        }
        val qrMeta = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(UiKit.dp(activity, 14), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        qrMeta.addView(UiKit.kvRow(activity, "Model", Build.MODEL))
        qrMeta.addView(UiKit.kvRow(activity, "Health", "$score / 100", healthCol))
        qrRow.addView(badgeView)
        qrRow.addView(qrMeta)
        qrCard.addView(qrRow)
        qrCard.addView(UiKit.neonButton(activity, "Share Compact Spec Card", UiKit.accentSecondary(activity)) {
            val s = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, payload)
            }
            activity.startActivity(Intent.createChooser(s, "Share SpecLab Spec Card"))
        })
        container.addView(qrCard)

        // 6. Side-by-Side Popular Phones & SoC Rankings
        val cmpCard = UiKit.card(activity, UiKit.accentPrimary(activity))
        cmpCard.addView(UiKit.cardTitle(activity, "SOC RANKINGS & COMPARE", UiKit.accentPrimary(activity)))
        val rankings = listOf(
            Triple("Snapdragon 8 Gen 3 (S24 Ultra)", 9800, UiKit.accentSecondary(activity)),
            Triple("Dimensity 9300 / A18 Pro", 9500, UiKit.accentPrimary(activity)),
            Triple("Tensor G4 (Pixel 9 Pro)", 7400, UiKit.accentPrimary(activity)),
            Triple("Snapdragon 7+ Gen 3", 5600, UiKit.textSecondary(activity)),
            Triple("Dimensity 7200 (Phone 2a)", 4200, UiKit.textSecondary(activity))
        )
        for ((name, pts, col) in rankings) {
            cmpCard.addView(UiKit.kvRow(activity, name, "$pts pts", col))
            cmpCard.addView(UiKit.progressBar(activity, pts, 10000, col))
        }
        container.addView(cmpCard)
    }

    private fun recordSensorCsv(activity: Activity, status: TextView) {
        val sm = activity.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (accel == null) {
            status.text = "Accelerometer not available."
            return
        }
        status.text = "Recording accelerometer samples (5s)..."
        val sb = StringBuilder("timestamp_ms,ax,ay,az\n")
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                sb.append(System.currentTimeMillis()).append(',')
                    .append(String.format(Locale.US, "%.4f,%.4f,%.4f\n", e.values[0], e.values[1], e.values[2]))
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
        status.postDelayed({
            sm.unregisterListener(listener)
            try {
                val dir = File(activity.cacheDir, "reports").apply { mkdirs() }
                val f = File(dir, "SpecLab_Sensors_${System.currentTimeMillis()}.csv")
                FileOutputStream(f).use { it.write(sb.toString().toByteArray()) }
                status.text = "Saved ${f.name} — opening share sheet..."
                val uri = ReportContentProvider.getUriForFile(f)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                activity.startActivity(Intent.createChooser(share, "Export Sensor CSV"))
            } catch (e: Exception) {
                Toast.makeText(activity, "CSV export error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }, 5000)
    }

    private class SpecQrMatrixView(ctx: Context, private val payload: String) : View(ctx) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val n = 21
            val cell = width.coerceAtMost(height) / n.toFloat()
            paint.color = Color.WHITE
            canvas.drawRect(0f, 0f, cell * n, cell * n, paint)
            paint.color = Color.parseColor("#0A0E1A")
            drawFinder(canvas, 0, 0, cell)
            drawFinder(canvas, n - 7, 0, cell)
            drawFinder(canvas, 0, n - 7, cell)
            var h = payload.hashCode()
            for (r in 0 until n) {
                for (c in 0 until n) {
                    val inFinder = (r < 8 && c < 8) || (r < 8 && c >= n - 8) || (r >= n - 8 && c < 8)
                    if (!inFinder) {
                        h = h * 1103515245 + 12345
                        if ((h ushr 16) and 1 == 1) {
                            canvas.drawRect(c * cell, r * cell, (c + 1) * cell, (r + 1) * cell, paint)
                        }
                    }
                }
            }
        }
        private fun drawFinder(c: Canvas, ox: Int, oy: Int, s: Float) {
            for (r in 0 until 7) for (col in 0 until 7) {
                val border = r == 0 || r == 6 || col == 0 || col == 6
                val center = r in 2..4 && col in 2..4
                if (border || center) {
                    c.drawRect((ox + col) * s, (oy + r) * s, (ox + col + 1) * s, (oy + r + 1) * s, paint)
                }
            }
        }
    }
}
