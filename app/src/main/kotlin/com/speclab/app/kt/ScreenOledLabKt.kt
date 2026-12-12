package com.speclab.app.kt

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.speclab.app.UiKit
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

object ScreenOledLabKt {

    private var fpsRunning = false
    private var frameCallback: Choreographer.FrameCallback? = null

    @JvmStatic
    fun stopAll() {
        fpsRunning = false
        frameCallback?.let {
            try { Choreographer.getInstance().removeFrameCallback(it) } catch (_: Throwable) {}
        }
        frameCallback = null
    }

    @JvmStatic
    fun buildScreenOledView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()
        val amber = UiKit.amber()

        // 1. LIVE TOUCH SAMPLING RATE (Hz) & MULTI-TOUCH TESTER
        val touchCard = UiKit.card(activity, accent)
        touchCard.addView(UiKit.cardTitle(activity, "TOUCH SAMPLING RATE (Hz) & MULTI-TOUCH", accent))
        val touchStats = TextView(activity).apply {
            text = "Touch & drag rapidly inside the pad below to measure real touch Hz & max simultaneous fingers."
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(UiKit.textPrimary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        touchCard.addView(touchStats)

        var lastEventNs = 0L
        var peakHz = 0.0
        var sampleCount = 0
        var sumHz = 0.0
        var maxFingers = 0

        val touchPad = TextView(activity).apply {
            text = "SWIPE / MULTI-TOUCH HERE\n(Measures hardware touch Hz + finger count)"
            gravity = Gravity.CENTER
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accent)
            background = UiKit.roundedRect(UiKit.tileColor(activity), accent, 14, 2, activity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 145)).apply {
                bottomMargin = UiKit.dp(activity, 8)
            }
            setOnTouchListener { v, ev ->
                v.parent?.requestDisallowInterceptTouchEvent(true)
                val fingers = ev.pointerCount
                if (fingers > maxFingers) maxFingers = fingers
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        lastEventNs = System.nanoTime()
                        peakHz = 0.0
                        sampleCount = 0
                        sumHz = 0.0
                        touchStats.text = "Active Fingers: $fingers  •  Max Multi-Touch: $maxFingers"
                    }
                    MotionEvent.ACTION_POINTER_DOWN -> {
                        touchStats.text = "Active Fingers: $fingers  •  Max Multi-Touch: $maxFingers"
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val now = System.nanoTime()
                        val eventsInBatch = ev.historySize + 1
                        val dtSec = (now - lastEventNs) / 1_000_000_000.0
                        if (dtSec > 0.0005) {
                            val hz = eventsInBatch / dtSec
                            if (hz in 15.0..1200.0) {
                                peakHz = max(peakHz, hz)
                                sumHz += hz
                                sampleCount++
                                val avgHz = sumHz / sampleCount
                                val intervalMs = 1000.0 / avgHz
                                touchStats.text = String.format(
                                    Locale.US,
                                    "Live: %.0f Hz • Avg: %.0f Hz • Peak: %.0f Hz (%.1f ms)\nFingers: %d (Max %d-point multi-touch)",
                                    hz, avgHz, peakHz, intervalMs, fingers, maxFingers
                                )
                                touchStats.setTextColor(if (avgHz >= 180) green else if (avgHz >= 110) accent else amber)
                            }
                        }
                        lastEventNs = now
                    }
                }
                true
            }
        }
        touchCard.addView(touchPad)
        root.addView(touchCard)

        // 2. LIVE FPS & FRAME-TIME JITTER METER
        val fpsCard = UiKit.card(activity, green)
        fpsCard.addView(UiKit.cardTitle(activity, "LIVE FPS & FRAME-TIME JITTER METER", green))
        val fpsOut = TextView(activity).apply {
            text = "Tap Start to measure Choreographer frame cadence & dropped frames."
            textSize = 12.5f
            typeface = Typeface.MONOSPACE
            setTextColor(UiKit.textPrimary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        fpsCard.addView(fpsOut)

        var prevFrameNs: Long
        var frames: Int
        var dropped: Int
        var maxFrameMs: Double
        var minFrameMs: Double
        var sumFrameMs: Double

        val toggleBtn = UiKit.neonButton(activity, "Start FPS Meter", green) {}
        toggleBtn.setOnClickListener {
            if (fpsRunning) {
                stopAll()
                toggleBtn.text = "Start FPS Meter"
            } else {
                fpsRunning = true
                prevFrameNs = 0L
                frames = 0
                dropped = 0
                maxFrameMs = 0.0
                minFrameMs = 999.0
                sumFrameMs = 0.0
                toggleBtn.text = "Stop FPS Meter"
                val cb = object : Choreographer.FrameCallback {
                    override fun doFrame(frameTimeNanos: Long) {
                        if (!fpsRunning) return
                        if (prevFrameNs > 0L) {
                            val dtMs = (frameTimeNanos - prevFrameNs) / 1_000_000.0
                            if (dtMs in 2.0..250.0) {
                                frames++
                                sumFrameMs += dtMs
                                maxFrameMs = max(maxFrameMs, dtMs)
                                minFrameMs = min(minFrameMs, dtMs)
                                if (dtMs > 20.0) dropped++
                                if (frames % 12 == 0) {
                                    val avgMs = sumFrameMs / frames
                                    val fps = 1000.0 / avgMs
                                    fpsOut.text = String.format(
                                        Locale.US,
                                        "FPS: %.1f  •  Avg Frame: %.2f ms\nMin/Max: %.2f / %.2f ms  •  Jank (>20ms): %d",
                                        fps, avgMs, minFrameMs, maxFrameMs, dropped
                                    )
                                }
                            }
                        }
                        prevFrameNs = frameTimeNanos
                        Choreographer.getInstance().postFrameCallback(this)
                    }
                }
                frameCallback = cb
                Choreographer.getInstance().postFrameCallback(cb)
            }
        }
        fpsCard.addView(toggleBtn)
        root.addView(fpsCard)

        // 3. TRUE EDGE-TO-EDGE OLED BURN-IN, UNIFORMITY, GRADIENT & GRID SUITE
        val oledCard = UiKit.card(activity, sec)
        oledCard.addView(UiKit.cardTitle(activity, "EDGE-TO-EDGE OLED & PANEL TEST SUITE", sec))
        oledCard.addView(TextView(activity).apply {
            text = "True full-screen cutout-to-cutout tests (zero status bar gap). Tap screen to advance, long-press to hide/show HUD & brightness controls."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        })
        oledCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Gray & Uniformity", sec) { launchSolidSlides(activity, false) },
            UiKit.neonButton(activity, "RGB / Dead Pixel", accent) { launchSolidSlides(activity, true) }
        ))
        oledCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Color Banding", green) { launchCanvasPattern(activity, 0) },
            UiKit.neonButton(activity, "Sharpness Grid", amber) { launchCanvasPattern(activity, 1) }
        ))
        oledCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Pixel Refresher", UiKit.red()) { launchPixelRefresher(activity) },
            UiKit.neonButton(activity, "White Point Split", sec) { launchCanvasPattern(activity, 2) }
        ))
        root.addView(oledCard)

        // 4. DISPLAY HDR, WIDE GAMUT & SUPPORTED MODES
        val capCard = UiKit.card(activity, amber)
        capCard.addView(UiKit.cardTitle(activity, "HDR, COLOR GAMUT & REFRESH MODES", amber))
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        activity.windowManager.defaultDisplay.getRealMetrics(dm)
        val display = if (Build.VERSION.SDK_INT >= 30) activity.display else @Suppress("DEPRECATION") activity.windowManager.defaultDisplay

        val hdrList = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 24 && display != null) {
            val caps = display.hdrCapabilities
            if (caps != null) {
                @Suppress("DEPRECATION")
                for (t in caps.supportedHdrTypes) {
                    when (t) {
                        1 -> hdrList.add("Dolby Vision")
                        2 -> hdrList.add("HDR10")
                        3 -> hdrList.add("HLG")
                        4 -> hdrList.add("HDR10+")
                    }
                }
            }
        }
        val wideGamut = if (Build.VERSION.SDK_INT >= 26 && display != null) display.isWideColorGamut else false
        val modesStr = if (Build.VERSION.SDK_INT >= 23 && display != null) {
            display.supportedModes.map { String.format(Locale.US, "%.0fHz", it.refreshRate) }.distinct().joinToString(" / ")
        } else {
            String.format(Locale.US, "%.0fHz", display?.refreshRate ?: 60f)
        }

        capCard.addView(UiKit.kvRow(activity, "Real Resolution", "${dm.widthPixels} × ${dm.heightPixels} px"))
        capCard.addView(UiKit.kvRow(activity, "Exact DPI (X / Y)", String.format(Locale.US, "%.1f / %.1f dpi", dm.xdpi, dm.ydpi)))
        capCard.addView(UiKit.kvRow(activity, "Wide Color (DCI-P3)", if (wideGamut) "Supported" else "Standard sRGB", if (wideGamut) green else UiKit.textSecondary(activity)))
        capCard.addView(UiKit.kvRow(activity, "HDR Formats", if (hdrList.isEmpty()) "None reported" else hdrList.joinToString(", "), if (hdrList.isNotEmpty()) accent else UiKit.textSecondary(activity)))
        capCard.addView(UiKit.kvRow(activity, "Supported Refresh Modes", modesStr, accent))
        root.addView(capCard)

        return root
    }

    private fun createEdgeToEdgeDialog(activity: Activity): Dialog {
        val dlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dlg.window?.let { w ->
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            w.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_FULLSCREEN)
            @Suppress("DEPRECATION")
            w.statusBarColor = Color.TRANSPARENT
            @Suppress("DEPRECATION")
            w.navigationBarColor = Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= 28) {
                val lp = w.attributes
                lp.layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
                w.attributes = lp
            }
            if (Build.VERSION.SDK_INT >= 30) {
                w.setDecorFitsSystemWindows(false)
            }
        }
        return dlg
    }

    private fun applyImmersiveMode(dlg: Dialog) {
        val w = dlg.window ?: return
        if (Build.VERSION.SDK_INT >= 30) {
            w.insetsController?.let { ic ->
                ic.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                ic.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            w.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
            )
        }
    }

    private fun setDialogBrightness(dlg: Dialog, level: Float) {
        val w = dlg.window ?: return
        val lp = w.attributes
        lp.screenBrightness = level
        w.attributes = lp
    }

    private fun launchSolidSlides(activity: Activity, rgbOnly: Boolean) {
        val slides = if (rgbOnly) {
            listOf(
                "Pure Red (Subpixel Check)" to Color.RED,
                "Pure Green (Subpixel Check)" to Color.GREEN,
                "Pure Blue (Subpixel Check)" to Color.BLUE,
                "Pure Cyan (G+B Subpixel)" to Color.CYAN,
                "Pure Magenta (R+B Subpixel)" to Color.MAGENTA,
                "Pure Yellow (R+G Subpixel)" to Color.YELLOW,
                "Pure White (Dead Pixel / Tint)" to Color.WHITE,
                "True Black (OLED Pixel Off)" to Color.BLACK
            )
        } else {
            listOf(
                "1% Near-Black (Black Crush)" to Color.rgb(3, 3, 3),
                "3% Dark Gray (OLED Smear)" to Color.rgb(8, 8, 8),
                "5% Dark Gray (OLED Banding / Tint)" to Color.rgb(13, 13, 13),
                "10% Dark Gray (Uniformity)" to Color.rgb(26, 26, 26),
                "25% Gray (Uniformity)" to Color.rgb(64, 64, 64),
                "50% Mid Gray (Burn-In Check)" to Color.rgb(128, 128, 128),
                "75% Light Gray (Retention Check)" to Color.rgb(192, 192, 192),
                "Pure White (Tint / Burn-In)" to Color.WHITE,
                "True Black (OLED Pixel Off)" to Color.BLACK
            )
        }

        var idx = 0
        var hudVisible = true
        val dlg = createEdgeToEdgeDialog(activity)
        val frame = FrameLayout(activity).apply {
            setBackgroundColor(slides[0].second)
        }

        val hud = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 16, 24, 40)
        }

        val label = TextView(activity).apply {
            text = "${slides[0].first} (${idx + 1}/${slides.size})\nTap: Next  •  Long-press: Hide HUD"
            gravity = Gravity.CENTER
            textSize = 12.5f
            setTextColor(Color.argb(190, 230, 230, 230))
            setPadding(16, 8, 16, 10)
        }
        hud.addView(label)

        val ctrlRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val levels = listOf("15%" to 0.15f, "35%" to 0.35f, "70%" to 0.70f, "100%" to 1.0f, "Exit" to -1f)
        for ((txt, br) in levels) {
            ctrlRow.addView(TextView(activity).apply {
                text = txt
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                setPadding(22, 12, 22, 12)
                background = UiKit.roundedRect(Color.argb(135, 25, 28, 36), Color.argb(140, 255, 255, 255), 14, 1, activity)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    rightMargin = 10
                }
                setOnClickListener {
                    if (br < 0f) dlg.dismiss() else setDialogBrightness(dlg, br)
                }
            })
        }
        hud.addView(ctrlRow)

        frame.addView(hud, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        frame.setOnClickListener {
            idx++
            if (idx >= slides.size) {
                dlg.dismiss()
            } else {
                val bg = slides[idx].second
                frame.setBackgroundColor(bg)
                val darkText = bg == Color.WHITE || bg == Color.GREEN || bg == Color.YELLOW || bg == Color.CYAN || bg == Color.rgb(192, 192, 192)
                label.setTextColor(if (darkText) Color.argb(200, 25, 25, 25) else Color.argb(200, 230, 230, 230))
                label.text = "${slides[idx].first} (${idx + 1}/${slides.size})\nTap: Next  •  Long-press: Hide HUD"
            }
        }
        frame.setOnLongClickListener {
            hudVisible = !hudVisible
            hud.visibility = if (hudVisible) View.VISIBLE else View.GONE
            true
        }

        dlg.setContentView(frame)
        dlg.show()
        applyImmersiveMode(dlg)
    }

    private fun launchCanvasPattern(activity: Activity, startMode: Int) {
        var mode = startMode // 0=Color Banding, 1=Sharpness Grid, 2=White Point Split
        val modeNames = arrayOf(
            "8-bit/10-bit Color Banding & Gradient",
            "Pixel Grid & Subpixel Sharpness",
            "White Point & Tint Reference (Cool / Neutral / Warm)"
        )
        val dlg = createEdgeToEdgeDialog(activity)
        val frame = FrameLayout(activity)
        val canvasView = PatternView(activity, mode)
        frame.addView(canvasView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val badge = TextView(activity).apply {
            text = "${modeNames[mode]}\nTap: Switch Pattern  •  Long-press: Close"
            gravity = Gravity.CENTER
            textSize = 12f
            setTextColor(Color.WHITE)
            setPadding(24, 12, 24, 12)
            background = UiKit.roundedRect(Color.argb(150, 15, 18, 25), Color.argb(120, 255, 255, 255), 14, 1, activity)
        }
        frame.addView(badge, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = 48
        })

        frame.setOnClickListener {
            mode = (mode + 1) % 3
            canvasView.patternMode = mode
            canvasView.invalidate()
            badge.text = "${modeNames[mode]}\nTap: Switch Pattern  •  Long-press: Close"
        }
        frame.setOnLongClickListener {
            dlg.dismiss()
            true
        }

        dlg.setContentView(frame)
        dlg.show()
        applyImmersiveMode(dlg)
    }

    private fun launchPixelRefresher(activity: Activity) {
        val colors = intArrayOf(Color.RED, Color.GREEN, Color.BLUE, Color.WHITE, Color.BLACK, Color.CYAN, Color.MAGENTA, Color.YELLOW)
        val dlg = createEdgeToEdgeDialog(activity)
        val frame = FrameLayout(activity).apply { setBackgroundColor(colors[0]) }
        val h = Handler(Looper.getMainLooper())
        var cIdx = 0
        var active = true

        val label = TextView(activity).apply {
            text = "OLED Pixel Refresher Running\nTap anywhere to stop"
            gravity = Gravity.CENTER
            textSize = 12.5f
            setTextColor(Color.WHITE)
            setPadding(24, 12, 24, 12)
            background = UiKit.roundedRect(Color.argb(150, 15, 18, 25), Color.argb(120, 255, 255, 255), 14, 1, activity)
        }
        frame.addView(label, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = 48
        })

        val ticker = object : Runnable {
            override fun run() {
                if (!active) return
                cIdx = (cIdx + 1) % colors.size
                frame.setBackgroundColor(colors[cIdx])
                h.postDelayed(this, 900L)
            }
        }
        frame.setOnClickListener {
            active = false
            h.removeCallbacks(ticker)
            dlg.dismiss()
        }
        dlg.setOnDismissListener {
            active = false
            h.removeCallbacks(ticker)
        }

        dlg.setContentView(frame)
        dlg.show()
        applyImmersiveMode(dlg)
        h.postDelayed(ticker, 900L)
    }

    private class PatternView(ctx: Context, var patternMode: Int) : View(ctx) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            when (patternMode) {
                0 -> {
                    // 4 horizontal smooth gradients: Grayscale, Red, Green, Blue
                    val bandH = h / 4f
                    val targets = intArrayOf(Color.WHITE, Color.RED, Color.GREEN, Color.BLUE)
                    for (i in 0..3) {
                        paint.shader = LinearGradient(0f, i * bandH, w, i * bandH, Color.BLACK, targets[i], Shader.TileMode.CLAMP)
                        canvas.drawRect(0f, i * bandH, w, (i + 1) * bandH, paint)
                    }
                    paint.shader = null
                }
                1 -> {
                    // Sharpness & Subpixel Grid
                    canvas.drawColor(Color.BLACK)
                    paint.shader = null
                    paint.color = Color.WHITE
                    paint.strokeWidth = 1f
                    val step = 24f
                    var x = 0f
                    while (x < w) {
                        canvas.drawLine(x, 0f, x, h, paint)
                        x += step
                    }
                    var y = 0f
                    while (y < h) {
                        canvas.drawLine(0f, y, w, y, paint)
                        y += step
                    }
                    paint.color = Color.RED
                    paint.strokeWidth = 2f
                    canvas.drawLine(0f, 0f, w, h, paint)
                    canvas.drawLine(w, 0f, 0f, h, paint)
                }
                else -> {
                    // Cool / Neutral / Warm White Split
                    paint.shader = null
                    val third = h / 3f
                    paint.color = Color.rgb(235, 244, 255) // Cool ~7500K
                    canvas.drawRect(0f, 0f, w, third, paint)
                    paint.color = Color.WHITE // Neutral 6500K
                    canvas.drawRect(0f, third, w, third * 2f, paint)
                    paint.color = Color.rgb(255, 243, 224) // Warm ~5000K
                    canvas.drawRect(0f, third * 2f, w, h, paint)
                }
            }
        }
    }
}
