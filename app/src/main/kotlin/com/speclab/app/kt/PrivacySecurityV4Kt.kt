package com.speclab.app.kt

import android.app.Activity
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.widget.LinearLayout
import android.widget.TextView
import com.speclab.app.UiKit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PrivacySecurityV4Kt {

    @JvmStatic
    fun buildPrivacyView(activity: Activity): LinearLayout {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)

        // 1. Security Patch Age & Outdated-OS Alert
        val patchCard = UiKit.card(activity, UiKit.green())
        patchCard.addView(UiKit.cardTitle(activity, "SECURITY PATCH & OS HEALTH", UiKit.green()))
        val patchStr = if (Build.VERSION.SDK_INT >= 23) Build.VERSION.SECURITY_PATCH else "N/A (Android 5)"
        val ageDays = computePatchAgeDays(patchStr)
        val patchStatus = when {
            ageDays < 0 -> "Unknown"
            ageDays <= 90 -> "UP TO DATE (${ageDays}d old)"
            ageDays <= 180 -> "AGING (${ageDays}d old)"
            else -> "OUTDATED (${ageDays}d old — Check OS updates)"
        }
        val patchCol = if (ageDays in 0..90) UiKit.green() else if (ageDays <= 180) UiKit.amber() else UiKit.red()
        patchCard.addView(UiKit.kvRow(activity, "Security Patch Level", patchStr, accent))
        patchCard.addView(UiKit.kvRow(activity, "Patch Status", patchStatus, patchCol))
        val osOld = Build.VERSION.SDK_INT < 33
        patchCard.addView(UiKit.kvRow(activity, "Android OS Support",
            "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})" + if (osOld) " • Aging OS" else " • Modern",
            if (osOld) UiKit.amber() else UiKit.green()))
        root.addView(patchCard)

        // 2. Wi-Fi Safety Check
        val wifiCard = UiKit.card(activity, accent)
        wifiCard.addView(UiKit.cardTitle(activity, "WI-FI NETWORK SAFETY CHECK", accent))
        val wm = activity.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val secInfo = try {
            @Suppress("DEPRECATION") val ci = try { wm?.connectionInfo } catch (_: Throwable) { null }
            val connected = wm != null && wm.isWifiEnabled && ci != null && ci.rssi > -120 && ci.frequency > 2000
            if (wm == null || !wm.isWifiEnabled) Pair("Wi-Fi Disabled", UiKit.textSecondary(activity))
            else if (!connected) Pair("Wi-Fi On (Not Connected)", UiKit.textSecondary(activity))
            else if (Build.VERSION.SDK_INT >= 31) {
                when (ci!!.currentSecurityType) {
                    WifiInfo.SECURITY_TYPE_OPEN -> Pair("OPEN (Unencrypted — Risk!)", UiKit.red())
                    WifiInfo.SECURITY_TYPE_WEP -> Pair("WEP (Weak/Broken Encryption)", UiKit.red())
                    WifiInfo.SECURITY_TYPE_PSK -> Pair("WPA2-PSK (Secure)", UiKit.green())
                    WifiInfo.SECURITY_TYPE_SAE -> Pair("WPA3-SAE (Strongest)", UiKit.green())
                    WifiInfo.SECURITY_TYPE_OWE -> Pair("Enhanced Open (Encrypted)", UiKit.green())
                    else -> Pair("Encrypted / Enterprise", UiKit.accentPrimary(activity))
                }
            } else {
                Pair("Connected (WPA2/Standard)", UiKit.accentPrimary(activity))
            }
        } catch (_: Exception) { Pair("Permission / Status Restricted", UiKit.textSecondary(activity)) }
        wifiCard.addView(UiKit.kvRow(activity, "Encryption Security", secInfo.first, secInfo.second))
        root.addView(wifiCard)

        // 3. App Permission Audit & Risk Score + Background Cam/Mic/Loc
        val pm = activity.packageManager
        val highRisk = mutableListOf<Pair<String, Int>>()
        val bgWatch = mutableListOf<String>()
        val sideloaded = mutableListOf<String>()

        try {
            for (pi in pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
                if (((pi.applicationInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM) != 0) continue
                val label = (pi.applicationInfo?.loadLabel(pm) ?: pi.packageName).toString()
                val perms = pi.requestedPermissions ?: emptyArray()
                var risk = 0
                var hasCam = false; var hasMic = false; var hasBgLoc = false
                for (p in perms) {
                    when (p) {
                        "android.permission.CAMERA" -> { risk += 15; hasCam = true }
                        "android.permission.RECORD_AUDIO" -> { risk += 20; hasMic = true }
                        "android.permission.ACCESS_BACKGROUND_LOCATION" -> { risk += 30; hasBgLoc = true }
                        "android.permission.READ_SMS" -> risk += 25
                        "android.permission.READ_CONTACTS" -> risk += 15
                        "android.permission.SYSTEM_ALERT_WINDOW" -> risk += 15
                    }
                }
                if (risk >= 35) highRisk.add(Pair(label, risk.coerceAtMost(100)))
                if (hasBgLoc || (hasCam && hasMic)) {
                    val tags = mutableListOf<String>()
                    if (hasBgLoc) tags.add("BG-Loc")
                    if (hasCam) tags.add("Cam")
                    if (hasMic) tags.add("Mic")
                    bgWatch.add("$label (${tags.joinToString("/")})")
                }
                val installer = try {
                    if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pi.packageName).installingPackageName
                    else @Suppress("DEPRECATION") pm.getInstallerPackageName(pi.packageName)
                } catch (_: Exception) { null }
                if (installer == null || (installer != "com.android.vending" && !installer.contains("store", true))) {
                    sideloaded.add("$label (${installer ?: "Manual APK"})")
                }
            }
        } catch (_: Exception) {}

        val auditCard = UiKit.card(activity, UiKit.accentSecondary(activity))
        auditCard.addView(UiKit.cardTitle(activity, "PERMISSION RISK AUDIT (${highRisk.size} HIGH-PRIVILEGE)", UiKit.accentSecondary(activity)))
        if (highRisk.isEmpty()) {
            auditCard.addView(UiKit.kvRow(activity, "Status", "No high-risk user apps detected", UiKit.green()))
        } else {
            highRisk.sortedByDescending { it.second }.take(8).forEach { (name, score) ->
                val c = if (score >= 65) UiKit.red() else UiKit.amber()
                auditCard.addView(UiKit.kvRow(activity, name, "Risk $score / 100", c))
            }
        }
        root.addView(auditCard)

        val bgCard = UiKit.card(activity, UiKit.amber())
        bgCard.addView(UiKit.cardTitle(activity, "CAMERA / MIC / BG-LOCATION WATCH (${bgWatch.size})", UiKit.amber()))
        if (bgWatch.isEmpty()) {
            bgCard.addView(UiKit.kvRow(activity, "Status", "None detected", UiKit.green()))
        } else {
            bgWatch.take(8).forEach { item ->
                bgCard.addView(UiKit.kvRow(activity, item.substringBefore(" ("), item.substringAfter("(").removeSuffix(")"), UiKit.amber()))
            }
        }
        root.addView(bgCard)

        val sideCard = UiKit.card(activity, UiKit.red())
        sideCard.addView(UiKit.cardTitle(activity, "SIDELOADED & UNKNOWN-SOURCE APPS (${sideloaded.size})", UiKit.red()))
        if (sideloaded.isEmpty()) {
            sideCard.addView(UiKit.kvRow(activity, "Status", "All user apps verified from Store", UiKit.green()))
        } else {
            sideloaded.take(8).forEach { item ->
                sideCard.addView(UiKit.kvRow(activity, item.substringBefore(" ("), item.substringAfter("(").removeSuffix(")"), UiKit.amber()))
            }
        }
        root.addView(sideCard)

        return root
    }

    private fun computePatchAgeDays(patch: String): Long {
        return try {
            val d = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(patch) ?: return -1L
            ((Date().time - d.time) / (1000L * 60 * 60 * 24)).coerceAtLeast(0L)
        } catch (_: Exception) { -1L }
    }
}
