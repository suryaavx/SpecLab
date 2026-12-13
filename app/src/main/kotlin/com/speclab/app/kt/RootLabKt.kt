package com.speclab.app.kt

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.ReportContentProvider
import com.speclab.app.UiKit
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Locale
import java.util.concurrent.TimeUnit

object RootLabKt {
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var rootVerified: Boolean? = null

    @JvmStatic
    fun buildRootLabView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)

        // 1. DEEP ROOT, SU, MAGISK / KERNELSU / APATCH & MODULES CHECKER
        val suCard = UiKit.card(activity, accent)
        suCard.addView(UiKit.cardTitle(activity, "ROOT, SU & MODULE ENVIRONMENT", accent))
        val suPaths = listOf(
            "/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su",
            "/data/local/su", "/data/local/bin/su", "/data/local/xbin/su", "/vendor/bin/su"
        )
        val foundSu = suPaths.filter { File(it).exists() }
        val pm = activity.packageManager
        val hasMagisk = isPkgInstalled(pm, "com.topjohnwu.magisk") || File("/sbin/.magisk").exists() || File("/data/adb/magisk").exists()
        val hasKsu = isPkgInstalled(pm, "me.weishu.kernelsu") || isPkgInstalled(pm, "com.rifsxd.ksunext") || File("/data/adb/ksu").exists()
        val hasApatch = isPkgInstalled(pm, "me.bmax.apatch") || File("/data/adb/ap").exists()
        val hasBusybox = File("/system/xbin/busybox").exists() || File("/system/bin/busybox").exists() || File("/sbin/busybox").exists()

        val managers = mutableListOf<String>()
        if (hasMagisk) managers.add("Magisk")
        if (hasKsu) managers.add("KernelSU")
        if (hasApatch) managers.add("APatch")

        val suStatusText = TextView(activity).apply {
            text = when {
                rootVerified == true -> "ROOT ACCESS GRANTED (uid=0)"
                foundSu.isNotEmpty() || managers.isNotEmpty() -> "Root binaries/manager detected — Tap Test Live SU"
                else -> "Not Rooted (Stock / Non-Root Environment)"
            }
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(when {
                rootVerified == true -> UiKit.green()
                foundSu.isNotEmpty() || managers.isNotEmpty() -> UiKit.amber()
                else -> UiKit.textPrimary(activity)
            })
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        suCard.addView(suStatusText)
        suCard.addView(UiKit.kvRow(activity, "SU Binaries", if (foundSu.isEmpty()) "None found" else foundSu.joinToString(", "), if (foundSu.isEmpty()) UiKit.textSecondary(activity) else UiKit.amber()))
        suCard.addView(UiKit.kvRow(activity, "Root Managers", if (managers.isEmpty()) "None detected" else managers.joinToString(" + "), if (managers.isEmpty()) UiKit.textSecondary(activity) else UiKit.green()))
        suCard.addView(UiKit.kvRow(activity, "BusyBox", if (hasBusybox) "Installed" else "Not Detected"))

        val modOut = TextView(activity).apply {
            text = "Tap 'List Modules' to inspect /data/adb/modules (Zygisk, PIF, Shamiko, etc.)."
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, UiKit.dp(activity, 6), 0, UiKit.dp(activity, 6))
        }
        suCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Test Live SU", accent) {
                suStatusText.text = "Requesting su -c id && su -v..."
                suStatusText.setTextColor(accent)
                Thread {
                    val res = runShell("id && su -v 2>/dev/null || true", asRoot = true, timeoutSec = 4)
                    val ok = res.first && res.second.contains("uid=0")
                    rootVerified = ok
                    handler.post {
                        if (ok) {
                            suStatusText.text = "ROOT GRANTED: ${res.second.replace("\n", " • ").trim()}"
                            suStatusText.setTextColor(UiKit.green())
                        } else {
                            suStatusText.text = "No Root Access (${res.second.ifEmpty { "su denied or not installed" }})"
                            suStatusText.setTextColor(UiKit.amber())
                        }
                    }
                }.start()
            },
            UiKit.neonButton(activity, "List Modules (su)", sec) {
                modOut.text = "Scanning /data/adb/modules..."
                Thread {
                    val cmd = "for d in /data/adb/modules/*; do [ -d \"\$d\" ] && n=\$(grep -m1 '^name=' \"\$d/module.prop\" 2>/dev/null | cut -d= -f2) && v=\$(grep -m1 '^version=' \"\$d/module.prop\" 2>/dev/null | cut -d= -f2) && echo \"• \${n:-\$(basename \$d)} (\${v:-?})\"; done"
                    val (ok, out) = runShell(cmd, asRoot = true, timeoutSec = 5)
                    handler.post {
                        modOut.text = when {
                            ok && out.isNotBlank() -> out
                            ok -> "No modules installed in /data/adb/modules."
                            else -> "Root (su) required to inspect /data/adb/modules."
                        }
                        modOut.setTextColor(if (ok) UiKit.textPrimary(activity) else UiKit.amber())
                    }
                }.start()
            }
        ))
        suCard.addView(modOut)
        root.addView(suCard)

        // 2. BOOTLOADER, SELINUX SWITCHER & TREBLE / GKI INSPECTOR
        val bootCard = UiKit.card(activity, sec)
        bootCard.addView(UiKit.cardTitle(activity, "BOOTLOADER, SELINUX & TREBLE / GKI", sec))
        val vbState = getProp("ro.boot.verifiedbootstate").ifEmpty { "Unknown" }
        val flashLocked = getProp("ro.boot.flash.locked")
        val lockLabel = when (flashLocked) {
            "1" -> "Locked (Verified)"
            "0" -> "UNLOCKED"
            else -> if (vbState.equals("orange", true)) "UNLOCKED (Orange)" else "Locked / Restricted"
        }
        val selinux = readSelinuxStatus()
        val slot = getProp("ro.boot.slot_suffix").ifEmpty { "Non-A/B (Single Slot)" }
        val abUpdate = getProp("ro.build.ab_update").ifEmpty { "false" }
        val dynPart = getProp("ro.boot.dynamic_partitions").ifEmpty { "Unknown" }
        val treble = getProp("ro.treble.enabled").ifEmpty { "Unknown" }
        val vndk = getProp("ro.vndk.version").ifEmpty { "N/A" }
        val kernelVer = System.getProperty("os.version") ?: "Unknown"
        val isGki = kernelVer.contains("android12") || kernelVer.contains("android13") ||
            kernelVer.contains("android14") || kernelVer.contains("android15") ||
            kernelVer.contains("android16") || kernelVer.startsWith("5.10") ||
            kernelVer.startsWith("5.15") || kernelVer.startsWith("6.")

        bootCard.addView(UiKit.kvRow(activity, "Bootloader Lock", lockLabel, if (lockLabel.contains("UNLOCKED")) UiKit.amber() else UiKit.green()))
        bootCard.addView(UiKit.kvRow(activity, "Verified Boot State", vbState.uppercase(Locale.US), if (vbState.equals("green", true)) UiKit.green() else UiKit.amber()))
        bootCard.addView(UiKit.kvRow(activity, "SELinux Mode", selinux, if (selinux.contains("Enforcing")) UiKit.green() else UiKit.amber()))
        bootCard.addView(UiKit.kvRow(activity, "A/B Seamless Slot", "$slot (A/B: $abUpdate)"))
        bootCard.addView(UiKit.kvRow(activity, "Dynamic Partitions", dynPart))
        bootCard.addView(UiKit.kvRow(activity, "Project Treble / VNDK", "$treble  /  VNDK $vndk"))
        bootCard.addView(UiKit.kvRow(activity, "Kernel / GKI", "$kernelVer${if (isGki) " (GKI)" else ""}"))
        val seNote = TextView(activity).apply {
            text = "SELinux switcher requires root (resets on reboot)."
            textSize = 11.5f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, UiKit.dp(activity, 6), 0, UiKit.dp(activity, 6))
        }
        bootCard.addView(seNote)
        bootCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "SELinux: Enforcing", UiKit.green()) {
                confirmRootCmd(activity, "Set SELinux Enforcing", "setenforce 1 && getenforce", seNote)
            },
            UiKit.neonButton(activity, "SELinux: Permissive", UiKit.amber()) {
                confirmRootCmd(activity, "Set SELinux Permissive", "setenforce 0 && getenforce", seNote)
            }
        ))
        root.addView(bootCard)

        // 3. PLAY INTEGRITY & DEVICE TRUST PRE-CHECK
        val trustCard = UiKit.card(activity, UiKit.green())
        trustCard.addView(UiKit.cardTitle(activity, "PLAY INTEGRITY & TRUST PRE-CHECK", UiKit.green()))
        val buildTags = Build.TAGS ?: "unknown"
        val isReleaseKeys = buildTags.contains("release-keys")
        val debuggable = getProp("ro.debuggable") == "1"
        val adbOn = try { Settings.Global.getInt(activity.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1 } catch (_: Throwable) { false }
        val devOn = try { Settings.Global.getInt(activity.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1 } catch (_: Throwable) { false }
        val strongBox = Build.VERSION.SDK_INT >= 28 && pm.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)
        val hwKeystore = Build.VERSION.SDK_INT >= 31 && pm.hasSystemFeature(PackageManager.FEATURE_HARDWARE_KEYSTORE)

        val flags = mutableListOf<String>()
        if (lockLabel.contains("UNLOCKED")) flags.add("Unlocked Bootloader")
        if (!isReleaseKeys) flags.add("Non-Release Keys")
        if (debuggable) flags.add("Debuggable ROM")
        if (foundSu.isNotEmpty() || managers.isNotEmpty()) flags.add("Root Traces")

        val readiness = if (flags.isEmpty()) "PASS — Clean Stock Integrity Profile" else "FLAGGED: ${flags.joinToString(", ")}"
        trustCard.addView(UiKit.kvRow(activity, "Integrity Estimate", readiness, if (flags.isEmpty()) UiKit.green() else UiKit.amber()))
        trustCard.addView(UiKit.kvRow(activity, "Build Signing Keys", buildTags, if (isReleaseKeys) UiKit.green() else UiKit.amber()))
        trustCard.addView(UiKit.kvRow(activity, "USB Debugging / Dev", "${if (adbOn) "ADB ON" else "ADB Off"}  •  ${if (devOn) "Dev ON" else "Dev Off"}"))
        trustCard.addView(UiKit.kvRow(activity, "Hardware Keystore", if (strongBox) "StrongBox Hardware" else if (hwKeystore) "TEE Hardware" else "Standard Keystore", accent))
        root.addView(trustCard)

        // 4. ADVANCED ROOT POWER MENU (SU)
        val pwrCard = UiKit.card(activity, UiKit.red())
        pwrCard.addView(UiKit.cardTitle(activity, "ADVANCED ROOT POWER MENU (SU)", UiKit.red()))
        val pwrNote = TextView(activity).apply {
            text = "All reboot actions ask for confirmation first. Non-rooted devices are safely blocked."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        pwrCard.addView(pwrNote)
        pwrCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Reboot", UiKit.amber()) { confirmRootCmd(activity, "Reboot Device", "reboot", pwrNote) },
            UiKit.neonButton(activity, "Recovery", sec) { confirmRootCmd(activity, "Reboot to Recovery", "reboot recovery", pwrNote) },
            UiKit.neonButton(activity, "Fastboot", UiKit.red()) { confirmRootCmd(activity, "Reboot to Bootloader", "reboot bootloader", pwrNote) }
        ))
        pwrCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Soft Reboot", accent) { confirmRootCmd(activity, "Soft Reboot (Restart Zygote)", "setprop ctl.restart zygote", pwrNote) },
            UiKit.neonButton(activity, "Restart UI", UiKit.green()) { confirmRootCmd(activity, "Restart SystemUI", "pkill -f com.android.systemui", pwrNote) },
            UiKit.neonButton(activity, "EDL / DL", UiKit.red()) { confirmRootCmd(activity, "Reboot to EDL / Download Mode", "reboot edl", pwrNote) }
        ))
        root.addView(pwrCard)

        // 5. KERNEL, CPU GOVERNOR, MEMORY & DISPLAY TWEAKS (SU)
        val tuneCard = UiKit.card(activity, accent)
        tuneCard.addView(UiKit.cardTitle(activity, "KERNEL, CPU, RAM & DISPLAY TWEAKS (SU)", accent))
        val curGov = readSysFile("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor")
        val curTcp = readSysFile("/proc/sys/net/ipv4/tcp_congestion_control")
        val curSwap = readSysFile("/proc/sys/vm/swappiness")
        val zramBytes = readSysFile("/sys/block/zram0/disksize").toLongOrNull() ?: 0L
        val zramStr = if (zramBytes > 0L) "${zramBytes / (1024L * 1024L)} MB" else "N/A"

        tuneCard.addView(UiKit.kvRow(activity, "CPU0 Governor", curGov.ifEmpty { "Restricted" }))
        tuneCard.addView(UiKit.kvRow(activity, "TCP Congestion", curTcp.ifEmpty { "Restricted" }))
        tuneCard.addView(UiKit.kvRow(activity, "Swappiness / ZRAM", "${curSwap.ifEmpty { "?" }}  •  ZRAM $zramStr"))

        val tuneNote = TextView(activity).apply {
            text = "Apply runtime kernel tweaks (changes reset after reboot)."
            textSize = 11.5f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, UiKit.dp(activity, 6), 0, UiKit.dp(activity, 6))
        }
        tuneCard.addView(tuneNote)

        tuneCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Gov: schedutil", accent) {
                runRootAction(activity, "for c in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do echo schedutil > \$c 2>/dev/null; done; cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor", tuneNote)
            },
            UiKit.neonButton(activity, "Gov: perf", UiKit.amber()) {
                runRootAction(activity, "for c in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do echo performance > \$c 2>/dev/null; done; cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor", tuneNote)
            },
            UiKit.neonButton(activity, "Gov: powersave", UiKit.green()) {
                runRootAction(activity, "for c in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do echo powersave > \$c 2>/dev/null; done; cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor", tuneNote)
            }
        ))
        tuneCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Drop RAM Cache", UiKit.green()) {
                runRootAction(activity, "sync && echo 3 > /proc/sys/vm/drop_caches && echo 'Page/slab caches dropped'", tuneNote)
            },
            UiKit.neonButton(activity, "TCP: BBR", accent) {
                runRootAction(activity, "echo bbr > /proc/sys/net/ipv4/tcp_congestion_control && cat /proc/sys/net/ipv4/tcp_congestion_control", tuneNote)
            },
            UiKit.neonButton(activity, "Swap: 20", sec) {
                runRootAction(activity, "echo 20 > /proc/sys/vm/swappiness && cat /proc/sys/vm/swappiness", tuneNote)
            }
        ))
        tuneCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Force 120Hz", accent) {
                runRootAction(activity, "settings put system peak_refresh_rate 120.0 && settings put system min_refresh_rate 120.0 && echo 'Refresh rate locked to 120 Hz'", tuneNote)
            },
            UiKit.neonButton(activity, "Auto Hz", UiKit.green()) {
                runRootAction(activity, "settings delete system min_refresh_rate; settings put system peak_refresh_rate 120.0 && echo 'Refresh rate restored to Auto'", tuneNote)
            },
            UiKit.neonButton(activity, "Trim Caches", UiKit.amber()) {
                runRootAction(activity, "pm trim-caches 999G && echo 'System app caches trimmed'", tuneNote)
            }
        ))
        root.addView(tuneCard)

        // 6. BATTERY CHARGING CONTROL & WIRELESS ADB (SU)
        val utilCard = UiKit.card(activity, UiKit.green())
        utilCard.addView(UiKit.cardTitle(activity, "CHARGING CONTROL & WIRELESS ADB (SU)", UiKit.green()))
        val lanIp = getLocalIpv4()
        utilCard.addView(UiKit.kvRow(activity, "Device LAN IP", lanIp))
        val utilNote = TextView(activity).apply {
            text = "Pause/resume charging via kernel power_supply sysfs or enable ADB over Wi-Fi (port 5555)."
            textSize = 11.5f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, UiKit.dp(activity, 4), 0, UiKit.dp(activity, 6))
        }
        utilCard.addView(utilNote)
        utilCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Pause Charge", UiKit.amber()) {
                val cmd = "if [ -w /sys/class/power_supply/battery/input_suspend ]; then echo 1 > /sys/class/power_supply/battery/input_suspend && echo 'Charging paused (input_suspend=1)'; elif [ -w /sys/class/power_supply/battery/charging_enabled ]; then echo 0 > /sys/class/power_supply/battery/charging_enabled && echo 'Charging paused (charging_enabled=0)'; else echo 'No supported charging sysfs node found on this kernel'; fi"
                runRootAction(activity, cmd, utilNote)
            },
            UiKit.neonButton(activity, "Resume Charge", UiKit.green()) {
                val cmd = "if [ -w /sys/class/power_supply/battery/input_suspend ]; then echo 0 > /sys/class/power_supply/battery/input_suspend && echo 'Charging resumed'; elif [ -w /sys/class/power_supply/battery/charging_enabled ]; then echo 1 > /sys/class/power_supply/battery/charging_enabled && echo 'Charging resumed'; else echo 'No supported charging sysfs node found on this kernel'; fi"
                runRootAction(activity, cmd, utilNote)
            }
        ))
        utilCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "ADB Wi-Fi ON", accent) {
                runRootAction(activity, "setprop service.adb.tcp.port 5555 && stop adbd && start adbd && echo 'Ready: adb connect $lanIp:5555'", utilNote)
            },
            UiKit.neonButton(activity, "ADB Wi-Fi OFF", UiKit.red()) {
                runRootAction(activity, "setprop service.adb.tcp.port -1 && stop adbd && start adbd && echo 'Wireless ADB disabled'", utilNote)
            },
            UiKit.neonButton(activity, "Copy Cmd", sec) {
                copyText(activity, "ADB Connect", "adb connect $lanIp:5555")
            }
        ))
        root.addView(utilCard)

        // 7. PARTITION INSPECTOR & BOOT IMAGE BACKUP (SU)
        val partCard = UiKit.card(activity, UiKit.amber())
        partCard.addView(UiKit.cardTitle(activity, "PARTITIONS & BOOT IMAGE BACKUP (SU)", UiKit.amber()))
        val targetImg = if (Build.VERSION.SDK_INT >= 33 && isGki) "init_boot" else "boot"
        val activeSlotSuffix = if (slot.startsWith("_")) slot else ""
        val partNote = TextView(activity).apply {
            text = "Active patch target: $targetImg$activeSlotSuffix. Dump a clean backup before flashing Magisk/KernelSU."
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        partCard.addView(partNote)
        partCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "List Partitions", accent) {
                runRootAction(activity, "ls /dev/block/by-name 2>/dev/null | grep -E 'boot|vbmeta|dtbo|recovery|efs|persist|super' | tr '\\n' ' '", partNote)
            },
            UiKit.neonButton(activity, "Backup $targetImg.img", UiKit.amber()) {
                val outPath = "/sdcard/Download/SpecLab_${targetImg}${activeSlotSuffix}.img"
                val cmd = "dd if=/dev/block/by-name/${targetImg}${activeSlotSuffix} of=$outPath bs=4096 2>&1 && ls -lh $outPath"
                confirmRootCmd(activity, "Dump ${targetImg}${activeSlotSuffix}.img", cmd, partNote)
            }
        ))
        root.addView(partCard)

        // 8. LIVE SYSTEM PROPERTIES (getprop) INSPECTOR
        val propCard = UiKit.card(activity, sec)
        propCard.addView(UiKit.cardTitle(activity, "LIVE SYSTEM PROPERTIES (getprop)", sec))
        val propInput = EditText(activity).apply {
            hint = "Filter prop key (e.g. ro.product, persist.sys, ro.boot)"
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 8), UiKit.dp(activity, 12), UiKit.dp(activity, 8))
            background = UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 10, 1, activity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = UiKit.dp(activity, 8)
            }
        }
        val propOut = TextView(activity).apply {
            text = "Enter a keyword and tap Search Props (works without root)."
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, UiKit.dp(activity, 6), 0, 0)
        }
        propCard.addView(propInput)
        propCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Search Props", sec) {
                val q = propInput.text.toString().trim().replace("'", "").replace("\"", "")
                val cmd = if (q.isEmpty()) "getprop | head -n 30" else "getprop | grep -i '$q' | head -n 35"
                propOut.text = "Querying getprop..."
                Thread {
                    val (_, out) = runShell(cmd, asRoot = false, timeoutSec = 4)
                    handler.post {
                        propOut.text = out.ifBlank { "No matching properties found." }
                        propOut.setTextColor(UiKit.textPrimary(activity))
                    }
                }.start()
            },
            UiKit.neonButton(activity, "Copy Props", accent) {
                copyText(activity, "System Props", propOut.text.toString())
            }
        ))
        propCard.addView(propOut)
        root.addView(propCard)

        // 9. ROOT SHELL & KERNEL LOG CONSOLE (WITH NON-ROOT SAFE FALLBACK)
        val shCard = UiKit.card(activity, accent)
        shCard.addView(UiKit.cardTitle(activity, "ROOT SHELL & KERNEL CONSOLE", accent))
        val cmdInput = EditText(activity).apply {
            hint = "Enter shell command (e.g. uname -a, df -h, dmesg | tail -n 20)"
            setText("uname -a && id")
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 8), UiKit.dp(activity, 12), UiKit.dp(activity, 8))
            background = UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 10, 1, activity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = UiKit.dp(activity, 8)
            }
        }
        val shOut = TextView(activity).apply {
            text = "Console ready — Run as Root (su) or Standard Shell (sh)."
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(UiKit.textPrimary(activity))
            setPadding(UiKit.dp(activity, 10), UiKit.dp(activity, 10), UiKit.dp(activity, 10), UiKit.dp(activity, 10))
            background = UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 10, 1, activity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = UiKit.dp(activity, 8)
            }
        }
        fun execConsole(cmd: String, asRoot: Boolean) {
            shOut.text = "Running (${if (asRoot) "su" else "sh"}): $cmd..."
            Thread {
                val (ok, out) = runShell(cmd, asRoot = asRoot, timeoutSec = 6)
                val trimmed = if (out.length > 2200) out.take(2200) + "\n... (truncated)" else out
                handler.post {
                    shOut.text = if (trimmed.isBlank()) (if (ok) "(Command completed with no output)" else "Command failed / denied.") else trimmed
                }
            }.start()
        }
        shCard.addView(cmdInput)
        shCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Run (Root su)", UiKit.red()) { execConsole(cmdInput.text.toString(), true) },
            UiKit.neonButton(activity, "Run (Standard sh)", accent) { execConsole(cmdInput.text.toString(), false) },
            UiKit.neonButton(activity, "Copy Out", UiKit.green()) { copyText(activity, "Shell Output", shOut.text.toString()) }
        ))
        shCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "dmesg", sec) { cmdInput.setText("dmesg | tail -n 25"); execConsole("dmesg | tail -n 25", true) },
            UiKit.neonButton(activity, "df -h", accent) { cmdInput.setText("df -h"); execConsole("df -h", false) },
            UiKit.neonButton(activity, "mounts", UiKit.amber()) { cmdInput.setText("cat /proc/mounts | head -n 25"); execConsole("cat /proc/mounts | head -n 25", false) }
        ))
        shCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "logcat", UiKit.green()) { cmdInput.setText("logcat -d -t 25"); execConsole("logcat -d -t 25", true) },
            UiKit.neonButton(activity, "top", sec) { cmdInput.setText("top -b -n 1 | head -n 20"); execConsole("top -b -n 1 | head -n 20", false) },
            UiKit.neonButton(activity, "lsmod", accent) { cmdInput.setText("lsmod | head -n 25"); execConsole("lsmod | head -n 25", true) }
        ))
        shCard.addView(shOut)
        root.addView(shCard)

        // 10. SYSTEM APP FREEZER / DEBLOATER (ROOT + ADB FALLBACK)
        val frzCard = UiKit.card(activity, sec)
        frzCard.addView(UiKit.cardTitle(activity, "APP FREEZER, FORCE STOP & DEBLOATER", sec))
        val pkgInput = EditText(activity).apply {
            hint = "Package name (e.g. com.example.bloatware)"
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 8), UiKit.dp(activity, 12), UiKit.dp(activity, 8))
            background = UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 10, 1, activity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = UiKit.dp(activity, 8)
            }
        }
        val frzStatus = TextView(activity).apply {
            text = "Enter a package name to freeze, unfreeze, or force-stop with Root (su), or copy the non-root ADB command."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 6))
        }
        frzCard.addView(pkgInput)
        frzCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Pick Installed App", accent) {
                val apps = pm.getInstalledApplications(0)
                    .map { app -> Pair(pm.getApplicationLabel(app).toString(), app.packageName) }
                    .sortedBy { it.first.lowercase(Locale.US) }
                val labels = apps.map { "${it.first}\n${it.second}" }.toTypedArray()
                AlertDialog.Builder(activity)
                    .setTitle("Select App (${apps.size})")
                    .setItems(labels) { _, which ->
                        val chosen = apps[which]
                        pkgInput.setText(chosen.second)
                        frzStatus.text = "Selected: ${chosen.first} (${chosen.second})"
                        frzStatus.setTextColor(accent)
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            },
            UiKit.neonButton(activity, "Extract APK", UiKit.green()) {
                val pkg = pkgInput.text.toString().trim()
                if (pkg.isEmpty()) { frzStatus.text = "Pick or enter a package name first."; return@neonButton }
                frzStatus.text = "Extracting base.apk for $pkg..."
                Thread {
                    try {
                        val ai = pm.getApplicationInfo(pkg, 0)
                        val src = File(ai.sourceDir)
                        val outDir = File(activity.cacheDir, "reports").apply { mkdirs() }
                        val outFile = File(outDir, "${pkg.replace('.', '_')}.apk")
                        src.copyTo(outFile, overwrite = true)
                        val uri = ReportContentProvider.getUriForFile(outFile)
                        handler.post {
                            frzStatus.text = String.format(Locale.US, "Extracted %.2f MB → %s", outFile.length() / 1048576.0, outFile.name)
                            frzStatus.setTextColor(UiKit.green())
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "application/vnd.android.package-archive"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            activity.startActivity(Intent.createChooser(share, "Share / Save $pkg APK"))
                        }
                    } catch (e: Throwable) {
                        handler.post {
                            frzStatus.text = "APK Extract failed: ${e.message}"
                            frzStatus.setTextColor(UiKit.red())
                        }
                    }
                }.start()
            }
        ))
        frzCard.addView(frzStatus)
        frzCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Freeze (su)", UiKit.red()) {
                val pkg = pkgInput.text.toString().trim()
                if (pkg.isEmpty()) { frzStatus.text = "Pick or enter a package name first."; return@neonButton }
                runRootAction(activity, "pm disable-user --user 0 $pkg", frzStatus)
            },
            UiKit.neonButton(activity, "Unfreeze (su)", UiKit.green()) {
                val pkg = pkgInput.text.toString().trim()
                if (pkg.isEmpty()) { frzStatus.text = "Pick or enter a package name first."; return@neonButton }
                runRootAction(activity, "pm enable $pkg", frzStatus)
            }
        ))
        frzCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Force Stop (su)", UiKit.amber()) {
                val pkg = pkgInput.text.toString().trim()
                if (pkg.isEmpty()) { frzStatus.text = "Pick or enter a package name first."; return@neonButton }
                runRootAction(activity, "am force-stop $pkg && echo 'Force stopped $pkg'", frzStatus)
            },
            UiKit.neonButton(activity, "Clear Data (su)", UiKit.red()) {
                val pkg = pkgInput.text.toString().trim()
                if (pkg.isEmpty()) { frzStatus.text = "Pick or enter a package name first."; return@neonButton }
                confirmRootCmd(activity, "Clear App Data ($pkg)", "pm clear $pkg", frzStatus)
            }
        ))
        frzCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Backup Splits (su)", sec) {
                val pkg = pkgInput.text.toString().trim()
                if (pkg.isEmpty()) { frzStatus.text = "Pick or enter a package name first."; return@neonButton }
                runRootAction(activity, "mkdir -p /sdcard/Download/SpecLab_APKs/$pkg && cp \$(pm path $pkg | cut -d: -f2) /sdcard/Download/SpecLab_APKs/$pkg/ && ls -lh /sdcard/Download/SpecLab_APKs/$pkg/", frzStatus)
            },
            UiKit.neonButton(activity, "Copy ADB Cmd", accent) {
                val pkg = pkgInput.text.toString().trim().ifEmpty { "<package.name>" }
                copyText(activity, "ADB Debloat", "adb shell pm uninstall -k --user 0 $pkg")
            }
        ))
        root.addView(frzCard)

        // 11. DEVICE-SPECIFIC ROOT READINESS GUIDE
        val guideCard = UiKit.card(activity, UiKit.amber())
        guideCard.addView(UiKit.cardTitle(activity, "DEVICE-SPECIFIC ROOT READINESS GUIDE", UiKit.amber()))
        val targetImgLabel = if (Build.VERSION.SDK_INT >= 33 && isGki) "init_boot.img (Android 13+ GKI)" else "boot.img"
        val guideText = """
            Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})
            Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})  •  Slot: $slot
            Patch Target: $targetImgLabel

            Safe Preparation Checklist (Requires PC + Fastboot):
            1. Back up all personal data (unlocking bootloader wipes /data).
            2. Enable Developer Options → OEM Unlocking & USB Debugging.
            3. Unlock bootloader via OEM unlock tool / 'fastboot flashing unlock'.
            4. Extract matching stock '$targetImgLabel' for your exact build (${Build.DISPLAY}).
            5. Patch with Magisk or KernelSU (GKI), then flash via fastboot:
               fastboot flash $targetImg patched.img
        """.trimIndent()
        val guideView = TextView(activity).apply {
            text = guideText
            textSize = 12f
            setTextColor(UiKit.textPrimary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        guideCard.addView(guideView)
        guideCard.addView(UiKit.neonButton(activity, "Copy Root Guide", UiKit.amber()) {
            copyText(activity, "SpecLab Root Guide", guideText)
        })
        root.addView(guideCard)

        return root
    }

    private fun confirmRootCmd(activity: Activity, title: String, cmd: String, out: TextView) {
        AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage("Execute 'su -c $cmd'? This requires granted root access.")
            .setPositiveButton("Execute") { _, _ -> runRootAction(activity, cmd, out) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun runRootAction(activity: Activity, cmd: String, out: TextView) {
        out.text = "Running root command..."
        out.setTextColor(UiKit.accentPrimary(activity))
        Thread {
            val (ok, txt) = runShell(cmd, asRoot = true, timeoutSec = 6)
            handler.post {
                if (ok) {
                    out.text = "Success: ${txt.ifBlank { "Done" }}"
                    out.setTextColor(UiKit.green())
                } else {
                    out.text = "Root (su) required — ${txt.ifBlank { "Device is not rooted or su denied" }}"
                    out.setTextColor(UiKit.amber())
                }
            }
        }.start()
    }

    private fun runShell(cmd: String, asRoot: Boolean, timeoutSec: Long): Pair<Boolean, String> {
        return try {
            val pb = if (asRoot) ProcessBuilder("su", "-c", cmd) else ProcessBuilder("sh", "-c", cmd)
            pb.redirectErrorStream(true)
            val proc = pb.start()
            val sb = StringBuilder()
            val reader = BufferedReader(InputStreamReader(proc.inputStream))
            val finished = proc.waitFor(timeoutSec, TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                return Pair(false, "Timed out after ${timeoutSec}s")
            }
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                sb.append(line).append("\n")
                if (sb.length > 4096) break
            }
            Pair(proc.exitValue() == 0, sb.toString().trim())
        } catch (e: Throwable) {
            Pair(false, e.message ?: "Shell unavailable")
        }
    }

    private fun readSysFile(path: String): String {
        return try { File(path).readText().trim() } catch (_: Throwable) { "" }
    }

    private fun getLocalIpv4(): String {
        return try {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces.hasMoreElements()) {
                val nif = ifaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val a = addrs.nextElement()
                    if (a is Inet4Address && !a.isLoopbackAddress) {
                        return a.hostAddress ?: "Unavailable"
                    }
                }
            }
            "Unavailable"
        } catch (_: Throwable) {
            "Unavailable"
        }
    }

    private fun getProp(key: String): String {
        try {
            val cls = Class.forName("android.os.SystemProperties")
            val m = cls.getMethod("get", String::class.java, String::class.java)
            val v = m.invoke(null, key, "") as? String
            if (!v.isNullOrEmpty()) return v
        } catch (_: Throwable) {}
        return runShell("getprop $key", asRoot = false, timeoutSec = 2).second.trim()
    }

    private fun readSelinuxStatus(): String {
        val enforce = runShell("getenforce", asRoot = false, timeoutSec = 2).second.trim()
        if (enforce.equals("Enforcing", true) || enforce.equals("Permissive", true)) return enforce
        return try {
            val v = File("/sys/fs/selinux/enforce").readText().trim()
            if (v == "1") "Enforcing" else if (v == "0") "Permissive" else "Enforcing (Restricted)"
        } catch (_: Throwable) {
            "Enforcing (Kernel Restricted)"
        }
    }

    private fun isPkgInstalled(pm: PackageManager, pkg: String): Boolean {
        return try { pm.getPackageInfo(pkg, 0); true } catch (_: Throwable) { false }
    }

    private fun copyText(activity: Activity, label: String, text: String) {
        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(activity, "Copied: $label", Toast.LENGTH_SHORT).show()
    }
}
