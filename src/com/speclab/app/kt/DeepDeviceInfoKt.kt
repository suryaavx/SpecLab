package com.speclab.app.kt

import android.app.Activity
import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.telephony.TelephonyManager
import android.text.format.DateFormat
import android.util.DisplayMetrics
import android.view.Display
import android.view.InputDevice
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.Toast
import com.speclab.app.HardwareCollector
import com.speclab.app.UiKit
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.hypot
import kotlin.math.pow

object DeepDeviceInfoKt {

    private fun readSys(path: String): String = try {
        File(path).readText().trim()
    } catch (_: Exception) { "" }

    private fun getProp(key: String): String = try {
        val c = Class.forName("android.os.SystemProperties")
        val m = c.getMethod("get", String::class.java, String::class.java)
        (m.invoke(null, key, "") as? String)?.trim() ?: ""
    } catch (_: Exception) { "" }

    private fun yesNo(b: Boolean): String = if (b) "Supported" else "No"

    @JvmStatic
    fun buildAllSpecsView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val green = UiKit.adaptColor(activity, UiKit.green())
        val safeMode = UiKit.prefs(activity).getBoolean("privacy_safe_mode", false)

        val sections = LinkedHashMap<String, LinkedHashMap<String, String>>()
        sections["SILICON, CPU & INSTRUCTION SETS"] = collectSilicon(activity)
        sections["OS, BUILD, SECURITY & PARTITIONS"] = collectOsSecurity(activity, safeMode)
        sections["MEMORY, ZRAM, JVM & STORAGE MOUNTS"] = collectMemoryStorage(activity)
        sections["DISPLAY, HDR & WINDOW METRICS"] = collectDisplay(activity)
        sections["RADIO, SIM, WI-FI, BT & NFC HARDWARE"] = collectRadiosAndHardware(activity)
        sections["INPUT DEVICES & SYSTEM ENVIRONMENT"] = collectEnvironment(activity)

        // Quick Action Header Card
        val topCard = UiKit.card(activity, accent)
        topCard.addView(UiKit.cardTitle(activity, "COMPLETE DEVICE SPECIFICATION DUMP", accent))
        topCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Copy All Specs", accent) {
                val sb = StringBuilder("SpecLab Full Device Specification\n====================================\n")
                for ((sec, map) in sections) {
                    sb.append("\n[").append(sec).append("]\n")
                    for ((k, v) in map) sb.append(k).append(": ").append(v).append("\n")
                }
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("SpecLab All Specs", sb.toString()))
                Toast.makeText(activity, "All device specs copied to clipboard!", Toast.LENGTH_SHORT).show()
            },
            UiKit.neonButton(activity, "Export JSON", green) {
                try {
                    val f = HardwareCollector.exportReport(activity, "json")
                    Toast.makeText(activity, "Exported: ${f.name}", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(activity, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        ))
        root.addView(topCard)

        for ((title, map) in sections) {
            val card = UiKit.card(activity, accent)
            card.addView(UiKit.cardTitle(activity, title, accent))
            for ((k, v) in map) {
                card.addView(UiKit.kvRow(activity, k, v))
            }
            root.addView(card)
        }
        return root
    }

    private fun collectSilicon(@Suppress("UNUSED_PARAMETER") ctx: Context): LinkedHashMap<String, String> {
        val m = LinkedHashMap<String, String>()
        if (Build.VERSION.SDK_INT >= 31) {
            m["SoC Manufacturer"] = Build.SOC_MANUFACTURER.ifEmpty { "Unknown" }
            m["SoC Model"] = Build.SOC_MODEL.ifEmpty { Build.HARDWARE }
        }
        m["Hardware / Board"] = "${Build.HARDWARE} / ${Build.BOARD}"
        val plat = getProp("ro.board.platform")
        if (plat.isNotEmpty()) m["Board Platform"] = plat
        m["CPU Architecture"] = System.getProperty("os.arch") ?: "Unknown"
        m["CPU Cores"] = "${Runtime.getRuntime().availableProcessors()} logical cores"
        m["64-bit ABIs"] = if (Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()) Build.SUPPORTED_64_BIT_ABIS.joinToString(", ") else "None (32-bit only)"
        m["32-bit ABIs"] = if (Build.SUPPORTED_32_BIT_ABIS.isNotEmpty()) Build.SUPPORTED_32_BIT_ABIS.joinToString(", ") else "None (64-bit only)"
        val cpuinfo = readSys("/proc/cpuinfo")
        val feat = cpuinfo.lines().firstOrNull { it.startsWith("Features", true) || it.startsWith("flags", true) }
            ?.substringAfter(":")?.trim()
        if (!feat.isNullOrEmpty()) m["CPU ISA Features"] = feat
        val bogo = cpuinfo.lines().firstOrNull { it.startsWith("BogoMIPS", true) }?.substringAfter(":")?.trim()
        if (!bogo.isNullOrEmpty()) m["BogoMIPS"] = bogo
        val gov = readSys("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor")
        if (gov.isNotEmpty()) m["Active Governor"] = gov
        val availGov = readSys("/sys/devices/system/cpu/cpu0/cpufreq/scaling_available_governors")
        if (availGov.isNotEmpty()) m["Available Governors"] = availGov
        return m
    }

    private fun collectOsSecurity(ctx: Context, safeMode: Boolean): LinkedHashMap<String, String> {
        val m = LinkedHashMap<String, String>()
        m["Manufacturer / Brand"] = "${Build.MANUFACTURER} / ${Build.BRAND}"
        m["Model / Device"] = "${Build.MODEL} (${Build.DEVICE})"
        m["Product Name"] = Build.PRODUCT
        m["Android Version"] = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        if (Build.VERSION.SDK_INT >= 23) {
            m["Security Patch"] = Build.VERSION.SECURITY_PATCH
            m["Base OS"] = Build.VERSION.BASE_OS.ifEmpty { "Stock" }
        }
        val firstApi = getProp("ro.product.first_api_level")
        if (firstApi.isNotEmpty()) m["Shipping API Level"] = "API $firstApi"
        m["Build ID / Type"] = if (safeMode) "•••••• (Hidden)" else "${Build.DISPLAY} (${Build.TYPE})"
        m["Build Tags"] = Build.TAGS ?: "Unknown"
        m["Build Date"] = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(Build.TIME))
        m["Baseband / Radio"] = try { Build.getRadioVersion() ?: "Unknown" } catch (_: Exception) { "Unknown" }
        m["Bootloader"] = if (safeMode) "•••••• (Hidden)" else (Build.BOOTLOADER ?: "Unknown")
        m["Fingerprint"] = if (safeMode) "•••••• (Hidden)" else Build.FINGERPRINT
        m["Kernel Version"] = System.getProperty("os.version") ?: "Unknown"
        val procVer = readSys("/proc/version")
        if (procVer.isNotEmpty()) m["Linux Kernel Full"] = procVer.take(140)
        val selinux = getProp("ro.boot.selinux").ifEmpty {
            when (readSys("/sys/fs/selinux/enforce")) {
                "1" -> "Enforcing"
                "0" -> "Permissive"
                else -> "Enforcing (Restricted)"
            }
        }
        m["SELinux Status"] = selinux
        val vb = getProp("ro.boot.verifiedbootstate")
        val lock = getProp("ro.boot.flash.locked")
        m["Verified Boot / Lock"] = "${vb.ifEmpty { "Unknown" }.uppercase(Locale.US)} • ${if (lock == "1") "Locked" else if (lock == "0") "Unlocked" else "Unknown"}"
        val treble = getProp("ro.treble.enabled")
        val ab = getProp("ro.build.ab_update")
        val slot = getProp("ro.boot.slot_suffix")
        val dyn = getProp("ro.boot.dynamic_partitions")
        m["Project Treble"] = if (treble == "true") "Enabled (VNDK ${getProp("ro.vndk.version").ifEmpty { "Yes" }})" else "No / Legacy"
        m["A/B Seamless Updates"] = if (ab == "true") "Yes (Active slot: ${slot.ifEmpty { "_a" }})" else "No (A-only)"
        m["Dynamic Partitions"] = if (dyn == "true") "Enabled" else "Standard"
        val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val enc = when (dpm?.storageEncryptionStatus) {
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE -> "Encrypted (Active)"
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_PER_USER -> "File-Based Encryption (FBE)"
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_DEFAULT_KEY -> "Encrypted (Default Key)"
            DevicePolicyManager.ENCRYPTION_STATUS_INACTIVE -> "Not Encrypted"
            else -> "Unknown"
        }
        m["Storage Encryption"] = enc
        val pm = ctx.packageManager
        val strongBox = Build.VERSION.SDK_INT >= 28 && pm.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)
        m["Hardware StrongBox"] = yesNo(strongBox)
        m["Biometrics HW"] = listOfNotNull(
            if (Build.VERSION.SDK_INT >= 23 && pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)) "Fingerprint" else null,
            if (Build.VERSION.SDK_INT >= 29 && pm.hasSystemFeature(PackageManager.FEATURE_FACE)) "Face" else null,
            if (Build.VERSION.SDK_INT >= 29 && pm.hasSystemFeature(PackageManager.FEATURE_IRIS)) "Iris" else null
        ).joinToString(", ").ifEmpty { "None" }
        m["Root Detection"] = if (HardwareCollector.isRooted()) "Rooted (su/test-keys)" else "Not Rooted"
        return m
    }

    private fun collectMemoryStorage(ctx: Context): LinkedHashMap<String, String> {
        val m = LinkedHashMap<String, String>()
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        m["Total RAM"] = HardwareCollector.formatBytes(mi.totalMem)
        m["Available RAM"] = HardwareCollector.formatBytes(mi.availMem)
        m["Low-Memory Threshold"] = HardwareCollector.formatBytes(mi.threshold)
        val meminfo = readSys("/proc/meminfo")
        fun memKb(key: String): String {
            val line = meminfo.lines().firstOrNull { it.startsWith("$key:") } ?: return ""
            val kb = line.replace(Regex("[^0-9]"), "").toLongOrNull() ?: return ""
            return HardwareCollector.formatBytes(kb * 1024L)
        }
        val cached = memKb("Cached")
        val swapTot = memKb("SwapTotal")
        val swapFree = memKb("SwapFree")
        if (cached.isNotEmpty()) m["Page Cache"] = cached
        if (swapTot.isNotEmpty()) m["ZRAM / Swap"] = "$swapTot (Free: $swapFree)"

        val rt = Runtime.getRuntime()
        m["App ART Heap"] = "${HardwareCollector.formatBytes(rt.totalMemory() - rt.freeMemory())} used / ${HardwareCollector.formatBytes(rt.maxMemory())} max"
        m["Java / ART VM"] = "${System.getProperty("java.vm.name") ?: "ART"} ${System.getProperty("java.vm.version") ?: ""}".trim()

        fun addMount(label: String, dir: File) {
            try {
                val sf = StatFs(dir.path)
                val tot = sf.totalBytes
                val free = sf.availableBytes
                val used = (tot - free).coerceAtLeast(0L)
                val pct = (100L * used / tot.coerceAtLeast(1L)).toInt()
                m[label] = "${HardwareCollector.formatBytes(used)} / ${HardwareCollector.formatBytes(tot)} ($pct%)"
            } catch (_: Exception) {}
        }
        addMount("Internal Data (/data)", Environment.getDataDirectory())
        addMount("System Partition (/system)", Environment.getRootDirectory())
        addMount("External Storage", Environment.getExternalStorageDirectory())
        return m
    }

    private fun collectDisplay(ctx: Context): LinkedHashMap<String, String> {
        val m = LinkedHashMap<String, String>()
        val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        val disp: Display? = wm?.defaultDisplay
        @Suppress("DEPRECATION")
        disp?.getRealMetrics(dm)
        val w = dm.widthPixels
        val h = dm.heightPixels
        m["Physical Resolution"] = "$w × $h px"
        val inches = if (dm.xdpi > 0 && dm.ydpi > 0) hypot((w / dm.xdpi).toDouble(), (h / dm.ydpi).toDouble()) else 0.0
        if (inches > 0.5) m["Screen Diagonal"] = String.format(Locale.US, "%.2f inches", inches)
        m["Density (DPI)"] = "${dm.densityDpi} dpi (x:${dm.xdpi.toInt()} y:${dm.ydpi.toInt()})"
        val g = gcd(w.coerceAtLeast(1), h.coerceAtLeast(1))
        m["Aspect Ratio"] = "${h / g}:${w / g} (${String.format(Locale.US, "%.2f:1", h.toDouble() / w.coerceAtLeast(1))})"
        if (disp != null) {
            m["Active Refresh Rate"] = String.format(Locale.US, "%.1f Hz", disp.refreshRate)
            if (Build.VERSION.SDK_INT >= 23) {
                val modes = disp.supportedModes.map { "${it.refreshRate.toInt()}Hz" }.distinct().joinToString(", ")
                if (modes.isNotEmpty()) m["Supported Modes"] = modes
            }
            if (Build.VERSION.SDK_INT >= 24) {
                @Suppress("DEPRECATION") val hdr = disp.hdrCapabilities?.supportedHdrTypes?.map {
                    when (it) {
                        Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
                        Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
                        Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
                        Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> "HDR10+"
                        else -> "HDR"
                    }
                }?.distinct()?.joinToString(", ")
                m["HDR Formats"] = if (hdr.isNullOrEmpty()) "SDR Only" else hdr
            }
            if (Build.VERSION.SDK_INT >= 26) {
                m["Wide Color Gamut"] = yesNo(disp.isWideColorGamut)
            }
        }
        val bright = try { Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS) } catch (_: Exception) { -1 }
        if (bright >= 0) m["Screen Brightness"] = "${(bright * 100) / 255}% ($bright / 255)"
        m["System Font Scale"] = String.format(Locale.US, "%.2fx", ctx.resources.configuration.fontScale)
        return m
    }

    private fun collectRadiosAndHardware(ctx: Context): LinkedHashMap<String, String> {
        val m = LinkedHashMap<String, String>()
        val pm = ctx.packageManager
        val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        if (tm != null) {
            val pt = when (tm.phoneType) {
                TelephonyManager.PHONE_TYPE_GSM -> "GSM"
                TelephonyManager.PHONE_TYPE_CDMA -> "CDMA"
                TelephonyManager.PHONE_TYPE_SIP -> "SIP"
                else -> "None"
            }
            m["Radio / Phone Type"] = pt
            val op = tm.networkOperatorName
            if (!op.isNullOrEmpty()) m["Carrier / Network"] = op
            val simOp = tm.simOperatorName
            if (!simOp.isNullOrEmpty()) m["SIM Operator"] = "$simOp (${tm.simCountryIso.uppercase(Locale.US)})"
            if (Build.VERSION.SDK_INT >= 30) {
                m["Active Modem Count"] = "${tm.activeModemCount} SIM slot(s)"
            } else if (Build.VERSION.SDK_INT >= 23) {
                @Suppress("DEPRECATION")
                m["Phone / SIM Count"] = "${tm.phoneCount} slot(s)"
            }
        }
        m["eSIM (eUICC)"] = yesNo(Build.VERSION.SDK_INT >= 28 && pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY_EUICC))
        val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val w5 = Build.VERSION.SDK_INT >= 21 && (wm?.is5GHzBandSupported == true)
        val w6 = Build.VERSION.SDK_INT >= 30 && (wm?.is6GHzBandSupported == true)
        m["Wi-Fi Bands"] = listOfNotNull("2.4 GHz", if (w5) "5 GHz" else null, if (w6) "6 GHz (Wi-Fi 6E)" else null).joinToString(" • ")
        m["Wi-Fi Direct / Aware"] = "${yesNo(pm.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT))} / ${yesNo(Build.VERSION.SDK_INT >= 26 && pm.hasSystemFeature(PackageManager.FEATURE_WIFI_AWARE))}"
        m["Bluetooth / BLE"] = "${yesNo(pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH))} / ${yesNo(pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE))}"
        val nfc = NfcAdapter.getDefaultAdapter(ctx)
        m["NFC Hardware"] = if (nfc != null) (if (nfc.isEnabled) "Present (Enabled)" else "Present (Turned Off)") else "Not Present"
        m["NFC HCE (Card Emul.)"] = yesNo(pm.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION))
        m["USB Host (OTG)"] = yesNo(pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST))
        m["IR Blaster"] = yesNo(pm.hasSystemFeature(PackageManager.FEATURE_CONSUMER_IR))
        m["Ultra-Wideband (UWB)"] = yesNo(Build.VERSION.SDK_INT >= 31 && pm.hasSystemFeature("android.hardware.uwb"))
        m["GPS / GNSS"] = yesNo(pm.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS))
        return m
    }

    private fun collectEnvironment(ctx: Context): LinkedHashMap<String, String> {
        val m = LinkedHashMap<String, String>()
        val upMs = SystemClock.elapsedRealtime()
        val awakeMs = SystemClock.uptimeMillis()
        val sleepMs = (upMs - awakeMs).coerceAtLeast(0L)
        val sleepPct = (100L * sleepMs / upMs.coerceAtLeast(1L)).toInt()
        m["System Uptime"] = "${upMs / 3600000}h ${(upMs % 3600000) / 60000}m"
        m["Deep Sleep Ratio"] = "${sleepMs / 3600000}h ${(sleepMs % 3600000) / 60000}m ($sleepPct%)"
        m["System Features"] = "${ctx.packageManager.systemAvailableFeatures.size} Android features"
        val inputs = InputDevice.getDeviceIds().toList().mapNotNull { InputDevice.getDevice(it)?.name }.distinct()
        m["Input Devices (${inputs.size})"] = inputs.take(6).joinToString(", ").ifEmpty { "None" }
        m["Locale / Language"] = "${Locale.getDefault().displayName} (${Locale.getDefault()})"
        m["Timezone"] = "${TimeZone.getDefault().id} (${TimeZone.getDefault().displayName})"
        m["24-Hour Clock"] = if (DateFormat.is24HourFormat(ctx)) "24-Hour" else "12-Hour"
        return m
    }

    private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
}
