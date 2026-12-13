package com.speclab.app.kt

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.speclab.app.HardwareCollector
import com.speclab.app.UiKit
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object ThermalStressLabKt {

    private val running = AtomicBoolean(false)
    private val opsCounter = AtomicLong(0L)
    private val handler = Handler(Looper.getMainLooper())
    private var ticker: Runnable? = null

    private val perfSamples = ArrayList<Float>() // % of peak
    private val tempSamples = ArrayList<Float>() // °C
    private var targetDurationSec = 60

    @JvmStatic
    fun stopAll() {
        running.set(false)
        ticker?.let { handler.removeCallbacks(it) }
        ticker = null
    }

    @JvmStatic
    fun buildThermalStressView(activity: Activity): View {
        stopAll()
        val root = LinearLayout(activity)
        root.orientation = LinearLayout.VERTICAL

        // 1. CPU Throttling Stress Test
        val stressCard = UiKit.card(activity, UiKit.red())
        stressCard.addView(UiKit.cardTitle(activity, "CPU THROTTLING STRESS TEST", UiKit.red()))

        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
        val statusTv = TextView(activity).apply {
            text = "Ready • $cores CPU threads available. Pick a duration to measure sustained performance & thermal throttling."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        stressCard.addView(statusTv)

        val graph = ThrottleGraphView(activity)
        val glp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 192))
        glp.bottomMargin = UiKit.dp(activity, 8)
        graph.layoutParams = glp
        stressCard.addView(graph)

        val kpiBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        stressCard.addView(kpiBox)

        fun updateKpis(peakGips: Double, curPct: Int, minPct: Int, avgPct: Int, tempC: Float, elapsedSec: Int) {
            kpiBox.removeAllViews()
            val col = when {
                minPct >= 85 -> UiKit.green()
                minPct >= 70 -> UiKit.amber()
                else -> UiKit.red()
            }
            kpiBox.addView(UiKit.buttonRow(activity,
                UiKit.kpiTile(activity, "Retention (Min)", "$minPct%", col),
                UiKit.kpiTile(activity, "Avg / Peak", "$avgPct% • ${String.format(Locale.US, "%.1f", peakGips)}M", UiKit.accentPrimary(activity))
            ))
            kpiBox.addView(UiKit.kvRow(activity, "Elapsed / Temp", "${elapsedSec}s / ${targetDurationSec}s  •  ${UiKit.formatTemp(activity, tempC)}", col))
        }

        fun startStress(durationSec: Int) {
            stopAll()
            targetDurationSec = durationSec
            perfSamples.clear()
            tempSamples.clear()
            opsCounter.set(0L)
            running.set(true)

            val workers = cores.coerceAtMost(8)
            for (t in 0 until workers) {
                Thread {
                    var x = 1.0001 + t * 0.13
                    while (running.get()) {
                        var acc = 0L
                        for (i in 0 until 2000) {
                            x = sin(x) * cos(x) + sqrt(x * x + 1.0)
                            if (x > 1e6) x = 1.0001
                            acc++
                        }
                        opsCounter.addAndGet(acc)
                    }
                }.start()
            }

            var sec = 0
            var peakOps = 1L
            var sumPct = 0
            var minPct = 100
            opsCounter.set(0L)

            val r = object : Runnable {
                override fun run() {
                    if (!running.get() || !graph.isAttachedToWindow) {
                        stopAll()
                        return
                    }
                    sec++
                    val ops = opsCounter.getAndSet(0L).coerceAtLeast(1L)
                    if (ops > peakOps) peakOps = ops
                    val pct = ((ops * 100.0) / peakOps).toInt().coerceIn(10, 100)
                    if (pct < minPct) minPct = pct
                    sumPct += pct
                    val avgPct = sumPct / sec
                    val tempC = HardwareCollector.getCpuTempCelsius(activity)
                    val displayTemp = if (tempC > 10f) tempC else HardwareCollector.getBatteryTempCelsius(activity)

                    perfSamples.add(pct.toFloat())
                    tempSamples.add(displayTemp)
                    graph.invalidate()
                    updateKpis(peakOps / 1_000_000.0, pct, minPct, avgPct, displayTemp, sec)

                    if (sec >= durationSec) {
                        stopAll()
                        val verdict = when {
                            minPct >= 88 -> "EXCELLENT (Minimal throttling)"
                            minPct >= 75 -> "GOOD (Mild thermal throttle)"
                            else -> "HEAVY THROTTLING DETECTED"
                        }
                        statusTv.text = "Done (${durationSec}s) • Throttled to $minPct% of peak — $verdict"
                        BenchHistoryKt.record(activity, "THERMAL", minPct.toFloat(), "%", displayTemp, "°C", durationSec.toDouble(), verdict)
                        statusTv.setTextColor(if (minPct >= 80) UiKit.green() else UiKit.amber())
                    } else {
                        statusTv.text = "Stressing $workers threads... ${sec}/${durationSec}s  •  Live: $pct%"
                        statusTv.setTextColor(UiKit.amber())
                        handler.postDelayed(this, 1000L)
                    }
                }
            }
            ticker = r
            handler.postDelayed(r, 1000L)
        }

        stressCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "30s Quick", UiKit.green()) { startStress(30) },
            UiKit.neonButton(activity, "60s Std", UiKit.amber()) { startStress(60) },
            UiKit.neonButton(activity, "3m Deep", UiKit.red()) { startStress(180) },
            UiKit.neonButton(activity, "Stop", UiKit.textSecondary(activity)) {
                stopAll()
                statusTv.text = "Stress test stopped."
            }
        ))
        root.addView(stressCard)

        // 2. Thermal Zone Explorer
        val tzCard = UiKit.card(activity, UiKit.amber())
        tzCard.addView(UiKit.cardTitle(activity, "THERMAL ZONE EXPLORER", UiKit.amber()))
        val tzBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        tzCard.addView(tzBox)
        populateThermalZones(activity, tzBox)
        tzCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Refresh Sensors", UiKit.amber()) { populateThermalZones(activity, tzBox) }
        ))
        root.addView(tzCard)

        return root
    }

    private fun populateThermalZones(activity: Activity, box: LinearLayout) {
        box.removeAllViews()
        if (Build.VERSION.SDK_INT >= 29) {
            val pm = activity.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val st = pm?.currentThermalStatus ?: -1
            val stName = when (st) {
                PowerManager.THERMAL_STATUS_NONE -> "NONE (Cool)"
                PowerManager.THERMAL_STATUS_LIGHT -> "LIGHT"
                PowerManager.THERMAL_STATUS_MODERATE -> "MODERATE"
                PowerManager.THERMAL_STATUS_SEVERE -> "SEVERE"
                PowerManager.THERMAL_STATUS_CRITICAL -> "CRITICAL"
                PowerManager.THERMAL_STATUS_EMERGENCY -> "EMERGENCY"
                else -> "Normal"
            }
            val stCol = if (st <= PowerManager.THERMAL_STATUS_LIGHT) UiKit.green() else if (st == PowerManager.THERMAL_STATUS_MODERATE) UiKit.amber() else UiKit.red()
            box.addView(UiKit.kvRow(activity, "Android Thermal Status", stName, stCol))
        }

        val batT = HardwareCollector.getBatteryTempCelsius(activity)
        box.addView(UiKit.kvRow(activity, "Battery Thermistor", UiKit.formatTemp(activity, batT),
            if (batT <= 38f) UiKit.green() else UiKit.amber()))

        var found = 0
        for (i in 0..60) {
            val dir = File("/sys/class/thermal/thermal_zone$i")
            if (!dir.exists()) continue
            try {
                val type = File(dir, "type").readText().trim()
                val raw = File(dir, "temp").readText().trim().toDoubleOrNull() ?: continue
                val c = if (raw > 1000.0) raw / 1000.0 else if (raw > 150.0) raw / 10.0 else raw
                if (c < -20.0 || c > 130.0) continue
                val col = if (c <= 45.0) UiKit.green() else if (c <= 65.0) UiKit.amber() else UiKit.red()
                box.addView(UiKit.kvRow(activity, "$type (tz$i)", UiKit.formatTemp(activity, c.toFloat()), col))
                found++
                if (found >= 18) break
            } catch (_: Throwable) {}
        }
        if (found == 0) {
            box.addView(UiKit.kvRow(activity, "Sysfs Thermal Zones", "Restricted by SELinux (Root required for per-core zones)", UiKit.textSecondary(activity)))
        }
    }

    private class ThrottleGraphView(private val gCtx: Context) : View(gCtx) {
        private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(45, 148, 163, 184)
            strokeWidth = 1f
        }
        private val vGridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(38, 148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 1f
            pathEffect = DashPathEffect(floatArrayOf(UiKit.dp(gCtx, 3).toFloat(), UiKit.dp(gCtx, 4).toFloat()), 0f)
        }
        private val avgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(170, 34, 197, 94)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            pathEffect = DashPathEffect(floatArrayOf(UiKit.dp(gCtx, 4).toFloat(), UiKit.dp(gCtx, 3).toFloat()), 0f)
        }
        private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val tempPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = UiKit.adaptColor(gCtx, UiKit.accentPrimary(gCtx))
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = UiKit.dp(gCtx, 2).toFloat() + 0.5f
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = UiKit.adaptColor(gCtx, UiKit.accentPrimary(gCtx))
            style = Paint.Style.FILL
        }
        private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            val c = UiKit.adaptColor(gCtx, UiKit.accentPrimary(gCtx))
            color = Color.argb(70, Color.red(c), Color.green(c), Color.blue(c))
            style = Paint.Style.FILL
        }
        private val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = UiKit.textSecondary(gCtx)
            textSize = UiKit.dp(gCtx, 9).toFloat() * UiKit.fontScale(gCtx)
            typeface = Typeface.MONOSPACE
        }
        private val legendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = UiKit.textPrimary(gCtx)
            textSize = UiKit.dp(gCtx, 10).toFloat() * UiKit.fontScale(gCtx)
            typeface = Typeface.DEFAULT_BOLD
        }
        private val tPath = Path()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val padT = UiKit.dp(gCtx, 36).toFloat()
            val padB = UiKit.dp(gCtx, 20).toFloat()
            val ch = (h - padT - padB).coerceAtLeast(24f)

            for (i in 0..4) {
                val y = padT + ch * (i / 4f)
                canvas.drawLine(0f, y, w, y, gridPaint)
            }
            for (i in 1..3) {
                val x = w * i / 4f
                canvas.drawLine(x, padT, x, padT + ch, vGridPaint)
            }

            // Legend header
            legendPaint.textAlign = Paint.Align.LEFT
            legendPaint.color = UiKit.green()
            canvas.drawText("■ Throughput (%)", UiKit.dp(gCtx, 2).toFloat(), UiKit.dp(gCtx, 13).toFloat(), legendPaint)
            legendPaint.color = UiKit.adaptColor(gCtx, UiKit.accentPrimary(gCtx))
            canvas.drawText("● SoC Temp (°C)", w * 0.50f, UiKit.dp(gCtx, 13).toFloat(), legendPaint)

            val n = perfSamples.size
            if (n == 0) {
                txtPaint.textAlign = Paint.Align.LEFT
                canvas.drawText("Tap 30s / 60s / 3m to start live throttle & thermal plot", UiKit.dp(gCtx, 4).toFloat(), padT + ch / 2f, txtPaint)
                return
            }

            var minP = 100f
            var sumP = 0f
            var maxT = 0f
            for (i in 0 until n) {
                val p = perfSamples[i]
                if (p < minP) minP = p
                sumP += p
                if (tempSamples[i] > maxT) maxT = tempSamples[i]
            }
            val avgP = sumP / n

            // Stats strip
            txtPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(
                String.format(Locale.US, "Min %.0f%%  •  Avg %.0f%%  •  Peak Temp %.1f°C", minP, avgP, maxT),
                UiKit.dp(gCtx, 2).toFloat(),
                UiKit.dp(gCtx, 27).toFloat(),
                txtPaint
            )

            val slotW = w / n.coerceAtLeast(15)
            tPath.reset()
            var lastX = 0f
            var lastY = 0f
            for (i in 0 until n) {
                val pct = perfSamples[i]
                barPaint.color = when {
                    pct >= 85f -> Color.argb(200, 34, 197, 94)
                    pct >= 70f -> Color.argb(200, 245, 158, 11)
                    else -> Color.argb(200, 239, 68, 68)
                }
                val x = i * slotW
                val top = padT + ch * (1f - (pct / 100f).coerceIn(0f, 1f))
                canvas.drawRect(x + 1.5f, top, (x + slotW - 1.5f).coerceAtLeast(x + 2.5f), padT + ch, barPaint)

                val tNorm = ((tempSamples[i] - 20f) / 65f).coerceIn(0f, 1f)
                val ty = padT + ch * (1f - tNorm)
                val cx = x + slotW * 0.5f
                if (i == 0) tPath.moveTo(cx, ty) else tPath.lineTo(cx, ty)
                lastX = cx
                lastY = ty
            }

            // Dashed Avg % reference line
            val avgY = padT + ch * (1f - (avgP / 100f).coerceIn(0f, 1f))
            canvas.drawLine(0f, avgY, w, avgY, avgPaint)

            if (n >= 2) canvas.drawPath(tPath, tempPaint)
            canvas.drawCircle(lastX, lastY, UiKit.dp(gCtx, 5).toFloat(), haloPaint)
            canvas.drawCircle(lastX, lastY, UiKit.dp(gCtx, 3).toFloat(), dotPaint)

            // Left Y-axis (Throughput %)
            txtPaint.textAlign = Paint.Align.LEFT
            canvas.drawText("100%", UiKit.dp(gCtx, 2).toFloat(), padT + UiKit.dp(gCtx, 10).toFloat(), txtPaint)
            canvas.drawText("50%", UiKit.dp(gCtx, 2).toFloat(), padT + ch * 0.5f - UiKit.dp(gCtx, 2).toFloat(), txtPaint)

            // Right Y-axis (Temp °C)
            txtPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("85°C", w - UiKit.dp(gCtx, 2).toFloat(), padT + UiKit.dp(gCtx, 10).toFloat(), txtPaint)
            canvas.drawText("52°C", w - UiKit.dp(gCtx, 2).toFloat(), padT + ch * 0.5f - UiKit.dp(gCtx, 2).toFloat(), txtPaint)
            canvas.drawText("20°C", w - UiKit.dp(gCtx, 2).toFloat(), padT + ch - UiKit.dp(gCtx, 2).toFloat(), txtPaint)

            // X-axis elapsed time labels
            val axisY = h - UiKit.dp(gCtx, 4).toFloat()
            txtPaint.textAlign = Paint.Align.LEFT
            canvas.drawText("0s", UiKit.dp(gCtx, 2).toFloat(), axisY, txtPaint)
            txtPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("${(n / 2)}s", w * 0.5f, axisY, txtPaint)
            txtPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("${n}s / ${targetDurationSec}s", w - UiKit.dp(gCtx, 2).toFloat(), axisY, txtPaint)
        }
    }
}
