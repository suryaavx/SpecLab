package com.speclab.app.kt

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

class ToolIconView(context: Context, private val toolIdx: Int, iconColor: Int) : View(context) {

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = iconColor
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = iconColor
    }
    private val rect = RectF()
    private val path = Path()

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val s = minOf(w, h)
        if (s <= 0f) return
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = s * 0.36f
        strokePaint.strokeWidth = (s * 0.085f).coerceAtLeast(2.2f)
        path.reset()

        when (toolIdx) {
            0 -> { // Speed Test: Speedometer gauge + needle
                rect.set(cx - r, cy - r, cx + r, cy + r)
                c.drawArc(rect, 150f, 240f, false, strokePaint)
                c.drawLine(cx, cy + r * 0.1f, cx + r * 0.55f, cy - r * 0.45f, strokePaint)
                c.drawCircle(cx, cy + r * 0.1f, s * 0.06f, fillPaint)
            }
            1 -> { // NFC Tools: Contactless arcs
                for (k in 1..3) {
                    val rr = r * (0.35f * k)
                    rect.set(cx - rr, cy - rr, cx + rr, cy + rr)
                    c.drawArc(rect, -45f, 90f, false, strokePaint)
                }
                c.drawCircle(cx - r * 0.45f, cy, s * 0.065f, fillPaint)
            }
            2 -> { // RF & Signal: Cell tower + arcs
                c.drawLine(cx, cy - r * 0.4f, cx, cy + r * 0.85f, strokePaint)
                c.drawLine(cx - r * 0.4f, cy + r * 0.85f, cx + r * 0.4f, cy + r * 0.85f, strokePaint)
                c.drawCircle(cx, cy - r * 0.45f, s * 0.06f, fillPaint)
                rect.set(cx - r * 0.6f, cy - r * 1.0f, cx + r * 0.6f, cy + r * 0.1f)
                c.drawArc(rect, -35f, 70f, false, strokePaint)
                c.drawArc(rect, 145f, 70f, false, strokePaint)
            }
            3 -> { // Motion Lab: 3-axis gyro rings
                rect.set(cx - r, cy - r * 0.45f, cx + r, cy + r * 0.45f)
                c.drawOval(rect, strokePaint)
                rect.set(cx - r * 0.45f, cy - r, cx + r * 0.45f, cy + r)
                c.drawOval(rect, strokePaint)
                c.drawCircle(cx, cy, s * 0.065f, fillPaint)
            }
            4 -> { // Display & Cam: Camera body + lens
                rect.set(cx - r, cy - r * 0.6f, cx + r, cy + r * 0.75f)
                c.drawRoundRect(rect, r * 0.25f, r * 0.25f, strokePaint)
                c.drawCircle(cx, cy + r * 0.08f, r * 0.36f, strokePaint)
                c.drawLine(cx - r * 0.35f, cy - r * 0.6f, cx - r * 0.2f, cy - r * 0.88f, strokePaint)
                c.drawLine(cx - r * 0.2f, cy - r * 0.88f, cx + r * 0.2f, cy - r * 0.88f, strokePaint)
                c.drawLine(cx + r * 0.2f, cy - r * 0.88f, cx + r * 0.35f, cy - r * 0.6f, strokePaint)
            }
            5 -> { // Net & WoL: Globe with meridian
                c.drawCircle(cx, cy, r, strokePaint)
                rect.set(cx - r * 0.48f, cy - r, cx + r * 0.48f, cy + r)
                c.drawOval(rect, strokePaint)
                c.drawLine(cx - r, cy, cx + r, cy, strokePaint)
            }
            6 -> { // Media & DRM: Play button in rounded frame
                rect.set(cx - r, cy - r * 0.75f, cx + r, cy + r * 0.75f)
                c.drawRoundRect(rect, r * 0.25f, r * 0.25f, strokePaint)
                path.moveTo(cx - r * 0.22f, cy - r * 0.32f)
                path.lineTo(cx + r * 0.36f, cy)
                path.lineTo(cx - r * 0.22f, cy + r * 0.32f)
                path.close()
                c.drawPath(path, fillPaint)
            }
            7 -> { // USB & Gamepad: Controller with D-pad + buttons
                rect.set(cx - r, cy - r * 0.55f, cx + r, cy + r * 0.65f)
                c.drawRoundRect(rect, r * 0.45f, r * 0.45f, strokePaint)
                c.drawLine(cx - r * 0.62f, cy + r * 0.05f, cx - r * 0.22f, cy + r * 0.05f, strokePaint)
                c.drawLine(cx - r * 0.42f, cy - r * 0.15f, cx - r * 0.42f, cy + r * 0.25f, strokePaint)
                c.drawCircle(cx + r * 0.38f, cy - r * 0.05f, s * 0.055f, fillPaint)
                c.drawCircle(cx + r * 0.56f, cy + r * 0.15f, s * 0.055f, fillPaint)
            }
            8 -> { // Storage & Hash: SSD/HDD drive
                rect.set(cx - r * 0.85f, cy - r * 0.9f, cx + r * 0.85f, cy + r * 0.9f)
                c.drawRoundRect(rect, r * 0.22f, r * 0.22f, strokePaint)
                c.drawLine(cx - r * 0.85f, cy + r * 0.35f, cx + r * 0.85f, cy + r * 0.35f, strokePaint)
                c.drawCircle(cx + r * 0.45f, cy + r * 0.62f, s * 0.055f, fillPaint)
                c.drawCircle(cx, cy - r * 0.25f, r * 0.32f, strokePaint)
            }
            9 -> { // Dev & RF Kit: Code brackets < / >
                path.moveTo(cx - r * 0.42f, cy - r * 0.48f)
                path.lineTo(cx - r * 0.92f, cy)
                path.lineTo(cx - r * 0.42f, cy + r * 0.48f)
                path.moveTo(cx + r * 0.42f, cy - r * 0.48f)
                path.lineTo(cx + r * 0.92f, cy)
                path.lineTo(cx + r * 0.42f, cy + r * 0.48f)
                c.drawPath(path, strokePaint)
                c.drawLine(cx + r * 0.15f, cy - r * 0.62f, cx - r * 0.15f, cy + r * 0.62f, strokePaint)
            }
            10 -> { // Thermal Stress: Thermometer
                rect.set(cx - r * 0.25f, cy - r * 0.95f, cx + r * 0.25f, cy + r * 0.35f)
                c.drawRoundRect(rect, r * 0.25f, r * 0.25f, strokePaint)
                c.drawCircle(cx, cy + r * 0.55f, r * 0.38f, strokePaint)
                c.drawCircle(cx, cy + r * 0.55f, r * 0.18f, fillPaint)
                c.drawLine(cx, cy - r * 0.2f, cx, cy + r * 0.45f, strokePaint)
            }
            11 -> { // GPS Speed & Pin: Location pin
                c.drawCircle(cx, cy - r * 0.22f, r * 0.62f, strokePaint)
                c.drawCircle(cx, cy - r * 0.22f, r * 0.2f, fillPaint)
                path.moveTo(cx - r * 0.48f, cy + r * 0.18f)
                path.lineTo(cx, cy + r * 0.95f)
                path.lineTo(cx + r * 0.48f, cy + r * 0.18f)
                c.drawPath(path, strokePaint)
            }
            12 -> { // Crypto & Vault: Padlock
                rect.set(cx - r * 0.72f, cy - r * 0.12f, cx + r * 0.72f, cy + r * 0.88f)
                c.drawRoundRect(rect, r * 0.2f, r * 0.2f, strokePaint)
                rect.set(cx - r * 0.42f, cy - r * 0.88f, cx + r * 0.42f, cy + r * 0.1f)
                c.drawArc(rect, 180f, 180f, false, strokePaint)
                c.drawCircle(cx, cy + r * 0.38f, s * 0.065f, fillPaint)
            }
            13 -> { // QR & Light Lab: QR finder squares
                val b = r * 0.42f
                rect.set(cx - r * 0.85f, cy - r * 0.85f, cx - r * 0.85f + b * 1.4f, cy - r * 0.85f + b * 1.4f)
                c.drawRect(rect, strokePaint)
                rect.set(cx + r * 0.85f - b * 1.4f, cy - r * 0.85f, cx + r * 0.85f, cy - r * 0.85f + b * 1.4f)
                c.drawRect(rect, strokePaint)
                rect.set(cx - r * 0.85f, cy + r * 0.85f - b * 1.4f, cx - r * 0.85f + b * 1.4f, cy + r * 0.85f)
                c.drawRect(rect, strokePaint)
                c.drawRect(cx + r * 0.25f, cy + r * 0.25f, cx + r * 0.82f, cy + r * 0.82f, fillPaint)
            }
            14 -> { // Audio Lab: Speaker + sound waves
                path.moveTo(cx - r * 0.85f, cy - r * 0.3f)
                path.lineTo(cx - r * 0.4f, cy - r * 0.3f)
                path.lineTo(cx + r * 0.08f, cy - r * 0.75f)
                path.lineTo(cx + r * 0.08f, cy + r * 0.75f)
                path.lineTo(cx - r * 0.4f, cy + r * 0.3f)
                path.lineTo(cx - r * 0.85f, cy + r * 0.3f)
                path.close()
                c.drawPath(path, strokePaint)
                rect.set(cx + r * 0.1f, cy - r * 0.45f, cx + r * 0.65f, cy + r * 0.45f)
                c.drawArc(rect, -50f, 100f, false, strokePaint)
                rect.set(cx + r * 0.25f, cy - r * 0.75f, cx + r * 0.95f, cy + r * 0.75f)
                c.drawArc(rect, -50f, 100f, false, strokePaint)
            }
            15 -> { // Root Lab: Terminal #_
                rect.set(cx - r, cy - r * 0.78f, cx + r, cy + r * 0.78f)
                c.drawRoundRect(rect, r * 0.22f, r * 0.22f, strokePaint)
                c.drawLine(cx - r * 0.55f, cy - r * 0.25f, cx - r * 0.2f, cy, strokePaint)
                c.drawLine(cx - r * 0.55f, cy + r * 0.25f, cx - r * 0.2f, cy, strokePaint)
                c.drawLine(cx + r * 0.05f, cy + r * 0.28f, cx + r * 0.55f, cy + r * 0.28f, strokePaint)
            }
            16 -> { // Pro System: Gear
                c.drawCircle(cx, cy, r * 0.52f, strokePaint)
                c.drawCircle(cx, cy, r * 0.18f, fillPaint)
                for (i in 0 until 8) {
                    val ang = Math.toRadians(i * 45.0)
                    c.drawLine(
                        cx + (r * 0.58f * Math.cos(ang)).toFloat(),
                        cy + (r * 0.58f * Math.sin(ang)).toFloat(),
                        cx + (r * 0.95f * Math.cos(ang)).toFloat(),
                        cy + (r * 0.95f * Math.sin(ang)).toFloat(),
                        strokePaint
                    )
                }
            }
            17 -> { // Offline DB: Database cylinder
                rect.set(cx - r * 0.75f, cy - r * 0.85f, cx + r * 0.75f, cy - r * 0.35f)
                c.drawOval(rect, strokePaint)
                c.drawLine(cx - r * 0.75f, cy - r * 0.6f, cx - r * 0.75f, cy + r * 0.6f, strokePaint)
                c.drawLine(cx + r * 0.75f, cy - r * 0.6f, cx + r * 0.75f, cy + r * 0.6f, strokePaint)
                rect.set(cx - r * 0.75f, cy + r * 0.35f, cx + r * 0.75f, cy + r * 0.85f)
                c.drawArc(rect, 0f, 180f, false, strokePaint)
                rect.set(cx - r * 0.75f, cy - r * 0.1f, cx + r * 0.75f, cy + r * 0.35f)
                c.drawArc(rect, 0f, 180f, false, strokePaint)
            }
            18 -> { // Field Tools: Compass
                c.drawCircle(cx, cy, r * 0.92f, strokePaint)
                path.moveTo(cx, cy - r * 0.55f)
                path.lineTo(cx + r * 0.25f, cy)
                path.lineTo(cx, cy + r * 0.55f)
                path.lineTo(cx - r * 0.25f, cy)
                path.close()
                c.drawPath(path, strokePaint)
                c.drawCircle(cx, cy, s * 0.055f, fillPaint)
            }
            19 -> { // Power Tools: Wrench / APK Extract arrow
                rect.set(cx - r * 0.8f, cy + r * 0.2f, cx + r * 0.8f, cy + r * 0.85f)
                c.drawRoundRect(rect, r * 0.18f, r * 0.18f, strokePaint)
                c.drawLine(cx, cy - r * 0.85f, cx, cy + r * 0.2f, strokePaint)
                c.drawLine(cx - r * 0.38f, cy - r * 0.2f, cx, cy + r * 0.2f, strokePaint)
                c.drawLine(cx + r * 0.38f, cy - r * 0.2f, cx, cy + r * 0.2f, strokePaint)
            }
            20 -> { // Smart & Buyer: Shield with check
                path.moveTo(cx, cy - r * 0.92f)
                path.lineTo(cx + r * 0.78f, cy - r * 0.52f)
                path.lineTo(cx + r * 0.72f, cy + r * 0.25f)
                path.lineTo(cx, cy + r * 0.92f)
                path.lineTo(cx - r * 0.72f, cy + r * 0.25f)
                path.lineTo(cx - r * 0.78f, cy - r * 0.52f)
                path.close()
                c.drawPath(path, strokePaint)
                c.drawLine(cx - r * 0.28f, cy + r * 0.05f, cx - r * 0.05f, cy + r * 0.28f, strokePaint)
                c.drawLine(cx - r * 0.05f, cy + r * 0.28f, cx + r * 0.36f, cy - r * 0.22f, strokePaint)
            }
            21 -> { // Performance: Lightning bolt
                path.moveTo(cx + r * 0.12f, cy - r * 0.95f)
                path.lineTo(cx - r * 0.55f, cy + r * 0.08f)
                path.lineTo(cx + r * 0.05f, cy + r * 0.08f)
                path.lineTo(cx - r * 0.18f, cy + r * 0.95f)
                path.lineTo(cx + r * 0.58f, cy - r * 0.12f)
                path.lineTo(cx - r * 0.04f, cy - r * 0.12f)
                path.close()
                c.drawPath(path, fillPaint)
            }
            22 -> { // Privacy Audit: Eye scanner
                path.moveTo(cx - r, cy)
                path.quadTo(cx, cy - r * 0.95f, cx + r, cy)
                path.quadTo(cx, cy + r * 0.95f, cx - r, cy)
                c.drawPath(path, strokePaint)
                c.drawCircle(cx, cy, r * 0.32f, fillPaint)
            }
            23 -> { // Utilities & Dev: 3 sliders
                for (row in -1..1) {
                    val y = cy + row * r * 0.58f
                    c.drawLine(cx - r * 0.85f, y, cx + r * 0.85f, y, strokePaint)
                    val kx = cx + (if (row == 0) 0.3f else -0.3f) * r
                    c.drawCircle(kx, y, s * 0.08f, fillPaint)
                }
            }
            24 -> { // Screen & OLED Lab: Phone display
                rect.set(cx - r * 0.58f, cy - r * 0.95f, cx + r * 0.58f, cy + r * 0.95f)
                c.drawRoundRect(rect, r * 0.22f, r * 0.22f, strokePaint)
                c.drawLine(cx - r * 0.2f, cy + r * 0.65f, cx + r * 0.2f, cy + r * 0.65f, strokePaint)
            }
            25 -> { // Benchmark Suite: Rising bar chart
                val bw = r * 0.35f
                c.drawRoundRect(RectF(cx - r * 0.82f, cy + r * 0.1f, cx - r * 0.82f + bw, cy + r * 0.85f), 4f, 4f, fillPaint)
                c.drawRoundRect(RectF(cx - bw * 0.5f, cy - r * 0.35f, cx + bw * 0.5f, cy + r * 0.85f), 4f, 4f, fillPaint)
                c.drawRoundRect(RectF(cx + r * 0.82f - bw, cy - r * 0.85f, cx + r * 0.82f, cy + r * 0.85f), 4f, 4f, fillPaint)
            }
            26 -> { // Bench History & Card: Trend line graph
                path.moveTo(cx - r * 0.85f, cy + r * 0.55f)
                path.lineTo(cx - r * 0.28f, cy - r * 0.05f)
                path.lineTo(cx + r * 0.18f, cy + r * 0.22f)
                path.lineTo(cx + r * 0.82f, cy - r * 0.65f)
                c.drawPath(path, strokePaint)
                c.drawCircle(cx + r * 0.82f, cy - r * 0.65f, s * 0.07f, fillPaint)
            }
            27 -> { // Floating Perf HUD: PiP overlay window
                rect.set(cx - r * 0.92f, cy - r * 0.72f, cx + r * 0.92f, cy + r * 0.72f)
                c.drawRoundRect(rect, r * 0.2f, r * 0.2f, strokePaint)
                rect.set(cx + r * 0.05f, cy - r * 0.02f, cx + r * 0.72f, cy + r * 0.5f)
                c.drawRoundRect(rect, r * 0.12f, r * 0.12f, fillPaint)
            }
            28 -> { // Charge & Health Log: Battery
                rect.set(cx - r * 0.9f, cy - r * 0.48f, cx + r * 0.72f, cy + r * 0.48f)
                c.drawRoundRect(rect, r * 0.18f, r * 0.18f, strokePaint)
                c.drawLine(cx + r * 0.92f, cy - r * 0.18f, cx + r * 0.92f, cy + r * 0.18f, strokePaint)
                c.drawRect(cx - r * 0.62f, cy - r * 0.22f, cx + r * 0.25f, cy + r * 0.22f, fillPaint)
            }
            29 -> { // 3D GPU Benchmark: 3D Cube
                path.moveTo(cx, cy - r * 0.92f)
                path.lineTo(cx + r * 0.82f, cy - r * 0.45f)
                path.lineTo(cx + r * 0.82f, cy + r * 0.45f)
                path.lineTo(cx, cy + r * 0.92f)
                path.lineTo(cx - r * 0.82f, cy + r * 0.45f)
                path.lineTo(cx - r * 0.82f, cy - r * 0.45f)
                path.close()
                c.drawPath(path, strokePaint)
                c.drawLine(cx, cy, cx, cy + r * 0.92f, strokePaint)
                c.drawLine(cx, cy, cx + r * 0.82f, cy - r * 0.45f, strokePaint)
                c.drawLine(cx, cy, cx - r * 0.82f, cy - r * 0.45f, strokePaint)
            }
            30 -> { // Hardware DB (65K): Magnifying glass
                c.drawCircle(cx - r * 0.18f, cy - r * 0.18f, r * 0.6f, strokePaint)
                c.drawLine(cx + r * 0.26f, cy + r * 0.26f, cx + r * 0.85f, cy + r * 0.85f, strokePaint)
            }
            31 -> { // Studio Calibration: Audio equalizer bars
                val xs = floatArrayOf(-0.66f, -0.22f, 0.22f, 0.66f)
                val hs = floatArrayOf(0.45f, 0.85f, 0.6f, 0.35f)
                for (i in xs.indices) {
                    val x = cx + xs[i] * r
                    c.drawLine(x, cy - hs[i] * r, x, cy + hs[i] * r, strokePaint)
                }
            }
            32 -> { // Chip & ISA Decoder: CPU silicon die with pins
                rect.set(cx - r * 0.55f, cy - r * 0.55f, cx + r * 0.55f, cy + r * 0.55f)
                c.drawRoundRect(rect, r * 0.15f, r * 0.15f, strokePaint)
                c.drawRect(cx - r * 0.22f, cy - r * 0.22f, cx + r * 0.22f, cy + r * 0.22f, fillPaint)
                for (k in -1..1 step 2) {
                    val off = k * r * 0.28f
                    c.drawLine(cx + off, cy - r * 0.55f, cx + off, cy - r * 0.92f, strokePaint)
                    c.drawLine(cx + off, cy + r * 0.55f, cx + off, cy + r * 0.92f, strokePaint)
                    c.drawLine(cx - r * 0.55f, cy + off, cx - r * 0.92f, cy + off, strokePaint)
                    c.drawLine(cx + r * 0.55f, cy + off, cx + r * 0.92f, cy + off, strokePaint)
                }
            }
            33 -> { // Cache & RAM Latency: RAM DIMM module
                rect.set(cx - r * 0.95f, cy - r * 0.45f, cx + r * 0.95f, cy + r * 0.45f)
                c.drawRoundRect(rect, r * 0.15f, r * 0.15f, strokePaint)
                for (k in -1..1) {
                    val x = cx + k * r * 0.52f
                    c.drawRect(x - r * 0.14f, cy - r * 0.18f, x + r * 0.14f, cy + r * 0.18f, fillPaint)
                }
                c.drawLine(cx - r * 0.65f, cy + r * 0.45f, cx - r * 0.65f, cy + r * 0.72f, strokePaint)
                c.drawLine(cx + r * 0.65f, cy + r * 0.45f, cx + r * 0.65f, cy + r * 0.72f, strokePaint)
            }
            34 -> { // LAN & Port Scanner: Radar sweep
                c.drawCircle(cx, cy, r * 0.92f, strokePaint)
                c.drawCircle(cx, cy, r * 0.46f, strokePaint)
                c.drawLine(cx, cy, cx + r * 0.65f, cy - r * 0.65f, strokePaint)
                c.drawCircle(cx - r * 0.35f, cy + r * 0.25f, s * 0.065f, fillPaint)
            }
            35 -> { // Bluetooth & BLE Radar: Bluetooth rune
                path.moveTo(cx - r * 0.42f, cy - r * 0.42f)
                path.lineTo(cx + r * 0.48f, cy + r * 0.42f)
                path.lineTo(cx, cy + r * 0.88f)
                path.lineTo(cx, cy - r * 0.88f)
                path.lineTo(cx + r * 0.48f, cy - r * 0.42f)
                path.lineTo(cx - r * 0.42f, cy + r * 0.42f)
                c.drawPath(path, strokePaint)
            }
            36 -> { // PCI, BT & IANA DB: PCIe expansion card
                rect.set(cx - r * 0.88f, cy - r * 0.55f, cx + r * 0.88f, cy + r * 0.35f)
                c.drawRoundRect(rect, r * 0.15f, r * 0.15f, strokePaint)
                c.drawLine(cx - r * 0.55f, cy + r * 0.35f, cx - r * 0.55f, cy + r * 0.72f, strokePaint)
                c.drawLine(cx - r * 0.15f, cy + r * 0.35f, cx - r * 0.15f, cy + r * 0.72f, strokePaint)
                c.drawLine(cx + r * 0.35f, cy + r * 0.35f, cx + r * 0.35f, cy + r * 0.72f, strokePaint)
                c.drawCircle(cx - r * 0.2f, cy - r * 0.1f, r * 0.2f, strokePaint)
            }
            37 -> { // 5G/4G RF Band Atlas: Ascending signal bars
                val xs = floatArrayOf(-0.72f, -0.24f, 0.24f, 0.72f)
                val hs = floatArrayOf(0.32f, 0.55f, 0.78f, 1.0f)
                for (i in xs.indices) {
                    val x = cx + xs[i] * r
                    c.drawLine(x, cy + r * 0.75f, x, cy + r * 0.75f - hs[i] * r * 1.45f, strokePaint)
                }
            }
            38 -> { // Hi-Res 48kHz DAC Lab: Headphones
                rect.set(cx - r * 0.82f, cy - r * 0.82f, cx + r * 0.82f, cy + r * 0.82f)
                c.drawArc(rect, 180f, 180f, false, strokePaint)
                c.drawRoundRect(RectF(cx - r * 0.92f, cy, cx - r * 0.52f, cy + r * 0.72f), 6f, 6f, fillPaint)
                c.drawRoundRect(RectF(cx + r * 0.52f, cy, cx + r * 0.92f, cy + r * 0.72f), 6f, 6f, fillPaint)
            }
            39 -> { // 4K Optical & OLED Charts: Optical crosshair
                c.drawCircle(cx, cy, r * 0.65f, strokePaint)
                c.drawLine(cx - r, cy, cx + r, cy, strokePaint)
                c.drawLine(cx, cy - r, cx, cy + r, strokePaint)
                c.drawCircle(cx, cy, s * 0.06f, fillPaint)
            }
            40 -> { // RF & Electronics Calc: Calculator 2x2 grid
                rect.set(cx - r * 0.8f, cy - r * 0.9f, cx + r * 0.8f, cy + r * 0.9f)
                c.drawRoundRect(rect, r * 0.2f, r * 0.2f, strokePaint)
                c.drawLine(cx - r * 0.5f, cy - r * 0.48f, cx + r * 0.5f, cy - r * 0.48f, strokePaint)
                c.drawCircle(cx - r * 0.32f, cy + r * 0.05f, s * 0.06f, fillPaint)
                c.drawCircle(cx + r * 0.32f, cy + r * 0.05f, s * 0.06f, fillPaint)
                c.drawCircle(cx - r * 0.32f, cy + r * 0.48f, s * 0.06f, fillPaint)
                c.drawCircle(cx + r * 0.32f, cy + r * 0.48f, s * 0.06f, fillPaint)
            }
            41 -> { // APK & Binary Hex Lab: Document + binary lines
                rect.set(cx - r * 0.72f, cy - r * 0.9f, cx + r * 0.72f, cy + r * 0.9f)
                c.drawRoundRect(rect, r * 0.18f, r * 0.18f, strokePaint)
                c.drawLine(cx - r * 0.38f, cy - r * 0.38f, cx + r * 0.38f, cy - r * 0.38f, strokePaint)
                c.drawLine(cx - r * 0.38f, cy, cx + r * 0.38f, cy, strokePaint)
                c.drawLine(cx - r * 0.38f, cy + r * 0.38f, cx + r * 0.15f, cy + r * 0.38f, strokePaint)
            }
            42 -> { // Kernel & Thermal Zones: Flame / thermal pulse
                path.moveTo(cx, cy - r * 0.92f)
                path.quadTo(cx + r * 0.82f, cy - r * 0.1f, cx + r * 0.58f, cy + r * 0.52f)
                path.quadTo(cx, cy + r * 1.02f, cx - r * 0.58f, cy + r * 0.52f)
                path.quadTo(cx - r * 0.82f, cy - r * 0.1f, cx, cy - r * 0.92f)
                c.drawPath(path, strokePaint)
                c.drawCircle(cx, cy + r * 0.32f, r * 0.2f, fillPaint)
            }
            else -> { // 43: HTTPS & TLS Cert Lab: Lock + verified check
                rect.set(cx - r * 0.75f, cy - r * 0.15f, cx + r * 0.75f, cy + r * 0.85f)
                c.drawRoundRect(rect, r * 0.2f, r * 0.2f, strokePaint)
                rect.set(cx - r * 0.42f, cy - r * 0.88f, cx + r * 0.42f, cy + r * 0.1f)
                c.drawArc(rect, 180f, 180f, false, strokePaint)
                c.drawLine(cx - r * 0.26f, cy + r * 0.36f, cx - r * 0.05f, cy + r * 0.55f, strokePaint)
                c.drawLine(cx - r * 0.05f, cy + r * 0.55f, cx + r * 0.32f, cy + r * 0.15f, strokePaint)
            }
        }
    }
}
