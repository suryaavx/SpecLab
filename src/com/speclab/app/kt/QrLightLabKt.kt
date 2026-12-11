package com.speclab.app.kt

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.ReportContentProvider
import com.speclab.app.UiKit
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.log2

object QrLightLabKt {

    private var sensorMgr: SensorManager? = null
    private var luxListener: SensorEventListener? = null
    private val morseRunning = AtomicBoolean(false)

    private val morseMap = mapOf(
        'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..", 'E' to ".",
        'F' to "..-.", 'G' to "--.", 'H' to "....", 'I' to "..", 'J' to ".---",
        'K' to "-.-", 'L' to ".-..", 'M' to "--", 'N' to "-.", 'O' to "---",
        'P' to ".--.", 'Q' to "--.-", 'R' to ".-.", 'S' to "...", 'T' to "-",
        'U' to "..-", 'V' to "...-", 'W' to ".--", 'X' to "-..-", 'Y' to "-.--",
        'Z' to "--..", '0' to "-----", '1' to ".----", '2' to "..---", '3' to "...--",
        '4' to "....-", '5' to ".....", '6' to "-....", '7' to "--...", '8' to "---..",
        '9' to "----."
    )

    @JvmStatic
    fun stopAll() {
        morseRunning.set(false)
        try {
            luxListener?.let { sensorMgr?.unregisterListener(it) }
        } catch (_: Throwable) {}
        luxListener = null
    }

    @JvmStatic
    fun buildQrLightView(activity: Activity): View {
        stopAll()
        val root = LinearLayout(activity)
        root.orientation = LinearLayout.VERTICAL

        // 1. Offline QR Code Studio (URL / Wi-Fi / UPI / Text)
        val qrCard = UiKit.card(activity, UiKit.accentPrimary(activity))
        qrCard.addView(UiKit.cardTitle(activity, "OFFLINE QR CODE STUDIO", UiKit.accentPrimary(activity)))

        val qrEt = EditText(activity).apply {
            hint = "Enter URL, text, WIFI:T:WPA;S:Name;P:Pass;; or upi://pay?pa=..."
            setText("https://github.com/suryaavx/SpecLab")
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            val p = UiKit.dp(activity, 10)
            setPadding(p, p, p, p)
            background = UiKit.roundedRect(UiKit.bgColor(activity), UiKit.borderColor(activity), 10, 1, activity)
        }
        qrCard.addView(qrEt)

        val qrImg = ImageView(activity).apply {
            val sz = UiKit.dp(activity, 210)
            val lp = LinearLayout.LayoutParams(sz, sz)
            lp.gravity = Gravity.CENTER_HORIZONTAL
            lp.topMargin = UiKit.dp(activity, 10)
            lp.bottomMargin = UiKit.dp(activity, 8)
            layoutParams = lp
            setBackgroundColor(Color.WHITE)
            setPadding(UiKit.dp(activity, 10), UiKit.dp(activity, 10), UiKit.dp(activity, 10), UiKit.dp(activity, 10))
        }
        qrCard.addView(qrImg)

        var lastBmp: Bitmap? = null
        fun renderQr() {
            val txt = qrEt.text.toString().trim()
            if (txt.isEmpty()) return
            try {
                val bmp = MiniQrEncoder.encodeToBitmap(txt, 420)
                lastBmp = bmp
                qrImg.setImageBitmap(bmp)
            } catch (t: Throwable) {
                Toast.makeText(activity, "QR limit (~62 chars max): ${t.message}", Toast.LENGTH_SHORT).show()
            }
        }
        renderQr()

        qrCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Generate QR", UiKit.green()) { renderQr() },
            UiKit.neonButton(activity, "UPI Preset", UiKit.amber()) {
                qrEt.setText("upi://pay?pa=name@upi&pn=SpecLab&cu=INR")
                renderQr()
            },
            UiKit.neonButton(activity, "Share PNG", UiKit.accentPrimary(activity)) {
                val bmp = lastBmp ?: return@neonButton
                try {
                    val f = File(activity.cacheDir, "speclab_qr.png")
                    FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    val uri = ReportContentProvider.getUriForFile(f)
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    activity.startActivity(Intent.createChooser(share, "Share QR Code"))
                } catch (t: Throwable) {
                    Toast.makeText(activity, "Share failed: ${t.message}", Toast.LENGTH_SHORT).show()
                }
            }
        ))
        root.addView(qrCard)

        // 2. Live Lux Meter & Camera EV Exposure Guide
        val luxCard = UiKit.card(activity, UiKit.amber())
        luxCard.addView(UiKit.cardTitle(activity, "AMBIENT LIGHT (LUX) & EV GUIDE", UiKit.amber()))
        val luxBig = TextView(activity).apply {
            text = "0 lx"
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(UiKit.amber())
        }
        val luxSub = TextView(activity).apply {
            text = "Reading ambient light sensor..."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
        }
        luxCard.addView(luxBig)
        luxCard.addView(luxSub)

        val sm = activity.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        sensorMgr = sm
        val lightSensor = sm?.getDefaultSensor(Sensor.TYPE_LIGHT)
        if (lightSensor != null) {
            val l = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (!luxBig.isAttachedToWindow) { stopAll(); return }
                    val lx = event.values[0].coerceAtLeast(0f)
                    val ev100 = if (lx > 0.1f) log2(lx / 2.5f) else 0f
                    val env = when {
                        lx < 10f -> "Dark / Dim Room"
                        lx < 150f -> "Indoor Living Room"
                        lx < 500f -> "Bright Office / Desk"
                        lx < 5000f -> "Overcast Daylight"
                        else -> "Direct Sunlight"
                    }
                    val cam = when {
                        lx < 50f -> "ISO 1600 • 1/30s • f/1.8"
                        lx < 400f -> "ISO 400 • 1/60s • f/1.8"
                        lx < 3000f -> "ISO 100 • 1/250s • f/2.0"
                        else -> "ISO 100 • 1/2000s • f/2.2"
                    }
                    luxBig.text = String.format(Locale.US, "%.0f lx", lx)
                    luxSub.text = String.format(Locale.US, "%s  •  EV100: %.1f\nPhoto Guide: %s", env, ev100, cam)
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            luxListener = l
            sm.registerListener(l, lightSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            luxSub.text = "No hardware ambient light sensor on this device."
        }
        root.addView(luxCard)

        // 3. Morse Code Flashlight & Audio Transmitter
        val morseCard = UiKit.card(activity, UiKit.green())
        morseCard.addView(UiKit.cardTitle(activity, "MORSE CODE TRANSMITTER (FLASH / AUDIO)", UiKit.green()))
        val mEt = EditText(activity).apply {
            hint = "Type message (e.g. SOS or HELLO)"
            setText("SOS")
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            val p = UiKit.dp(activity, 10)
            setPadding(p, p, p, p)
            background = UiKit.roundedRect(UiKit.bgColor(activity), UiKit.borderColor(activity), 10, 1, activity)
        }
        val mPreview = TextView(activity).apply {
            text = "Morse: ... --- ..."
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(UiKit.green())
            setPadding(0, UiKit.dp(activity, 6), 0, UiKit.dp(activity, 6))
        }
        morseCard.addView(mEt)
        morseCard.addView(mPreview)

        fun toMorse(s: String): String = s.uppercase(Locale.US).mapNotNull { ch ->
            if (ch == ' ') "/" else morseMap[ch]
        }.joinToString(" ")

        fun transmit(useFlash: Boolean) {
            morseRunning.set(false)
            val code = toMorse(mEt.text.toString())
            mPreview.text = "Morse: $code"
            if (code.isEmpty()) return
            morseRunning.set(true)
            Thread {
                val cm = if (useFlash && Build.VERSION.SDK_INT >= 23) activity.getSystemService(Context.CAMERA_SERVICE) as? CameraManager else null
                val camId = if (cm != null && Build.VERSION.SDK_INT >= 23) findFlashCameraId(cm) else null
                val tg = if (!useFlash) try { ToneGenerator(AudioManager.STREAM_MUSIC, 80) } catch (_: Throwable) { null } else null
                val unit = 140L
                try {
                    for (ch in code) {
                        if (!morseRunning.get()) break
                        when (ch) {
                            '.' -> {
                                signalOn(cm, camId, tg, unit)
                                Thread.sleep(unit)
                                signalOff(cm, camId)
                                Thread.sleep(unit)
                            }
                            '-' -> {
                                signalOn(cm, camId, tg, unit * 3)
                                Thread.sleep(unit * 3)
                                signalOff(cm, camId)
                                Thread.sleep(unit)
                            }
                            ' ' -> Thread.sleep(unit * 2)
                            '/' -> Thread.sleep(unit * 4)
                        }
                    }
                } catch (_: Throwable) {
                } finally {
                    signalOff(cm, camId)
                    try { tg?.release() } catch (_: Throwable) {}
                    morseRunning.set(false)
                }
            }.start()
        }

        morseCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Send Flash", UiKit.amber()) { transmit(true) },
            UiKit.neonButton(activity, "Send Audio", UiKit.green()) { transmit(false) },
            UiKit.neonButton(activity, "Stop", UiKit.red()) { morseRunning.set(false) }
        ))
        root.addView(morseCard)

        return root
    }

    private fun findFlashCameraId(cm: CameraManager): String? {
        return try {
            cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Throwable) { null }
    }

    private fun signalOn(cm: CameraManager?, camId: String?, tg: ToneGenerator?, ms: Long) {
        try {
            if (cm != null && camId != null && Build.VERSION.SDK_INT >= 23) cm.setTorchMode(camId, true)
            tg?.startTone(ToneGenerator.TONE_DTMF_1, ms.toInt())
        } catch (_: Throwable) {}
    }

    private fun signalOff(cm: CameraManager?, camId: String?) {
        try {
            if (cm != null && camId != null && Build.VERSION.SDK_INT >= 23) cm.setTorchMode(camId, false)
        } catch (_: Throwable) {}
    }

    /**
     * Compact 100% offline QR Code Version 1–4 Byte-Mode Encoder (EC Level M)
     */
    private object MiniQrEncoder {
        // Version 1..4 Level M: (totalDataCodewords, ecCodewordsPerBlock, numBlocks, alignCenter)
        private val specs = arrayOf(
            intArrayOf(16, 10, 1, 0),  // V1 (21x21) max 14 bytes
            intArrayOf(28, 16, 1, 18), // V2 (25x25) max 26 bytes
            intArrayOf(44, 26, 1, 22), // V3 (29x29) max 42 bytes
            intArrayOf(64, 18, 2, 26)  // V4 (33x33) max 62 bytes
        )

        fun encodeToBitmap(text: String, pixelSize: Int): Bitmap {
            val data = text.toByteArray(Charsets.UTF_8)
            val verIdx = specs.indexOfFirst { data.size <= it[0] - 2 }
            require(verIdx >= 0) { "Max 62 bytes" }
            val ver = verIdx + 1
            val size = 17 + ver * 4
            val spec = specs[verIdx]
            val dataCw = spec[0]
            val ecPerBlk = spec[1]
            val blocks = spec[2]
            val align = spec[3]

            // Build bit stream: Byte mode (0100), 8-bit length, payload, terminator, pad
            val bits = ArrayList<Int>()
            fun pushBits(v: Int, len: Int) {
                for (i in len - 1 downTo 0) bits.add((v ushr i) and 1)
            }
            pushBits(0b0100, 4)
            pushBits(data.size, 8)
            for (b in data) pushBits(b.toInt() and 0xFF, 8)
            val capBits = dataCw * 8
            pushBits(0, (capBits - bits.size).coerceAtMost(4))
            while (bits.size % 8 != 0) bits.add(0)
            var padIdx = 0
            while (bits.size < capBits) {
                pushBits(if (padIdx % 2 == 0) 0xEC else 0x11, 8)
                padIdx++
            }

            val cw = IntArray(dataCw) { i ->
                var v = 0
                for (b in 0 until 8) v = (v shl 1) or bits[i * 8 + b]
                v
            }

            // Reed-Solomon per block + interleave
            val blkLen = dataCw / blocks
            val dataBlocks = Array(blocks) { b -> cw.copyOfRange(b * blkLen, (b + 1) * blkLen) }
            val ecBlocks = Array(blocks) { b -> rsRemainder(dataBlocks[b], ecPerBlk) }
            val finalCw = ArrayList<Int>()
            for (i in 0 until blkLen) for (b in 0 until blocks) finalCw.add(dataBlocks[b][i])
            for (i in 0 until ecPerBlk) for (b in 0 until blocks) finalCw.add(ecBlocks[b][i])

            // Matrix setup
            val mat = Array(size) { BooleanArray(size) }
            val isFunc = Array(size) { BooleanArray(size) }
            fun setFunc(x: Int, y: Int, dark: Boolean) {
                mat[y][x] = dark; isFunc[y][x] = true
            }
            fun drawFinder(ox: Int, oy: Int) {
                for (dy in -1..7) for (dx in -1..7) {
                    val xx = ox + dx; val yy = oy + dy
                    if (xx in 0 until size && yy in 0 until size) {
                        val d = (dx in 0..6 && dy in 0..6) &&
                                (dx == 0 || dx == 6 || dy == 0 || dy == 6 || (dx in 2..4 && dy in 2..4))
                        setFunc(xx, yy, d)
                    }
                }
            }
            drawFinder(0, 0)
            drawFinder(size - 7, 0)
            drawFinder(0, size - 7)
            for (i in 8 until size - 8) {
                setFunc(i, 6, i % 2 == 0)
                setFunc(6, i, i % 2 == 0)
            }
            if (align > 0) {
                for (dy in -2..2) for (dx in -2..2) {
                    val d = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy)) != 1
                    setFunc(align + dx, align + dy, d)
                }
            }
            setFunc(8, size - 8, true) // Dark module
            // Reserve format info cells
            for (i in 0..8) {
                if (i != 6) { isFunc[8][i] = true; isFunc[i][8] = true }
            }
            for (i in 0..7) isFunc[8][size - 1 - i] = true
            for (i in 0..6) isFunc[size - 1 - i][8] = true

            // Place data bits (zigzag) + mask 0 ((x+y)%2==0)
            var bitIdx = 0
            var upward = true
            var col = size - 1
            while (col >= 1) {
                if (col == 6) col--
                for (step in 0 until size) {
                    val row = if (upward) size - 1 - step else step
                    for (dc in 0..1) {
                        val x = col - dc
                        if (!isFunc[row][x]) {
                            val bit = if (bitIdx < finalCw.size * 8) {
                                (finalCw[bitIdx / 8] ushr (7 - (bitIdx % 8))) and 1
                            } else 0
                            bitIdx++
                            val mask = ((row + x) % 2 == 0)
                            mat[row][x] = (bit == 1) xor mask
                        }
                    }
                }
                upward = !upward
                col -= 2
            }

            // Format info for Level M (00) + Mask 0 (000) -> 15-bit BCH + XOR 0x5412 = 0x5412
            val fmt = 0x5412
            val fBits = BooleanArray(15) { i -> ((fmt ushr i) and 1) == 1 }
            for (i in 0..5) mat[i][8] = fBits[i]
            mat[7][8] = fBits[6]; mat[8][8] = fBits[7]; mat[8][7] = fBits[8]
            for (i in 9..14) mat[8][14 - i] = fBits[i]
            for (i in 0..7) mat[8][size - 1 - i] = fBits[i]
            for (i in 8..14) mat[size - 15 + i][8] = fBits[i]

            val scale = (pixelSize / (size + 4)).coerceAtLeast(4)
            val bmpSize = (size + 4) * scale
            val bmp = Bitmap.createBitmap(bmpSize, bmpSize, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(Color.WHITE)
            for (y in 0 until size) {
                for (x in 0 until size) {
                    if (mat[y][x]) {
                        val px = (x + 2) * scale
                        val py = (y + 2) * scale
                        for (dy in 0 until scale) for (dx in 0 until scale) {
                            bmp.setPixel(px + dx, py + dy, Color.BLACK)
                        }
                    }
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
                y = y ushr 1
            }
            return r
        }

        private fun rsRemainder(data: IntArray, degree: Int): IntArray {
            var gen = intArrayOf(1)
            var root = 1
            for (i in 0 until degree) {
                val next = IntArray(gen.size + 1)
                for (j in gen.indices) {
                    next[j] = next[j] xor gen[j]
                    next[j + 1] = next[j + 1] xor gfMul(gen[j], root)
                }
                gen = next
                root = gfMul(root, 2)
            }
            val rem = IntArray(degree)
            for (b in data) {
                val factor = b xor rem[0]
                System.arraycopy(rem, 1, rem, 0, degree - 1)
                rem[degree - 1] = 0
                for (j in 0 until degree) {
                    rem[j] = rem[j] xor gfMul(gen[j + 1], factor)
                }
            }
            return rem
        }
    }
}
