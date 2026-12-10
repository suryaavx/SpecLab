package com.speclab.app.kt

import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.MifareClassic
import android.nfc.tech.MifareUltralight
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.nfc.tech.NfcA
import android.os.Build
import android.os.Vibrator
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.UiKit
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NfcToolsKt {

    // Active NFC operation mode: 0=READ, 1=WRITE, 2=CLONE, 3=ERASE, 4=LOCK
    private var activeMode = 0
    private var writeType = 0 // 0=Text, 1=URL, 2=Wi-Fi, 3=Phone, 4=App
    private var pendingPayload1 = "Hello from SpecLab!"
    private var pendingPayload2 = ""

    private var lastTagUid = ""
    private var lastTagSummary = "No NFC tag scanned yet. Hold any NFC card or tag against the back of your phone."
    private var lastNdefMessage: NdefMessage? = null
    private val scanHistory = ArrayList<String>()

    private var statusBannerRef: TextView? = null
    private var outputViewRef: TextView? = null
    private var historyViewRef: TextView? = null

    @JvmStatic
    fun enableForegroundDispatch(activity: Activity) {
        try {
            val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return
            if (!adapter.isEnabled) return
            val intent = Intent(activity, activity.javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val flags = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val pi = PendingIntent.getActivity(activity, 901, intent, flags)
            adapter.enableForegroundDispatch(activity, pi, null, null)
        } catch (_: Exception) {}
    }

    @JvmStatic
    fun disableForegroundDispatch(activity: Activity) {
        try {
            NfcAdapter.getDefaultAdapter(activity)?.disableForegroundDispatch(activity)
        } catch (_: Exception) {}
    }

    @JvmStatic
    fun handleTagIntent(activity: Activity, intent: Intent?): Boolean {
        if (intent == null) return false
        val action = intent.action ?: return false
        if (action != NfcAdapter.ACTION_TAG_DISCOVERED &&
            action != NfcAdapter.ACTION_TECH_DISCOVERED &&
            action != NfcAdapter.ACTION_NDEF_DISCOVERED) {
            return false
        }
        @Suppress("DEPRECATION")
        val tag: Tag? = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        }
        if (tag == null) return false

        vibrateShort(activity)
        val result = when (activeMode) {
            1 -> writePendingToTag(tag)
            2 -> cloneLastToTag(tag)
            3 -> eraseTag(tag)
            4 -> lockTagReadOnly(tag)
            else -> readTagDetails(tag)
        }

        // Return to safe READ mode after any destructive/write action
        if (activeMode != 0) activeMode = 0
        lastTagSummary = result
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        scanHistory.add(0, "[$ts] UID: ${bytesToHex(tag.id)} • ${result.lines().firstOrNull() ?: "Tag"}")
        if (scanHistory.size > 10) scanHistory.removeAt(scanHistory.size - 1)

        activity.runOnUiThread {
            updateLiveViews(activity)
            Toast.makeText(activity, result.lines().firstOrNull() ?: "NFC Tag Processed", Toast.LENGTH_SHORT).show()
        }
        return true
    }

    @JvmStatic
    fun buildNfcToolsView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.adaptColor(activity, UiKit.green())
        val red = UiKit.red()

        val adapter = NfcAdapter.getDefaultAdapter(activity)
        val pm = activity.packageManager

        // 1. NFC Hardware & Radio Status Card
        val hwCard = UiKit.card(activity, accent)
        hwCard.addView(UiKit.cardTitle(activity, "NFC HARDWARE & STATUS", accent))
        hwCard.addView(UiKit.kvRow(activity, "NFC Adapter", if (adapter != null) "Available" else "Not Supported on Device",
            if (adapter != null) green else red))
        hwCard.addView(UiKit.kvRow(activity, "NFC Radio", when {
            adapter == null -> "Unavailable"
            adapter.isEnabled -> "Enabled & Listening"
            else -> "Turned OFF"
        }, if (adapter?.isEnabled == true) green else UiKit.amber()))
        hwCard.addView(UiKit.kvRow(activity, "Host Card Emulation", if (pm.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION)) "Supported (HCE)" else "No"))
        hwCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Open NFC Settings", accent) {
                try {
                    activity.startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
                } catch (_: Exception) {
                    activity.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                }
            },
            UiKit.neonButton(activity, "Refresh Status", sec) {
                Toast.makeText(activity, if (NfcAdapter.getDefaultAdapter(activity)?.isEnabled == true) "NFC is ON & ready!" else "Please turn ON NFC in Settings", Toast.LENGTH_SHORT).show()
            }
        ))
        root.addView(hwCard)

        // 2. Live NFC Reader & Active Mode Card
        val readCard = UiKit.card(activity, accent)
        readCard.addView(UiKit.cardTitle(activity, "NFC TAG READER & INSPECTOR", accent))

        val banner = TextView(activity).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f * UiKit.fontScale(activity))
            typeface = Typeface.DEFAULT_BOLD
            setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 10), UiKit.dp(activity, 12), UiKit.dp(activity, 10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = UiKit.dp(activity, 10)
            }
        }
        statusBannerRef = banner
        readCard.addView(banner)

        val outTv = TextView(activity).apply {
            setTextColor(UiKit.textPrimary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f * UiKit.fontScale(activity))
            typeface = Typeface.MONOSPACE
            setLineSpacing(0f, 1.2f)
            setBackground(UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 12, 1, activity))
            setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 10), UiKit.dp(activity, 12), UiKit.dp(activity, 10))
        }
        outputViewRef = outTv
        readCard.addView(outTv)

        readCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Read Mode", accent) {
                activeMode = 0
                updateLiveViews(activity)
                Toast.makeText(activity, "READ mode active — tap an NFC tag", Toast.LENGTH_SHORT).show()
            },
            UiKit.neonButton(activity, "Copy UID", green) {
                if (lastTagUid.isEmpty()) {
                    Toast.makeText(activity, "Scan a tag first", Toast.LENGTH_SHORT).show()
                } else {
                    copyClip(activity, "NFC Tag UID", lastTagUid)
                }
            },
            UiKit.neonButton(activity, "Copy Dump", sec) {
                copyClip(activity, "NFC Tag Dump", lastTagSummary)
            }
        ))
        root.addView(readCard)

        // 3. NFC NDEF Tag Writer Card
        val writeCard = UiKit.card(activity, green)
        writeCard.addView(UiKit.cardTitle(activity, "NFC NDEF TAG WRITER", green))
        writeCard.addView(UiKit.subLabel(activity, "Record Type"))

        val fieldContainer = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val input1 = styledInput(activity, "Enter text to write to NFC tag...", pendingPayload1)
        val input2 = styledInput(activity, "Wi-Fi Password (optional)", pendingPayload2)

        fun updateHints() {
            when (writeType) {
                0 -> {
                    input1.hint = "Text message (e.g. Hello SpecLab)"
                    input1.inputType = InputType.TYPE_CLASS_TEXT
                    input2.visibility = View.GONE
                }
                1 -> {
                    input1.hint = "URL (e.g. https://example.com)"
                    input1.inputType = InputType.TYPE_TEXT_VARIATION_URI
                    input2.visibility = View.GONE
                }
                2 -> {
                    input1.hint = "Wi-Fi Network Name (SSID)"
                    input1.inputType = InputType.TYPE_CLASS_TEXT
                    input2.hint = "Wi-Fi Password"
                    input2.visibility = View.VISIBLE
                }
                3 -> {
                    input1.hint = "Phone Number (e.g. +919876543210)"
                    input1.inputType = InputType.TYPE_CLASS_PHONE
                    input2.visibility = View.GONE
                }
                else -> {
                    input1.hint = "Android Package (e.g. com.speclab.app)"
                    input1.inputType = InputType.TYPE_CLASS_TEXT
                    input2.visibility = View.GONE
                }
            }
        }

        val segWrap = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        fun renderSeg() {
            segWrap.removeAllViews()
            segWrap.addView(UiKit.segmentedControl(activity, arrayOf("Text", "URL", "Wi-Fi", "Phone", "App"), writeType, green) { idx ->
                writeType = idx
                updateHints()
                renderSeg()
            })
        }
        renderSeg()
        writeCard.addView(segWrap)
        updateHints()
        fieldContainer.addView(input1)
        fieldContainer.addView(input2)
        writeCard.addView(fieldContainer)

        writeCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Arm Write Mode (Tap Tag)", green) {
                val v1 = input1.text.toString().trim()
                if (v1.isEmpty()) {
                    Toast.makeText(activity, "Enter data to write first", Toast.LENGTH_SHORT).show()
                    return@neonButton
                }
                pendingPayload1 = v1
                pendingPayload2 = input2.text.toString().trim()
                activeMode = 1
                updateLiveViews(activity)
                Toast.makeText(activity, "WRITE ARMED — Hold a writable NFC tag to the phone!", Toast.LENGTH_LONG).show()
            }
        ))
        root.addView(writeCard)

        // 4. NFC Clone, Erase & Lock Utilities Card
        val utilCard = UiKit.card(activity, sec)
        utilCard.addView(UiKit.cardTitle(activity, "NFC CLONE, ERASE & LOCK", sec))
        utilCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Clone Last Tag", accent) {
                if (lastNdefMessage == null) {
                    Toast.makeText(activity, "Read an NDEF tag first to clone its records", Toast.LENGTH_LONG).show()
                } else {
                    activeMode = 2
                    updateLiveViews(activity)
                    Toast.makeText(activity, "CLONE ARMED — Tap target blank/writable NFC tag!", Toast.LENGTH_LONG).show()
                }
            },
            UiKit.neonButton(activity, "Erase Tag", UiKit.amber()) {
                activeMode = 3
                updateLiveViews(activity)
                Toast.makeText(activity, "ERASE ARMED — Tap writable NFC tag to clear it", Toast.LENGTH_LONG).show()
            }
        ))
        utilCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Lock Tag (Permanent Read-Only)", red) {
                AlertDialog.Builder(activity)
                    .setTitle("Permanent NFC Lock Warning")
                    .setMessage("Locking an NFC tag makes it permanently read-only and CANNOT be undone. Continue and arm LOCK mode?")
                    .setPositiveButton("Arm Lock Mode") { _, _ ->
                        activeMode = 4
                        updateLiveViews(activity)
                        Toast.makeText(activity, "LOCK ARMED — Tap NFC tag to permanently lock", Toast.LENGTH_LONG).show()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        ))
        root.addView(utilCard)

        // 5. Recent NFC Scan History
        val histCard = UiKit.card(activity, accent)
        histCard.addView(UiKit.cardTitle(activity, "RECENT NFC SCAN HISTORY", accent))
        val hTv = TextView(activity).apply {
            setTextColor(UiKit.textSecondary(activity))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f * UiKit.fontScale(activity))
            setLineSpacing(0f, 1.25f)
        }
        historyViewRef = hTv
        histCard.addView(hTv)
        root.addView(histCard)

        updateLiveViews(activity)
        return root
    }

    private fun updateLiveViews(ctx: Context) {
        val banner = statusBannerRef
        if (banner != null) {
            val (msg, col) = when (activeMode) {
                1 -> Pair("WRITE ARMED — Hold writable NFC tag to phone...", UiKit.adaptColor(ctx, UiKit.green()))
                2 -> Pair("CLONE ARMED — Tap target tag to copy NDEF...", UiKit.accentPrimary(ctx))
                3 -> Pair("ERASE ARMED — Tap tag to wipe NDEF data...", UiKit.adaptColor(ctx, UiKit.amber()))
                4 -> Pair("LOCK ARMED — Tap tag to make READ-ONLY...", UiKit.red())
                else -> Pair("READ MODE — Tap any NFC tag or card to inspect", UiKit.accentPrimary(ctx))
            }
            banner.text = msg
            banner.setTextColor(col)
            banner.setBackground(UiKit.roundedRect(
                Color.argb(if (UiKit.isLight(ctx)) 26 else 36, Color.red(col), Color.green(col), Color.blue(col)),
                Color.argb(150, Color.red(col), Color.green(col), Color.blue(col)), 10, 1, ctx
            ))
        }
        outputViewRef?.text = lastTagSummary
        historyViewRef?.text = if (scanHistory.isEmpty()) "No tags scanned in this session yet." else scanHistory.joinToString("\n")
    }

    private fun styledInput(ctx: Context, hintTxt: String, initial: String): EditText {
        return EditText(ctx).apply {
            hint = hintTxt
            setText(initial)
            setTextColor(UiKit.textPrimary(ctx))
            setHintTextColor(UiKit.textSecondary(ctx))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f * UiKit.fontScale(ctx))
            setBackground(UiKit.roundedRect(UiKit.tileColor(ctx), UiKit.borderColor(ctx), 10, 1, ctx))
            setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 10), UiKit.dp(ctx, 12), UiKit.dp(ctx, 10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = UiKit.dp(ctx, 8)
            }
        }
    }

    private fun readTagDetails(tag: Tag): String {
        val sb = StringBuilder()
        val uidHex = bytesToHex(tag.id)
        lastTagUid = uidHex
        val uidDec = try {
            var v = 0L
            for (b in tag.id) v = (v shl 8) or (b.toLong() and 0xFFL)
            v.toString()
        } catch (_: Exception) { "N/A" }
        val techs = tag.techList.map { it.substringAfterLast('.') }

        sb.append("TAG READ SUCCESS\n")
        sb.append("UID (Hex)  : ").append(uidHex).append("\n")
        sb.append("UID (Dec)  : ").append(uidDec).append("\n")
        sb.append("Techs      : ").append(techs.joinToString(", ")).append("\n")

        try {
            val nfca = NfcA.get(tag)
            if (nfca != null) {
                sb.append("ATQA / SAK : ").append(bytesToHex(nfca.atqa)).append(" / 0x").append(String.format("%02X", nfca.sak)).append("\n")
            }
        } catch (_: Exception) {}

        try {
            val mc = MifareClassic.get(tag)
            if (mc != null) sb.append("MIFARE     : Classic (${mc.size} B, ${mc.sectorCount} sectors)\n")
        } catch (_: Exception) {}
        try {
            val mu = MifareUltralight.get(tag)
            if (mu != null) sb.append("MIFARE     : Ultralight (type ${mu.type})\n")
        } catch (_: Exception) {}

        val ndef = Ndef.get(tag)
        if (ndef != null) {
            try {
                ndef.connect()
                val msg = ndef.ndefMessage ?: ndef.cachedNdefMessage
                lastNdefMessage = msg
                val used = msg?.toByteArray()?.size ?: 0
                sb.append("NDEF Type  : ").append(ndef.type ?: "Standard").append("\n")
                sb.append("Capacity   : ").append("$used / ${ndef.maxSize} bytes\n")
                sb.append("Writable   : ").append(if (ndef.isWritable) "Yes (Writable)" else "No (Read-Only)").append("\n")
                sb.append("Can Lock   : ").append(if (ndef.canMakeReadOnly()) "Yes" else "No").append("\n")
                if (msg != null && msg.records.isNotEmpty()) {
                    sb.append("\n--- NDEF RECORDS (${msg.records.size}) ---\n")
                    msg.records.forEachIndexed { idx, rec ->
                        sb.append("#${idx + 1}: ").append(decodeRecord(rec)).append("\n")
                    }
                } else {
                    sb.append("\nNDEF Tag is empty (0 records).")
                }
                ndef.close()
            } catch (e: Exception) {
                sb.append("NDEF Read Error: ${e.message}")
            }
        } else {
            lastNdefMessage = null
            val fmt = NdefFormatable.get(tag)
            sb.append("NDEF Status: ").append(if (fmt != null) "Blank / NDEF Formatable" else "Non-NDEF Raw Tag")
        }
        return sb.toString().trim()
    }

    private fun buildPendingMessage(): NdefMessage {
        val record = when (writeType) {
            0 -> NdefRecord.createTextRecord("en", pendingPayload1)
            1 -> {
                val url = if (pendingPayload1.startsWith("http://") || pendingPayload1.startsWith("https://")) pendingPayload1 else "https://$pendingPayload1"
                NdefRecord.createUri(url)
            }
            2 -> {
                val wifiStr = "WIFI:T:WPA;S:$pendingPayload1;P:$pendingPayload2;;"
                NdefRecord.createTextRecord("en", wifiStr)
            }
            3 -> NdefRecord.createUri("tel:$pendingPayload1")
            else -> NdefRecord.createApplicationRecord(pendingPayload1)
        }
        return NdefMessage(arrayOf(record))
    }

    private fun writePendingToTag(tag: Tag): String {
        val msg = buildPendingMessage()
        return writeMessageToTag(tag, msg, "WRITE")
    }

    private fun cloneLastToTag(tag: Tag): String {
        val msg = lastNdefMessage ?: return "CLONE FAILED: No scanned NDEF message in memory."
        return writeMessageToTag(tag, msg, "CLONE")
    }

    private fun eraseTag(tag: Tag): String {
        val empty = NdefMessage(arrayOf(NdefRecord(NdefRecord.TNF_EMPTY, ByteArray(0), ByteArray(0), ByteArray(0))))
        return writeMessageToTag(tag, empty, "ERASE")
    }

    private fun writeMessageToTag(tag: Tag, msg: NdefMessage, op: String): String {
        val bytes = msg.toByteArray()
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            return try {
                ndef.connect()
                if (!ndef.isWritable) {
                    ndef.close()
                    return "$op FAILED: Tag is Read-Only (locked)."
                }
                if (ndef.maxSize < bytes.size) {
                    ndef.close()
                    return "$op FAILED: Data (${bytes.size} B) exceeds tag capacity (${ndef.maxSize} B)."
                }
                ndef.writeNdefMessage(msg)
                ndef.close()
                "$op SUCCESS!\nUID: ${bytesToHex(tag.id)}\nBytes written: ${bytes.size} / ${ndef.maxSize} B"
            } catch (e: Exception) {
                "$op ERROR: ${e.message}"
            }
        }
        val fmt = NdefFormatable.get(tag)
        if (fmt != null) {
            return try {
                fmt.connect()
                fmt.format(msg)
                fmt.close()
                "$op + FORMAT SUCCESS!\nUID: ${bytesToHex(tag.id)}\nBytes written: ${bytes.size} B"
            } catch (e: Exception) {
                "$op FORMAT ERROR: ${e.message}"
            }
        }
        return "$op FAILED: Tag does not support NDEF writing."
    }

    private fun lockTagReadOnly(tag: Tag): String {
        val ndef = Ndef.get(tag) ?: return "LOCK FAILED: Tag is not NDEF."
        return try {
            ndef.connect()
            if (!ndef.canMakeReadOnly()) {
                ndef.close()
                return "LOCK FAILED: This tag cannot be locked."
            }
            val ok = ndef.makeReadOnly()
            ndef.close()
            if (ok) "TAG PERMANENTLY LOCKED (READ-ONLY)\nUID: ${bytesToHex(tag.id)}" else "LOCK FAILED on tag."
        } catch (e: Exception) {
            "LOCK ERROR: ${e.message}"
        }
    }

    private fun decodeRecord(rec: NdefRecord): String {
        val tnf = rec.tnf
        val type = String(rec.type, Charset.forName("US-ASCII"))
        val payload = rec.payload
        if (tnf == NdefRecord.TNF_WELL_KNOWN && type == "T" && payload.isNotEmpty()) {
            val enc = if ((payload[0].toInt() and 0x80) == 0) "UTF-8" else "UTF-16"
            val langLen = payload[0].toInt() and 0x3F
            val text = if (payload.size > 1 + langLen) String(payload, 1 + langLen, payload.size - 1 - langLen, Charset.forName(enc)) else ""
            return "[TEXT] $text"
        }
        if (tnf == NdefRecord.TNF_WELL_KNOWN && type == "U" && payload.isNotEmpty()) {
            val uri = rec.toUri()?.toString() ?: String(payload, 1, payload.size - 1, Charset.forName("UTF-8"))
            return "[URI] $uri"
        }
        if (tnf == NdefRecord.TNF_EXTERNAL_TYPE && type == "android.com:pkg") {
            return "[APP] ${String(payload, Charset.forName("UTF-8"))}"
        }
        if (tnf == NdefRecord.TNF_MIME_MEDIA) {
            val preview = String(payload, Charset.forName("UTF-8")).take(100)
            return "[MIME:$type] $preview"
        }
        if (tnf == NdefRecord.TNF_EMPTY) return "[EMPTY]"
        return "[RAW TNF=$tnf] ${bytesToHex(payload).take(60)}"
    }

    private fun bytesToHex(bytes: ByteArray?): String {
        if (bytes == null || bytes.isEmpty()) return "N/A"
        return bytes.joinToString(":") { String.format("%02X", it) }
    }

    private fun copyClip(ctx: Context, label: String, text: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(ctx, "$label copied!", Toast.LENGTH_SHORT).show()
    }

    private fun vibrateShort(ctx: Context) {
        try {
            @Suppress("DEPRECATION")
            val v = ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            @Suppress("DEPRECATION")
            v?.vibrate(45L)
        } catch (_: Exception) {}
    }
}
