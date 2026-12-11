package com.speclab.app.kt

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.speclab.app.UiKit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

object MotionLabKt {
    private var sensorMgr: SensorManager? = null
    private var seisListener: SensorEventListener? = null
    private var baroListener: SensorEventListener? = null
    private var stepListener: SensorEventListener? = null

    @JvmStatic
    fun stopAll() {
        try {
            if (seisListener != null) sensorMgr?.unregisterListener(seisListener)
            if (baroListener != null) sensorMgr?.unregisterListener(baroListener)
            if (stepListener != null) sensorMgr?.unregisterListener(stepListener)
        } catch (_: Throwable) {}
        seisListener = null
        baroListener = null
        stepListener = null
    }

    @JvmStatic
    fun buildMotionLabView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        sensorMgr = activity.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

        // 1. SEISMOMETER / VIBRATION METER + G-FORCE
        val seisCard = UiKit.card(activity, accent)
        seisCard.addView(UiKit.cardTitle(activity, "SEISMOMETER & G-FORCE METER", accent))
        val seisGraph = SeismographView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 130)).apply {
                bottomMargin = UiKit.dp(activity, 8)
            }
        }
        val seisReadout = TextView(activity).apply {
            text = "0.00 m/s²  •  0.00 G"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accent)
            gravity = Gravity.CENTER
        }
        val seisStats = TextView(activity).apply {
            text = "Peak: 0.00 G  |  Status: Tap Start to measure vibrations"
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            gravity = Gravity.CENTER
            setPadding(0, UiKit.dp(activity, 4), 0, UiKit.dp(activity, 8))
        }
        seisCard.addView(seisGraph)
        seisCard.addView(seisReadout)
        seisCard.addView(seisStats)

        var seisRunning = false
        var peakG = 0f
        var grav = FloatArray(3)

        lateinit var seisBtn: TextView
        seisBtn = UiKit.neonButton(activity, "Start Seismometer", accent) {
            if (seisRunning) {
                seisRunning = false
                if (seisListener != null) sensorMgr?.unregisterListener(seisListener)
                seisListener = null
                seisBtn.text = "Start Seismometer"
            } else {
                val lin = sensorMgr?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
                val acc = sensorMgr?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                val chosen = lin ?: acc
                if (chosen == null) {
                    seisStats.text = "No accelerometer hardware detected."
                    return@neonButton
                }
                val isLinear = (lin != null)
                seisRunning = true
                seisBtn.text = "Stop Seismometer"
                seisGraph.clear()
                seisListener = object : SensorEventListener {
                    override fun onSensorChanged(e: SensorEvent) {
                        val lx: Float; val ly: Float; val lz: Float
                        if (isLinear) {
                            lx = e.values[0]; ly = e.values[1]; lz = e.values[2]
                        } else {
                            val alpha = 0.85f
                            grav[0] = alpha * grav[0] + (1 - alpha) * e.values[0]
                            grav[1] = alpha * grav[1] + (1 - alpha) * e.values[1]
                            grav[2] = alpha * grav[2] + (1 - alpha) * e.values[2]
                            lx = e.values[0] - grav[0]
                            ly = e.values[1] - grav[1]
                            lz = e.values[2] - grav[2]
                        }
                        val mag = sqrt(lx * lx + ly * ly + lz * lz)
                        val g = mag / 9.80665f
                        if (g > peakG) peakG = g
                        val desc = when {
                            mag < 0.25f -> "Still / Flat Surface"
                            mag < 1.2f -> "Micro Vibration"
                            mag < 3.5f -> "Moderate Shake"
                            else -> "Strong Impact / Motion"
                        }
                        val col = when {
                            mag < 0.5f -> UiKit.green()
                            mag < 2.0f -> accent
                            mag < 4.5f -> UiKit.amber()
                            else -> UiKit.red()
                        }
                        seisGraph.addSample(mag, col)
                        seisReadout.text = String.format(Locale.US, "%.2f m/s²  •  %.2f G", mag, g)
                        seisReadout.setTextColor(col)
                        seisStats.text = String.format(Locale.US, "Peak: %.2f G  |  %s", peakG, desc)
                    }
                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                }
                sensorMgr?.registerListener(seisListener, chosen, SensorManager.SENSOR_DELAY_UI)
            }
        }
        val resetPeakBtn = UiKit.neonButton(activity, "Reset Peak", UiKit.amber()) {
            peakG = 0f
            seisGraph.clear()
            seisStats.text = "Peak reset to 0.00 G"
        }
        seisCard.addView(UiKit.buttonRow(activity, seisBtn, resetPeakBtn))
        root.addView(seisCard)

        // 2. BAROMETER & ALTIMETER
        val baroCard = UiKit.card(activity, sec)
        baroCard.addView(UiKit.cardTitle(activity, "BAROMETER & PRESSURE ALTIMETER", sec))
        val baroSensor = sensorMgr?.getDefaultSensor(Sensor.TYPE_PRESSURE)
        val baroOut = TextView(activity).apply {
            text = if (baroSensor != null) "Barometer detected (${baroSensor.name}) — Tap Start to read hPa & altitude."
            else "No hardware pressure/barometer sensor on this phone model."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        baroCard.addView(baroOut)
        if (baroSensor != null) {
            var firstHpa = -1f
            baroCard.addView(UiKit.neonButton(activity, "Read Live Barometer", sec) {
                if (baroListener != null) sensorMgr?.unregisterListener(baroListener)
                baroListener = object : SensorEventListener {
                    override fun onSensorChanged(e: SensorEvent) {
                        val hpa = e.values[0]
                        if (firstHpa < 0f) firstHpa = hpa
                        val altM = SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, hpa)
                        val delta = hpa - firstHpa
                        val trend = when {
                            delta > 0.15f -> "Rising"
                            delta < -0.15f -> "Falling"
                            else -> "Steady"
                        }
                        baroOut.text = String.format(
                            Locale.US,
                            "Pressure: %.2f hPa (mbar)\nEst. Barometric Altitude: %.1f m\nTrend: %s (%+.2f hPa)",
                            hpa, altM, trend, delta
                        )
                        baroOut.setTextColor(UiKit.textPrimary(activity))
                    }
                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                }
                sensorMgr?.registerListener(baroListener, baroSensor, SensorManager.SENSOR_DELAY_UI)
            })
        }
        root.addView(baroCard)

        // 3. HARDWARE STEP COUNTER
        val stepCard = UiKit.card(activity, UiKit.green())
        stepCard.addView(UiKit.cardTitle(activity, "HARDWARE PEDOMETER / STEP COUNTER", UiKit.green()))
        val stepSensor = sensorMgr?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        val stepOut = TextView(activity).apply {
            text = if (stepSensor != null) "Hardware Step Counter detected (${stepSensor.name}) — Tap Start to read steps since boot."
            else "No dedicated hardware step counter sensor found."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        stepCard.addView(stepOut)
        if (stepSensor != null) {
            stepCard.addView(UiKit.neonButton(activity, "Read Live Step Counter", UiKit.green()) {
                if (stepListener != null) sensorMgr?.unregisterListener(stepListener)
                stepOut.text = "Listening for steps — take a step to trigger sensor update..."
                stepListener = object : SensorEventListener {
                    override fun onSensorChanged(e: SensorEvent) {
                        val steps = e.values[0].toLong()
                        val estKm = steps * 0.00076
                        stepOut.text = String.format(Locale.US, "Steps Since Boot: %,d steps\nEstimated Distance: %.2f km", steps, estKm)
                        stepOut.setTextColor(UiKit.green())
                    }
                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                }
                sensorMgr?.registerListener(stepListener, stepSensor, SensorManager.SENSOR_DELAY_UI)
            })
        }
        root.addView(stepCard)

        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {}
            override fun onViewDetachedFromWindow(v: View) { stopAll() }
        })
        return root
    }

    private class SeismographView(ctx: Context) : View(ctx) {
        private val pts = ArrayList<Pair<Float, Int>>()
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 4f; strokeCap = Paint.Cap.ROUND }
        private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = UiKit.dividerColor(ctx); strokeWidth = 1.5f }
        fun clear() { pts.clear(); invalidate() }
        fun addSample(mag: Float, col: Int) {
            pts.add(Pair(mag, col))
            if (pts.size > 60) pts.removeAt(0)
            invalidate()
        }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val mid = h / 2f
            canvas.drawLine(0f, mid, w, mid, gridPaint)
            if (pts.size < 2) return
            val dx = w / 59f
            for (i in 1 until pts.size) {
                val (m1, _) = pts[i - 1]
                val (m2, col) = pts[i]
                val sign1 = if (i % 2 == 0) 1f else -1f
                val sign2 = if (i % 2 == 0) -1f else 1f
                val y1 = mid + sign1 * (min(m1 / 8f, 1f) * (mid - 10f))
                val y2 = mid + sign2 * (min(m2 / 8f, 1f) * (mid - 10f))
                linePaint.color = col
                canvas.drawLine((i - 1) * dx, y1, i * dx, y2, linePaint)
            }
        }
        private fun min(a: Float, b: Float) = if (a < b) a else b
    }
}
