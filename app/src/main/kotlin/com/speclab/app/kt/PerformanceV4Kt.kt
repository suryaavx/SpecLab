package com.speclab.app.kt

import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.HardwareCollector
import com.speclab.app.OverlayService
import com.speclab.app.UiKit
import java.io.File

object PerformanceV4Kt {

    @JvmStatic
    fun buildPerformanceView(activity: Activity): LinearLayout {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)

        // 1. Game Mode Monitor
        val gameCard = UiKit.card(activity, UiKit.accentSecondary(activity))
        gameCard.addView(UiKit.cardTitle(activity, "GAME MODE MONITOR (FPS / TEMP / THROTTLING)", UiKit.accentSecondary(activity)))
        val gameTxt = TextView(activity).apply {
            text = "Launch the floating FPS + Temp + CPU pill before opening a game to monitor live frame pacing and thermal throttling."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
        }
        gameCard.addView(gameTxt)
        gameCard.addView(UiKit.kvRow(activity, "Game Overlay Status", if (OverlayService.overlayActive) "ACTIVE" else "READY",
            if (OverlayService.overlayActive) UiKit.green() else accent))
        gameCard.addView(UiKit.neonButton(activity, if (OverlayService.overlayActive) "Stop Game Mode Overlay" else "Launch Game Mode FPS Overlay", UiKit.accentSecondary(activity)) {
            if (android.os.Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(activity)) {
                Toast.makeText(activity, "Allow 'Display over other apps' to use Game Mode Overlay", Toast.LENGTH_LONG).show()
                activity.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:${activity.packageName}")))
            } else {
                val svc = Intent(activity, OverlayService::class.java).apply {
                    action = if (OverlayService.overlayActive) OverlayService.ACTION_STOP_OVERLAY else OverlayService.ACTION_START_OVERLAY
                }
                if (android.os.Build.VERSION.SDK_INT >= 26) activity.startForegroundService(svc) else activity.startService(svc)
                Toast.makeText(activity, if (OverlayService.overlayActive) "Game Monitor stopped" else "Game Monitor active!", Toast.LENGTH_SHORT).show()
            }
        })
        root.addView(gameCard)

        // 2. Pinnable Live Graphs for Overview
        val pinCard = UiKit.card(activity, accent)
        pinCard.addView(UiKit.cardTitle(activity, "PIN LIVE GRAPH TO HOME OVERVIEW", accent))
        val pinned = UiKit.prefs(activity).getInt("pinned_graph", 1) // 0=Off, 1=CPU, 2=Battery Watts/Temp
        pinCard.addView(UiKit.kvRow(activity, "Pinned Overview Graph",
            when (pinned) { 1 -> "CPU Clock & Temp"; 2 -> "Battery Temp & Level"; else -> "None" }, accent))
        pinCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Pin CPU", if (pinned == 1) accent else UiKit.textSecondary(activity)) {
                UiKit.prefs(activity).edit().putInt("pinned_graph", 1).apply()
                Toast.makeText(activity, "Pinned CPU graph to Overview", Toast.LENGTH_SHORT).show()
            },
            UiKit.neonButton(activity, "Pin Battery", if (pinned == 2) UiKit.green() else UiKit.textSecondary(activity)) {
                UiKit.prefs(activity).edit().putInt("pinned_graph", 2).apply()
                Toast.makeText(activity, "Pinned Battery graph to Overview", Toast.LENGTH_SHORT).show()
            },
            UiKit.neonButton(activity, "Unpin", if (pinned == 0) UiKit.amber() else UiKit.textSecondary(activity)) {
                UiKit.prefs(activity).edit().putInt("pinned_graph", 0).apply()
                Toast.makeText(activity, "Unpinned live graph", Toast.LENGTH_SHORT).show()
            }
        ))
        root.addView(pinCard)

        // 3. Startup Apps (RECEIVE_BOOT_COMPLETED)
        val bootCard = UiKit.card(activity, UiKit.amber())
        bootCard.addView(UiKit.cardTitle(activity, "STARTUP & AUTO-BOOT APPS", UiKit.amber()))
        val pm = activity.packageManager
        val startupApps = mutableListOf<String>()
        try {
            for (pi in pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
                if (((pi.applicationInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM) != 0) continue
                val perms = pi.requestedPermissions ?: continue
                if (perms.any { it == "android.permission.RECEIVE_BOOT_COMPLETED" }) {
                    startupApps.add((pi.applicationInfo?.loadLabel(pm) ?: pi.packageName).toString())
                }
            }
        } catch (_: Exception) {}
        bootCard.addView(UiKit.kvRow(activity, "User Startup Apps", "${startupApps.size} apps auto-start on boot", UiKit.amber()))
        startupApps.take(8).forEach { name ->
            bootCard.addView(UiKit.kvRow(activity, name, "BOOT_COMPLETED"))
        }
        root.addView(bootCard)

        // 4. Storage Cleaner & Cache Tool
        val stoCard = UiKit.card(activity, UiKit.green())
        stoCard.addView(UiKit.cardTitle(activity, "STORAGE & CACHE CLEANER", UiKit.green()))
        val cacheBytes = dirSize(activity.cacheDir)
        val stoOut = TextView(activity).apply {
            text = "SpecLab Local Cache: ${HardwareCollector.formatBytes(cacheBytes)}\nUse system Storage Manager for safe cross-app cache & large file cleanup."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
        }
        stoCard.addView(stoOut)
        stoCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Clear App Cache", UiKit.green()) {
                deleteContents(activity.cacheDir)
                stoOut.text = "Cleared SpecLab cache! Current cache: ${HardwareCollector.formatBytes(dirSize(activity.cacheDir))}"
                stoOut.setTextColor(UiKit.green())
            },
            UiKit.neonButton(activity, "Android Storage", accent) {
                try { activity.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) } catch (_: Exception) {}
            }
        ))
        root.addView(stoCard)

        // 5. Honest RAM Booster Explanation
        val ramCard = UiKit.card(activity, accent)
        ramCard.addView(UiKit.cardTitle(activity, "HONEST RAM GUIDE (NO FAKE BOOSTERS)", accent))
        val ramTxt = TextView(activity).apply {
            text = "Android is built on Linux memory management: 'Free RAM is wasted RAM.' Keeping recent apps cached in RAM makes switching instant and saves battery.\n\nApps promising '1-tap RAM boost' simply force-kill cached processes, causing Android to immediately reload them — which uses MORE CPU and battery. Only close apps that are genuinely misbehaving or draining battery in the background."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12.5f
        }
        ramCard.addView(ramTxt)
        root.addView(ramCard)

        return root
    }

    private fun dirSize(f: File): Long {
        if (!f.exists()) return 0L
        if (f.isFile) return f.length()
        return f.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }

    private fun deleteContents(f: File) {
        f.listFiles()?.forEach { child ->
            if (child.isDirectory) deleteContents(child)
            child.delete()
        }
    }
}
