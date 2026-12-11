package com.speclab.app.kt

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.ReportContentProvider
import com.speclab.app.UiKit
import java.io.File
import java.io.FileOutputStream
import java.net.Inet4Address
import java.net.Inet6Address
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ProSystemKt {

    @JvmStatic
    fun buildProSystemView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)

        // 1. NETWORK PRIVACY, PRIVATE DNS & ROUTING INSPECTOR
        val netCard = UiKit.card(activity, accent)
        netCard.addView(UiKit.cardTitle(activity, "NETWORK PRIVACY, PRIVATE DNS & ROUTING", accent))
        val netBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        netCard.addView(netBox)
        populateNetworkPrivacy(activity, netBox)
        netCard.addView(UiKit.neonButton(activity, "Refresh Network Privacy", accent) {
            populateNetworkPrivacy(activity, netBox)
        })
        root.addView(netCard)

        // 2. ADB & WIRELESS DEBUGGING COMMAND KIT (NO ROOT REQUIRED)
        val adbCard = UiKit.card(activity, sec)
        adbCard.addView(UiKit.cardTitle(activity, "ADB & WIRELESS DEBUGGING KIT (NON-ROOT)", sec))
        val adbDesc = TextView(activity).apply {
            text = "One-tap copyable ADB commands customized for ${Build.MODEL} (${Build.DEVICE}) — works without root via PC or Wireless Debugging."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        adbCard.addView(adbDesc)

        val adbCommands = listOf(
            "Wireless ADB Pair" to "adb pair <IP>:<PAIR_PORT> && adb connect <IP>:<PORT>",
            "Debloat App (Safe)" to "adb shell pm uninstall -k --user 0 <package.name>",
            "Restore Debloated App" to "adb shell cmd package install-existing <package.name>",
            "Force 120 Hz Refresh" to "adb shell settings put system min_refresh_rate 120.0",
            "Reset Battery Stats" to "adb shell dumpsys batterystats --reset",
            "Grant SpecLab DUMP" to "adb shell pm grant com.speclab.app android.permission.DUMP"
        )
        for ((title, cmd) in adbCommands) {
            adbCard.addView(UiKit.kvRow(activity, title, cmd, UiKit.textSecondary(activity)))
        }
        adbCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Copy Wireless ADB", sec) {
                copyText(activity, "Wireless ADB", "adb pair <IP>:<PAIR_PORT> && adb connect <IP>:<PORT>")
            },
            UiKit.neonButton(activity, "Copy Debloat Cmd", UiKit.amber()) {
                copyText(activity, "ADB Debloat", "adb shell pm uninstall -k --user 0 <package.name>")
            },
            UiKit.neonButton(activity, "Copy All Kit", UiKit.green()) {
                val all = adbCommands.joinToString("\n") { "${it.first}:\n${it.second}\n" }
                copyText(activity, "SpecLab ADB Kit", all)
            }
        ))
        root.addView(adbCard)

        // 3. DEEP KERNEL & /PROC EXPLORER (NON-ROOT)
        val procCard = UiKit.card(activity, UiKit.green())
        procCard.addView(UiKit.cardTitle(activity, "DEEP KERNEL & /PROC EXPLORER", UiKit.green()))
        val procOut = TextView(activity).apply {
            text = "Tap any /proc node below to inspect live Linux kernel telemetry."
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(UiKit.textPrimary(activity))
            setPadding(UiKit.dp(activity, 10), UiKit.dp(activity, 10), UiKit.dp(activity, 10), UiKit.dp(activity, 10))
            background = UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 10, 1, activity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = UiKit.dp(activity, 8)
                bottomMargin = UiKit.dp(activity, 8)
            }
        }
        fun loadProc(path: String) {
            val content = try {
                val raw = File(path).readText()
                if (raw.length > 2200) raw.take(2200) + "\n... (truncated)" else raw
            } catch (e: Throwable) {
                "Restricted by SELinux on this Android version ($path): ${e.message}"
            }
            procOut.text = "=== $path ===\n$content"
        }
        procCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "/proc/version", UiKit.green()) { loadProc("/proc/version") },
            UiKit.neonButton(activity, "/proc/cpuinfo", accent) { loadProc("/proc/cpuinfo") },
            UiKit.neonButton(activity, "/proc/meminfo", sec) { loadProc("/proc/meminfo") }
        ))
        procCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "/proc/uptime", UiKit.amber()) { loadProc("/proc/uptime") },
            UiKit.neonButton(activity, "/proc/loadavg", accent) { loadProc("/proc/loadavg") },
            UiKit.neonButton(activity, "Copy Output", UiKit.textSecondary(activity)) { copyText(activity, "/proc dump", procOut.text.toString()) }
        ))
        procCard.addView(procOut)
        root.addView(procCard)

        // 4. EXPORT FULL PRO DIAGNOSTIC BUNDLE
        val expCard = UiKit.card(activity, UiKit.amber())
        expCard.addView(UiKit.cardTitle(activity, "FULL PRO DIAGNOSTIC BUNDLE EXPORT", UiKit.amber()))
        val expDesc = TextView(activity).apply {
            text = "Generates a unified report combining Hardware Info, Kernel/Proc snapshot, Network Privacy/DNS state, and Build Fingerprint ready to share."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        expCard.addView(expDesc)
        expCard.addView(UiKit.neonButton(activity, "Export & Share Pro Bundle (.txt)", UiKit.amber()) {
            exportProBundle(activity)
        })
        root.addView(expCard)

        return root
    }

    private fun populateNetworkPrivacy(activity: Activity, box: LinearLayout) {
        box.removeAllViews()
        try {
            val cm = activity.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            if (cm == null) {
                box.addView(UiKit.kvRow(activity, "Network", "Unavailable"))
                return
            }
            if (Build.VERSION.SDK_INT >= 23) {
                val net = cm.activeNetwork
                val caps = cm.getNetworkCapabilities(net)
                val lp = cm.getLinkProperties(net)

                val vpnActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
                val transport = when {
                    caps == null -> "Offline"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular (5G/LTE)"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                    else -> "Active"
                }
                val privDns = if (Build.VERSION.SDK_INT >= 28 && lp != null) {
                    if (lp.isPrivateDnsActive) "ACTIVE (${lp.privateDnsServerName ?: "Auto DoT"})" else "Off (Standard DNS)"
                } else "Requires Android 9+"

                val proxy = lp?.httpProxy?.let { "${it.host}:${it.port}" } ?: "None (Direct)"
                val addrs = lp?.linkAddresses?.mapNotNull { it.address } ?: emptyList()
                val hasV4 = addrs.any { it is Inet4Address }
                val hasV6 = addrs.any { it is Inet6Address && !it.isLinkLocalAddress }
                val stack = when {
                    hasV4 && hasV6 -> "Dual-Stack (IPv4 + IPv6)"
                    hasV6 -> "IPv6 Only"
                    hasV4 -> "IPv4 Only"
                    else -> "None"
                }
                val dnsList = lp?.dnsServers?.mapNotNull { it.hostAddress }?.take(3)?.joinToString(", ") ?: "N/A"
                val mtu = if (Build.VERSION.SDK_INT >= 29 && lp != null && lp.mtu > 0) "${lp.mtu} bytes" else "Default (1500)"

                box.addView(UiKit.kvRow(activity, "Active Transport", transport, UiKit.accentPrimary(activity)))
                box.addView(UiKit.kvRow(activity, "VPN Tunnel", if (vpnActive) "ACTIVE" else "Not Connected", if (vpnActive) UiKit.green() else UiKit.textSecondary(activity)))
                box.addView(UiKit.kvRow(activity, "Private DNS (DoT)", privDns, if (privDns.startsWith("ACTIVE")) UiKit.green() else UiKit.amber()))
                box.addView(UiKit.kvRow(activity, "HTTP Proxy", proxy))
                box.addView(UiKit.kvRow(activity, "IP Stack / MTU", "$stack  •  MTU $mtu"))
                box.addView(UiKit.kvRow(activity, "DNS Servers", dnsList))
            } else {
                box.addView(UiKit.kvRow(activity, "Network Privacy", "Detailed inspection requires Android 6.0+"))
            }
        } catch (e: Throwable) {
            box.addView(UiKit.kvRow(activity, "Error", e.message ?: "Unavailable", UiKit.red()))
        }
    }

    private fun exportProBundle(activity: Activity) {
        try {
            val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            val sb = StringBuilder()
            sb.append("=== SPECLAB PRO DIAGNOSTIC BUNDLE ===\n")
            sb.append("Generated: $ts\n")
            sb.append("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})\n")
            sb.append("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) | Patch: ${if (Build.VERSION.SDK_INT >= 23) Build.VERSION.SECURITY_PATCH else "N/A"}\n")
            sb.append("Fingerprint: ${Build.FINGERPRINT}\n")
            sb.append("Build Tags: ${Build.TAGS} | Kernel: ${System.getProperty("os.version")}\n\n")
            sb.append("--- /proc/version ---\n")
            sb.append(try { File("/proc/version").readText().trim() } catch (_: Throwable) { "Restricted" }).append("\n\n")
            sb.append("--- /proc/meminfo (top 10) ---\n")
            sb.append(try { File("/proc/meminfo").readLines().take(10).joinToString("\n") } catch (_: Throwable) { "Restricted" }).append("\n")

            val fileName = "SpecLab_Pro_Bundle.txt"
            val f = File(activity.cacheDir, fileName)
            FileOutputStream(f).use { it.write(sb.toString().toByteArray(Charsets.UTF_8)) }
            val uri = Uri.parse("content://${ReportContentProvider.AUTHORITY}/$fileName")
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "SpecLab Pro Diagnostic Bundle — ${Build.MODEL}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(Intent.createChooser(share, "Share Pro Diagnostic Bundle"))
        } catch (e: Throwable) {
            Toast.makeText(activity, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun copyText(activity: Activity, label: String, text: String) {
        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(activity, "Copied: $label", Toast.LENGTH_SHORT).show()
    }
}
