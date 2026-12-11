package com.speclab.app.kt

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.CameraLoupeActivity
import com.speclab.app.ReportContentProvider
import com.speclab.app.UiKit
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object FieldToolsKt {
    private var magListener: SensorEventListener? = null
    private var lvlListener: SensorEventListener? = null
    private var sensorMgr: SensorManager? = null

    @JvmStatic
    fun stopAll() {
        try {
            if (magListener != null) sensorMgr?.unregisterListener(magListener)
            if (lvlListener != null) sensorMgr?.unregisterListener(lvlListener)
        } catch (_: Throwable) {}
        magListener = null
        lvlListener = null
    }

    @JvmStatic
    fun buildFieldToolsView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        sensorMgr = activity.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

        // 1. METAL & MAGNETIC FIELD DETECTOR
        val magCard = UiKit.card(activity, accent)
        magCard.addView(UiKit.cardTitle(activity, "METAL & MAGNETIC FIELD DETECTOR", accent))
        val magGauge = MagNeedleGaugeView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 130)).apply {
                bottomMargin = UiKit.dp(activity, 6)
            }
        }
        val magText = TextView(activity).apply {
            text = "Idle — Tap Start to detect magnets, metal studs, or live electronics (μT)."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        magCard.addView(magGauge)
        magCard.addView(magText)

        var magBaseline = 0f
        var magLastRaw = 45f
        var magActive = false
        var lastBeepMs = 0L

        lateinit var magBtn: TextView
        magBtn = UiKit.neonButton(activity, "Start Metal Detector", accent) {
            if (magActive) {
                magActive = false
                if (magListener != null) sensorMgr?.unregisterListener(magListener)
                magListener = null
                magBtn.text = "Start Metal Detector"
                magText.text = "Detector stopped."
            } else {
                val s = sensorMgr?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
                if (s == null) {
                    magText.text = "No magnetometer sensor detected on this device."
                    return@neonButton
                }
                magActive = true
                magBtn.text = "Stop Metal Detector"
                @Suppress("DEPRECATION") val vib = activity.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                magListener = object : SensorEventListener {
                    override fun onSensorChanged(e: SensorEvent) {
                        val mag = sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2])
                        magLastRaw = mag
                        val delta = abs(mag - magBaseline)
                        val displayVal = if (magBaseline > 0f) delta else mag
                        val alert = displayVal > (if (magBaseline > 0f) 45f else 85f)
                        magGauge.setValue(displayVal, alert)
                        val status = if (alert) "STRONG METAL / MAGNET DETECTED!" else "Normal ambient field"
                        magText.text = String.format(
                            Locale.US,
                            "Field: %.1f μT (X:%.0f Y:%.0f Z:%.0f)  •  %s",
                            displayVal, e.values[0], e.values[1], e.values[2], status
                        )
                        magText.setTextColor(if (alert) UiKit.red() else UiKit.textPrimary(activity))
                        val now = System.currentTimeMillis()
                        if (alert && now - lastBeepMs > 500) {
                            lastBeepMs = now
                            try {
                                if (vib != null && vib.hasVibrator()) {
                                    if (Build.VERSION.SDK_INT >= 26) vib.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))
                                    else @Suppress("DEPRECATION") vib.vibrate(45)
                                }
                            } catch (_: Throwable) {}
                        }
                    }
                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                }
                sensorMgr?.registerListener(magListener, s, SensorManager.SENSOR_DELAY_UI)
            }
        }
        val zeroBtn = UiKit.neonButton(activity, "Zero Baseline", UiKit.amber()) {
            magBaseline = if (magBaseline == 0f) magLastRaw else 0f
            Toast.makeText(activity, if (magBaseline > 0f) "Baseline zeroed at ${magBaseline.toInt()} μT" else "Baseline reset to raw μT", Toast.LENGTH_SHORT).show()
        }
        magCard.addView(UiKit.buttonRow(activity, magBtn, zeroBtn))
        root.addView(magCard)

        // 2. BUBBLE LEVEL PRO (2-AXIS BULLSEYE)
        val lvlCard = UiKit.card(activity, UiKit.green())
        lvlCard.addView(UiKit.cardTitle(activity, "BUBBLE LEVEL PRO (2-AXIS BULLSEYE)", UiKit.green()))
        val bullseye = BullseyeLevelView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 170)).apply {
                bottomMargin = UiKit.dp(activity, 6)
            }
        }
        val lvlText = TextView(activity).apply {
            text = "Pitch: 0.0°   |   Roll: 0.0°   •   Tap Start Level"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(UiKit.textPrimary(activity))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        lvlCard.addView(bullseye)
        lvlCard.addView(lvlText)

        var lvlActive = false
        var lvlHold = false
        var calPitch = 0f
        var calRoll = 0f
        var rawPitch = 0f
        var rawRoll = 0f

        lateinit var lvlBtn: TextView
        lvlBtn = UiKit.neonButton(activity, "Start Level", UiKit.green()) {
            if (lvlActive) {
                lvlActive = false
                if (lvlListener != null) sensorMgr?.unregisterListener(lvlListener)
                lvlListener = null
                lvlBtn.text = "Start Level"
            } else {
                val s = sensorMgr?.getDefaultSensor(Sensor.TYPE_GRAVITY)
                    ?: sensorMgr?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                if (s == null) { lvlText.text = "Accelerometer unavailable."; return@neonButton }
                lvlActive = true
                lvlBtn.text = "Stop Level"
                lvlListener = object : SensorEventListener {
                    override fun onSensorChanged(e: SensorEvent) {
                        if (lvlHold) return
                        val ax = e.values[0]; val ay = e.values[1]; val az = e.values[2]
                        rawPitch = Math.toDegrees(atan2(ay.toDouble(), sqrt((ax * ax + az * az).toDouble()))).toFloat()
                        rawRoll = Math.toDegrees(atan2(-ax.toDouble(), sqrt((ay * ay + az * az).toDouble()))).toFloat()
                        val p = rawPitch - calPitch
                        val r = rawRoll - calRoll
                        val isLevel = abs(p) < 1.0f && abs(r) < 1.0f
                        bullseye.setAngles(p, r, isLevel)
                        lvlText.text = String.format(Locale.US, "Pitch: %+.1f°   |   Roll: %+.1f°%s", p, r, if (isLevel) "   •   LEVEL!" else "")
                        lvlText.setTextColor(if (isLevel) UiKit.green() else UiKit.textPrimary(activity))
                    }
                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                }
                sensorMgr?.registerListener(lvlListener, s, SensorManager.SENSOR_DELAY_UI)
            }
        }
        val calBtn = UiKit.neonButton(activity, "Zero", accent) {
            calPitch = rawPitch; calRoll = rawRoll
            Toast.makeText(activity, "Level calibrated to current surface", Toast.LENGTH_SHORT).show()
        }
        lateinit var holdBtn: TextView
        holdBtn = UiKit.neonButton(activity, "Hold", sec) {
            lvlHold = !lvlHold
            holdBtn.text = if (lvlHold) "Resume" else "Hold"
        }
        lvlCard.addView(UiKit.buttonRow(activity, lvlBtn, calBtn, holdBtn))
        root.addView(lvlCard)

        // 3. CAMERA LOUPE / MACRO MAGNIFIER
        val loupeCard = UiKit.card(activity, sec)
        loupeCard.addView(UiKit.cardTitle(activity, "CAMERA LOUPE & MACRO MAGNIFIER", sec))
        val loupeDesc = TextView(activity).apply {
            text = "Full-screen zoomable macro magnifier with smooth digital zoom slider, flashlight torch toggle, and freeze-frame inspection for reading tiny PCB or IC markings."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        loupeCard.addView(loupeDesc)
        loupeCard.addView(UiKit.neonButton(activity, "Launch Camera Magnifier", sec) {
            activity.startActivity(Intent(activity, CameraLoupeActivity::class.java))
        })
        root.addView(loupeCard)

        // 4. QR CODE GENERATOR (URL / TEXT / WI-FI)
        val qrCard = UiKit.card(activity, UiKit.amber())
        qrCard.addView(UiKit.cardTitle(activity, "QR CODE GENERATOR (URL / TEXT / WI-FI)", UiKit.amber()))
        val qrInput = EditText(activity).apply {
            hint = "Enter URL, text, or WIFI:T:WPA;S:MyWiFi;P:Pass;;"
            setText("https://speclab.app")
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 13f
            setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 10), UiKit.dp(activity, 12), UiKit.dp(activity, 10))
            background = UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 10, 1, activity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = UiKit.dp(activity, 8)
            }
        }
        val qrImg = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(UiKit.dp(activity, 180), UiKit.dp(activity, 180)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = UiKit.dp(activity, 8)
            }
        }
        var currentQrBmp: Bitmap? = null
        fun renderQr() {
            val txt = qrInput.text.toString().trim().ifEmpty { "SpecLab" }
            currentQrBmp = generateScannableQrBitmap(txt, 512)
            qrImg.setImageBitmap(currentQrBmp)
        }
        renderQr()
        qrCard.addView(qrInput)
        qrCard.addView(qrImg)
        qrCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Generate QR", UiKit.amber()) { renderQr() },
            UiKit.neonButton(activity, "Wi-Fi Builder", accent) {
                val box = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    val p = UiKit.dp(activity, 18)
                    setPadding(p, p, p, p)
                }
                val ssidEt = EditText(activity).apply { hint = "Wi-Fi Network Name (SSID)" }
                val passEt = EditText(activity).apply { hint = "Wi-Fi Password (leave empty if Open)" }
                box.addView(ssidEt)
                box.addView(passEt)
                AlertDialog.Builder(activity)
                    .setTitle("Wi-Fi QR Code Builder")
                    .setView(box)
                    .setPositiveButton("Build QR") { _, _ ->
                        val s = ssidEt.text.toString().trim()
                        val p = passEt.text.toString()
                        val t = if (p.isEmpty()) "nopass" else "WPA"
                        if (s.isNotEmpty()) {
                            qrInput.setText("WIFI:T:$t;S:$s;P:$p;;")
                            renderQr()
                        }
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            },
            UiKit.neonButton(activity, "Share PNG", UiKit.green()) {
                val bmp = currentQrBmp ?: return@neonButton
                try {
                    val f = File(activity.cacheDir, "speclab_qr.png")
                    FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    val uri: Uri = Uri.parse("content://${ReportContentProvider.AUTHORITY}/speclab_qr.png")
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    activity.startActivity(Intent.createChooser(share, "Share QR Code"))
                } catch (e: Throwable) {
                    Toast.makeText(activity, "Share failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        ))
        root.addView(qrCard)

        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {}
            override fun onViewDetachedFromWindow(v: View) { stopAll() }
        })
        return root
    }

    // Standard ISO/IEC 18004 QR Code Encoder (Version 1-4, Byte Mode, Level L, Mask 0)
    private fun generateScannableQrBitmap(text: String, sizePx: Int): Bitmap {
        val data = text.toByteArray(Charsets.UTF_8)
        // Pick smallest version 1..4 (Level L byte capacities: V1=17, V2=32, V3=53, V4=78)
        val version = when {
            data.size <= 17 -> 1
            data.size <= 32 -> 2
            data.size <= 53 -> 3
            else -> 4
        }
        val maxBytes = when (version) { 1 -> 17; 2 -> 32; 3 -> 53; else -> 78 }
        val totalCodewords = when (version) { 1 -> 19; 2 -> 34; 3 -> 55; else -> 80 }
        val ecCodewords = when (version) { 1 -> 7; 2 -> 10; 3 -> 15; else -> 20 }
        val payload = if (data.size > maxBytes) data.copyOf(maxBytes) else data

        val bits = ArrayList<Int>()
        fun pushBits(v: Int, len: Int) { for (i in len - 1 downTo 0) bits.add((v shr i) and 1) }
        pushBits(0b0100, 4) // Byte mode
        pushBits(payload.size, 8)
        for (b in payload) pushBits(b.toInt() and 0xFF, 8)
        for (i in 0 until min(4, totalCodewords * 8 - bits.size)) bits.add(0)
        while (bits.size % 8 != 0) bits.add(0)
        val cw = IntArray(totalCodewords)
        var idx = 0
        var i = 0
        while (i < bits.size && idx < totalCodewords) {
            var v = 0
            for (k in 0 until 8) v = (v shl 1) or bits[i + k]
            cw[idx++] = v
            i += 8
        }
        val pad = intArrayOf(0xEC, 0x11)
        var pIdx = 0
        while (idx < totalCodewords) cw[idx++] = pad[(pIdx++) % 2]

        val ec = rsCompute(cw, ecCodewords)
        val allBytes = IntArray(cw.size + ec.size)
        System.arraycopy(cw, 0, allBytes, 0, cw.size)
        System.arraycopy(ec, 0, allBytes, cw.size, ec.size)

        val n = 17 + version * 4
        val mod = Array(n) { IntArray(n) { -1 } } // -1=empty, 0=white, 1=black
        val isFunc = Array(n) { BooleanArray(n) }

        fun setFunc(r: Int, c: Int, black: Boolean) {
            if (r in 0 until n && c in 0 until n) {
                mod[r][c] = if (black) 1 else 0
                isFunc[r][c] = true
            }
        }
        fun drawFinder(tr: Int, tc: Int) {
            for (r in -1..7) for (c in -1..7) {
                val inside = r in 0..6 && c in 0..6
                val black = inside && (r == 0 || r == 6 || c == 0 || c == 6 || (r in 2..4 && c in 2..4))
                setFunc(tr + r, tc + c, black)
            }
        }
        drawFinder(0, 0)
        drawFinder(0, n - 7)
        drawFinder(n - 7, 0)
        // Timing patterns
        for (k in 8 until n - 8) {
            setFunc(6, k, k % 2 == 0)
            setFunc(k, 6, k % 2 == 0)
        }
        // Alignment pattern for V2..V4
        if (version >= 2) {
            val pos = n - 7
            for (r in -2..2) for (c in -2..2) {
                setFunc(pos + r, pos + c, maxOf(abs(r), abs(c)) != 1)
            }
        }
        // Dark module
        setFunc(4 * version + 9, 8, true)
        // Reserve format info (Level L=01, Mask 0=000 -> 15-bit format string 0x77C4)
        val fmtBits = 0x77C4
        for (k in 0..5) setFunc(8, k, ((fmtBits shr (14 - k)) and 1) == 1)
        setFunc(8, 7, ((fmtBits shr 8) and 1) == 1)
        setFunc(8, 8, ((fmtBits shr 7) and 1) == 1)
        setFunc(7, 8, ((fmtBits shr 6) and 1) == 1)
        for (k in 0..5) setFunc(5 - k, 8, ((fmtBits shr (5 - k)) and 1) == 1)
        for (k in 0..6) setFunc(n - 1 - k, 8, ((fmtBits shr (14 - k)) and 1) == 1)
        for (k in 0..7) setFunc(8, n - 8 + k, ((fmtBits shr (7 - k)) and 1) == 1)

        // Place data bits with Mask 0 ((r + c) % 2 == 0)
        var bitPos = 0
        val totalBits = allBytes.size * 8
        var col = n - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col--
            for (step in 0 until n) {
                val r = if (upward) n - 1 - step else step
                for (dx in 0..1) {
                    val c = col - dx
                    if (!isFunc[r][c]) {
                        val rawBit = if (bitPos < totalBits) ((allBytes[bitPos / 8] shr (7 - (bitPos % 8))) and 1) else 0
                        bitPos++
                        val masked = if ((r + c) % 2 == 0) rawBit xor 1 else rawBit
                        mod[r][c] = masked
                    }
                }
            }
            col -= 2
            upward = !upward
        }

        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply { color = Color.BLACK }
        val quiet = 2
        val cell = sizePx.toFloat() / (n + quiet * 2)
        for (r in 0 until n) for (c in 0 until n) {
            if (mod[r][c] == 1) {
                val x = (c + quiet) * cell
                val y = (r + quiet) * cell
                canvas.drawRect(x, y, x + cell + 0.5f, y + cell + 0.5f, paint)
            }
        }
        return bmp
    }

    private fun gfMul(a: Int, b: Int): Int {
        var x = a; var y = b; var r = 0
        while (y > 0) {
            if ((y and 1) != 0) r = r xor x
            x = x shl 1
            if ((x and 0x100) != 0) x = x xor 0x11D
            y = y shr 1
        }
        return r
    }

    private fun rsCompute(data: IntArray, ecCount: Int): IntArray {
        var gen = intArrayOf(1)
        var root = 1
        for (i in 0 until ecCount) {
            val next = IntArray(gen.size + 1)
            for (j in gen.indices) {
                next[j] = next[j] xor gen[j]
                next[j + 1] = next[j + 1] xor gfMul(gen[j], root)
            }
            gen = next
            root = gfMul(root, 2)
        }
        val rem = IntArray(ecCount)
        for (b in data) {
            val factor = b xor rem[0]
            System.arraycopy(rem, 1, rem, 0, ecCount - 1)
            rem[ecCount - 1] = 0
            for (j in 0 until ecCount) {
                rem[j] = rem[j] xor gfMul(gen[j + 1], factor)
            }
        }
        return rem
    }

    private class MagNeedleGaugeView(ctx: Context) : View(ctx) {
        private var valueUt = 0f
        private var alert = false
        private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = UiKit.dp(ctx, 10).toFloat()
            strokeCap = Paint.Cap.ROUND
        }
        private val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = UiKit.dp(ctx, 3).toFloat()
            strokeCap = Paint.Cap.ROUND
        }
        private val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            textSize = UiKit.dp(ctx, 18).toFloat()
        }
        fun setValue(ut: Float, isAlert: Boolean) { valueUt = ut; alert = isAlert; invalidate() }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val r = min(cx - 24f, height - 32f)
            val cy = height - 16f
            val rect = RectF(cx - r, cy - r, cx + r, cy + r)
            arcPaint.color = UiKit.tileColor(context)
            canvas.drawArc(rect, 180f, 180f, false, arcPaint)
            val frac = (valueUt / 150f).coerceIn(0f, 1f)
            val col = if (alert) UiKit.red() else if (frac > 0.45f) UiKit.amber() else UiKit.accentPrimary(context)
            arcPaint.color = col
            canvas.drawArc(rect, 180f, 180f * frac, false, arcPaint)
            val ang = Math.toRadians(180.0 + 180.0 * frac)
            needlePaint.color = col
            canvas.drawLine(cx, cy, cx + (r * 0.78f * cos(ang)).toFloat(), cy + (r * 0.78f * sin(ang)).toFloat(), needlePaint)
            txtPaint.color = col
            canvas.drawText(String.format(Locale.US, "%.1f μT", valueUt), cx, cy - r * 0.25f, txtPaint)
        }
    }

    private class BullseyeLevelView(ctx: Context) : View(ctx) {
        private var pitch = 0f
        private var roll = 0f
        private var isLevel = false
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        private val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun setAngles(p: Float, r: Float, level: Boolean) { pitch = p; roll = r; isLevel = level; invalidate() }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val r = min(cx, cy) - UiKit.dp(context, 10)
            ringPaint.color = if (isLevel) UiKit.green() else UiKit.borderColor(context)
            canvas.drawCircle(cx, cy, r, ringPaint)
            canvas.drawCircle(cx, cy, r * 0.5f, ringPaint)
            canvas.drawCircle(cx, cy, r * 0.16f, ringPaint)
            canvas.drawLine(cx - r, cy, cx + r, cy, ringPaint)
            canvas.drawLine(cx, cy - r, cx, cy + r, ringPaint)
            val dx = (roll / 45f).coerceIn(-1f, 1f) * (r * 0.8f)
            val dy = (pitch / 45f).coerceIn(-1f, 1f) * (r * 0.8f)
            bubblePaint.color = if (isLevel) UiKit.green() else UiKit.accentPrimary(context)
            canvas.drawCircle(cx + dx, cy + dy, UiKit.dp(context, 12).toFloat(), bubblePaint)
        }
    }
}
