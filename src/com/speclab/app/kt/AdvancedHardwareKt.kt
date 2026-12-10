package com.speclab.app.kt

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.usb.UsbManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaCodecList
import android.media.MediaDrm
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import com.speclab.app.HardwareCollector
import com.speclab.app.UiKit
import java.io.File
import java.util.Locale
import java.util.UUID

object AdvancedHardwareKt {

    private val WIDEVINE_UUID = UUID(-0x121074568629b532L, -0x5c37d8232ae2de13L)

    @JvmStatic
    fun getThermalZones(ctx: Context): LinkedHashMap<String, String> {
        val map = LinkedHashMap<String, String>()
        for (i in 0 until 35) {
            val type = HardwareCollector.readFirstLine("/sys/class/thermal/thermal_zone$i/type")
            val raw = HardwareCollector.readFirstLine("/sys/class/thermal/thermal_zone$i/temp")
            if (type.isNotEmpty() && raw.isNotEmpty()) {
                val v = raw.toFloatOrNull() ?: continue
                val c = when {
                    v > 1000f -> v / 1000f
                    v > 200f -> v / 10f
                    else -> v
                }
                if (c in -20f..130f) {
                    map["$type (zone$i)"] = UiKit.formatTemp(ctx, c)
                }
            }
        }
        if (map.isEmpty()) {
            map["Battery Sensor (Fallback)"] = UiKit.formatTemp(ctx, HardwareCollector.getBatteryTempCelsius(ctx))
            map["Thermal sysfs"] = "Restricted by SELinux on this ROM"
        }
        return map
    }

    @JvmStatic
    fun getCpuSleepAndPower(): LinkedHashMap<String, String> {
        val map = LinkedHashMap<String, String>()
        val elapsed = SystemClock.elapsedRealtime()
        val uptime = SystemClock.uptimeMillis()
        val deepSleep = (elapsed - uptime).coerceAtLeast(0L)
        val pct = if (elapsed > 0) (100.0 * deepSleep / elapsed) else 0.0
        map["Total Uptime (w/ Sleep)"] = formatDuration(elapsed)
        map["Awake Time"] = formatDuration(uptime)
        map["Deep Sleep Time"] = "${formatDuration(deepSleep)} (${String.format(Locale.US, "%.1f%%", pct)})"
        val idleDriver = HardwareCollector.readFirstLine("/sys/devices/system/cpu/cpuidle/current_driver")
        val idleGov = HardwareCollector.readFirstLine("/sys/devices/system/cpu/cpuidle/current_governor")
        map["CPU Idle Driver"] = idleDriver.ifEmpty { "Standard / Restricted" }
        map["CPU Idle Governor"] = idleGov.ifEmpty { "Standard / Restricted" }
        return map
    }

    @JvmStatic
    fun getCodecsAndDrm(): LinkedHashMap<String, String> {
        val map = LinkedHashMap<String, String>()
        try {
            val drm = MediaDrm(WIDEVINE_UUID)
            val sec = drm.getPropertyString("securityLevel")
            val ver = drm.getPropertyString("version")
            val hdcp = try { drm.getPropertyString("maxHdcpLevel") } catch (_: Exception) { "N/A" }
            map["Widevine DRM Level"] = sec.ifEmpty { "Unknown" }
            map["Widevine Version"] = ver.ifEmpty { "Unknown" }
            map["Max HDCP Level"] = hdcp
            drm.close()
        } catch (_: Exception) {
            map["Widevine DRM"] = "Not Supported / Unavailable"
        }

        try {
            val list = MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos
            var hwCount = 0
            var swCount = 0
            val highlights = mutableListOf<String>()
            for (info in list) {
                val isHw = if (Build.VERSION.SDK_INT >= 29) info.isHardwareAccelerated
                else !info.name.startsWith("OMX.google.", true) && !info.name.startsWith("c2.android.", true)
                if (isHw) hwCount++ else swCount++
                if (isHw && !info.isEncoder) {
                    for (t in info.supportedTypes) {
                        val lower = t.lowercase(Locale.US)
                        if (lower.contains("hevc") && !highlights.contains("HEVC/H.265")) highlights.add("HEVC/H.265")
                        if (lower.contains("av01") && !highlights.contains("AV1")) highlights.add("AV1")
                        if (lower.contains("vp9") && !highlights.contains("VP9")) highlights.add("VP9")
                        if (lower.contains("dolby") && !highlights.contains("Dolby Vision")) highlights.add("Dolby Vision")
                    }
                }
            }
            map["Hardware Codecs"] = "$hwCount accelerated"
            map["Software Codecs"] = "$swCount software"
            map["HW Video Decoders"] = if (highlights.isEmpty()) "AVC / Standard" else highlights.joinToString(", ")
        } catch (_: Exception) {
            map["Codecs"] = "Unavailable"
        }
        return map
    }

    @JvmStatic
    fun getKernelTreblePartitions(): LinkedHashMap<String, String> {
        val map = LinkedHashMap<String, String>()
        map["Kernel Release"] = System.getProperty("os.version") ?: "Unknown"
        map["Kernel Arch"] = System.getProperty("os.arch") ?: "Unknown"
        val enforce = HardwareCollector.readFirstLine("/sys/fs/selinux/enforce")
        map["SELinux Status"] = when (enforce) {
            "1" -> "Enforcing"
            "0" -> "Permissive"
            else -> "Enforcing (Restricted read)"
        }
        val treble = HardwareCollector.getProp("ro.treble.enabled")
        map["Project Treble"] = if (treble == "true") "Supported" else "No / Unknown"
        val ab = HardwareCollector.getProp("ro.build.ab_update")
        val slot = HardwareCollector.getProp("ro.boot.slot_suffix")
        map["Seamless A/B Updates"] = if (ab == "true") "Supported (Active Slot: ${slot.ifEmpty { "_a" }})" else "Legacy A-Only"
        val dynPart = HardwareCollector.getProp("ro.boot.dynamic_partitions")
        map["Dynamic Partitions"] = if (dynPart == "true") "Enabled" else "Standard"
        return map
    }

    @JvmStatic
    fun getUsbAndCharging(ctx: Context): LinkedHashMap<String, String> {
        val map = LinkedHashMap<String, String>()
        val hasOtg = ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_USB_HOST)
        map["USB OTG Host"] = if (hasOtg) "Supported" else "Not Supported"
        try {
            val um = ctx.getSystemService(Context.USB_SERVICE) as? UsbManager
            val devs = um?.deviceList?.values?.map { it.productName ?: it.deviceName } ?: emptyList()
            map["Connected USB Devices"] = if (devs.isEmpty()) "None" else devs.joinToString(", ")
        } catch (_: Exception) {
            map["Connected USB Devices"] = "None"
        }

        val bi = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val mv = bi?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val curUa = bm?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0L
        val curMa = if (kotlin.math.abs(curUa) > 10000L) curUa / 1000L else curUa
        val watts = kotlin.math.abs((mv / 1000.0) * (curMa / 1000.0))
        val plugged = bi?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val protocol = when {
            plugged == 0 -> "Discharging"
            plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless Qi"
            watts >= 18.0 -> "USB-PD / Quick Charge (Fast)"
            watts >= 10.0 -> "Fast AC Charging"
            plugged == BatteryManager.BATTERY_PLUGGED_USB -> "Standard USB (5V)"
            else -> "Standard AC"
        }
        map["Charging Protocol Est."] = protocol
        map["Live Power (W)"] = String.format(Locale.US, "%.2f W (%d mV • %d mA)", watts, mv, curMa)
        return map
    }

    @JvmStatic
    fun getAudioCapabilities(ctx: Context): LinkedHashMap<String, String> {
        val map = LinkedHashMap<String, String>()
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val rate = am?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE) ?: "48000"
        val frames = am?.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER) ?: "N/A"
        map["Native Output Rate"] = "$rate Hz"
        map["Frames / Buffer"] = frames
        val pm = ctx.packageManager
        val lowLat = pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_LOW_LATENCY)
        val proAudio = pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_PRO)
        map["Low-Latency / Pro Audio"] = when {
            proAudio -> "Pro Audio + Low Latency"
            lowLat -> "Low Latency Supported"
            else -> "Standard"
        }
        val dolby = File("/vendor/lib64/soundfx/libswdap.so").exists() ||
            File("/system/vendor/lib/soundfx/libswdap.so").exists() ||
            HardwareCollector.getProp("ro.vendor.dolby.dax.version").isNotEmpty()
        map["Dolby Atmos / DAP"] = if (dolby) "Detected" else "Not Detected"
        val outs = (if (Build.VERSION.SDK_INT >= 23) am?.getDevices(AudioManager.GET_DEVICES_OUTPUTS) else null)?.map {
            when (it.type) {
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Speaker"
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "3.5mm Jack"
                AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> "USB-C DAC"
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
                else -> ""
            }
        }?.filter { it.isNotEmpty() }?.distinct() ?: emptyList()
        map["Audio Routes"] = if (outs.isEmpty()) "Built-in Speaker" else outs.joinToString(", ")
        return map
    }

    private fun formatDuration(ms: Long): String {
        val s = ms / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        return "${h}h ${m}m"
    }
}
