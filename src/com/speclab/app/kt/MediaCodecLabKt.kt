package com.speclab.app.kt

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaDrm
import android.os.Build
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.speclab.app.UiKit
import java.util.Locale
import java.util.UUID

object MediaCodecLabKt {

    private val WIDEVINE_UUID = UUID(-0x121074568629b532L, -0x5c37d8232ae2de13L)
    private val PLAYREADY_UUID = UUID(-0x65fb0f8667bfbd7aL, -0x546d19a41f77a06bL)
    private val CLEARKEY_UUID = UUID(-0x1d8e62a7567a4c37L, 0x781ab030af78d30eL)

    @JvmStatic
    fun buildMediaCodecView(activity: Activity): View {
        val root = LinearLayout(activity)
        root.orientation = LinearLayout.VERTICAL

        // 1. Widevine DRM & HDCP Inspector
        val drmCard = UiKit.card(activity, UiKit.green())
        drmCard.addView(UiKit.cardTitle(activity, "WIDEVINE DRM & HDCP INSPECTOR", UiKit.green()))
        populateDrmCard(activity, drmCard)
        root.addView(drmCard)

        // 2. Bluetooth & Audio Output Inspector
        val audioCard = UiKit.card(activity, UiKit.accentSecondary(activity))
        audioCard.addView(UiKit.cardTitle(activity, "AUDIO OUTPUTS & BLUETOOTH CODECS", UiKit.accentSecondary(activity)))
        val audioBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        audioCard.addView(audioBox)
        populateAudioOutputs(activity, audioBox)
        audioCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Refresh Audio Outputs", UiKit.accentSecondary(activity)) {
                populateAudioOutputs(activity, audioBox)
            }
        ))
        root.addView(audioCard)

        // 3. Hardware Video & Audio Codec Explorer
        val codecCard = UiKit.card(activity, UiKit.accentPrimary(activity))
        codecCard.addView(UiKit.cardTitle(activity, "HARDWARE & SOFTWARE CODEC EXPLORER", UiKit.accentPrimary(activity)))
        val summaryTv = TextView(activity).apply {
            setTextColor(UiKit.textSecondary(activity))
            textSize = 11.5f
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        codecCard.addView(summaryTv)

        val listBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        var filterMode = 0 // 0=Video HW, 1=Video SW, 2=Audio, 3=All

        fun renderCodecs() {
            listBox.removeAllViews()
            val allCodecs = try {
                MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.toList()
            } catch (_: Throwable) { emptyList() }

            var hwVideoCount = 0
            var swVideoCount = 0
            var audioCount = 0
            val filtered = ArrayList<MediaCodecInfo>()

            for (info in allCodecs) {
                val types = info.supportedTypes
                val isVideo = types.any { it.startsWith("video/", true) }
                val isAudio = types.any { it.startsWith("audio/", true) }
                val isHw = isHardwareCodec(info)
                if (isVideo && isHw) hwVideoCount++
                else if (isVideo) swVideoCount++
                if (isAudio) audioCount++

                val match = when (filterMode) {
                    0 -> isVideo && isHw
                    1 -> isVideo && !isHw
                    2 -> isAudio
                    else -> true
                }
                if (match) filtered.add(info)
            }

            summaryTv.text = "Total: ${allCodecs.size} codecs  •  Video HW: $hwVideoCount  •  Video SW: $swVideoCount  •  Audio: $audioCount"

            val cap = filtered.take(40)
            if (cap.isEmpty()) {
                val empty = TextView(activity).apply {
                    text = "No codecs matched this filter."
                    setTextColor(UiKit.textSecondary(activity))
                    textSize = 12f
                }
                listBox.addView(empty)
            } else {
                for (info in cap) {
                    val mime = info.supportedTypes.firstOrNull() ?: "unknown"
                    val isHw = isHardwareCodec(info)
                    val role = if (info.isEncoder) "ENC" else "DEC"
                    val hwTag = if (isHw) "HW" else "SW"
                    var detail = "$role • $hwTag • $mime"
                    try {
                        val caps = info.getCapabilitiesForType(mime)
                        val vc = caps.videoCapabilities
                        if (vc != null) {
                            val maxW = vc.supportedWidths.upper
                            val maxH = vc.supportedHeights.upper
                            val maxFps = try { vc.getSupportedFrameRatesFor(maxW.coerceAtMost(3840), maxH.coerceAtMost(2160)).upper.toInt() } catch (_: Throwable) { vc.supportedFrameRates.upper.toInt() }
                            detail += "\nMax: ${maxW}×${maxH} (up to ${maxFps} fps)"
                            val hdrFlags = ArrayList<String>()
                            for (pl in caps.profileLevels) {
                                if (mime.equals("video/hevc", true)) {
                                    if (pl.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10) hdrFlags.add("HDR10")
                                    if (Build.VERSION.SDK_INT >= 29 && pl.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10Plus) hdrFlags.add("HDR10+")
                                }
                                if (mime.equals("video/dolby-vision", true)) hdrFlags.add("Dolby Vision")
                                if (mime.equals("video/av01", true) && Build.VERSION.SDK_INT >= 29) {
                                    if (pl.profile == MediaCodecInfo.CodecProfileLevel.AV1ProfileMain10HDR10) hdrFlags.add("AV1 HDR10")
                                }
                            }
                            if (hdrFlags.isNotEmpty()) {
                                detail += " • " + hdrFlags.distinct().joinToString("/")
                            }
                        }
                    } catch (_: Throwable) {}

                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        val p = UiKit.dp(activity, 8)
                        setPadding(p, p, p, p)
                        background = UiKit.roundedRect(UiKit.bgColor(activity), UiKit.borderColor(activity), 10, 1, activity)
                        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                        lp.bottomMargin = UiKit.dp(activity, 6)
                        layoutParams = lp
                    }
                    val title = TextView(activity).apply {
                        text = info.name
                        textSize = 12f
                        typeface = Typeface.MONOSPACE
                        setTextColor(if (isHw) UiKit.green() else UiKit.textPrimary(activity))
                    }
                    val sub = TextView(activity).apply {
                        text = detail
                        textSize = 11f
                        setTextColor(UiKit.textSecondary(activity))
                    }
                    row.addView(title)
                    row.addView(sub)
                    listBox.addView(row)
                }
                if (filtered.size > 40) {
                    val more = TextView(activity).apply {
                        text = "+ ${filtered.size - 40} more codecs in this category"
                        textSize = 11f
                        setTextColor(UiKit.textSecondary(activity))
                    }
                    listBox.addView(more)
                }
            }
        }

        codecCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Video HW", UiKit.green()) { filterMode = 0; renderCodecs() },
            UiKit.neonButton(activity, "Video SW", UiKit.amber()) { filterMode = 1; renderCodecs() },
            UiKit.neonButton(activity, "Audio", UiKit.accentSecondary(activity)) { filterMode = 2; renderCodecs() },
            UiKit.neonButton(activity, "All", UiKit.accentPrimary(activity)) { filterMode = 3; renderCodecs() }
        ))
        codecCard.addView(listBox)
        renderCodecs()
        root.addView(codecCard)

        return root
    }

    private fun populateDrmCard(activity: Activity, card: LinearLayout) {
        var drm: MediaDrm? = null
        try {
            if (!MediaDrm.isCryptoSchemeSupported(WIDEVINE_UUID)) {
                card.addView(UiKit.kvRow(activity, "Widevine DRM", "Not Supported", UiKit.red()))
                return
            }
            drm = MediaDrm(WIDEVINE_UUID)
            val secLevel = safeDrmProp(drm, "securityLevel")
            val isL1 = secLevel.equals("L1", true)
            val hdcpMax = safeDrmProp(drm, "maxHdcpLevel")
            val hdcpConn = safeDrmProp(drm, "hdcpLevel")
            val sysId = safeDrmProp(drm, "systemId")
            val vendor = safeDrmProp(drm, "vendor")
            val version = safeDrmProp(drm, "version")
            val maxSess = safeDrmProp(drm, "maxNumberOfSessions")
            val algos = safeDrmProp(drm, "algorithms")

            card.addView(UiKit.buttonRow(activity,
                UiKit.kpiTile(activity, "Widevine Level", if (secLevel.isNotEmpty()) secLevel else "Unknown", if (isL1) UiKit.green() else UiKit.red()),
                UiKit.kpiTile(activity, "Max HDCP", if (hdcpMax.isNotEmpty()) hdcpMax else "N/A", UiKit.accentPrimary(activity))
            ))
            card.addView(UiKit.kvRow(activity, "Streaming Tier", if (isL1) "HD / 4K HDR Certified (L1)" else "SD Only — L3 Fallback", if (isL1) UiKit.green() else UiKit.red()))
            if (hdcpConn.isNotEmpty()) card.addView(UiKit.kvRow(activity, "Active HDCP Level", hdcpConn))
            if (sysId.isNotEmpty()) card.addView(UiKit.kvRow(activity, "System ID", sysId, UiKit.accentPrimary(activity)))
            if (vendor.isNotEmpty()) card.addView(UiKit.kvRow(activity, "Vendor / Version", "$vendor ($version)"))
            if (maxSess.isNotEmpty()) card.addView(UiKit.kvRow(activity, "Max DRM Sessions", maxSess))
            if (algos.isNotEmpty()) card.addView(UiKit.kvRow(activity, "Algorithms", algos))
        } catch (t: Throwable) {
            card.addView(UiKit.kvRow(activity, "Widevine Query Error", t.message ?: "Unavailable", UiKit.amber()))
        } finally {
            try {
                if (Build.VERSION.SDK_INT >= 28) drm?.close() else @Suppress("DEPRECATION") drm?.release()
            } catch (_: Throwable) {}
        }

        val pr = try { MediaDrm.isCryptoSchemeSupported(PLAYREADY_UUID) } catch (_: Throwable) { false }
        val ck = try { MediaDrm.isCryptoSchemeSupported(CLEARKEY_UUID) } catch (_: Throwable) { false }
        card.addView(UiKit.kvRow(activity, "Other DRM Schemes",
            "ClearKey: ${if (ck) "Yes" else "No"}  •  PlayReady: ${if (pr) "Yes" else "No"}"))
    }

    private fun safeDrmProp(drm: MediaDrm, key: String): String {
        return try { drm.getPropertyString(key) } catch (_: Throwable) { "" }
    }

    private fun populateAudioOutputs(activity: Activity, box: LinearLayout) {
        box.removeAllViews()
        val am = activity.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (am == null || Build.VERSION.SDK_INT < 23) {
            box.addView(UiKit.kvRow(activity, "Audio Output Inspector", "Requires Android 6.0+"))
            return
        }
        val outs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val outSr = am.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE) ?: "48000"
        val outFrames = am.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER) ?: "N/A"
        box.addView(UiKit.kvRow(activity, "Native Mixer Rate", "$outSr Hz  •  $outFrames frames/buf", UiKit.green()))

        var btFound = false
        for (d in outs) {
            val typeStr = when (d.type) {
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Built-in Speaker"
                AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
                AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset"
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> { btFound = true; "Bluetooth A2DP" }
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth SCO (Call)"
                AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB-C Audio / DAC"
                AudioDeviceInfo.TYPE_HDMI -> "HDMI / DisplayPort"
                else -> if (Build.VERSION.SDK_INT >= 31 && d.type == 26) { btFound = true; "Bluetooth LE Audio" } else null
            } ?: continue
            val rates = if (d.sampleRates.isNotEmpty()) d.sampleRates.joinToString(",") { "${it / 1000}k" } else "Auto"
            val encs = if (Build.VERSION.SDK_INT >= 24 && d.encodings.isNotEmpty()) {
                d.encodings.take(4).joinToString("/") { encName(it) }
            } else "PCM"
            val label = if (!d.productName.isNullOrBlank()) "$typeStr (${d.productName})" else typeStr
            box.addView(UiKit.kvRow(activity, label, "$rates Hz • $encs",
                if (d.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || d.type == AudioDeviceInfo.TYPE_USB_HEADSET) UiKit.green() else UiKit.textPrimary(activity)))
        }
        if (!btFound) {
            box.addView(UiKit.kvRow(activity, "Bluetooth A2DP Codec", "Connect BT earbuds to inspect active codec", UiKit.textSecondary(activity)))
        } else {
            val caps = readSysProp("persist.bluetooth.a2dp_offload.cap")
            if (caps.isNotEmpty()) {
                box.addView(UiKit.kvRow(activity, "BT Offload Codecs", caps.uppercase(Locale.US), UiKit.accentPrimary(activity)))
            }
        }
    }

    private fun encName(e: Int): String = when (e) {
        2 -> "PCM16"
        3 -> "PCM8"
        4 -> "Float"
        5 -> "AC3"
        6 -> "E-AC3"
        9 -> "MP3"
        10 -> "AAC"
        14 -> "Dolby"
        else -> "E$e"
    }

    private fun isHardwareCodec(info: MediaCodecInfo): Boolean {
        if (Build.VERSION.SDK_INT >= 29) return info.isHardwareAccelerated
        val n = info.name.lowercase(Locale.US)
        return !(n.startsWith("omx.google.") || n.startsWith("c2.android.") || n.contains(".sw."))
    }

    private fun readSysProp(prop: String): String {
        return try {
            val c = Class.forName("android.os.SystemProperties")
            val m = c.getMethod("get", String::class.java, String::class.java)
            (m.invoke(null, prop, "") as? String) ?: ""
        } catch (_: Throwable) { "" }
    }
}
