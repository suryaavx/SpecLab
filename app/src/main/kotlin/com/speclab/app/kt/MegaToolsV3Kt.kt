package com.speclab.app.kt

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.UiKit
import org.json.JSONArray
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.URL
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.io.RandomAccessFile
import java.util.Locale
import java.util.zip.ZipFile
import javax.net.ssl.HttpsURLConnection
import kotlin.math.log10
import kotlin.math.pow

object MegaToolsV3Kt {

    private val ui = Handler(Looper.getMainLooper())
    private var studioPlayer: MediaPlayer? = null

    @Volatile private var pciCache: List<Pair<String, String>>? = null
    @Volatile private var portCache: List<Triple<String, String, String>>? = null
    @Volatile private var btCache: List<Pair<String, String>>? = null

    @JvmStatic
    fun stopAll() {
        try {
            studioPlayer?.stop()
            studioPlayer?.release()
        } catch (_: Throwable) {}
        studioPlayer = null
    }

    // -------------------------------------------------------------------------
    // 1. PCI-SIG, IANA Ports & Bluetooth SIG Vendor Encyclopedia
    // -------------------------------------------------------------------------
    @JvmStatic
    fun buildPciBtDbView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()

        val hero = UiKit.card(activity, accent)
        hero.addView(UiKit.cardTitle(activity, "PCI-SIG, IANA PORTS & BLUETOOTH DB", accent))
        val kpiHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        hero.addView(kpiHost)

        var tabIdx = 0 // 0=PCI IDs, 1=IANA Ports, 2=BT Company IDs
        val tabHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        hero.addView(tabHost)

        val searchEt = EditText(activity).apply {
            hint = "Search PCI ID (10DE, NVIDIA), Port (443, ssh), or BT vendor (0x004C)..."
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 12.5f
            val p = UiKit.dp(activity, 10)
            setPadding(p, p, p, p)
            background = UiKit.roundedRect(UiKit.bgColor(activity), UiKit.borderColor(activity), 12, 1, activity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = UiKit.dp(activity, 8)
            }
        }
        hero.addView(searchEt)
        root.addView(hero)

        val resCard = UiKit.card(activity, sec)
        val hdrHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val resBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        resCard.addView(hdrHost)
        resCard.addView(resBox)
        root.addView(resCard)

        fun render() {
            val q = searchEt.text?.toString()?.trim()?.lowercase(Locale.US) ?: ""
            hdrHost.removeAllViews()
            resBox.removeAllViews()
            when (tabIdx) {
                0 -> {
                    val data = pciCache ?: emptyList()
                    val m = if (q.isEmpty()) data.take(35) else data.asSequence()
                        .filter { it.first.lowercase(Locale.US).contains(q) || it.second.lowercase(Locale.US).contains(q) }
                        .take(45).toList()
                    hdrHost.addView(UiKit.cardTitle(activity, "PCI-SIG HARDWARE REGISTRY (${m.size} / ${data.size})", sec))
                    for ((k, v) in m) resBox.addView(UiKit.kvRow(activity, k, v, accent))
                }
                1 -> {
                    val data = portCache ?: emptyList()
                    val m = if (q.isEmpty()) data.take(35) else data.asSequence()
                        .filter {
                            it.first.lowercase(Locale.US).contains(q) ||
                                it.second.lowercase(Locale.US).contains(q) ||
                                it.third.lowercase(Locale.US).contains(q)
                        }.take(45).toList()
                    hdrHost.addView(UiKit.cardTitle(activity, "IANA TCP/UDP PORT REGISTRY (${m.size} / ${data.size})", sec))
                    for ((port, svc, desc) in m) resBox.addView(UiKit.kvRow(activity, "Port $port ($svc)", desc, green))
                }
                else -> {
                    val data = btCache ?: emptyList()
                    val m = if (q.isEmpty()) data else data.filter {
                        it.first.lowercase(Locale.US).contains(q) || it.second.lowercase(Locale.US).contains(q)
                    }
                    hdrHost.addView(UiKit.cardTitle(activity, "BLUETOOTH SIG COMPANY IDS (${m.size})", sec))
                    for ((k, v) in m) resBox.addView(UiKit.kvRow(activity, k, v, accent))
                }
            }
            if (resBox.childCount == 0) resBox.addView(UiKit.kvRow(activity, "No Matches", "Try another hex ID, port number, or vendor."))
        }

        fun rebuildTabs() {
            tabHost.removeAllViews()
            tabHost.addView(UiKit.subLabel(activity, "Registry"))
            tabHost.addView(UiKit.segmentedControl(activity, arrayOf("PCI IDs", "IANA Ports", "BT SIG"), tabIdx, accent) { idx ->
                tabIdx = idx
                rebuildTabs()
                render()
            })
        }

        var pending: Runnable? = null
        searchEt.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                pending?.let { ui.removeCallbacks(it) }
                val r = Runnable { render() }
                pending = r
                ui.postDelayed(r, 150L)
            }
        })

        rebuildTabs()
        resBox.addView(UiKit.kvRow(activity, "Indexing", "Loading PCI-SIG, IANA Ports & Bluetooth SIG databases..."))

        Thread {
            if (pciCache == null) {
                val list = ArrayList<Pair<String, String>>(30000)
                try {
                    BufferedReader(InputStreamReader(activity.assets.open("databases/pci_ids.txt"))).use { br ->
                        var curV = ""
                        var line = br.readLine()
                        while (line != null) {
                            if (line.isNotEmpty() && !line.startsWith("#")) {
                                if (line.startsWith("\t") && !line.startsWith("\t\t") && curV.isNotEmpty()) {
                                    val t = line.trim()
                                    if (t.length > 6) list.add("$curV:${t.substring(0, 4).uppercase(Locale.US)}" to t.substring(4).trim())
                                } else if (!line.startsWith("\t") && line.length > 6 && line[0].isLetterOrDigit() && !line.startsWith("C ")) {
                                    curV = line.substring(0, 4).uppercase(Locale.US)
                                    list.add(curV to line.substring(4).trim())
                                }
                            }
                            line = br.readLine()
                        }
                    }
                } catch (_: Throwable) {}
                pciCache = list
            }
            if (portCache == null) {
                val list = ArrayList<Triple<String, String, String>>(12000)
                try {
                    BufferedReader(InputStreamReader(activity.assets.open("databases/iana_ports.csv"))).use { br ->
                        br.readLine() // header
                        var line = br.readLine()
                        while (line != null) {
                            val parts = line.split(",")
                            if (parts.size >= 4 && parts[1].isNotEmpty() && parts[0].isNotEmpty()) {
                                list.add(Triple("${parts[1]}/${parts[2]}", parts[0], parts[3].trim('"')))
                            }
                            line = br.readLine()
                        }
                    }
                } catch (_: Throwable) {}
                portCache = list
            }
            if (btCache == null) {
                val list = ArrayList<Pair<String, String>>()
                try {
                    BufferedReader(InputStreamReader(activity.assets.open("databases/bt_company_ids.tsv"))).use { br ->
                        var line = br.readLine()
                        while (line != null) {
                            val t = line.indexOf('\t')
                            if (t > 0) list.add(line.substring(0, t) to line.substring(t + 1))
                            line = br.readLine()
                        }
                    }
                } catch (_: Throwable) {}
                btCache = list
            }
            ui.post {
                kpiHost.removeAllViews()
                kpiHost.addView(UiKit.buttonRow(activity,
                    UiKit.kpiTile(activity, "PCI-SIG", "${pciCache?.size ?: 0}", accent),
                    UiKit.kpiTile(activity, "IANA PORTS", "${portCache?.size ?: 0}", green),
                    UiKit.kpiTile(activity, "BT SIG", "${btCache?.size ?: 0}", sec)
                ))
                render()
            }
        }.start()

        return root
    }

    // -------------------------------------------------------------------------
    // 2. 4G LTE / 5G NR Frequency Band & Global MCC/MNC Carrier Atlas
    // -------------------------------------------------------------------------
    @JvmStatic
    fun buildRfBandAtlasView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()

        val simCard = UiKit.card(activity, accent)
        simCard.addView(UiKit.cardTitle(activity, "ACTIVE SIM & CELLULAR IDENTITY", accent))
        var simOp = "Unknown"
        var simCode = "—"
        try {
            val tm = activity.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            simOp = tm.networkOperatorName?.ifBlank { tm.simOperatorName } ?: "No SIM"
            val raw = tm.networkOperator?.ifBlank { tm.simOperator } ?: ""
            if (raw.length >= 5) simCode = "${raw.substring(0, 3)}-${raw.substring(3)}"
        } catch (_: Throwable) {}
        simCard.addView(UiKit.buttonRow(activity,
            UiKit.kpiTile(activity, "CARRIER", simOp, accent),
            UiKit.kpiTile(activity, "MCC-MNC", simCode, green)
        ))
        root.addView(simCard)

        val bandCard = UiKit.card(activity, sec)
        bandCard.addView(UiKit.cardTitle(activity, "5G NR & 4G LTE FREQUENCY BAND ATLAS", sec))
        try {
            val arr = JSONArray(activity.assets.open("databases/rf_bands.json").bufferedReader().use { it.readText() })
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                bandCard.addView(UiKit.kvRow(activity,
                    "${o.optString("band")} • ${o.optString("tech")} (${o.optString("duplex")})",
                    "DL ${o.optString("dl")} | UL ${o.optString("ul")}\nBW ${o.optString("bw")} • ${o.optString("region")}",
                    if (o.optString("tech").startsWith("5G")) accent else green
                ))
            }
        } catch (_: Throwable) {}
        root.addView(bandCard)

        val mccCard = UiKit.card(activity, green)
        mccCard.addView(UiKit.cardTitle(activity, "GLOBAL MCC-MNC CARRIER DIRECTORY", green))
        try {
            BufferedReader(InputStreamReader(activity.assets.open("databases/mcc_mnc.tsv"))).use { br ->
                var line = br.readLine()
                while (line != null) {
                    val p = line.split("\t")
                    if (p.size >= 3) mccCard.addView(UiKit.kvRow(activity, "${p[0]} (${p[2]})", p[1]))
                    line = br.readLine()
                }
            }
        } catch (_: Throwable) {}
        root.addView(mccCard)
        return root
    }

    // -------------------------------------------------------------------------
    // 3. Hi-Res DAC & Audiophile 48 kHz Studio Reference Lab
    // -------------------------------------------------------------------------
    @JvmStatic
    fun buildAudiophileLabView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()

        val dacCard = UiKit.card(activity, accent)
        dacCard.addView(UiKit.cardTitle(activity, "AUDIO DAC & OUTPUT CAPABILITIES", accent))
        val am = activity.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val sr = am.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE) ?: "48000"
        val fpb = am.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER) ?: "—"
        dacCard.addView(UiKit.buttonRow(activity,
            UiKit.kpiTile(activity, "NATIVE RATE", "$sr Hz", accent),
            UiKit.kpiTile(activity, "BUFFER", "$fpb frames", green)
        ))
        if (Build.VERSION.SDK_INT >= 23) {
            val outs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            val names = outs.map { d ->
                val typeStr = when (d.type) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Speaker"
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
                    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB-C DAC"
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "3.5mm Wired"
                    else -> "Audio Out (${d.type})"
                }
                "$typeStr (${d.productName})"
            }.distinct().take(6)
            dacCard.addView(UiKit.kvRow(activity, "Output Routes", names.joinToString("\n").ifEmpty { "Default Speaker" }))
        }
        root.addView(dacCard)

        val playCard = UiKit.card(activity, sec)
        playCard.addView(UiKit.cardTitle(activity, "48 KHZ LOSSLESS STUDIO REFERENCE TRACKS", sec))
        val statusTv = TextView(activity).apply {
            text = "Idle — tap any lossless 48 kHz stereo PCM track below."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        playCard.addView(statusTv)

        val tracks = listOf(
            Triple("Binaural 3D Orbit (360° Spatial)", "calibration/binaural_3d_orbit.wav", "Tests headphone soundstage & ITD/ILD imaging"),
            Triple("Impulse & Square Transient", "calibration/impulse_transient.wav", "Tests DAC filter ringing & driver speed"),
            Triple("1 kHz Ultra-Pure THD Ref (-1 dBFS)", "calibration/thd_1khz_ref.wav", "Reference sine for harmonic distortion checks"),
            Triple("SMPTE IMD & 11-Band Multitone", "calibration/multitone_imd.wav", "60Hz + 7kHz intermodulation & linearity"),
            Triple("Dynamic Range Staircase (-6 to -90 dB)", "calibration/dynamic_range_steps.wav", "Listen for DAC noise floor & quantization"),
            Triple("Full-Band Driver Sweep (25Hz–18kHz)", "calibration/speaker_burnin_sweep.wav", "Detects cabinet buzz & crossover dips")
        )

        fun playTrack(title: String, assetPath: String) {
            stopAll()
            try {
                val afd = activity.assets.openFd(assetPath)
                val mp = MediaPlayer()
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                mp.setOnCompletionListener {
                    ui.post { statusTv.text = "Finished: $title" }
                }
                mp.prepare()
                mp.start()
                studioPlayer = mp
                statusTv.text = "Playing 48 kHz PCM: $title"
            } catch (t: Throwable) {
                statusTv.text = "Playback error: ${t.message}"
            }
        }

        for ((title, path, desc) in tracks) {
            playCard.addView(UiKit.kvRow(activity, title, desc))
            playCard.addView(UiKit.neonButton(activity, "Play: $title", accent) { playTrack(title, path) })
        }
        playCard.addView(UiKit.neonButton(activity, "Stop Playback", UiKit.red()) {
            stopAll()
            statusTv.text = "Playback stopped."
        })
        root.addView(playCard)
        return root
    }

    // -------------------------------------------------------------------------
    // 4. 4K Camera & OLED Optical Calibration Chart Viewer
    // -------------------------------------------------------------------------
    @JvmStatic
    fun buildChartViewerView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)

        val card = UiKit.card(activity, accent)
        card.addView(UiKit.cardTitle(activity, "4K OPTICAL & OLED CALIBRATION CHARTS", accent))
        card.addView(UiKit.kvRow(activity, "Resolution", "3840 × 2160 True 4K Lossless PNG", accent))
        card.addView(UiKit.kvRow(activity, "Usage", "Tap any chart to open fullscreen for camera sharpness, color accuracy, or OLED banding inspection."))

        val charts = listOf(
            Triple("ISO-12233 Siemens Star Sharpness", "calibration/chart_4k_sfr_resolution.png", "Optical lens sharpness, moiré & corner MTF"),
            Triple("24-Patch Macbeth ColorChecker", "calibration/chart_4k_colorchecker.png", "Camera white balance, skin tone & sRGB check"),
            Triple("10-Bit RGB & Near-Black OLED Banding", "calibration/chart_4k_hdr_banding.png", "Detects 0–24 IRE black crush & gradient steps")
        )

        fun openFullscreen(title: String, assetPath: String) {
            try {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                val bmp = activity.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, opts) }
                if (bmp == null) {
                    Toast.makeText(activity, "Could not decode chart", Toast.LENGTH_SHORT).show()
                    return
                }
                val dlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
                val iv = ImageView(activity).apply {
                    setBackgroundColor(Color.BLACK)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setImageBitmap(bmp)
                    setOnClickListener { dlg.dismiss() }
                }
                dlg.setContentView(iv)
                dlg.show()
                Toast.makeText(activity, "$title — tap anywhere to close", Toast.LENGTH_SHORT).show()
            } catch (t: Throwable) {
                Toast.makeText(activity, "Error: ${t.message}", Toast.LENGTH_SHORT).show()
            }
        }

        for ((title, path, desc) in charts) {
            card.addView(UiKit.kvRow(activity, title, desc))
            card.addView(UiKit.neonButton(activity, "Open 4K: $title", sec) { openFullscreen(title, path) })
        }
        root.addView(card)
        return root
    }

    // -------------------------------------------------------------------------
    // 5. Scientific, RF & Electronics Engineering Calculator
    // -------------------------------------------------------------------------
    @JvmStatic
    fun buildEngCalcView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()

        fun makeField(hintTxt: String, def: String): EditText = EditText(activity).apply {
            hint = hintTxt
            setText(def)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 13f
            val p = UiKit.dp(activity, 10)
            setPadding(p, p, p, p)
            background = UiKit.roundedRect(UiKit.bgColor(activity), UiKit.borderColor(activity), 12, 1, activity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = UiKit.dp(activity, 6)
            }
        }

        // Card A: Ohm's Law & Power
        val ohmCard = UiKit.card(activity, accent)
        ohmCard.addView(UiKit.cardTitle(activity, "OHM'S LAW & BATTERY POWER", accent))
        val vEt = makeField("Voltage (V)", "5.0")
        val rEt = makeField("Resistance (Ω)", "10.0")
        val ohmOut = TextView(activity).apply {
            textSize = 13f
            setTextColor(green)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, UiKit.dp(activity, 6), 0, 0)
        }
        ohmCard.addView(vEt)
        ohmCard.addView(rEt)
        ohmCard.addView(UiKit.neonButton(activity, "Calculate Current & Power", accent) {
            val v = vEt.text.toString().toDoubleOrNull() ?: 0.0
            val r = rEt.text.toString().toDoubleOrNull() ?: 1.0
            if (r > 0) {
                val i = v / r
                val w = v * i
                ohmOut.text = String.format(Locale.US, "Current: %.3f A (%.1f mA)  •  Power: %.3f W", i, i * 1000.0, w)
            }
        })
        ohmCard.addView(ohmOut)
        root.addView(ohmCard)

        // Card B: RC Low-Pass Filter Cutoff & Battery Runtime Estimator
        val rcCard = UiKit.card(activity, sec)
        rcCard.addView(UiKit.cardTitle(activity, "RC LOW-PASS FILTER & BATTERY RUNTIME", sec))
        val resEt = makeField("Resistor R (Ohms, e.g. 1000)", "1000")
        val capEt = makeField("Capacitor C (microfarads µF, e.g. 0.1)", "0.1")
        val rcOut = TextView(activity).apply {
            textSize = 12.5f
            setTextColor(accent)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, UiKit.dp(activity, 6), 0, UiKit.dp(activity, 8))
        }
        rcCard.addView(resEt)
        rcCard.addView(capEt)
        rcCard.addView(UiKit.neonButton(activity, "Compute RC Cutoff (-3 dB)", sec) {
            val r = (resEt.text.toString().toDoubleOrNull() ?: 1000.0).coerceAtLeast(0.001)
            val cUf = (capEt.text.toString().toDoubleOrNull() ?: 0.1).coerceAtLeast(0.000001)
            val cF = cUf * 1e-6
            val fc = 1.0 / (2.0 * Math.PI * r * cF)
            val tauMs = r * cF * 1000.0
            rcOut.text = String.format(Locale.US, "Cutoff fc = %.2f Hz  •  Time Constant τ = %.4f ms", fc, tauMs)
        })
        rcCard.addView(rcOut)

        val capMahEt = makeField("Battery Capacity (mAh)", "5000")
        val loadMaEt = makeField("Load Draw (mA)", "450")
        val rtOut = TextView(activity).apply {
            textSize = 12.5f
            setTextColor(green)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, UiKit.dp(activity, 6), 0, 0)
        }
        rcCard.addView(capMahEt)
        rcCard.addView(loadMaEt)
        rcCard.addView(UiKit.neonButton(activity, "Estimate Battery Runtime", green) {
            val mah = (capMahEt.text.toString().toDoubleOrNull() ?: 5000.0).coerceAtLeast(1.0)
            val ma = (loadMaEt.text.toString().toDoubleOrNull() ?: 450.0).coerceAtLeast(1.0)
            val hrs = (mah * 0.85) / ma
            rtOut.text = String.format(Locale.US, "Est. Runtime (85%% eff.): %.1f hrs (%.0f mins)", hrs, hrs * 60.0)
        })
        rcCard.addView(rtOut)
        root.addView(rcCard)
        return root
    }

    // -------------------------------------------------------------------------
    // 6. APK & Binary File Hex / SHA-256 Inspector (with App Picker & Offset Paging)
    // -------------------------------------------------------------------------
    @JvmStatic
    fun buildHexInspectorView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()

        val card = UiKit.card(activity, accent)
        card.addView(UiKit.cardTitle(activity, "APK & BINARY HEX INSPECTOR", accent))

        val pathEt = EditText(activity).apply {
            setText(activity.applicationInfo.sourceDir)
            setTextColor(UiKit.textPrimary(activity))
            textSize = 12f
            val p = UiKit.dp(activity, 10)
            setPadding(p, p, p, p)
            background = UiKit.roundedRect(UiKit.bgColor(activity), UiKit.borderColor(activity), 12, 1, activity)
        }
        card.addView(pathEt)

        val outBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val offsetLbl = TextView(activity).apply {
            text = "HEX + ASCII DUMP (OFFSET 0x0000)"
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, UiKit.dp(activity, 10), 0, UiKit.dp(activity, 4))
        }
        val hexTv = TextView(activity).apply {
            typeface = Typeface.MONOSPACE
            textSize = 10.5f
            setTextColor(UiKit.textPrimary(activity))
            setPadding(UiKit.dp(activity, 10), UiKit.dp(activity, 10), UiKit.dp(activity, 10), UiKit.dp(activity, 10))
            background = UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 12, 1, activity)
        }

        var currentOffset = 0L
        var currentFileLen = 0L

        fun loadHexSlice(path: String, offset: Long) {
            Thread {
                try {
                    val f = File(path)
                    if (!f.exists() || !f.canRead()) throw Exception("File not readable")
                    val safeOff = offset.coerceIn(0L, (f.length() - 1L).coerceAtLeast(0L))
                    val slice = ByteArray(192)
                    var readLen: Int
                    RandomAccessFile(f, "r").use { raf ->
                        raf.seek(safeOff)
                        readLen = raf.read(slice).coerceAtLeast(0)
                    }
                    val sb = StringBuilder()
                    for (off in 0 until readLen step 8) {
                        sb.append(String.format(Locale.US, "%04X: ", safeOff + off))
                        for (j in 0 until 8) {
                            if (off + j < readLen) sb.append(String.format(Locale.US, "%02X ", slice[off + j]))
                            else sb.append("   ")
                        }
                        sb.append(" ")
                        for (j in 0 until 8) {
                            if (off + j < readLen) {
                                val ch = slice[off + j].toInt() and 0xFF
                                sb.append(if (ch in 32..126) ch.toChar() else '.')
                            }
                        }
                        sb.append('\n')
                    }
                    currentOffset = safeOff
                    ui.post {
                        offsetLbl.text = String.format(Locale.US, "HEX + ASCII DUMP (OFFSET 0x%04X • %d BYTES)", safeOff, readLen)
                        hexTv.text = sb.toString()
                    }
                } catch (t: Throwable) {
                    ui.post { hexTv.text = "Read error: ${t.message}" }
                }
            }.start()
        }

        fun inspect(path: String, pkgHint: String? = null) {
            currentOffset = 0L
            outBox.removeAllViews()
            hexTv.text = "Analyzing $path..."
            Thread {
                try {
                    val f = File(path)
                    if (!f.exists() || !f.canRead()) throw Exception("File not readable: $path")
                    currentFileLen = f.length()
                    val head = ByteArray(4)
                    var readLen: Int
                    FileInputStream(f).use { readLen = it.read(head).coerceAtLeast(0) }
                    val md = MessageDigest.getInstance("SHA-256")
                    val buf = ByteArray(32768)
                    var total = 0L
                    FileInputStream(f).use { fis ->
                        var n: Int
                        while (fis.read(buf).also { n = it } > 0 && total < 64L * 1024 * 1024) {
                            md.update(buf, 0, n)
                            total += n
                        }
                    }
                    val sha = md.digest().joinToString("") { "%02x".format(it) }
                    val isZip = readLen >= 2 && head[0] == 0x50.toByte() && head[1] == 0x4B.toByte()
                    val magic = when {
                        isZip -> "ZIP / Android APK (PK)"
                        readLen >= 4 && head[0] == 0x7F.toByte() && head[1] == 0x45.toByte() -> "ELF Executable/Library"
                        readLen >= 4 && head[0] == 0x64.toByte() && head[1] == 0x65.toByte() -> "Dalvik DEX Bytecode"
                        else -> "Text / Raw Binary"
                    }

                    var apkSummary = ""
                    if (isZip && path.lowercase(Locale.US).endsWith(".apk")) {
                        try {
                            ZipFile(f).use { zf ->
                                var dexCount = 0
                                var entries = 0
                                val abis = LinkedHashSet<String>()
                                val en = zf.entries()
                                while (en.hasMoreElements()) {
                                    val name = en.nextElement().name
                                    entries++
                                    if (name.endsWith(".dex")) dexCount++
                                    if (name.startsWith("lib/") && name.endsWith(".so")) {
                                        val parts = name.split("/")
                                        if (parts.size >= 3) abis.add(parts[1])
                                    }
                                }
                                apkSummary = "$entries entries • $dexCount DEX • ABIs: ${if (abis.isEmpty()) "Universal (No .so)" else abis.joinToString(", ")}"
                            }
                        } catch (_: Throwable) {}
                    }

                    var pkgMeta = ""
                    if (pkgHint != null) {
                        try {
                            val pi = activity.packageManager.getPackageInfo(pkgHint, 0)
                            val vc = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
                            val minSdk = if (Build.VERSION.SDK_INT >= 24) (pi.applicationInfo?.minSdkVersion ?: 0) else 0
                            pkgMeta = "v${pi.versionName} (Build $vc) • Target SDK ${(pi.applicationInfo?.targetSdkVersion ?: 0)}" + (if (minSdk > 0) " / Min $minSdk" else "")
                        } catch (_: Throwable) {}
                    }

                    ui.post {
                        outBox.removeAllViews()
                        if (pkgHint != null) outBox.addView(UiKit.kvRow(activity, "Package", "$pkgHint\n$pkgMeta", accent))
                        outBox.addView(UiKit.kvRow(activity, "Format", magic, accent))
                        outBox.addView(UiKit.kvRow(activity, "Size", String.format(Locale.US, "%.2f MB (%,d bytes)", f.length() / 1048576.0, f.length()), green))
                        if (apkSummary.isNotEmpty()) outBox.addView(UiKit.kvRow(activity, "APK Contents", apkSummary, sec))
                        outBox.addView(UiKit.kvRow(activity, "SHA-256", sha.take(32) + "\n" + sha.drop(32)))
                    }
                    loadHexSlice(path, 0L)
                } catch (t: Throwable) {
                    ui.post { hexTv.text = "Error: ${t.message}" }
                }
            }.start()
        }

        card.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Pick Installed App", accent) {
                val pm = activity.packageManager
                val apps = pm.getInstalledApplications(0)
                    .map { app -> Triple(pm.getApplicationLabel(app).toString(), app.packageName, app.sourceDir) }
                    .sortedBy { it.first.lowercase(Locale.US) }
                val labels = apps.map { "${it.first}\n${it.second}" }.toTypedArray()
                AlertDialog.Builder(activity)
                    .setTitle("Inspect App APK (${apps.size})")
                    .setItems(labels) { _, which ->
                        val chosen = apps[which]
                        pathEt.setText(chosen.third)
                        inspect(chosen.third, chosen.second)
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            },
            UiKit.neonButton(activity, "Inspect Path", green) { inspect(pathEt.text.toString().trim()) }
        ))
        card.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "build.prop", sec) {
                pathEt.setText("/system/build.prop")
                inspect("/system/build.prop")
            },
            UiKit.neonButton(activity, "/proc/version", accent) {
                pathEt.setText("/proc/version")
                inspect("/proc/version")
            }
        ))
        card.addView(outBox)
        card.addView(offsetLbl)
        card.addView(hexTv)
        card.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "« -192B", sec) { loadHexSlice(pathEt.text.toString().trim(), (currentOffset - 192L).coerceAtLeast(0L)) },
            UiKit.neonButton(activity, "Top", accent) { loadHexSlice(pathEt.text.toString().trim(), 0L) },
            UiKit.neonButton(activity, "+192B »", green) { loadHexSlice(pathEt.text.toString().trim(), currentOffset + 192L) }
        ))
        root.addView(card)
        inspect(activity.applicationInfo.sourceDir, activity.packageName)
        return root
    }

    // -------------------------------------------------------------------------
    // 7. Thermal Zones, Slab Memory & Kernel Explorer
    // -------------------------------------------------------------------------
    @JvmStatic
    fun buildKernelExplorerView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()

        val card = UiKit.card(activity, accent)
        card.addView(UiKit.cardTitle(activity, "KERNEL THERMAL ZONES & LOAD", accent))
        val tzBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        card.addView(tzBox)

        fun refresh() {
            tzBox.removeAllViews()
            try {
                val load = File("/proc/loadavg").readText().trim()
                tzBox.addView(UiKit.kvRow(activity, "Kernel Load Avg", load, accent))
            } catch (_: Throwable) {}
            try {
                val tzDir = File("/sys/class/thermal")
                val zones = tzDir.listFiles { f -> f.name.startsWith("thermal_zone") }?.sortedBy { it.name } ?: emptyList()
                var shown = 0
                for (z in zones) {
                    if (shown >= 18) break
                    try {
                        val type = File(z, "type").readText().trim()
                        val raw = File(z, "temp").readText().trim().toLongOrNull() ?: continue
                        val c = if (raw > 1000) raw / 1000.0 else raw.toDouble()
                        if (c > -20 && c < 130) {
                            val col = if (c >= 50) UiKit.red() else if (c >= 40) sec else green
                            tzBox.addView(UiKit.kvRow(activity, "${z.name} ($type)", String.format(Locale.US, "%.1f °C", c), col))
                            shown++
                        }
                    } catch (_: Throwable) {}
                }
                if (shown == 0) tzBox.addView(UiKit.kvRow(activity, "Thermal Zones", "Restricted by SELinux on this kernel"))
            } catch (_: Throwable) {}
        }

        card.addView(UiKit.neonButton(activity, "Refresh Sensors", accent) { refresh() })
        root.addView(card)

        val memCard = UiKit.card(activity, sec)
        memCard.addView(UiKit.cardTitle(activity, "KERNEL /PROC/MEMINFO BREAKDOWN", sec))
        try {
            val wanted = setOf("MemTotal", "MemAvailable", "Buffers", "Cached", "Active", "Inactive", "Slab", "SReclaimable", "SUnreclaim", "PageTables", "SwapTotal", "SwapFree")
            File("/proc/meminfo").forEachLine { line ->
                val idx = line.indexOf(':')
                if (idx > 0) {
                    val k = line.substring(0, idx).trim()
                    if (k in wanted) memCard.addView(UiKit.kvRow(activity, k, line.substring(idx + 1).trim()))
                }
            }
        } catch (_: Throwable) {}
        root.addView(memCard)

        refresh()
        return root
    }

    // -------------------------------------------------------------------------
    // 8. Live HTTP / API & TLS Certificate Inspector
    // -------------------------------------------------------------------------
    @JvmStatic
    fun buildHttpTlsLabView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()

        val card = UiKit.card(activity, accent)
        card.addView(UiKit.cardTitle(activity, "HTTPS & TLS CERTIFICATE INSPECTOR", accent))

        val urlEt = EditText(activity).apply {
            setText("https://github.com")
            setTextColor(UiKit.textPrimary(activity))
            textSize = 13f
            val p = UiKit.dp(activity, 10)
            setPadding(p, p, p, p)
            background = UiKit.roundedRect(UiKit.bgColor(activity), UiKit.borderColor(activity), 12, 1, activity)
        }
        card.addView(urlEt)

        val resBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

        fun probe(rawUrl: String) {
            val target = if (rawUrl.startsWith("http")) rawUrl else "https://$rawUrl"
            resBox.removeAllViews()
            resBox.addView(UiKit.kvRow(activity, "Probing", target, accent))
            Thread {
                try {
                    val u = URL(target)
                    val t0 = System.nanoTime()
                    val ip = InetAddress.getByName(u.host).hostAddress ?: "—"
                    val dnsMs = (System.nanoTime() - t0) / 1_000_000.0
                    val t1 = System.nanoTime()
                    val conn = (u.openConnection() as HttpsURLConnection).apply {
                        requestMethod = "HEAD"
                        connectTimeout = 7000
                        readTimeout = 7000
                        setRequestProperty("User-Agent", "SpecLab-TLS-Inspector")
                    }
                    val code = conn.responseCode
                    val ttfbMs = (System.nanoTime() - t1) / 1_000_000.0
                    val cipher = conn.cipherSuite ?: "—"
                    val certs = conn.serverCertificates
                    val x509 = certs.firstOrNull() as? X509Certificate
                    val subject = x509?.subjectX500Principal?.name ?: "—"
                    val issuer = x509?.issuerX500Principal?.name ?: "—"
                    val daysLeft = if (x509 != null) ((x509.notAfter.time - System.currentTimeMillis()) / 86400000L) else -1L
                    val serverHdr = conn.getHeaderField("Server") ?: "—"
                    conn.disconnect()
                    ui.post {
                        resBox.removeAllViews()
                        resBox.addView(UiKit.buttonRow(activity,
                            UiKit.kpiTile(activity, "HTTP STATUS", "$code", if (code < 400) green else UiKit.red()),
                            UiKit.kpiTile(activity, "DNS / TTFB", String.format(Locale.US, "%.0f / %.0f ms", dnsMs, ttfbMs), accent)
                        ))
                        resBox.addView(UiKit.kvRow(activity, "Resolved IP", ip, accent))
                        resBox.addView(UiKit.kvRow(activity, "TLS Cipher", cipher, green))
                        resBox.addView(UiKit.kvRow(activity, "Cert Expiry", if (daysLeft >= 0) "$daysLeft days remaining" else "—", if (daysLeft > 30) green else sec))
                        resBox.addView(UiKit.kvRow(activity, "Server Header", serverHdr))
                        resBox.addView(UiKit.kvRow(activity, "Cert Subject", subject))
                        resBox.addView(UiKit.kvRow(activity, "Cert Issuer", issuer))
                    }
                } catch (t: Throwable) {
                    ui.post {
                        resBox.removeAllViews()
                        resBox.addView(UiKit.kvRow(activity, "Probe Failed", t.message ?: "Unknown error", UiKit.red()))
                    }
                }
            }.start()
        }

        card.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Probe HEAD + TLS", accent) { probe(urlEt.text.toString().trim()) },
            UiKit.neonButton(activity, "api.github.com", sec) {
                urlEt.setText("https://api.github.com")
                probe("https://api.github.com")
            }
        ))
        card.addView(resBox)
        root.addView(card)
        return root
    }
}
