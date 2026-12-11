package com.speclab.app.kt

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.ReportContentProvider
import com.speclab.app.UiKit
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale

object PowerUserKt {
    private val handler = Handler(Looper.getMainLooper())
    private var wakeActive = false
    private var wakeRunnable: Runnable? = null

    @JvmStatic
    fun buildPowerUserView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)

        // 1. APK EXTRACTOR & APP INSPECTOR
        val apkCard = UiKit.card(activity, accent)
        apkCard.addView(UiKit.cardTitle(activity, "APK EXTRACTOR & APP INSPECTOR", accent))
        val searchBox = EditText(activity).apply {
            hint = "Filter installed apps (e.g. Chrome, WhatsApp)..."
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 13f
            setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 8), UiKit.dp(activity, 12), UiKit.dp(activity, 8))
            background = UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 10, 1, activity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = UiKit.dp(activity, 8)
            }
        }
        val apkListBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        var includeSystem = false
        lateinit var modeBtn: TextView
        modeBtn = UiKit.neonButton(activity, "Scope: User Apps", sec) {
            includeSystem = !includeSystem
            modeBtn.text = if (includeSystem) "Scope: All Apps" else "Scope: User Apps"
            populateApkList(activity, searchBox.text.toString().trim(), includeSystem, apkListBox)
        }
        apkCard.addView(searchBox)
        apkCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Filter Apps", accent) {
                populateApkList(activity, searchBox.text.toString().trim(), includeSystem, apkListBox)
            },
            modeBtn
        ))
        apkCard.addView(apkListBox)
        populateApkList(activity, "", false, apkListBox)
        root.addView(apkCard)

        // 2. ANDROID SECRET MENUS & ENGINEERING SHORTCUTS
        val secCard = UiKit.card(activity, sec)
        secCard.addView(UiKit.cardTitle(activity, "ANDROID ENGINEERING & SYSTEM SHORTCUTS", sec))
        val secDesc = TextView(activity).apply {
            text = "One-tap launchers for hidden/system diagnostic menus (availability depends on OEM ROM)."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        secCard.addView(secDesc)
        secCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Phone Info (*#*#4636)", sec) {
                launchSafe(activity, Intent().setComponent(ComponentName("com.android.phone", "com.android.phone.settings.RadioInfo")),
                    Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.RadioInfo")),
                    Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))
            },
            UiKit.neonButton(activity, "Battery Usage", UiKit.green()) {
                launchSafe(activity, Intent(Intent.ACTION_POWER_USAGE_SUMMARY), Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
            }
        ))
        secCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Developer Options", accent) {
                launchSafe(activity, Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS), Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))
            },
            UiKit.neonButton(activity, "Notif History", UiKit.amber()) {
                launchSafe(activity, Intent("android.settings.NOTIFICATION_HISTORY"), Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS))
            }
        ))
        secCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Usage Access", accent) {
                launchSafe(activity, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            },
            UiKit.neonButton(activity, "Display Settings", sec) {
                launchSafe(activity, Intent(Settings.ACTION_DISPLAY_SETTINGS))
            }
        ))
        root.addView(secCard)

        // 3. SCREEN KEEP-AWAKE & BRIGHTNESS TIMER
        val wakeCard = UiKit.card(activity, UiKit.amber())
        wakeCard.addView(UiKit.cardTitle(activity, "SCREEN KEEP-AWAKE & TIMER", UiKit.amber()))
        val wakeStatus = TextView(activity).apply {
            text = if (wakeActive) "Keep-Awake ACTIVE — Screen will stay on." else "Inactive — Normal Android screen sleep timeout."
            textSize = 12f
            setTextColor(if (wakeActive) UiKit.green() else UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 6))
        }
        val brightSeek = SeekBar(activity).apply {
            max = 100
            progress = 75
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) {
                        val lp = activity.window.attributes
                        lp.screenBrightness = (p.coerceAtLeast(5)) / 100f
                        activity.window.attributes = lp
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        wakeCard.addView(wakeStatus)
        wakeCard.addView(UiKit.kvRow(activity, "Window Brightness", "Slide to override"))
        wakeCard.addView(brightSeek)

        fun setWake(minutes: Int) {
            wakeRunnable?.let { handler.removeCallbacks(it) }
            if (minutes == 0) {
                wakeActive = false
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val lp = activity.window.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                activity.window.attributes = lp
                wakeStatus.text = "Keep-Awake OFF — Restored system sleep & brightness."
                wakeStatus.setTextColor(UiKit.textSecondary(activity))
            } else {
                wakeActive = true
                activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                wakeStatus.text = if (minutes < 0) "Keep-Awake ON (Unlimited until stopped)" else "Keep-Awake ON — Auto-stop in $minutes min"
                wakeStatus.setTextColor(UiKit.green())
                if (minutes > 0) {
                    val r = Runnable { setWake(0) }
                    wakeRunnable = r
                    handler.postDelayed(r, minutes * 60_000L)
                }
            }
        }
        wakeCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "15 min", UiKit.amber()) { setWake(15) },
            UiKit.neonButton(activity, "30 min", UiKit.amber()) { setWake(30) },
            UiKit.neonButton(activity, "Unlimited", UiKit.green()) { setWake(-1) },
            UiKit.neonButton(activity, "Off", UiKit.red()) { setWake(0) }
        ))
        root.addView(wakeCard)

        // 4. USB-OTG & HID DEVICE INSPECTOR
        val usbCard = UiKit.card(activity, UiKit.green())
        usbCard.addView(UiKit.cardTitle(activity, "USB-OTG & HID DEVICE INSPECTOR", UiKit.green()))
        val usbBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        usbCard.addView(usbBox)
        populateUsbDevices(activity, usbBox)
        usbCard.addView(UiKit.neonButton(activity, "Refresh Connected USB Devices", UiKit.green()) {
            populateUsbDevices(activity, usbBox)
        })
        root.addView(usbCard)

        return root
    }

    private fun populateApkList(activity: Activity, query: String, includeSystem: Boolean, box: LinearLayout) {
        box.removeAllViews()
        try {
            val pm = activity.packageManager
            val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .filter { includeSystem || (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
                .filter {
                    if (query.isEmpty()) true
                    else pm.getApplicationLabel(it).toString().contains(query, true) || it.packageName.contains(query, true)
                }
                .sortedBy { pm.getApplicationLabel(it).toString().lowercase(Locale.US) }

            if (apps.isEmpty()) {
                box.addView(UiKit.kvRow(activity, "Result", "No matching user apps found"))
                return
            }
            for (app in apps.take(12)) {
                val label = pm.getApplicationLabel(app).toString()
                val apkFile = File(app.sourceDir)
                val mb = apkFile.length() / (1024.0 * 1024.0)
                val pInfo = try { pm.getPackageInfo(app.packageName, 0) } catch (_: Throwable) { null }
                val ver = pInfo?.versionName ?: "?"
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(0, UiKit.dp(activity, 6), 0, UiKit.dp(activity, 6))
                }
                row.addView(UiKit.kvRow(activity, label, String.format(Locale.US, "v%s • %.1f MB", ver, mb)))
                row.addView(UiKit.kvRow(activity, app.packageName, "Target SDK ${app.targetSdkVersion}", UiKit.textSecondary(activity)))
                row.addView(UiKit.buttonRow(activity,
                    UiKit.neonButton(activity, "Extract APK", UiKit.green()) {
                        extractAndShareApk(activity, label, app.packageName, apkFile)
                    },
                    UiKit.neonButton(activity, "SHA-256", UiKit.accentPrimary(activity)) {
                        val sha = getAppSigningSha256(pm, app.packageName)
                        Toast.makeText(activity, "$label SHA-256:\n$sha", Toast.LENGTH_LONG).show()
                    },
                    UiKit.neonButton(activity, "App Info", UiKit.textSecondary(activity)) {
                        try {
                            activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}")))
                        } catch (_: Throwable) {}
                    }
                ))
                box.addView(row)
            }
            if (apps.size > 12) {
                box.addView(UiKit.kvRow(activity, "Showing 12 of ${apps.size}", "Type above to filter", UiKit.textSecondary(activity)))
            }
        } catch (e: Throwable) {
            box.addView(UiKit.kvRow(activity, "Error", e.message ?: "Unable to list apps", UiKit.red()))
        }
    }

    private fun extractAndShareApk(activity: Activity, label: String, pkg: String, src: File) {
        Thread {
            try {
                val safeName = label.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".apk"
                val dst = File(activity.cacheDir, safeName)
                FileInputStream(src).use { input ->
                    FileOutputStream(dst).use { output -> input.copyTo(output) }
                }
                val uri = Uri.parse("content://${ReportContentProvider.AUTHORITY}/$safeName")
                handler.post {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "application/vnd.android.package-archive"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "$label ($pkg)")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    activity.startActivity(Intent.createChooser(share, "Export APK: $label"))
                }
            } catch (e: Throwable) {
                handler.post { Toast.makeText(activity, "Extract failed: ${e.message}", Toast.LENGTH_SHORT).show() }
            }
        }.start()
    }

    @Suppress("DEPRECATION")
    private fun getAppSigningSha256(pm: PackageManager, pkg: String): String {
        return try {
            val sigBytes = if (Build.VERSION.SDK_INT >= 28) {
                val pi: PackageInfo = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
                pi.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
            } else {
                val pi: PackageInfo = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
                pi.signatures?.firstOrNull()?.toByteArray()
            } ?: return "Unavailable"
            val digest = MessageDigest.getInstance("SHA-256").digest(sigBytes)
            digest.joinToString(":") { String.format(Locale.US, "%02X", it) }.take(47) + "..."
        } catch (_: Throwable) { "Unavailable" }
    }

    private fun populateUsbDevices(activity: Activity, box: LinearLayout) {
        box.removeAllViews()
        try {
            val um = activity.getSystemService(Context.USB_SERVICE) as? UsbManager
            val map = um?.deviceList
            if (map.isNullOrEmpty()) {
                box.addView(UiKit.kvRow(activity, "USB-OTG Status", "No external USB-OTG devices connected"))
                return
            }
            for ((_, dev) in map) {
                val name = if (Build.VERSION.SDK_INT >= 21) (dev.productName ?: dev.deviceName) else dev.deviceName
                val cls = when (dev.deviceClass) {
                    UsbConstants.USB_CLASS_HID -> "HID (Keyboard/Mouse)"
                    UsbConstants.USB_CLASS_MASS_STORAGE -> "Mass Storage"
                    UsbConstants.USB_CLASS_AUDIO -> "USB Audio"
                    UsbConstants.USB_CLASS_VIDEO -> "USB Video"
                    UsbConstants.USB_CLASS_HUB -> "USB Hub"
                    UsbConstants.USB_CLASS_COMM -> "Communications"
                    else -> "Class ${dev.deviceClass}"
                }
                box.addView(UiKit.kvRow(activity, name, String.format(Locale.US, "VID:%04X  PID:%04X", dev.vendorId, dev.productId), UiKit.green()))
                box.addView(UiKit.kvRow(activity, "Type / Interfaces", "$cls  •  ${dev.interfaceCount} iface(s)"))
            }
        } catch (e: Throwable) {
            box.addView(UiKit.kvRow(activity, "USB Error", e.message ?: "Unavailable", UiKit.red()))
        }
    }

    private fun launchSafe(activity: Activity, vararg intents: Intent) {
        for (i in intents) {
            try {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                activity.startActivity(i)
                return
            } catch (_: Throwable) {}
        }
        Toast.makeText(activity, "This menu is restricted on your device ROM", Toast.LENGTH_SHORT).show()
    }
}
