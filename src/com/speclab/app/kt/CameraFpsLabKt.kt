package com.speclab.app.kt

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.view.Choreographer
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.CameraLoupeActivity
import com.speclab.app.UiKit
import java.util.Locale
import kotlin.math.max

object CameraFpsLabKt {
    private var fpsRunning = false
    private var frameCb: Choreographer.FrameCallback? = null

    @JvmStatic
    fun stopAll() {
        fpsRunning = false
        try {
            if (frameCb != null) Choreographer.getInstance().removeFrameCallback(frameCb)
        } catch (_: Throwable) {}
        frameCb = null
    }

    @JvmStatic
    fun buildCameraFpsView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)

        // 1. LIVE REFRESH RATE (Hz) & FRAME-TIME JANK MONITOR
        val fpsCard = UiKit.card(activity, accent)
        fpsCard.addView(UiKit.cardTitle(activity, "REFRESH RATE & FRAME-TIME MONITOR", accent))

        @Suppress("DEPRECATION")
        val panelHz = try {
            if (Build.VERSION.SDK_INT >= 30) activity.display?.mode?.refreshRate ?: 60f
            else activity.windowManager.defaultDisplay.refreshRate
        } catch (_: Throwable) { 60f }

        val fpsReadout = TextView(activity).apply {
            text = String.format(Locale.US, "%.0f Hz Panel", panelHz)
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accent)
            gravity = Gravity.CENTER
        }
        val fpsStats = TextView(activity).apply {
            text = "Tap Start to measure real-time Choreographer FPS & frame-time jank (ms)."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            gravity = Gravity.CENTER
            setPadding(0, UiKit.dp(activity, 4), 0, UiKit.dp(activity, 8))
        }
        val frameChart = FrameTimeBarView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 110)).apply {
                bottomMargin = UiKit.dp(activity, 8)
            }
        }
        fpsCard.addView(fpsReadout)
        fpsCard.addView(fpsStats)
        fpsCard.addView(frameChart)

        lateinit var fpsBtn: TextView
        fpsBtn = UiKit.neonButton(activity, "Start Live FPS Monitor", accent) {
            if (fpsRunning) {
                stopAll()
                fpsBtn.text = "Start Live FPS Monitor"
            } else {
                fpsRunning = true
                fpsBtn.text = "Stop FPS Monitor"
                frameChart.clear()
                var lastNs = 0L
                var jankCount = 0
                var frames = 0
                var windowStartNs = System.nanoTime()
                val targetMs = 1000f / max(panelHz, 60f)

                val cb = object : Choreographer.FrameCallback {
                    override fun doFrame(frameTimeNanos: Long) {
                        if (!fpsRunning) return
                        if (lastNs > 0L) {
                            val dtMs = (frameTimeNanos - lastNs) / 1_000_000f
                            val isJank = dtMs > targetMs * 1.45f
                            if (isJank) jankCount++
                            frameChart.addMs(dtMs, targetMs)
                        }
                        lastNs = frameTimeNanos
                        frames++
                        val elapsed = frameTimeNanos - windowStartNs
                        if (elapsed >= 500_000_000L) {
                            val fps = frames * 1_000_000_000f / elapsed
                            val avgMs = 1000f / max(fps, 1f)
                            fpsReadout.text = String.format(Locale.US, "%.1f FPS  (%.1f ms)", fps, avgMs)
                            fpsReadout.setTextColor(if (fps >= panelHz * 0.9f) UiKit.green() else UiKit.amber())
                            fpsStats.text = String.format(Locale.US, "Panel: %.0f Hz  |  Target: %.1f ms  |  Jank Frames: %d", panelHz, targetMs, jankCount)
                            frames = 0
                            windowStartNs = frameTimeNanos
                        }
                        Choreographer.getInstance().postFrameCallback(this)
                    }
                }
                frameCb = cb
                Choreographer.getInstance().postFrameCallback(cb)
            }
        }
        fpsCard.addView(fpsBtn)
        root.addView(fpsCard)

        // 2. CAMERA DEEP LENS & SENSOR ANALYZER
        val camCard = UiKit.card(activity, sec)
        camCard.addView(UiKit.cardTitle(activity, "CAMERA LENS & SENSOR DEEP ANALYZER", sec))
        val camBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        camCard.addView(camBox)
        populateCameraLenses(activity, camBox)
        camCard.addView(UiKit.neonButton(activity, "Open Camera Macro Loupe", sec) {
            activity.startActivity(Intent(activity, CameraLoupeActivity::class.java))
        })
        root.addView(camCard)

        // 3. INTERACTIVE COLOR PICKER & HEX / RGB / HSV STUDIO
        val colCard = UiKit.card(activity, UiKit.green())
        colCard.addView(UiKit.cardTitle(activity, "COLOR STUDIO (HEX / RGB / HSV)", UiKit.green()))
        val swatch = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 64)).apply {
                bottomMargin = UiKit.dp(activity, 8)
            }
        }
        val colOut = TextView(activity).apply {
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(UiKit.textPrimary(activity))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, UiKit.dp(activity, 6))
        }
        var rVal = 0; var gVal = 240; var bVal = 255
        fun refreshColor() {
            val c = Color.rgb(rVal, gVal, bVal)
            swatch.background = UiKit.roundedRect(c, UiKit.borderColor(activity), 12, 1, activity)
            val hsv = FloatArray(3)
            Color.colorToHSV(c, hsv)
            colOut.text = String.format(
                Locale.US,
                "#%02X%02X%02X   |   rgb(%d, %d, %d)\nhsv(%.0f°, %.0f%%, %.0f%%)",
                rVal, gVal, bVal, rVal, gVal, bVal, hsv[0], hsv[1] * 100f, hsv[2] * 100f
            )
        }
        fun makeSlider(init: Int, onChg: (Int) -> Unit): SeekBar = SeekBar(activity).apply {
            max = 255
            progress = init
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { onChg(p); refreshColor() }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        refreshColor()
        colCard.addView(swatch)
        colCard.addView(colOut)
        colCard.addView(UiKit.kvRow(activity, "Red (R)", "0 – 255"))
        colCard.addView(makeSlider(rVal) { rVal = it })
        colCard.addView(UiKit.kvRow(activity, "Green (G)", "0 – 255"))
        colCard.addView(makeSlider(gVal) { gVal = it })
        colCard.addView(UiKit.kvRow(activity, "Blue (B)", "0 – 255"))
        colCard.addView(makeSlider(bVal) { bVal = it })
        colCard.addView(UiKit.neonButton(activity, "Copy HEX Color", UiKit.green()) {
            val hex = String.format(Locale.US, "#%02X%02X%02X", rVal, gVal, bVal)
            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("SpecLab Color", hex))
            Toast.makeText(activity, "Copied $hex", Toast.LENGTH_SHORT).show()
        })
        root.addView(colCard)

        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {}
            override fun onViewDetachedFromWindow(v: View) { stopAll() }
        })
        return root
    }

    private fun populateCameraLenses(activity: Activity, box: LinearLayout) {
        box.removeAllViews()
        try {
            val cm = activity.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
            for (id in cm.cameraIdList) {
                val cc = cm.getCameraCharacteristics(id)
                val facing = when (cc.get(CameraCharacteristics.LENS_FACING)) {
                    CameraCharacteristics.LENS_FACING_BACK -> "Rear"
                    CameraCharacteristics.LENS_FACING_FRONT -> "Front"
                    else -> "External"
                }
                val px = cc.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
                val mp = if (px != null) (px.width.toLong() * px.height.toLong()) / 1_000_000.0 else 0.0
                val ap = cc.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)?.firstOrNull()
                val fl = cc.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
                val phys = cc.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                val oisModes = cc.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
                val hasOis = oisModes?.any { it == CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_ON } == true
                val caps = cc.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
                val hasRaw = caps?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW) == true

                val title = "Cam #$id ($facing)"
                val specs = String.format(
                    Locale.US,
                    "%.1f MP  •  f/%s  •  %smm",
                    mp,
                    if (ap != null) String.format(Locale.US, "%.1f", ap) else "?",
                    if (fl != null) String.format(Locale.US, "%.1f", fl) else "?"
                )
                val extra = buildString {
                    if (phys != null) append(String.format(Locale.US, "Sensor %.1f×%.1fmm", phys.width, phys.height))
                    if (hasOis) append(" • OIS")
                    if (hasRaw) append(" • RAW")
                }
                box.addView(UiKit.kvRow(activity, title, specs, UiKit.accentPrimary(activity)))
                if (extra.isNotEmpty()) box.addView(UiKit.kvRow(activity, "Capabilities", extra, UiKit.textSecondary(activity)))
            }
        } catch (e: Throwable) {
            box.addView(UiKit.kvRow(activity, "Camera Analyzer", e.message ?: "Unavailable", UiKit.amber()))
        }
    }

    private class FrameTimeBarView(ctx: Context) : View(ctx) {
        private val bars = ArrayList<Pair<Float, Boolean>>()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun clear() { bars.clear(); invalidate() }
        fun addMs(ms: Float, targetMs: Float) {
            bars.add(Pair(ms, ms > targetMs * 1.45f))
            if (bars.size > 60) bars.removeAt(0)
            invalidate()
        }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (bars.isEmpty()) return
            val slot = w / 60f
            val bw = max(2f, slot * 0.7f)
            val start = max(0, 60 - bars.size)
            for (i in bars.indices) {
                val (ms, jank) = bars[i]
                val frac = (ms / 34f).coerceIn(0.08f, 1f)
                paint.color = if (jank) UiKit.red() else UiKit.green()
                val x = (start + i) * slot
                canvas.drawRoundRect(RectF(x, h - h * frac, x + bw, h), 3f, 3f, paint)
            }
        }
    }
}
