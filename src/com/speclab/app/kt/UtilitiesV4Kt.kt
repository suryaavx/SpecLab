package com.speclab.app.kt

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.UiKit
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.sqrt

object UtilitiesV4Kt {
    private val handler = Handler(Looper.getMainLooper())
    private var torchPatternActive = false

    @JvmStatic
    fun buildUtilitiesView(activity: Activity): LinearLayout {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)

        // 1. Sensor Toolbox: Compass, Bubble Level & Lux Meter
        val boxCard = UiKit.card(activity, accent)
        boxCard.addView(UiKit.cardTitle(activity, "SENSOR TOOLBOX (COMPASS / LEVEL / LUX)", accent))
        val sensOut = TextView(activity).apply {
            text = "Tap Start to stream Compass Heading, Bubble Level Tilt, and Ambient Lux."
            setTextColor(UiKit.textPrimary(activity))
            textSize = 12.5f
        }
        boxCard.addView(sensOut)
        boxCard.addView(UiKit.neonButton(activity, "Start Live Compass + Level + Lux", accent) {
            startToolboxSensors(activity, sensOut)
        })
        root.addView(boxCard)

        // 2. Calibrated On-Screen Ruler (Physical DPI)
        val rulerCard = UiKit.card(activity, UiKit.accentSecondary(activity))
        rulerCard.addView(UiKit.cardTitle(activity, "CALIBRATED ON-SCREEN RULER (CM / IN)", UiKit.accentSecondary(activity)))
        val ruler = RulerView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 76))
        }
        rulerCard.addView(ruler)
        root.addView(rulerCard)

        // 3. Flashlight Patterns (SOS / Strobe / Stop)
        val flashCard = UiKit.card(activity, UiKit.amber())
        flashCard.addView(UiKit.cardTitle(activity, "FLASHLIGHT PATTERNS", UiKit.amber()))
        flashCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "SOS Morse", UiKit.amber()) { startTorchPattern(activity, true) },
            UiKit.neonButton(activity, "Strobe", UiKit.accentSecondary(activity)) { startTorchPattern(activity, false) },
            UiKit.neonButton(activity, "Stop", UiKit.red()) { stopTorch(activity) }
        ))
        root.addView(flashCard)

        // 4. Network Tools (DNS Lookup, Ping, Local LAN Port Scan)
        val netCard = UiKit.card(activity, UiKit.green())
        netCard.addView(UiKit.cardTitle(activity, "NETWORK TOOLS (DNS / PING / LAN SCAN)", UiKit.green()))
        val hostInput = EditText(activity).apply {
            setText("1.1.1.1")
            hint = "Host or Local IP (e.g. 192.168.1.1)"
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 13f
            setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 10), UiKit.dp(activity, 12), UiKit.dp(activity, 10))
            background = UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 10, 1, activity)
        }
        netCard.addView(hostInput)
        val netOut = TextView(activity).apply {
            text = "Run DNS lookup, TCP ping, or check common ports (22, 80, 443, 8080) on your own LAN device."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            setPadding(0, UiKit.dp(activity, 8), 0, 0)
        }
        netCard.addView(netOut)
        netCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "DNS Lookup", accent) { runDns(hostInput.text.toString().trim(), netOut) },
            UiKit.neonButton(activity, "TCP Ping", UiKit.green()) { runPing(hostInput.text.toString().trim(), netOut) },
            UiKit.neonButton(activity, "Port Scan", UiKit.amber()) { runPortScan(hostInput.text.toString().trim(), netOut) }
        ))
        root.addView(netCard)

        // 5. Quick Unit Converter & Field Notes
        val convCard = UiKit.card(activity, accent)
        convCard.addView(UiKit.cardTitle(activity, "QUICK TECH UNIT CONVERTER", accent))
        val valIn = EditText(activity).apply {
            setText("100")
            hint = "Enter numeric value"
            setTextColor(UiKit.textPrimary(activity))
            textSize = 13f
            setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 10), UiKit.dp(activity, 12), UiKit.dp(activity, 10))
            background = UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 10, 1, activity)
        }
        convCard.addView(valIn)
        val convOut = TextView(activity).apply {
            text = "Enter a number and tap Convert for Temp, Data, Speed & Power."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            setPadding(0, UiKit.dp(activity, 8), 0, 0)
        }
        convCard.addView(convOut)
        convCard.addView(UiKit.neonButton(activity, "Convert Value", accent) {
            val v = valIn.text.toString().toDoubleOrNull() ?: 0.0
            convOut.text = String.format(Locale.US,
                "• %.1f °C = %.1f °F\n• %.1f Mbps = %.2f MB/s\n• %.1f MB = %.3f GB\n• %.1f W @ 5V = %.0f mA",
                v, v * 9.0 / 5.0 + 32.0, v, v / 8.0, v, v / 1024.0, v, (v / 5.0) * 1000.0)
            convOut.setTextColor(UiKit.textPrimary(activity))
        })
        root.addView(convCard)

        val noteCard = UiKit.card(activity, UiKit.accentSecondary(activity))
        noteCard.addView(UiKit.cardTitle(activity, "HARDWARE FIELD NOTES", UiKit.accentSecondary(activity)))
        val noteInput = EditText(activity).apply {
            setText(UiKit.prefs(activity).getString("field_notes", ""))
            hint = "Record device test notes, seller checks, serial observations..."
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            minLines = 3
            textSize = 12.5f
            setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 10), UiKit.dp(activity, 12), UiKit.dp(activity, 10))
            background = UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 10, 1, activity)
        }
        noteCard.addView(noteInput)
        noteCard.addView(UiKit.neonButton(activity, "Save Field Notes Locally", UiKit.accentSecondary(activity)) {
            UiKit.prefs(activity).edit().putString("field_notes", noteInput.text.toString()).apply()
            Toast.makeText(activity, "Notes saved", Toast.LENGTH_SHORT).show()
        })
        root.addView(noteCard)

        return root
    }

    private fun startToolboxSensors(activity: Activity, out: TextView) {
        val sm = activity.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val acc = FloatArray(3); val mag = FloatArray(3); var lux = 0f
        val listener = object : SensorEventListener {
            var last = 0L
            override fun onSensorChanged(e: SensorEvent) {
                when (e.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> System.arraycopy(e.values, 0, acc, 0, 3)
                    Sensor.TYPE_MAGNETIC_FIELD -> System.arraycopy(e.values, 0, mag, 0, 3)
                    Sensor.TYPE_LIGHT -> lux = e.values[0]
                }
                val now = System.currentTimeMillis()
                if (now - last > 250) {
                    last = now
                    val pitch = Math.toDegrees(atan2(acc[1].toDouble(), sqrt((acc[0]*acc[0] + acc[2]*acc[2]).toDouble())))
                    val roll = Math.toDegrees(atan2(acc[0].toDouble(), sqrt((acc[1]*acc[1] + acc[2]*acc[2]).toDouble())))
                    var az = Math.toDegrees(atan2(mag[1].toDouble(), mag[0].toDouble()))
                    if (az < 0) az += 360.0
                    val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
                    val card = dirs[((az + 22.5) / 45.0).toInt() % 8]
                    out.text = String.format(Locale.US,
                        "Compass: %.0f° (%s)\nBubble Level: Pitch %.1f°  |  Roll %.1f°\nAmbient Light: %.0f lux",
                        az, card, pitch, roll, lux)
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        listOf(Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_MAGNETIC_FIELD, Sensor.TYPE_LIGHT).forEach { t ->
            sm.getDefaultSensor(t)?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        }
        handler.postDelayed({ sm.unregisterListener(listener) }, 15000)
    }

    private fun startTorchPattern(activity: Activity, sos: Boolean) {
        torchPatternActive = true
        Thread {
            try {
                val cm = activity.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return@Thread
                val id = cm.cameraIdList.firstOrNull() ?: return@Thread
                val pattern = if (sos) longArrayOf(180, 180, 180, 180, 180, 360, 500, 180, 500, 180, 500, 600) else longArrayOf(120, 120)
                var on = true
                var idx = 0
                while (torchPatternActive) {
                    if (android.os.Build.VERSION.SDK_INT >= 23) cm.setTorchMode(id, on)
                    Thread.sleep(pattern[idx % pattern.size])
                    on = !on
                    idx++
                }
                if (android.os.Build.VERSION.SDK_INT >= 23) cm.setTorchMode(id, false)
            } catch (_: Exception) {}
        }.start()
    }

    private fun stopTorch(activity: Activity) {
        torchPatternActive = false
        try {
            val cm = activity.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            if (android.os.Build.VERSION.SDK_INT >= 23) cm?.cameraIdList?.firstOrNull()?.let { cm.setTorchMode(it, false) }
        } catch (_: Exception) {}
    }

    private fun runDns(host: String, out: TextView) {
        out.text = "Resolving DNS for $host..."
        Thread {
            val res = try {
                InetAddress.getAllByName(host).joinToString("\n") { "• ${it.hostAddress} (${it.canonicalHostName})" }
            } catch (e: Exception) { "DNS error: ${e.message}" }
            handler.post { out.text = res; out.setTextColor(UiKit.textPrimary(out.context)) }
        }.start()
    }

    private fun runPing(host: String, out: TextView) {
        out.text = "Pinging $host:443 (3 samples)..."
        Thread {
            val times = mutableListOf<Long>()
            repeat(3) {
                try {
                    val t0 = System.nanoTime()
                    Socket().use { it.connect(InetSocketAddress(host, 443), 2000) }
                    times.add((System.nanoTime() - t0) / 1_000_000L)
                } catch (_: Exception) {}
            }
            val msg = if (times.isEmpty()) "No TCP response on port 443." else "Ping $host: ${times.joinToString("ms, ")}ms (Avg ${times.average().toInt()}ms)"
            handler.post { out.text = msg; out.setTextColor(UiKit.green()) }
        }.start()
    }

    private fun runPortScan(host: String, out: TextView) {
        out.text = "Scanning common ports on $host..."
        Thread {
            val ports = intArrayOf(22, 53, 80, 443, 5555, 8080)
            val open = mutableListOf<Int>()
            for (p in ports) {
                try {
                    Socket().use { it.connect(InetSocketAddress(host, p), 450) }
                    open.add(p)
                } catch (_: Exception) {}
            }
            val msg = if (open.isEmpty()) "Scanned ${ports.joinToString()}: None open" else "Open ports on $host: ${open.joinToString(", ")}"
            handler.post { out.text = msg; out.setTextColor(UiKit.amber()) }
        }.start()
    }

    private class RulerView(ctx: Context) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = UiKit.accentPrimary(ctx)
            strokeWidth = 2f
            textSize = UiKit.dp(ctx, 10).toFloat()
        }
        override fun onDraw(c: Canvas) {
            val pxPerMm = resources.displayMetrics.xdpi / 25.4f
            val maxMm = (width / pxPerMm).toInt()
            for (mm in 0..maxMm) {
                val x = mm * pxPerMm
                val h = when {
                    mm % 10 == 0 -> height * 0.65f
                    mm % 5 == 0 -> height * 0.45f
                    else -> height * 0.25f
                }
                c.drawLine(x, 0f, x, h, p)
                if (mm % 10 == 0 && mm > 0) {
                    c.drawText("${mm / 10}cm", x - 14f, height - 8f, p)
                }
            }
        }
    }
}
