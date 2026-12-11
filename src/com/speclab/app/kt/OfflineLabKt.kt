package com.speclab.app.kt

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface
import android.os.Build
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.UiKit
import java.security.MessageDigest
import java.util.Locale

object OfflineLabKt {

    private data class SocSpec(
        val name: String,
        val node: String,
        val cpu: String,
        val gpu: String,
        val score: Int
    )

    private val SOC_DB = listOf(
        SocSpec("Snapdragon 8 Elite", "3nm TSMC", "2x4.32GHz + 6x3.53GHz Oryon", "Adreno 830", 10000),
        SocSpec("MediaTek Dimensity 9400", "3nm TSMC", "1xX925 + 3xX4 + 4xA720", "Immortalis-G925 MC12", 9900),
        SocSpec("Apple A18 Pro", "3nm TSMC", "2x4.05GHz + 4x2.42GHz", "Apple 6-core GPU", 9850),
        SocSpec("Snapdragon 8 Gen 3", "4nm TSMC", "1xX4 + 5xA720 + 2xA520", "Adreno 750", 9200),
        SocSpec("MediaTek Dimensity 9300+", "4nm TSMC", "4xX4 + 4xA720 (All-Big)", "Immortalis-G720 MC12", 9300),
        SocSpec("MediaTek Dimensity 8400 (MT6899)", "4nm TSMC", "8x Cortex-A725 (All-Big)", "Mali-G720 MC7/MC8", 8500),
        SocSpec("Exynos 2400", "4nm Samsung", "1xX4 + 5xA720 + 4xA520", "Xclipse 940 (RDNA3)", 8800),
        SocSpec("Google Tensor G4", "4nm Samsung", "1xX4 + 3xA720 + 4xA520", "Mali-G715 MC7", 7600),
        SocSpec("Snapdragon 8s Gen 3", "4nm TSMC", "1xX4 + 4xA720 + 3xA520", "Adreno 735", 8300),
        SocSpec("Snapdragon 8 Gen 2", "4nm TSMC", "1xX3 + 4xA715/710 + 3xA510", "Adreno 740", 8400),
        SocSpec("MediaTek Dimensity 8300", "4nm TSMC", "4xA715 + 4xA510", "Mali-G615 MC6", 7800),
        SocSpec("Snapdragon 7+ Gen 3", "4nm TSMC", "1xX4 + 4xA720 + 3xA520", "Adreno 732", 7900),
        SocSpec("Snapdragon 7 Gen 3", "4nm TSMC", "1xA715 + 3xA715 + 4xA510", "Adreno 720", 6500),
        SocSpec("MediaTek Dimensity 7300", "4nm TSMC", "4xA78 + 4xA55", "Mali-G615 MC2", 5900),
        SocSpec("MediaTek Dimensity 7200", "4nm TSMC", "2xA715 + 6xA510", "Mali-G610 MC4", 6000),
        SocSpec("Exynos 1480", "4nm Samsung", "4xA78 + 4xA55", "Xclipse 530", 6100),
        SocSpec("Snapdragon 6 Gen 1", "4nm Samsung", "4xA78 + 4xA55", "Adreno 710", 5200),
        SocSpec("MediaTek Helio G99 / G100", "6nm TSMC", "2xA76 + 6xA55", "Mali-G57 MC2", 4100),
        SocSpec("Snapdragon 695 5G", "6nm TSMC", "2xA78 + 6xA55", "Adreno 619", 4300),
        SocSpec("MediaTek Dimensity 6300", "6nm TSMC", "2xA76 + 6xA55", "Mali-G57 MC2", 4200)
    )

    private val RF_BANDS = listOf(
        "5G n78 (3500 MHz TDD)" to "India Primary 5G (Airtel, Jio, Vi) • Global flagship mid-band",
        "5G n28 (700 MHz FDD)" to "Jio 5G SA Standalone • Deep indoor & long-range coverage",
        "5G n77 (3700 MHz TDD)" to "US / Japan / Global C-Band high-capacity 5G",
        "5G n41 (2500 MHz TDD)" to "T-Mobile US / China Mobile / Global mid-band",
        "5G n1 / n3 (2100 / 1800 FDD)" to "DSS / Refarmed 5G coverage bands (Asia & Europe)",
        "5G n258 (26 GHz mmWave)" to "Ultra-high-speed mmWave (India & Europe auctions)",
        "4G B40 (2300 MHz TDD)" to "India Primary 4G Capacity (Airtel, Jio, Vi)",
        "4G B3 (1800 MHz FDD)" to "India & Global balanced 4G speed + coverage",
        "4G B5 (850 MHz FDD)" to "Jio / Airtel / US rural & indoor 4G band",
        "4G B1 / B8 (2100 / 900 FDD)" to "Airtel / Vi / BSNL 4G & VoLTE bands",
        "4G B41 (2500 MHz TDD)" to "Vi / Global high-bandwidth TDD LTE"
    )

    private val VENDOR_DB = mapOf(
        "04E8" to "Samsung Electronics", "18D1" to "Google Inc.", "2717" to "Xiaomi Inc.",
        "2A70" to "OnePlus Technology", "22D9" to "OPPO / Realme", "2D95" to "vivo Mobile",
        "0E8D" to "MediaTek Inc.", "05C6" to "Qualcomm Inc.", "05AC" to "Apple Inc.",
        "046D" to "Logitech", "1532" to "Razer Inc.", "0781" to "SanDisk Corp.",
        "0951" to "Kingston Tech", "0BDA" to "Realtek Semiconductor", "8086" to "Intel Corp.",
        "045E" to "Microsoft Corp.", "054C" to "Sony Corp.", "0B05" to "ASUSTeK Computer",
        "12D1" to "Huawei Technologies", "2B0E" to "Nothing Technology", "1004" to "LG Electronics",
        "22B8" to "Motorola Mobility", "0403" to "FTDI (USB-Serial)", "1A86" to "QinHeng CH340 Serial",
        "10C4" to "Silicon Labs CP210x", "2341" to "Arduino SA", "303A" to "Espressif ESP32",
        "2E8A" to "Raspberry Pi", "00:1A:2B" to "Ayecom", "B8:27:EB" to "Raspberry Pi",
        "DC:A6:32" to "Raspberry Pi", "24:6F:28" to "Espressif ESP32", "A4:83:E7" to "Apple",
        "F0:18:98" to "Apple", "3C:28:6D" to "Google", "50:EC:50" to "Xiaomi",
        "64:CC:2E" to "Xiaomi", "C0:25:E9" to "TP-Link", "50:C7:BF" to "TP-Link",
        "00:14:22" to "Dell", "00:1B:63" to "Apple", "8C:85:90" to "Apple",
        "AC:BC:32" to "Apple", "FC:F8:AE" to "Intel", "D8:3A:DD" to "Raspberry Pi"
    )

    private val NFC_CHIPS = listOf(
        "NTAG213" to "144 B user memory • ISO 14443-A • Fast URL/text tags",
        "NTAG215" to "504 B user memory • ISO 14443-A • Amiibo / vCards / Wi-Fi",
        "NTAG216" to "888 B user memory • ISO 14443-A • Large NDEF / multi-record",
        "MIFARE Classic 1K" to "752 B usable (16 sectors) • Proprietary Crypto-1",
        "MIFARE DESFire EV2/EV3" to "2K–8K B • AES-128 hardware auth • Transit & Access",
        "FeliCa (NFC-F)" to "212/424 kbps • Sony JIS X 6319-4 • Transit cards"
    )

    private val COMMON_PORTS = listOf(
        "22 / TCP" to "SSH (Secure Shell / SFTP)",
        "53 / UDP+TCP" to "DNS (Domain Name System)",
        "80 / TCP" to "HTTP (Web / Router Admin)",
        "443 / TCP" to "HTTPS (TLS Encrypted Web)",
        "445 / TCP" to "SMB (Windows / NAS File Share)",
        "554 / TCP" to "RTSP (IP Camera Video Stream)",
        "1883 / TCP" to "MQTT (IoT Smart Home Broker)",
        "3389 / TCP" to "RDP (Remote Desktop)",
        "5555 / TCP" to "Android ADB over Wi-Fi",
        "8080 / 8443" to "Alt HTTP/HTTPS & Local Dev Servers"
    )

    @JvmStatic
    fun buildOfflineLabView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)

        // 1. OFFLINE SOC & GPU SPEC DATABASE
        val socCard = UiKit.card(activity, accent)
        socCard.addView(UiKit.cardTitle(activity, "OFFLINE SOC & GPU DATABASE (${SOC_DB.size} CHIPS)", accent))
        val mySoc = if (Build.VERSION.SDK_INT >= 31 && !Build.SOC_MODEL.isNullOrBlank()) Build.SOC_MODEL else Build.HARDWARE
        socCard.addView(UiKit.kvRow(activity, "Your Detected Silicon", "$mySoc (${Build.MODEL})", UiKit.green()))
        val socInput = makeInput(activity, "Search SoC (e.g. 8400, Snapdragon, Tensor, Dimensity)...")
        val socBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        fun renderSocs(q: String) {
            socBox.removeAllViews()
            val matches = SOC_DB.filter {
                q.isEmpty() || it.name.contains(q, true) || it.gpu.contains(q, true) || it.cpu.contains(q, true)
            }
            if (matches.isEmpty()) {
                socBox.addView(UiKit.kvRow(activity, "No match", "Try 'Snapdragon', 'Dimensity', 'Tensor', or '8400'"))
                return
            }
            for (s in matches.take(8)) {
                socBox.addView(UiKit.kvRow(activity, s.name, "${s.node} • ${s.score} pts", accent))
                socBox.addView(UiKit.kvRow(activity, s.gpu, s.cpu, UiKit.textSecondary(activity)))
            }
        }
        renderSocs("")
        socCard.addView(socInput)
        socCard.addView(UiKit.neonButton(activity, "Search Offline SoC DB", accent) {
            renderSocs(socInput.text.toString().trim())
        })
        socCard.addView(socBox)
        root.addView(socCard)

        // 2. OFFLINE 5G NR / 4G LTE BANDS & ARFCN CALCULATOR
        val rfCard = UiKit.card(activity, sec)
        rfCard.addView(UiKit.cardTitle(activity, "OFFLINE 5G/4G BANDS & ARFCN CALCULATOR", sec))
        val arfcnInput = makeInput(activity, "Enter LTE EARFCN or 5G NR-ARFCN (e.g. 632628 for n78)")
        val arfcnOut = TextView(activity).apply {
            text = "Convert 5G NR-ARFCN (0–3279165) or 4G EARFCN to MHz offline."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        rfCard.addView(arfcnInput)
        rfCard.addView(arfcnOut)
        rfCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "n78 (632628)", UiKit.textSecondary(activity)) { arfcnInput.setText("632628") },
            UiKit.neonButton(activity, "n28 (151600)", UiKit.textSecondary(activity)) { arfcnInput.setText("151600") },
            UiKit.neonButton(activity, "B40 (38750)", UiKit.textSecondary(activity)) { arfcnInput.setText("38750") }
        ))
        rfCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "5G NR-ARFCN → MHz", sec) {
                val n = arfcnInput.text.toString().trim().toLongOrNull()
                if (n == null || n < 0 || n > 3279165) {
                    arfcnOut.text = "Enter a valid 5G NR-ARFCN (0 – 3,279,165)."
                    arfcnOut.setTextColor(UiKit.amber())
                } else {
                    val mhz = when {
                        n <= 599999 -> n * 0.005
                        n <= 2016666 -> 3000.0 + (n - 600000) * 0.015
                        else -> 24250.08 + (n - 2016667) * 0.060
                    }
                    val bandHint = when {
                        mhz in 3300.0..3800.0 -> "n78 (3.5 GHz)"
                        mhz in 700.0..803.0 -> "n28 (700 MHz)"
                        mhz in 2496.0..2690.0 -> "n41 (2.5 GHz)"
                        mhz in 1805.0..1880.0 -> "n3 (1800 MHz)"
                        mhz in 2110.0..2170.0 -> "n1 (2100 MHz)"
                        mhz >= 24250.0 -> "mmWave (n257/n258)"
                        else -> "NR Mid/Low Band"
                    }
                    arfcnOut.text = String.format(Locale.US, "NR-ARFCN %d = %.2f MHz  (%s)", n, mhz, bandHint)
                    arfcnOut.setTextColor(UiKit.green())
                }
            },
            UiKit.neonButton(activity, "LTE EARFCN → MHz", accent) {
                val e = arfcnInput.text.toString().trim().toIntOrNull()
                if (e == null || e < 0) {
                    arfcnOut.text = "Enter a valid 4G LTE EARFCN (e.g. 38750 for B40)."
                    arfcnOut.setTextColor(UiKit.amber())
                } else {
                    val res = when {
                        e in 0..599 -> String.format(Locale.US, "B1 • %.1f MHz", 2110.0 + 0.1 * e)
                        e in 1200..1949 -> String.format(Locale.US, "B3 • %.1f MHz", 1805.0 + 0.1 * (e - 1200))
                        e in 2400..2649 -> String.format(Locale.US, "B5 • %.1f MHz", 869.0 + 0.1 * (e - 2400))
                        e in 3450..3799 -> String.format(Locale.US, "B8 • %.1f MHz", 925.0 + 0.1 * (e - 3450))
                        e in 38650..39649 -> String.format(Locale.US, "B40 TDD • %.1f MHz", 2300.0 + 0.1 * (e - 38650))
                        e in 39650..41589 -> String.format(Locale.US, "B41 TDD • %.1f MHz", 2496.0 + 0.1 * (e - 39650))
                        else -> "Other LTE EARFCN ($e)"
                    }
                    arfcnOut.text = "EARFCN $e = $res"
                    arfcnOut.setTextColor(UiKit.green())
                }
            }
        ))
        for ((band, desc) in RF_BANDS) {
            rfCard.addView(UiKit.kvRow(activity, band, desc, UiKit.textSecondary(activity)))
        }
        root.addView(rfCard)

        // 3. OFFLINE USB VID & MAC OUI VENDOR LOOKUP
        val venCard = UiKit.card(activity, UiKit.green())
        venCard.addView(UiKit.cardTitle(activity, "OFFLINE USB VID / MAC OUI VENDOR LOOKUP", UiKit.green()))
        val venInput = makeInput(activity, "Enter USB VID (e.g. 0E8D, 2717) or MAC OUI (e.g. 50:EC:50)")
        val venOut = TextView(activity).apply {
            text = "Instant offline hardware vendor identification (no internet needed)."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        venCard.addView(venInput)
        venCard.addView(venOut)
        venCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "0E8D", UiKit.textSecondary(activity)) { venInput.setText("0E8D") },
            UiKit.neonButton(activity, "05C6", UiKit.textSecondary(activity)) { venInput.setText("05C6") },
            UiKit.neonButton(activity, "2717", UiKit.textSecondary(activity)) { venInput.setText("2717") },
            UiKit.neonButton(activity, "04E8", UiKit.textSecondary(activity)) { venInput.setText("04E8") }
        ))
        venCard.addView(UiKit.neonButton(activity, "Lookup Vendor", UiKit.green()) {
            val raw = venInput.text.toString().trim().uppercase(Locale.US).replace("0X", "")
            val key = if (raw.length >= 8 && raw.contains(":")) raw.take(8) else raw
            val exact = VENDOR_DB[key]
            val partial = if (exact == null) VENDOR_DB.entries.firstOrNull { it.key.contains(key) || it.value.uppercase(Locale.US).contains(key) } else null
            if (exact != null) {
                venOut.text = "Match: $key → $exact"
                venOut.setTextColor(UiKit.green())
            } else if (partial != null) {
                venOut.text = "Match: ${partial.key} → ${partial.value}"
                venOut.setTextColor(UiKit.green())
            } else {
                venOut.text = "Not in built-in table ($key). Try 0E8D (MediaTek), 05C6 (Qualcomm), 2717 (Xiaomi), 04E8 (Samsung)."
                venOut.setTextColor(UiKit.amber())
            }
        })
        root.addView(venCard)

        // 4. OFFLINE HASH, BASE64 & HEX CONVERTER TOOL
        val hashCard = UiKit.card(activity, UiKit.amber())
        hashCard.addView(UiKit.cardTitle(activity, "OFFLINE HASH / BASE64 / HEX UTILITY", UiKit.amber()))
        val hashInput = makeInput(activity, "Enter text to hash (MD5 / SHA-256) or encode Base64/Hex...")
        val hashOut = TextView(activity).apply {
            text = "Compute cryptographic hashes and encodings 100% locally."
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(UiKit.textPrimary(activity))
            setPadding(0, UiKit.dp(activity, 6), 0, UiKit.dp(activity, 8))
        }
        hashCard.addView(hashInput)
        hashCard.addView(hashOut)
        hashCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "SHA-256 / MD5", UiKit.amber()) {
                val txt = hashInput.text.toString()
                val md5 = digestHex("MD5", txt)
                val sha = digestHex("SHA-256", txt)
                hashOut.text = "MD5:\n$md5\n\nSHA-256:\n$sha"
            },
            UiKit.neonButton(activity, "Base64 / Hex", accent) {
                val bytes = hashInput.text.toString().toByteArray(Charsets.UTF_8)
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val hex = bytes.joinToString(" ") { String.format(Locale.US, "%02X", it) }
                hashOut.text = "Base64:\n$b64\n\nHex:\n$hex"
            },
            UiKit.neonButton(activity, "Copy", UiKit.green()) {
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("SpecLab Hash", hashOut.text.toString()))
                Toast.makeText(activity, "Copied output", Toast.LENGTH_SHORT).show()
            }
        ))
        root.addView(hashCard)

        // 5. OFFLINE NFC CHIP SPECS & COMMON NETWORK PORTS REFERENCE
        val refCard = UiKit.card(activity, accent)
        refCard.addView(UiKit.cardTitle(activity, "OFFLINE NFC TAGS & TCP/UDP PORTS REFERENCE", accent))
        for ((chip, spec) in NFC_CHIPS) {
            refCard.addView(UiKit.kvRow(activity, chip, spec, UiKit.textSecondary(activity)))
        }
        for ((port, svc) in COMMON_PORTS) {
            refCard.addView(UiKit.kvRow(activity, "Port $port", svc, UiKit.accentPrimary(activity)))
        }
        root.addView(refCard)

        return root
    }

    private fun makeInput(activity: Activity, hintText: String): EditText {
        return EditText(activity).apply {
            hint = hintText
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 8), UiKit.dp(activity, 12), UiKit.dp(activity, 8))
            background = UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 10, 1, activity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = UiKit.dp(activity, 8)
            }
        }
    }

    private fun digestHex(alg: String, text: String): String {
        val d = MessageDigest.getInstance(alg).digest(text.toByteArray(Charsets.UTF_8))
        return d.joinToString("") { String.format(Locale.US, "%02x", it) }
    }
}
