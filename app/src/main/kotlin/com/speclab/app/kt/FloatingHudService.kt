package com.speclab.app.kt

import android.app.Activity
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.HardwareCollector
import com.speclab.app.UiKit
import java.util.Locale

class FloatingHudService : Service() {

    companion object {
        @Volatile
        var isRunning = false
    }

    private var wm: WindowManager? = null
    private var hudView: View? = null
    private var hudText: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private var frameCount = 0
    private var liveFps = 60

    private val frameCb = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isRunning) return
            frameCount++
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private val ticker = object : Runnable {
        override fun run() {
            if (!isRunning) return
            liveFps = frameCount.coerceIn(1, 240)
            frameCount = 0
            updateHudText()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val px = UiKit.dp(this@FloatingHudService, 11)
            val py = UiKit.dp(this@FloatingHudService, 6)
            setPadding(px, py, px, py)
            background = UiKit.roundedRect(
                Color.argb(215, 11, 17, 32),
                Color.argb(180, 56, 189, 248),
                18, 1, this@FloatingHudService
            )
        }

        val tv = TextView(this).apply {
            text = "60 FPS • --°C • --%"
            setTextColor(Color.WHITE)
            textSize = 11f
            typeface = Typeface.MONOSPACE
        }
        hudText = tv
        pill.addView(tv)

        val closeBtn = TextView(this).apply {
            text = "  ✕"
            setTextColor(Color.parseColor("#F87171"))
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setOnClickListener { stopSelf() }
        }
        pill.addView(closeBtn)

        val type = if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = UiKit.dp(this@FloatingHudService, 16)
            y = UiKit.dp(this@FloatingHudService, 90)
        }

        // Smooth drag-to-move
        var initX = 0; var initY = 0
        var touchX = 0f; var touchY = 0f
        pill.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x; initY = params.y
                    touchX = ev.rawX; touchY = ev.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initX + (ev.rawX - touchX).toInt()
                    params.y = initY + (ev.rawY - touchY).toInt()
                    try { wm?.updateViewLayout(pill, params) } catch (_: Throwable) {}
                    true
                }
                else -> false
            }
        }

        hudView = pill
        try {
            wm?.addView(pill, params)
            Choreographer.getInstance().postFrameCallback(frameCb)
            handler.post(ticker)
        } catch (t: Throwable) {
            isRunning = false
            stopSelf()
        }
    }

    private fun updateHudText() {
        val prefs = UiKit.prefs(this)
        val showFps = prefs.getBoolean("hud_fps", true)
        val showTemp = prefs.getBoolean("hud_temp", true)
        val showClk = prefs.getBoolean("hud_clk", true)
        val showPwr = prefs.getBoolean("hud_pwr", true)

        val parts = ArrayList<String>()
        if (showFps) parts.add("$liveFps FPS")
        if (showTemp) parts.add(UiKit.formatTemp(this, HardwareCollector.getCpuTempCelsius(this)))
        if (showClk) parts.add("${HardwareCollector.getCpuFreqPercent().toInt()}% CPU")
        if (showPwr) {
            val w = BatteryProKt.getLivePowerLabel(this)
            if (!w.isNullOrEmpty()) parts.add(w)
        }
        hudText?.text = if (parts.isEmpty()) "SpecLab HUD" else parts.joinToString(" • ")
    }

    override fun onDestroy() {
        isRunning = false
        handler.removeCallbacks(ticker)
        try { Choreographer.getInstance().removeFrameCallback(frameCb) } catch (_: Throwable) {}
        try { hudView?.let { wm?.removeView(it) } } catch (_: Throwable) {}
        hudView = null
        super.onDestroy()
    }
}

object FloatingHudKt {

    @JvmStatic
    fun buildHudView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val green = UiKit.green()
        val amber = UiKit.amber()

        val container = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        root.addView(container)

        fun render() {
            container.removeAllViews()
            val canOverlay = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(activity)
            val running = FloatingHudService.isRunning

            val hero = UiKit.card(activity, accent)
            hero.addView(UiKit.cardTitle(activity, "LIVE FLOATING PERFORMANCE HUD", accent))
            val info = TextView(activity).apply {
                text = "Display a draggable real-time FPS, SoC Temp, CPU Clock, and Battery Power pill over games and apps. Tap ✕ on the pill anytime to close."
                setTextColor(UiKit.textSecondary(activity))
                textSize = 12f
                setPadding(0, 0, 0, UiKit.dp(activity, 8))
            }
            hero.addView(info)

            hero.addView(UiKit.buttonRow(activity,
                UiKit.kpiTile(activity, "Overlay Status", if (running) "ACTIVE" else "OFF", if (running) green else UiKit.textSecondary(activity)),
                UiKit.kpiTile(activity, "Overlay Perm", if (canOverlay) "GRANTED" else "NEEDED", if (canOverlay) green else amber)
            ))

            hero.addView(UiKit.buttonRow(activity,
                UiKit.neonButton(
                    activity,
                    if (!canOverlay) "Grant Overlay Permission" else if (running) "Stop Floating HUD" else "Launch Floating HUD",
                    if (!canOverlay) amber else if (running) UiKit.red() else green
                ) {
                    if (!canOverlay && Build.VERSION.SDK_INT >= 23) {
                        val i = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${activity.packageName}"))
                        activity.startActivity(i)
                        Toast.makeText(activity, "Enable 'Display over other apps' for SpecLab, then return.", Toast.LENGTH_LONG).show()
                    } else if (running) {
                        activity.stopService(Intent(activity, FloatingHudService::class.java))
                        Toast.makeText(activity, "Floating HUD stopped.", Toast.LENGTH_SHORT).show()
                        root.postDelayed({ render() }, 180L)
                    } else {
                        try { activity.startService(Intent(activity, FloatingHudService::class.java)) } catch (_: Throwable) { Toast.makeText(activity, "Unable to start HUD overlay", Toast.LENGTH_SHORT).show() }
                        Toast.makeText(activity, "Floating HUD active! Drag it anywhere.", Toast.LENGTH_SHORT).show()
                        root.postDelayed({ render() }, 200L)
                    }
                }
            ))
            container.addView(hero)

            val prefs = UiKit.prefs(activity)
            val mCard = UiKit.card(activity, UiKit.accentSecondary(activity))
            mCard.addView(UiKit.cardTitle(activity, "HUD METRICS CUSTOMIZATION", UiKit.accentSecondary(activity)))
            val fOn = prefs.getBoolean("hud_fps", true)
            val tOn = prefs.getBoolean("hud_temp", true)
            val cOn = prefs.getBoolean("hud_clk", true)
            val pOn = prefs.getBoolean("hud_pwr", true)
            mCard.addView(UiKit.settingToggleRow(activity, "Live Frame Rate (FPS)", "Real-time Choreographer refresh FPS", fOn, accent) {
                prefs.edit().putBoolean("hud_fps", !fOn).apply(); render()
            })
            mCard.addView(UiKit.rowDivider(activity))
            mCard.addView(UiKit.settingToggleRow(activity, "SoC Temperature", "Live CPU thermal zone reading", tOn, accent) {
                prefs.edit().putBoolean("hud_temp", !tOn).apply(); render()
            })
            mCard.addView(UiKit.rowDivider(activity))
            mCard.addView(UiKit.settingToggleRow(activity, "CPU Clock Load %", "Average active core frequency %", cOn, accent) {
                prefs.edit().putBoolean("hud_clk", !cOn).apply(); render()
            })
            mCard.addView(UiKit.rowDivider(activity))
            mCard.addView(UiKit.settingToggleRow(activity, "Live Battery Power (W)", "Real-time discharge / charging wattage", pOn, accent) {
                prefs.edit().putBoolean("hud_pwr", !pOn).apply(); render()
            })
            container.addView(mCard)
        }

        render()
        return root
    }
}
