package com.speclab.app.kt

import android.app.Activity
import android.app.Dialog
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.MediaPlayer
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.UiKit

object StudioCalibrationKt {

    private var player: MediaPlayer? = null
    private var playingTrack: String? = null

    @JvmStatic
    fun stopAll() {
        try {
            player?.stop()
            player?.release()
        } catch (_: Throwable) {}
        player = null
        playingTrack = null
    }

    @JvmStatic
    fun buildStudioCalibrationView(activity: Activity): View {
        stopAll()
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()
        val amber = UiKit.amber()

        // 1. Studio Lossless Audio Calibration Pack (44.1 kHz 16-bit PCM WAV)
        val audioCard = UiKit.card(activity, accent)
        audioCard.addView(UiKit.cardTitle(activity, "STUDIO LOSSLESS AUDIO CALIBRATION (44.1 kHz WAV)", accent))
        val audioStatus = TextView(activity).apply {
            text = "4 uncompressed 16-bit stereo reference tracks bundled offline for speaker, DAC, and headphone testing."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        audioCard.addView(audioStatus)

        fun playAssetWav(assetFile: String, label: String) {
            stopAll()
            try {
                val afd = activity.assets.openFd("calibration/$assetFile")
                val mp = MediaPlayer()
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                mp.setOnCompletionListener {
                    playingTrack = null
                    audioStatus.text = "Finished: $label"
                    audioStatus.setTextColor(green)
                }
                mp.prepare()
                mp.start()
                player = mp
                playingTrack = label
                audioStatus.text = "Playing lossless WAV: $label"
                audioStatus.setTextColor(amber)
            } catch (t: Throwable) {
                audioStatus.text = "Audio error: ${t.message}"
                audioStatus.setTextColor(UiKit.red())
            }
        }

        audioCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "20Hz–20kHz Sweep", accent) {
                playAssetWav("sweep_20hz_20khz.wav", "20 Hz – 20 kHz Log Frequency Sweep (12s)")
            },
            UiKit.neonButton(activity, "Studio Pink Noise", sec) {
                playAssetWav("pink_noise_ref.wav", "Voss-McCartney -3dB/oct Pink Noise (12s)")
            }
        ))
        audioCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Stereo L/R & Phase", green) {
                playAssetWav("stereo_imaging_lr.wav", "Left → Right → In-Phase → Out-of-Phase (12s)")
            },
            UiKit.neonButton(activity, "Sub-Bass 30–120Hz", amber) {
                playAssetWav("subbass_30_120hz.wav", "Stepped Sub-Bass 30–120 Hz Excursion (14s)")
            }
        ))
        audioCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Stop Audio Playback", UiKit.red()) {
                stopAll()
                audioStatus.text = "Playback stopped."
                audioStatus.setTextColor(UiKit.textSecondary(activity))
            }
        ))
        root.addView(audioCard)

        // 2. 4K Ultra-HD Display Calibration Patterns (3840x2160 PNG)
        val dispCard = UiKit.card(activity, green)
        dispCard.addView(UiKit.cardTitle(activity, "4K ULTRA-HD DISPLAY CALIBRATION PATTERNS", green))
        val dispDesc = TextView(activity).apply {
            text = "True 3840×2160 lossless reference patterns rendered edge-to-edge fullscreen for OLED uniformity, color banding, and sharpness inspection."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        dispCard.addView(dispDesc)

        dispCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "4K Gray & Near-Black", accent) {
                showFullscreen4kPattern(activity, "oled_4k_gray_ramp.png", "4K Grayscale (16-Step) + Near-Black OLED Uniformity")
            },
            UiKit.neonButton(activity, "4K Color Banding", sec) {
                showFullscreen4kPattern(activity, "oled_4k_color_gamut.png", "4K RGBW Gradient Banding & Gamut Test")
            }
        ))
        dispCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "4K Sharpness Reticle", green) {
                showFullscreen4kPattern(activity, "oled_4k_sharpness_grid.png", "4K Subpixel Sharpness & Overscan Grid")
            }
        ))
        root.addView(dispCard)

        return root
    }

    private fun showFullscreen4kPattern(activity: Activity, assetName: String, caption: String) {
        try {
            val dlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
            val w = dlg.window
            if (w != null) {
                w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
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

            val frame = FrameLayout(activity).apply { setBackgroundColor(Color.BLACK) }
            val bmp = activity.assets.open("calibration/$assetName").use { BitmapFactory.decodeStream(it) }
            val iv = ImageView(activity).apply {
                setImageBitmap(bmp)
                scaleType = ImageView.ScaleType.FIT_XY
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
            frame.addView(iv)

            val hud = TextView(activity).apply {
                text = "$caption  •  Tap to close"
                setTextColor(Color.WHITE)
                textSize = 11.5f
                setPadding(UiKit.dp(activity, 14), UiKit.dp(activity, 8), UiKit.dp(activity, 14), UiKit.dp(activity, 8))
                setBackgroundColor(Color.argb(170, 8, 12, 22))
                val lp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
                lp.bottomMargin = UiKit.dp(activity, 26)
                layoutParams = lp
            }
            frame.addView(hud)
            frame.setOnClickListener {
                dlg.dismiss()
                bmp?.recycle()
            }

            dlg.setContentView(frame)
            dlg.show()
            if (Build.VERSION.SDK_INT >= 30) {
                w?.insetsController?.let {
                    it.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                    it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                }
            }
        } catch (t: Throwable) {
            Toast.makeText(activity, "Pattern error: ${t.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
