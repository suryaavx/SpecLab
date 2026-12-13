package com.speclab.app.kt

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.HardwareCollector
import com.speclab.app.UiKit
import java.io.File
import java.util.Locale
import kotlin.math.abs

object ChargeLoggerKt {

    private var logging = false
    private val handler = Handler(Looper.getMainLooper())
    private var ticker: Runnable? = null

    private var startTimeMs = 0L
    private var startLevel = 0
    private var currentLevel = 0
    private var integratedMah = 0.0
    private var peakWatts = 0.0
    private var peakTempC = 0f
    private val wattSamples = ArrayList<Float>()
    private val tempSamples = ArrayList<Float>()
    private var lastSampleMs = 0L

    @JvmStatic
    fun stopLogging() {
        logging = false
        ticker?.let { handler.removeCallbacks(it) }
        ticker = null
    }

    @JvmStatic
    fun buildChargeLoggerView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val green = UiKit.green()
        val amber = UiKit.amber()

        val container = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        root.addView(container)

        val designMah = readDesignCapacityMah(activity)

        fun render() {
            container.removeAllViews()
            val elapsedSec = if (startTimeMs > 0L) ((System.currentTimeMillis() - startTimeMs) / 1000L).coerceAtLeast(1L) else 0L
            val deltaPct = (currentLevel - startLevel).coerceAtLeast(0)
            val estFullMah = if (deltaPct >= 2 && integratedMah > 10.0) {
                (integratedMah / (deltaPct / 100.0)).coerceIn(1000.0, 12000.0)
            } else 0.0
            val estHealthPct = if (estFullMah > 0.0 && designMah > 0.0) {
                ((estFullMah / designMah) * 100.0).coerceIn(40.0, 105.0)
            } else 0.0

            val hero = UiKit.card(activity, green)
            hero.addView(UiKit.cardTitle(activity, "CHARGING SESSION LOGGER & BATTERY HEALTH", green))
            val sub = TextView(activity).apply {
                text = if (logging) {
                    "Logging live every 3s • Plug in charger and let battery rise ≥2% to estimate real mAh capacity & health."
                } else {
                    "Record a real charging session to plot live Wattage (W) vs Temp (°C) and calculate true battery health % via coulomb integration."
                }
                setTextColor(if (logging) amber else UiKit.textSecondary(activity))
                textSize = 12f
                setPadding(0, 0, 0, UiKit.dp(activity, 8))
            }
            hero.addView(sub)

            hero.addView(UiKit.buttonRow(activity,
                UiKit.kpiTile(activity, "Peak Power", if (peakWatts > 0.0) String.format(Locale.US, "%.1f W", peakWatts) else "—", green),
                UiKit.kpiTile(activity, "Charge Added", String.format(Locale.US, "+%.0f mAh (+%d%%)", integratedMah, deltaPct), accent)
            ))
            hero.addView(UiKit.buttonRow(activity,
                UiKit.kpiTile(activity, "Est. Health", if (estHealthPct > 0.0) String.format(Locale.US, "%.0f%%", estHealthPct) else "Need ≥2% rise", if (estHealthPct >= 85.0) green else amber),
                UiKit.kpiTile(activity, "Est. / Design", if (estFullMah > 0.0) String.format(Locale.US, "%.0f / %.0f mAh", estFullMah, designMah) else String.format(Locale.US, "Design: %.0f mAh", designMah), UiKit.accentSecondary(activity))
            ))

            if (wattSamples.size >= 2) {
                val maxW = (wattSamples.maxOrNull() ?: 20f).coerceAtLeast(10f) * 1.15f
                val g = UiKit.TelemetryGraphView(activity).apply {
                    setLabels("Battery Temp (°C)", "Charging Power (W)")
                    setUnits("°C", " W")
                    setClampBounds(15f, 60f, 0f, maxW)
                    setXLabels("0s", "${elapsedSec / 2}s", "${elapsedSec}s")
                    setHistory(ArrayList(tempSamples), ArrayList(wattSamples))
                    val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 172))
                    lp.topMargin = UiKit.dp(activity, 6)
                    lp.bottomMargin = UiKit.dp(activity, 8)
                    layoutParams = lp
                }
                hero.addView(g)
            }

            hero.addView(UiKit.buttonRow(activity,
                UiKit.neonButton(activity, if (logging) "Stop Session" else "Start Charge Session", if (logging) UiKit.red() else green) {
                    if (logging) {
                        stopLogging()
                        Toast.makeText(activity, "Charging session stopped.", Toast.LENGTH_SHORT).show()
                        render()
                    } else {
                        startSession(activity) {
                            activity.runOnUiThread {
                                if (root.isAttachedToWindow) render()
                            }
                        }
                        render()
                    }
                },
                UiKit.neonButton(activity, "Reset", UiKit.textSecondary(activity)) {
                    stopLogging()
                    wattSamples.clear()
                    tempSamples.clear()
                    integratedMah = 0.0
                    peakWatts = 0.0
                    peakTempC = 0f
                    startTimeMs = 0L
                    render()
                }
            ))
            container.addView(hero)

            // Live Telemetry Details
            val det = UiKit.card(activity, accent)
            det.addView(UiKit.cardTitle(activity, "SESSION TELEMETRY", accent))
            det.addView(UiKit.kvRow(activity, "Design Capacity", String.format(Locale.US, "%.0f mAh", designMah)))
            det.addView(UiKit.kvRow(activity, "Session Duration", "${elapsedSec / 60}m ${elapsedSec % 60}s"))
            det.addView(UiKit.kvRow(activity, "Start → Current Level", "$startLevel% → $currentLevel%"))
            det.addView(UiKit.kvRow(activity, "Peak Battery Temp", if (peakTempC > 0f) UiKit.formatTemp(activity, peakTempC) else "—", if (peakTempC <= 41f) green else amber))
            det.addView(UiKit.kvRow(activity, "Samples Logged", "${wattSamples.size} points"))
            container.addView(det)
        }

        render()
        return root
    }

    private fun startSession(ctx: Context, onTick: () -> Unit) {
        stopLogging()
        logging = true
        wattSamples.clear()
        tempSamples.clear()
        integratedMah = 0.0
        peakWatts = 0.0
        peakTempC = 0f
        startTimeMs = System.currentTimeMillis()
        lastSampleMs = startTimeMs
        startLevel = HardwareCollector.getBatteryLevel(ctx)
        currentLevel = startLevel

        val r = object : Runnable {
            override fun run() {
                if (!logging) return
                val now = System.currentTimeMillis()
                val dtHours = ((now - lastSampleMs).coerceAtLeast(500L)) / 3_600_000.0
                lastSampleMs = now

                val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                val rawUa = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
                val ma = abs(if (abs(rawUa) > 25000) rawUa / 1000.0 else rawUa.toDouble())
                val intent = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val mv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 4000) ?: 4000
                val volts = if (mv > 100) mv / 1000.0 else mv.toDouble()
                val watts = (volts * ma) / 1000.0
                val tempC = HardwareCollector.getBatteryTempCelsius(ctx)
                currentLevel = HardwareCollector.getBatteryLevel(ctx)

                integratedMah += ma * dtHours
                if (watts > peakWatts) peakWatts = watts
                if (tempC > peakTempC) peakTempC = tempC

                wattSamples.add(watts.toFloat())
                tempSamples.add(tempC)
                if (wattSamples.size > 120) {
                    wattSamples.removeAt(0)
                    tempSamples.removeAt(0)
                }

                onTick()
                handler.postDelayed(this, 3000L)
            }
        }
        ticker = r
        handler.post(r)
    }

    private fun readDesignCapacityMah(ctx: Context): Double {
        try {
            val f = File("/sys/class/power_supply/battery/charge_full_design")
            if (f.exists() && f.canRead()) {
                val raw = f.readText().trim().toDoubleOrNull() ?: 0.0
                if (raw > 100_000) return raw / 1000.0
                if (raw > 1000) return raw
            }
        } catch (_: Throwable) {}
        try {
            val clazz = Class.forName("com.android.internal.os.PowerProfile")
            val ctor = clazz.getConstructor(Context::class.java)
            val inst = ctor.newInstance(ctx)
            val m = clazz.getMethod("getBatteryCapacity")
            val cap = (m.invoke(inst) as? Double) ?: 0.0
            if (cap > 1000.0) return cap
        } catch (_: Throwable) {}
        return 5000.0
    }
}
