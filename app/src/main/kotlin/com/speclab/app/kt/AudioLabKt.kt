package com.speclab.app.kt

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.UiKit
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object AudioLabKt {
    private val handler = Handler(Looper.getMainLooper())
    private val meterRunning = AtomicBoolean(false)
    private val ejectRunning = AtomicBoolean(false)
    private val toneRunning = AtomicBoolean(false)
    @Volatile private var toneFreqHz: Double = 440.0
    @Volatile private var toneSquareWave: Boolean = false

    @JvmStatic
    fun stopAll() {
        meterRunning.set(false)
        ejectRunning.set(false)
        toneRunning.set(false)
    }

    @JvmStatic
    fun buildAudioLabView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)

        // 1. LIVE SOUND METER (dB SPL + GRAPH)
        val meterCard = UiKit.card(activity, accent)
        meterCard.addView(UiKit.cardTitle(activity, "SOUND METER (LIVE dB SPL)", accent))

        val dbReadout = TextView(activity).apply {
            text = "0.0 dB"
            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accent)
            gravity = Gravity.CENTER
        }
        val dbClass = TextView(activity).apply {
            text = "Tap Start to measure ambient noise level"
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        val dbStats = TextView(activity).apply {
            text = "Min: -- dB   |   Avg: -- dB   |   Peak: -- dB"
            textSize = 12f
            setTextColor(UiKit.textPrimary(activity))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, UiKit.dp(activity, 6))
        }
        val dbGraph = DbWaveformView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 110)).apply {
                bottomMargin = UiKit.dp(activity, 8)
            }
        }
        meterCard.addView(dbReadout)
        meterCard.addView(dbClass)
        meterCard.addView(dbStats)
        meterCard.addView(dbGraph)

        lateinit var meterBtn: TextView
        meterBtn = UiKit.neonButton(activity, if (meterRunning.get()) "Stop Sound Meter" else "Start Sound Meter", accent) {
            if (meterRunning.get()) {
                meterRunning.set(false)
                meterBtn.text = "Start Sound Meter"
            } else {
                startSoundMeter(activity, dbReadout, dbClass, dbStats, dbGraph, meterBtn)
            }
        }
        meterCard.addView(meterBtn)
        root.addView(meterCard)

        // 2. SPEAKER WATER EJECTOR & DUST CLEANER
        val ejectCard = UiKit.card(activity, UiKit.amber())
        ejectCard.addView(UiKit.cardTitle(activity, "SPEAKER WATER EJECTOR & DUST CLEANER", UiKit.amber()))
        val ejectStatus = TextView(activity).apply {
            text = "Plays tuned 145–210 Hz acoustic pulses with vibration bursts for 15s to expel water or dust from speaker grilles. Turn volume up."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        ejectCard.addView(ejectStatus)
        lateinit var ejectBtn: TextView
        ejectBtn = UiKit.neonButton(activity, "Run 15s Water Eject Cycle", UiKit.amber()) {
            if (ejectRunning.get()) {
                ejectRunning.set(false)
                ejectBtn.text = "Run 15s Water Eject Cycle"
                ejectStatus.text = "Water eject cycle stopped."
            } else {
                startWaterEject(activity, ejectStatus, ejectBtn)
            }
        }
        ejectCard.addView(ejectBtn)
        root.addView(ejectCard)

        // 3. PRECISION FREQUENCY & TONE GENERATOR
        val toneCard = UiKit.card(activity, sec)
        toneCard.addView(UiKit.cardTitle(activity, "FREQUENCY & TONE GENERATOR", sec))
        val freqLabel = TextView(activity).apply {
            text = "440 Hz  •  Sine Wave"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(sec)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, UiKit.dp(activity, 6))
        }
        toneCard.addView(freqLabel)

        val seek = SeekBar(activity).apply {
            max = 1000
            progress = 380 // ~440 Hz on log scale (20 Hz to 18,000 Hz)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val hz = 20.0 * Math.pow(900.0, p / 1000.0) // 20 Hz .. 18000 Hz
                    toneFreqHz = hz
                    freqLabel.text = String.format(Locale.US, "%.0f Hz  •  %s", hz, if (toneSquareWave) "Square Wave" else "Sine Wave")
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        toneCard.addView(seek)

        fun setPreset(hz: Double) {
            toneFreqHz = hz
            val p = (Math.log(hz / 20.0) / Math.log(900.0) * 1000.0).toInt().coerceIn(0, 1000)
            seek.progress = p
            freqLabel.text = String.format(Locale.US, "%.0f Hz  •  %s", hz, if (toneSquareWave) "Square Wave" else "Sine Wave")
        }

        toneCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "60 Hz", accent) { setPreset(60.0) },
            UiKit.neonButton(activity, "165 Hz", accent) { setPreset(165.0) },
            UiKit.neonButton(activity, "440 Hz", accent) { setPreset(440.0) },
            UiKit.neonButton(activity, "1 kHz", accent) { setPreset(1000.0) },
            UiKit.neonButton(activity, "12 kHz", accent) { setPreset(12000.0) }
        ))

        lateinit var waveBtn: TextView
        waveBtn = UiKit.neonButton(activity, "Wave: Sine", UiKit.textSecondary(activity)) {
            toneSquareWave = !toneSquareWave
            waveBtn.text = if (toneSquareWave) "Wave: Square" else "Wave: Sine"
            freqLabel.text = String.format(Locale.US, "%.0f Hz  •  %s", toneFreqHz, if (toneSquareWave) "Square Wave" else "Sine Wave")
        }
        lateinit var playBtn: TextView
        playBtn = UiKit.neonButton(activity, if (toneRunning.get()) "Stop Tone" else "Play Tone", sec) {
            if (toneRunning.get()) {
                toneRunning.set(false)
                playBtn.text = "Play Tone"
            } else {
                startToneGenerator(playBtn)
            }
        }
        toneCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "-10 Hz", UiKit.textSecondary(activity)) { setPreset((toneFreqHz - 10.0).coerceAtLeast(20.0)) },
            UiKit.neonButton(activity, "+10 Hz", UiKit.textSecondary(activity)) { setPreset((toneFreqHz + 10.0).coerceAtMost(18000.0)) }
        ))
        toneCard.addView(UiKit.buttonRow(activity, playBtn, waveBtn))
        root.addView(toneCard)

        // 4. AUDIO ROUTING & BLUETOOTH CODEC INSPECTOR
        val btCard = UiKit.card(activity, UiKit.green())
        btCard.addView(UiKit.cardTitle(activity, "AUDIO ROUTING & CAPABILITIES", UiKit.green()))
        val am = activity.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val pm = activity.packageManager
        val lowLat = pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_LOW_LATENCY)
        val proAudio = Build.VERSION.SDK_INT >= 23 && pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_PRO)
        val nativeSr = am?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE) ?: "48000"
        val framesBuf = am?.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER) ?: "N/A"
        btCard.addView(UiKit.kvRow(activity, "Native Sample Rate", "$nativeSr Hz"))
        btCard.addView(UiKit.kvRow(activity, "Optimal Buffer Size", "$framesBuf frames"))
        btCard.addView(UiKit.kvRow(activity, "Low-Latency Audio", if (lowLat) "Supported" else "Standard", if (lowLat) UiKit.green() else UiKit.textSecondary(activity)))
        btCard.addView(UiKit.kvRow(activity, "Pro Audio Pipeline", if (proAudio) "Supported" else "Standard", if (proAudio) UiKit.green() else UiKit.textSecondary(activity)))

        if (Build.VERSION.SDK_INT >= 23 && am != null) {
            val outs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            val labels = outs.mapNotNull { d ->
                val typeName = when (d.type) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Built-in Speaker"
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
                    AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset"
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "BT A2DP (${d.productName})"
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "BT SCO (${d.productName})"
                    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Audio (${d.productName})"
                    AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> "LE Audio (${d.productName})"
                    else -> null
                }
                if (typeName != null) {
                    val srs = d.sampleRates.takeIf { it.isNotEmpty() }?.joinToString("/") { "${it / 1000}k" } ?: "Auto"
                    "$typeName ($srs)"
                } else null
            }.distinct()
            btCard.addView(UiKit.kvRow(activity, "Active Outputs (${labels.size})", if (labels.isEmpty()) "Default" else labels.joinToString("\n")))
        }
        root.addView(btCard)

        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {}
            override fun onViewDetachedFromWindow(v: View) { stopAll() }
        })
        return root
    }

    private fun startSoundMeter(
        activity: Activity,
        dbReadout: TextView,
        dbClass: TextView,
        dbStats: TextView,
        dbGraph: DbWaveformView,
        btn: TextView
    ) {
        if (Build.VERSION.SDK_INT >= 23 && activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 201)
            Toast.makeText(activity, "Grant Microphone permission and tap Start again", Toast.LENGTH_SHORT).show()
            return
        }
        meterRunning.set(true)
        btn.text = "Stop Sound Meter"
        dbGraph.clear()

        Thread {
            var rec: AudioRecord? = null
            try {
                val sr = 16000
                val minBuf = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                rec = AudioRecord(MediaRecorder.AudioSource.MIC, sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, max(minBuf, 2048))
                if (rec.state != AudioRecord.STATE_INITIALIZED) {
                    handler.post {
                        dbClass.text = "Microphone is busy or unavailable"
                        btn.text = "Start Sound Meter"
                    }
                    meterRunning.set(false)
                    return@Thread
                }
                val buf = ShortArray(1024)
                rec.startRecording()
                var minDb = 999.0
                var maxDb = 0.0
                var sumDb = 0.0
                var count = 0
                while (meterRunning.get()) {
                    val n = rec.read(buf, 0, buf.size)
                    if (n > 0) {
                        var sum = 0.0
                        for (i in 0 until n) sum += buf[i].toDouble() * buf[i].toDouble()
                        val rms = sqrt(sum / n)
                        // Calibrated smartphone SPL estimate (reference ~94 dB at full-scale)
                        val db = if (rms > 1.0) (20.0 * log10(rms) + 12.0).coerceIn(18.0, 115.0) else 18.0
                        if (db < minDb) minDb = db
                        if (db > maxDb) maxDb = db
                        sumDb += db
                        count++
                        val avg = sumDb / count
                        val desc = when {
                            db < 35 -> "Quiet Room / Library"
                            db < 55 -> "Normal Conversation / Office"
                            db < 72 -> "Busy Street / Traffic"
                            db < 88 -> "Loud Machinery / Subway"
                            else -> "Very Loud — Hearing Risk"
                        }
                        val col = when {
                            db < 55 -> UiKit.green()
                            db < 75 -> UiKit.accentPrimary(activity)
                            db < 88 -> UiKit.amber()
                            else -> UiKit.red()
                        }
                        handler.post {
                            dbReadout.text = String.format(Locale.US, "%.1f dB", db)
                            dbReadout.setTextColor(col)
                            dbClass.text = desc
                            dbStats.text = String.format(Locale.US, "Min: %.1f dB   |   Avg: %.1f dB   |   Peak: %.1f dB", minDb, avg, maxDb)
                            dbGraph.addSample(db.toFloat(), col)
                        }
                    }
                    Thread.sleep(100)
                }
                try { rec.stop() } catch (_: Exception) {}
            } catch (e: Throwable) {
                handler.post { dbClass.text = "Sound meter error: ${e.message}" }
            } finally {
                try { rec?.release() } catch (_: Exception) {}
                meterRunning.set(false)
                handler.post { btn.text = "Start Sound Meter" }
            }
        }.start()
    }

    private fun startWaterEject(activity: Activity, status: TextView, btn: TextView) {
        toneRunning.set(false)
        ejectRunning.set(true)
        btn.text = "Stop Water Eject"
        Thread {
            var track: AudioTrack? = null
            try {
                val sr = 44100
                val chunkLen = sr / 10 // 100ms chunks
                val minBuf = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sr)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(max(minBuf, chunkLen * 4))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                track.play()
                val buf = ShortArray(chunkLen)
                @Suppress("DEPRECATION") val vib = activity.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                var phase = 0.0
                val totalSteps = 150 // 15 seconds
                for (step in 0 until totalSteps) {
                    if (!ejectRunning.get()) break
                    val cycle = step % 20
                    val freq = 145.0 + (65.0 * cycle / 20.0) // 145 -> 210 Hz sweep
                    val pulseGain = if (step % 5 == 4) 0.35 else 1.0
                    for (i in 0 until chunkLen) {
                        buf[i] = (sin(phase) * 28000.0 * pulseGain).toInt().toShort()
                        phase += 2.0 * PI * freq / sr
                        if (phase > 2.0 * PI) phase -= 2.0 * PI
                    }
                    track.write(buf, 0, chunkLen)
                    if (step % 10 == 0) {
                        val rem = (totalSteps - step) / 10
                        try {
                            if (vib != null && vib.hasVibrator()) {
                                if (Build.VERSION.SDK_INT >= 26) vib.vibrate(VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE))
                                else @Suppress("DEPRECATION") vib.vibrate(180)
                            }
                        } catch (_: Throwable) {}
                        handler.post {
                            status.text = String.format(Locale.US, "Ejecting... %.0f Hz pulse + vibration (%ds left)", freq, rem)
                        }
                    }
                }
                handler.post {
                    status.text = if (ejectRunning.get()) "Water eject cycle complete! Gently blot speaker grille." else "Water eject cycle stopped."
                }
            } catch (e: Throwable) {
                handler.post { status.text = "Audio error: ${e.message}" }
            } finally {
                try { track?.stop(); track?.release() } catch (_: Throwable) {}
                ejectRunning.set(false)
                handler.post { btn.text = "Run 15s Water Eject Cycle" }
            }
        }.start()
    }

    private fun startToneGenerator(btn: TextView) {
        ejectRunning.set(false)
        toneRunning.set(true)
        btn.text = "Stop Tone"
        Thread {
            var track: AudioTrack? = null
            try {
                val sr = 44100
                val chunk = 2048
                val minBuf = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sr)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(max(minBuf, chunk * 4))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                track.play()
                val buf = ShortArray(chunk)
                var phase = 0.0
                while (toneRunning.get()) {
                    val f = toneFreqHz
                    val sq = toneSquareWave
                    val step = 2.0 * PI * f / sr
                    for (i in 0 until chunk) {
                        val s = sin(phase)
                        val v = if (sq) (if (s >= 0) 14000.0 else -14000.0) else s * 20000.0
                        buf[i] = v.toInt().toShort()
                        phase += step
                        if (phase > 2.0 * PI) phase -= 2.0 * PI
                    }
                    track.write(buf, 0, chunk)
                }
            } catch (_: Throwable) {
            } finally {
                try { track?.stop(); track?.release() } catch (_: Throwable) {}
                toneRunning.set(false)
                handler.post { btn.text = "Play Tone" }
            }
        }.start()
    }

    private class DbWaveformView(ctx: Context) : View(ctx) {
        private val samples = ArrayList<Pair<Float, Int>>()
        private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = UiKit.dividerColor(ctx)
            strokeWidth = 1.5f
        }
        fun clear() { samples.clear(); invalidate() }
        fun addSample(db: Float, col: Int) {
            samples.add(Pair(db, col))
            if (samples.size > 48) samples.removeAt(0)
            invalidate()
        }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            for (i in 1..3) {
                val y = h * i / 4f
                canvas.drawLine(0f, y, w, y, gridPaint)
            }
            if (samples.isEmpty()) return
            val slot = w / 48f
            val barW = max(3f, slot * 0.65f)
            val startIdx = max(0, 48 - samples.size)
            for (i in samples.indices) {
                val (db, col) = samples[i]
                val frac = ((db - 15f) / 95f).coerceIn(0.05f, 1f)
                val bh = h * frac
                val x = (startIdx + i) * slot
                barPaint.color = col
                canvas.drawRoundRect(RectF(x, h - bh, x + barW, h), 4f, 4f, barPaint)
            }
        }
    }
}
