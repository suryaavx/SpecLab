package com.speclab.app.kt

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import com.speclab.app.UiKit
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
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

        // 1. DEEP ROOT & SU CHECKER
        val suCard = UiKit.card(activity, accent)
        suCard.addView(UiKit.cardTitle(activity, "ROOT & SU ENVIRONMENT CHECKER", accent))
        val suPaths = listOf(
            "/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su",
            "/data/local/su", "/data/local/bin/su", "/data/local/xbin/su", "/vendor/bin/su"
        )
        val foundSu = suPaths.filter { File(it).exists() }
        val pm = activity.packageManager
        val hasMagisk = isPkgInstalled(pm, "com.topjohnwu.magisk") || File("/sbin/.magisk").exists() || File("/data/adb/magisk").exists()
        val hasKsu = isPkgInstalled(pm, "me.weishu.kernelsu") || File("/data/adb/ksu").exists()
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

        suCard.addView(UiKit.neonButton(activity, "Test Live Root Access (su -c id)", accent) {
            suStatusText.text = "Requesting su -c id..."
            suStatusText.setTextColor(accent)
            Thread {
                val res = runShell("id", asRoot = true, timeoutSec = 4)
                val ok = res.first && res.second.contains("uid=0")
                rootVerified = ok
                handler.post {
                    if (ok) {
                        suStatusText.text = "ROOT ACCESS GRANTED: ${res.second.trim()}"
                        suStatusText.setTextColor(UiKit.green())
                    } else {
                        suStatusText.text = "No Root Access (${res.second.ifEmpty { "su denied or not installed" }})"
                        suStatusText.setTextColor(UiKit.amber())
                    }
                }
            }.start()
        })
        root.addView(suCard)

        // 2. BOOTLOADER, SELINUX & TREBLE / GKI INSPECTOR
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
            kernelVer.contains("android14") || kernelVer.contains("android15") || kernelVer.startsWith("5.10") ||
            kernelVer.startsWith("5.15") || kernelVer.startsWith("6.")

        bootCard.addView(UiKit.kvRow(activity, "Bootloader Lock", lockLabel, if (lockLabel.contains("UNLOCKED")) UiKit.amber() else UiKit.green()))
        bootCard.addView(UiKit.kvRow(activity, "Verified Boot State", vbState.uppercase(Locale.US), if (vbState.equals("green", true)) UiKit.green() else UiKit.amber()))
        bootCard.addView(UiKit.kvRow(activity, "SELinux Mode", selinux, if (selinux.contains("Enforcing")) UiKit.green() else UiKit.amber()))
        bootCard.addView(UiKit.kvRow(activity, "A/B Seamless Slot", "$slot (A/B: $abUpdate)"))
        bootCard.addView(UiKit.kvRow(activity, "Dynamic Partitions", dynPart))
        bootCard.addView(UiKit.kvRow(activity, "Project Treble / VNDK", "$treble  /  VNDK $vndk"))
        bootCard.addView(UiKit.kvRow(activity, "Kernel / GKI", "$kernelVer${if (isGki) " (GKI)" else ""}"))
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
        trustCard.addView(UiKit.kvRow(activity, "Hardware Keystore", if (strongBox) "StrongBox Hardware" else if (hwKeystore) "TEE Hardware" else "Standard Keystore", UiKit.accentPrimary(activity)))
        root.addView(trustCard)

        // 4. DEVICE-SPECIFIC ROOT READINESS GUIDE
        val guideCard = UiKit.card(activity, UiKit.amber())
        guideCard.addView(UiKit.cardTitle(activity, "DEVICE-SPECIFIC ROOT READINESS GUIDE", UiKit.amber()))
        val targetImg = if (Build.VERSION.SDK_INT >= 33 && isGki) "init_boot.img (Android 13+ GKI)" else "boot.img"
        val guideText = """
            Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})
            Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})  •  Slot: $slot
            Patch Target: $targetImg

            Safe Preparation Checklist (Requires PC + Fastboot):
            1. Back up all personal data (unlocking bootloader wipes /data).
            2. Enable Developer Options → OEM Unlocking & USB Debugging.
            3. Unlock bootloader via OEM unlock tool / 'fastboot flashing unlock'.
            4. Extract matching stock '$targetImg' for your exact build (${Build.DISPLAY}).
            5. Patch with Magisk or KernelSU (GKI), then flash via fastboot:
               fastboot flash ${if (targetImg.startsWith("init_boot")) "init_boot" else "boot"} patched.img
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

        // 5. PHASE 2: REAL ROOT POWER TOOLS (GATED BY SU)
        val pwrCard = UiKit.card(activity, UiKit.red())
        pwrCard.addView(UiKit.cardTitle(activity, "ROOT POWER MENU & CPU GOVERNOR (SU)", UiKit.red()))
        val pwrNote = TextView(activity).apply {
            text = "Requires granted root (su). Tap any action below—non-rooted devices are safely blocked."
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
            UiKit.neonButton(activity, "Gov: schedutil", accent) {
                runRootAction(activity, "for c in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do echo schedutil > \$c; done; cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor", pwrNote)
            },
            UiKit.neonButton(activity, "Gov: performance", UiKit.amber()) {
                runRootAction(activity, "for c in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do echo performance > \$c; done; cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor", pwrNote)
            },
            UiKit.neonButton(activity, "Gov: powersave", UiKit.green()) {
                runRootAction(activity, "for c in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do echo powersave > \$c; done; cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor", pwrNote)
            }
        ))
        root.addView(pwrCard)

        // 6. ROOT SHELL & KERNEL LOG CONSOLE (WITH NON-ROOT SAFE FALLBACK)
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
        shCard.addView(shOut)
        root.addView(shCard)

        // 7. SYSTEM APP FREEZER / DEBLOATER (ROOT + ADB FALLBACK)
        val frzCard = UiKit.card(activity, sec)
        frzCard.addView(UiKit.cardTitle(activity, "APP FREEZER / DEBLOATER", sec))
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
            text = "Enter a package name to freeze/unfreeze with Root (su), or copy the non-root ADB command."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 6))
        }
        frzCard.addView(pkgInput)
        frzCard.addView(frzStatus)
        frzCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Freeze (su)", UiKit.red()) {
                val p = pkgInput.text.toString().trim()
                if (p.isEmpty()) { frzStatus.text = "Enter a valid package name first."; return@neonButton }
                runRootAction(activity, "pm disable-user --user 0 $p", frzStatus)
            },
            UiKit.neonButton(activity, "Unfreeze (su)", UiKit.green()) {
                val p = pkgInput.text.toString().trim()
                if (p.isEmpty()) { frzStatus.text = "Enter a valid package name first."; return@neonButton }
                runRootAction(activity, "pm enable $p", frzStatus)
            },
            UiKit.neonButton(activity, "Copy ADB", accent) {
                val p = pkgInput.text.toString().trim().ifEmpty { "<package.name>" }
                copyText(activity, "ADB Debloat", "adb shell pm uninstall -k --user 0 $p")
            }
        ))
        root.addView(frzCard)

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
            val (ok, txt) = runShell(cmd, asRoot = true, timeoutSec = 5)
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
