package com.speclab.app.kt

import android.app.Activity
import android.app.AlertDialog
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.usb.UsbManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.telephony.TelephonyManager
import android.text.Editable
import android.text.TextWatcher
import android.util.DisplayMetrics
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.HardwareCollector
import com.speclab.app.UiKit
import java.io.File
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

object InfoTabsProKt {

    // =========================================================================
    // 1. APPS PRO TAB (Search, Filters, Sorting, APK Size, Full Inspector)
    // =========================================================================

    private data class AppEntry(
        val name: String,
        val pkg: String,
        val versionName: String,
        val versionCode: Long,
        val targetSdk: Int,
        val minSdk: Int,
        val apkSizeBytes: Long,
        val permCount: Int,
        val isSystem: Boolean,
        val installerLabel: String,
        val isSideloaded: Boolean,
        val firstInstallTime: Long,
        val lastUpdateTime: Long,
        val uid: Int,
        val sourceDir: String,
        val splitCount: Int
    )

    @Volatile
    private var cachedApps: List<AppEntry>? = null

    @JvmStatic
    fun buildAppsProTab(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()
        val amber = UiKit.amber()
        val uiHandler = Handler(Looper.getMainLooper())

        val heroHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val listCard = UiKit.card(activity, sec)
        val listHeaderHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        listCard.addView(listHeaderHost)
        val listBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        listCard.addView(listBox)
        root.addView(heroHost)
        root.addView(listCard)

        var filterMode = 0 // 0=User, 1=System, 2=All, 3=High-Perm, 4=Sideload
        var sortMode = 0   // 0=Name, 1=Size, 2=Perms, 3=Updated
        var pageLimit = 30
        var searchQuery = ""
        var pendingSearch: Runnable? = null

        fun bindApps(allApps: List<AppEntry>) {
            if (!root.isAttachedToWindow && activity.isFinishing) return
            heroHost.removeAllViews()
            val userCount = allApps.count { !it.isSystem }
            val sysCount = allApps.count { it.isSystem }
            val sideloadCount = allApps.count { !it.isSystem && it.isSideloaded }
            val highPermCount = allApps.count { !it.isSystem && it.permCount >= 20 }
            val totalUserBytes = allApps.filter { !it.isSystem }.sumOf { it.apkSizeBytes }

            val hero = UiKit.card(activity, accent)
            hero.addView(UiKit.cardTitle(activity, "INSTALLED APPS ANALYZER (${allApps.size} TOTAL)", accent))
            hero.addView(UiKit.buttonRow(activity,
                UiKit.kpiTile(activity, "User / System", "$userCount / $sysCount", accent),
                UiKit.kpiTile(activity, "User APK Size", formatSize(totalUserBytes), green)
            ))
            hero.addView(UiKit.buttonRow(activity,
                UiKit.kpiTile(activity, "High-Perm (20+)", "$highPermCount apps", if (highPermCount > 15) amber else sec),
                UiKit.kpiTile(activity, "Sideloaded", "$sideloadCount apps", if (sideloadCount > 0) amber else green)
            ))

            val searchEt = EditText(activity).apply {
                hint = "Search app name or package..."
                setText(searchQuery)
                setTextColor(UiKit.textPrimary(activity))
                setHintTextColor(UiKit.textSecondary(activity))
                textSize = 12.5f
                val pad = UiKit.dp(activity, 10)
                setPadding(pad, pad, pad, pad)
                background = UiKit.roundedRect(UiKit.bgColor(activity), UiKit.borderColor(activity), 12, 1, activity)
                val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                lp.topMargin = UiKit.dp(activity, 6)
                lp.bottomMargin = UiKit.dp(activity, 8)
                layoutParams = lp
            }
            hero.addView(searchEt)

            val filterHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            val sortHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            hero.addView(filterHost)
            hero.addView(sortHost)

            hero.addView(UiKit.buttonRow(activity,
                UiKit.neonButton(activity, "Refresh Package Cache", accent) {
                    cachedApps = null
                    listBox.removeAllViews()
                    listBox.addView(UiKit.kvRow(activity, "Status", "Rescanning packages in background...", amber))
                    Thread {
                        try {
                            val fresh = loadAllApps(activity.applicationContext)
                            cachedApps = fresh
                            activity.runOnUiThread { bindApps(fresh) }
                        } catch (e: Exception) {
                            activity.runOnUiThread {
                                showAppScanError(activity, listHeaderHost, listBox, e.message ?: "Unknown error")
                            }
                        }
                    }.start()
                }
            ))
            heroHost.addView(hero)

            fun renderList() {
                val q = searchQuery.trim().lowercase(Locale.US)
                var filtered = allApps.filter { app ->
                    val catOk = when (filterMode) {
                        0 -> !app.isSystem
                        1 -> app.isSystem
                        2 -> true
                        3 -> app.permCount >= 20
                        4 -> !app.isSystem && app.isSideloaded
                        else -> true
                    }
                    val qOk = q.isEmpty() || app.name.lowercase(Locale.US).contains(q) || app.pkg.lowercase(Locale.US).contains(q)
                    catOk && qOk
                }
                filtered = when (sortMode) {
                    1 -> filtered.sortedByDescending { it.apkSizeBytes }
                    2 -> filtered.sortedByDescending { it.permCount }
                    3 -> filtered.sortedByDescending { it.lastUpdateTime }
                    else -> filtered.sortedBy { it.name.lowercase(Locale.US) }
                }

                val catName = arrayOf("USER APPS", "SYSTEM APPS", "ALL APPS", "HIGH-PERM APPS", "SIDELOADED APPS")[filterMode]
                listHeaderHost.removeAllViews()
                listHeaderHost.addView(UiKit.cardTitle(activity, "$catName (${filtered.size}) • Tap to inspect", sec))

                listBox.removeAllViews()
                val slice = if (filtered.size > pageLimit) filtered.subList(0, pageLimit) else filtered
                for (app in slice) {
                    listBox.addView(buildAppRow(activity, app, accent, green, amber))
                }
                if (filtered.size > pageLimit) {
                    val remaining = filtered.size - pageLimit
                    val step = remaining.coerceAtMost(35)
                    listBox.addView(UiKit.neonButton(activity, "Load Next $step Apps ($remaining left)", accent) {
                        pageLimit += 35
                        renderList()
                    })
                }
                if (filtered.isEmpty()) {
                    listBox.addView(UiKit.kvRow(activity, "Result", "No apps match the current filter/search."))
                }
            }

            fun rebuildControls() {
                filterHost.removeAllViews()
                filterHost.addView(UiKit.subLabel(activity, "Filter"))
                filterHost.addView(UiKit.segmentedControl(
                    activity,
                    arrayOf("User", "System", "All", "20+ Perm", "Sideload"),
                    filterMode, accent
                ) { idx ->
                    filterMode = idx
                    pageLimit = 30
                    rebuildControls()
                    renderList()
                })

                sortHost.removeAllViews()
                sortHost.addView(UiKit.subLabel(activity, "Sort By"))
                sortHost.addView(UiKit.segmentedControl(
                    activity,
                    arrayOf("A–Z", "APK Size", "Perms", "Updated"),
                    sortMode, sec
                ) { idx ->
                    sortMode = idx
                    pageLimit = 30
                    rebuildControls()
                    renderList()
                })
            }

            searchEt.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(ed: Editable?) {
                    searchQuery = ed?.toString() ?: ""
                    pendingSearch?.let { uiHandler.removeCallbacks(it) }
                    val r = Runnable {
                        pageLimit = 30
                        renderList()
                    }
                    pendingSearch = r
                    uiHandler.postDelayed(r, 160L)
                }
            })

            rebuildControls()
            renderList()
        }

        val snap = cachedApps
        if (snap != null) {
            bindApps(snap)
        } else {
            val loadingCard = UiKit.card(activity, accent)
            loadingCard.addView(UiKit.cardTitle(activity, "INSTALLED APPS ANALYZER", accent))
            loadingCard.addView(UiKit.kvRow(activity, "Status", "Scanning packages in background (0-lag)...", amber))
            heroHost.addView(loadingCard)
            listHeaderHost.addView(UiKit.cardTitle(activity, "LOADING APPS...", sec))
            Thread {
                try {
                    val loaded = loadAllApps(activity.applicationContext)
                    cachedApps = loaded
                    activity.runOnUiThread { bindApps(loaded) }
                } catch (e: Exception) {
                    activity.runOnUiThread {
                        showAppScanError(activity, listHeaderHost, listBox, e.message ?: "Unknown error")
                    }
                }
            }.start()
        }

        return root
    }

    private fun showAppScanError(
        activity: Activity,
        listHeaderHost: LinearLayout,
        listBox: LinearLayout,
        message: String
    ) {
        if (activity.isFinishing) return
        listHeaderHost.removeAllViews()
        listHeaderHost.addView(UiKit.cardTitle(activity, "APP SCAN FAILED", UiKit.red()))
        listBox.removeAllViews()
        listBox.addView(UiKit.kvRow(activity, "Error", message, UiKit.red()))
    }

    private fun buildAppRow(activity: Activity, app: AppEntry, accent: Int, green: Int, amber: Int): View {
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = UiKit.dp(activity, 10)
            setPadding(p, UiKit.dp(activity, 8), p, UiKit.dp(activity, 8))
            background = UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 12, 1, activity)
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.bottomMargin = UiKit.dp(activity, 7)
            layoutParams = lp
            isClickable = true
            setOnClickListener { showAppInspectorDialog(activity, app) }
        }

        val top = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val nameTv = TextView(activity).apply {
            text = app.name
            setTextColor(UiKit.textPrimary(activity))
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val sizeTv = TextView(activity).apply {
            text = formatSize(app.apkSizeBytes)
            setTextColor(UiKit.adaptColor(activity, accent))
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
        }
        top.addView(nameTv)
        top.addView(sizeTv)
        row.addView(top)

        val pkgTv = TextView(activity).apply {
            text = "${app.pkg}  •  v${app.versionName}"
            setTextColor(UiKit.textSecondary(activity))
            textSize = 10.5f
            typeface = Typeface.MONOSPACE
            setPadding(0, UiKit.dp(activity, 2), 0, UiKit.dp(activity, 4))
        }
        row.addView(pkgTv)

        val meta = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val permCol = if (app.permCount >= 35) UiKit.red() else if (app.permCount >= 18) amber else green
        val metaTv = TextView(activity).apply {
            text = "SDK ${app.minSdk}→${app.targetSdk}  •  ${app.permCount} perms  •  ${app.installerLabel}" +
                    if (app.splitCount > 0) "  •  +${app.splitCount} splits" else ""
            setTextColor(UiKit.adaptColor(activity, permCol))
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
        }
        meta.addView(metaTv)
        row.addView(meta)
        return row
    }

    private fun showAppInspectorDialog(activity: Activity, app: AppEntry) {
        val pm = activity.packageManager
        val scroll = ScrollView(activity)
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = UiKit.dp(activity, 16)
            setPadding(p, p, p, p)
        }
        val accent = UiKit.accentPrimary(activity)
        val green = UiKit.green()
        val amber = UiKit.amber()
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

        box.addView(UiKit.kvRow(activity, "Package Name", app.pkg, accent))
        box.addView(UiKit.kvRow(activity, "Version", "${app.versionName} (Code ${app.versionCode})"))
        box.addView(UiKit.kvRow(activity, "APK Size", formatSize(app.apkSizeBytes), green))
        box.addView(UiKit.kvRow(activity, "Min / Target SDK", "API ${app.minSdk}  →  API ${app.targetSdk}"))
        box.addView(UiKit.kvRow(activity, "App Type", if (app.isSystem) "System App" else "User Installed"))
        box.addView(UiKit.kvRow(activity, "Installer Source", app.installerLabel, if (app.isSideloaded) amber else green))
        box.addView(UiKit.kvRow(activity, "Linux UID", app.uid.toString()))
        box.addView(UiKit.kvRow(activity, "Installed On", if (app.firstInstallTime > 0) sdf.format(Date(app.firstInstallTime)) else "Unknown"))
        box.addView(UiKit.kvRow(activity, "Last Updated", if (app.lastUpdateTime > 0) sdf.format(Date(app.lastUpdateTime)) else "Unknown"))
        box.addView(UiKit.kvRow(activity, "Split APKs", if (app.splitCount > 0) "${app.splitCount} split APK(s)" else "Single base APK"))
        box.addView(UiKit.kvRow(activity, "Base APK Path", app.sourceDir))

        // Permissions breakdown
        val permsList = ArrayList<Pair<String, Boolean>>()
        try {
            @Suppress("DEPRECATION")
            val pi = pm.getPackageInfo(app.pkg, PackageManager.GET_PERMISSIONS)
            val req = pi.requestedPermissions
            val flags = pi.requestedPermissionsFlags
            if (req != null) {
                for (i in req.indices) {
                    val granted = flags != null && i < flags.size && (flags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                    permsList.add(req[i].substringAfterLast('.') to granted)
                }
            }
        } catch (_: Throwable) {}

        val grantedCnt = permsList.count { it.second }
        box.addView(UiKit.subLabel(activity, "Permissions (${permsList.size} requested • $grantedCnt granted)"))
        if (permsList.isEmpty()) {
            box.addView(UiKit.kvRow(activity, "Permissions", "None declared", green))
        } else {
            for ((pName, granted) in permsList.take(60)) {
                box.addView(UiKit.kvRow(activity, pName, if (granted) "GRANTED" else "DENIED", if (granted) green else UiKit.textSecondary(activity)))
            }
            if (permsList.size > 60) {
                box.addView(UiKit.kvRow(activity, "More", "+${permsList.size - 60} additional permissions"))
            }
        }

        // Quick Action Buttons
        box.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Launch App", green) {
                try {
                    val launch = pm.getLaunchIntentForPackage(app.pkg)
                    if (launch != null) activity.startActivity(launch)
                    else Toast.makeText(activity, "No launcher activity for this package", Toast.LENGTH_SHORT).show()
                } catch (t: Throwable) {
                    Toast.makeText(activity, "Cannot launch: ${t.message}", Toast.LENGTH_SHORT).show()
                }
            },
            UiKit.neonButton(activity, "App Info", accent) {
                try {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}"))
                    activity.startActivity(intent)
                } catch (_: Throwable) {}
            }
        ))
        box.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Copy Package", UiKit.accentSecondary(activity)) {
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Package", app.pkg))
                Toast.makeText(activity, "Copied: ${app.pkg}", Toast.LENGTH_SHORT).show()
            },
            UiKit.neonButton(activity, "Copy Full Spec", amber) {
                val spec = "${app.name} (${app.pkg})\nVersion: ${app.versionName} (${app.versionCode})\nSize: ${formatSize(app.apkSizeBytes)}\nSDK: ${app.minSdk}->${app.targetSdk}\nInstaller: ${app.installerLabel}\nPerms: ${permsList.size} ($grantedCnt granted)\nAPK: ${app.sourceDir}"
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("App Spec", spec))
                Toast.makeText(activity, "App details copied!", Toast.LENGTH_SHORT).show()
            }
        ))

        scroll.addView(box)
        AlertDialog.Builder(activity)
            .setTitle(app.name)
            .setView(scroll)
            .setPositiveButton("Close", null)
            .show()
    }

    private fun loadAllApps(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        val result = ArrayList<AppEntry>()
        try {
            @Suppress("DEPRECATION")
            val pkgs = pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
            for (pi in pkgs) {
                val ai = pi.applicationInfo ?: continue
                val isSys = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val label = try { ai.loadLabel(pm).toString() } catch (_: Throwable) { pi.packageName }
                val verCode = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else {
                    @Suppress("DEPRECATION")
                    pi.versionCode.toLong()
                }
                val minSdk = if (Build.VERSION.SDK_INT >= 24) ai.minSdkVersion else 21
                val src = ai.sourceDir ?: ""
                var sz = try { if (src.isNotEmpty()) File(src).length() else 0L } catch (_: Throwable) { 0L }
                val splits = ai.splitSourceDirs
                val splitCnt = splits?.size ?: 0
                if (splits != null) {
                    for (sp in splits) {
                        try { sz += File(sp).length() } catch (_: Throwable) {}
                    }
                }
                val installerPkg = try {
                    if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pi.packageName).installingPackageName
                    else {
                        @Suppress("DEPRECATION")
                        pm.getInstallerPackageName(pi.packageName)
                    }
                } catch (_: Throwable) { null }
                val (instLabel, sideload) = when {
                    installerPkg == "com.android.vending" -> "Play Store" to false
                    installerPkg == "com.amazon.venezia" -> "Amazon" to false
                    installerPkg == "com.sec.android.app.samsungapps" -> "Galaxy Store" to false
                    installerPkg != null && (installerPkg.contains("xiaomi") || installerPkg.contains("miui") || installerPkg.contains("oppo") || installerPkg.contains("vivo") || installerPkg.contains("heytap")) -> "OEM Store" to false
                    isSys -> "System / ROM" to false
                    installerPkg.isNullOrEmpty() -> "Sideloaded / ADB" to true
                    else -> installerPkg.substringAfterLast('.') to true
                }
                result.add(AppEntry(
                    name = label,
                    pkg = pi.packageName,
                    versionName = pi.versionName ?: "1.0",
                    versionCode = verCode,
                    targetSdk = ai.targetSdkVersion,
                    minSdk = minSdk,
                    apkSizeBytes = sz,
                    permCount = pi.requestedPermissions?.size ?: 0,
                    isSystem = isSys,
                    installerLabel = instLabel,
                    isSideloaded = sideload,
                    firstInstallTime = pi.firstInstallTime,
                    lastUpdateTime = pi.lastUpdateTime,
                    uid = ai.uid,
                    sourceDir = src,
                    splitCount = splitCnt
                ))
            }
        } catch (e: Exception) {
            throw IllegalStateException("Could not enumerate installed apps", e)
        }
        return result
    }

    // =========================================================================
    // 2. SENSORS PRO TAB (Full Hardware Specs + Filters + Live Real-Time Monitor)
    // =========================================================================

    @JvmStatic
    fun buildSensorsProTab(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()
        val amber = UiKit.amber()

        val sm = activity.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensors = sm?.getSensorList(Sensor.TYPE_ALL) ?: emptyList()
        val wakeCnt = if (Build.VERSION.SDK_INT >= 21) sensors.count { it.isWakeUpSensor } else 0
        val totalMa = sensors.sumOf { it.power.toDouble() }
        val maxHz = sensors.mapNotNull {
            if (it.minDelay > 0) (1_000_000.0 / it.minDelay).roundToInt() else null
        }.maxOrNull() ?: 0

        val hero = UiKit.card(activity, accent)
        hero.addView(UiKit.cardTitle(activity, "HARDWARE SENSORS MATRIX (${sensors.size} DETECTED)", accent))
        hero.addView(UiKit.buttonRow(activity,
            UiKit.kpiTile(activity, "Total Sensors", "${sensors.size}", accent),
            UiKit.kpiTile(activity, "Wake-Up Capable", "$wakeCnt", green)
        ))
        hero.addView(UiKit.buttonRow(activity,
            UiKit.kpiTile(activity, "Peak Sample Rate", if (maxHz > 0) "$maxHz Hz" else "On-Change", sec),
            UiKit.kpiTile(activity, "Combined Power", String.format(Locale.US, "%.1f mA", totalMa), amber)
        ))

        var catIdx = 0 // 0=All, 1=Motion, 2=Position, 3=Env, 4=Wake-Up
        val filterHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        hero.addView(filterHost)
        root.addView(hero)

        val listBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        root.addView(listBox)

        fun renderSensors() {
            val filtered = sensors.filter { s ->
                when (catIdx) {
                    1 -> s.type in listOf(
                        Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GYROSCOPE, Sensor.TYPE_GRAVITY,
                        Sensor.TYPE_LINEAR_ACCELERATION, Sensor.TYPE_STEP_COUNTER, Sensor.TYPE_STEP_DETECTOR,
                        Sensor.TYPE_SIGNIFICANT_MOTION, Sensor.TYPE_ACCELEROMETER_UNCALIBRATED, Sensor.TYPE_GYROSCOPE_UNCALIBRATED
                    )
                    2 -> s.type in listOf(
                        Sensor.TYPE_MAGNETIC_FIELD, Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED,
                        Sensor.TYPE_PROXIMITY, Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_GAME_ROTATION_VECTOR,
                        Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR
                    )
                    3 -> s.type in listOf(
                        Sensor.TYPE_LIGHT, Sensor.TYPE_PRESSURE, Sensor.TYPE_AMBIENT_TEMPERATURE,
                        Sensor.TYPE_RELATIVE_HUMIDITY
                    )
                    4 -> Build.VERSION.SDK_INT >= 21 && s.isWakeUpSensor
                    else -> true
                }
            }
            listBox.removeAllViews()
            val card = UiKit.card(activity, sec)
            card.addView(UiKit.cardTitle(activity, "DETECTED SENSORS (${filtered.size}) • Tap for Live Monitor", sec))
            for (s in filtered) {
                card.addView(buildSensorCardRow(activity, sm, s, accent, green, amber))
            }
            if (filtered.isEmpty()) {
                card.addView(UiKit.kvRow(activity, "Result", "No sensors in this category"))
            }
            listBox.addView(card)
        }

        fun rebuildFilter() {
            filterHost.removeAllViews()
            filterHost.addView(UiKit.subLabel(activity, "Sensor Category"))
            filterHost.addView(UiKit.segmentedControl(
                activity,
                arrayOf("All", "Motion", "Position", "Env", "Wake-Up"),
                catIdx, accent
            ) { idx ->
                catIdx = idx
                rebuildFilter()
                renderSensors()
            })
        }

        rebuildFilter()
        renderSensors()
        return root
    }

    private fun buildSensorCardRow(activity: Activity, sm: SensorManager?, s: Sensor, accent: Int, green: Int, amber: Int): View {
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = UiKit.dp(activity, 10)
            setPadding(p, UiKit.dp(activity, 8), p, UiKit.dp(activity, 8))
            background = UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 12, 1, activity)
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.bottomMargin = UiKit.dp(activity, 7)
            layoutParams = lp
            isClickable = true
            setOnClickListener { if (sm != null) showLiveSensorDialog(activity, sm, s) }
        }

        val top = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(activity).apply {
            text = s.name
            setTextColor(UiKit.textPrimary(activity))
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val hzText = if (s.minDelay > 0) "${(1_000_000.0 / s.minDelay).roundToInt()} Hz" else "Event"
        val rateTv = TextView(activity).apply {
            text = hzText
            setTextColor(UiKit.adaptColor(activity, accent))
            textSize = 11f
            typeface = Typeface.MONOSPACE
        }
        top.addView(title)
        top.addView(rateTv)
        row.addView(top)

        val repMode = if (Build.VERSION.SDK_INT >= 21) when (s.reportingMode) {
            Sensor.REPORTING_MODE_CONTINUOUS -> "Continuous"
            Sensor.REPORTING_MODE_ON_CHANGE -> "On-Change"
            Sensor.REPORTING_MODE_ONE_SHOT -> "One-Shot"
            Sensor.REPORTING_MODE_SPECIAL_TRIGGER -> "Special"
            else -> "Standard"
        } else "Standard"
        val wakeStr = if (Build.VERSION.SDK_INT >= 21 && s.isWakeUpSensor) " • Wake-Up" else ""

        val sub1 = TextView(activity).apply {
            text = "${s.vendor} (v${s.version})  •  ${String.format(Locale.US, "%.2f mA", s.power)}  •  $repMode$wakeStr"
            setTextColor(UiKit.textSecondary(activity))
            textSize = 11f
            setPadding(0, UiKit.dp(activity, 2), 0, UiKit.dp(activity, 2))
        }
        row.addView(sub1)

        val sub2 = TextView(activity).apply {
            text = String.format(
                Locale.US,
                "Range: %.2f  •  Res: %.4f  •  FIFO: %d  •  MinDelay: %d µs",
                s.maximumRange, s.resolution, s.fifoMaxEventCount, s.minDelay
            )
            setTextColor(UiKit.adaptColor(activity, if (s.power <= 0.5f) green else amber))
            textSize = 10f
            typeface = Typeface.MONOSPACE
        }
        row.addView(sub2)
        return row
    }

    private fun showLiveSensorDialog(activity: Activity, sm: SensorManager, s: Sensor) {
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = UiKit.dp(activity, 16)
            setPadding(p, p, p, p)
        }
        val accent = UiKit.accentPrimary(activity)
        val liveTv = TextView(activity).apply {
            text = "Listening for live events from ${s.name}..."
            setTextColor(UiKit.adaptColor(activity, accent))
            textSize = 14f
            typeface = Typeface.MONOSPACE
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        box.addView(liveTv)

        val graph = UiKit.TelemetryGraphView(activity).apply {
            setLabels("Axis 0 / Value", "Magnitude")
            setUnits("", "")
            setXLabels("-15s", "-7s", "Live")
            setClampBounds(-s.maximumRange.coerceAtMost(200f), s.maximumRange.coerceAtMost(200f), 0f, s.maximumRange.coerceAtMost(200f))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 160))
        }
        box.addView(graph)

        box.addView(UiKit.kvRow(activity, "Vendor", s.vendor))
        box.addView(UiKit.kvRow(activity, "Type String", if (Build.VERSION.SDK_INT >= 20) s.stringType else "Type ${s.type}"))
        box.addView(UiKit.kvRow(activity, "Power Draw", String.format(Locale.US, "%.3f mA", s.power)))
        box.addView(UiKit.kvRow(activity, "Max Range / Res", String.format(Locale.US, "%.2f / %.5f", s.maximumRange, s.resolution)))
        box.addView(UiKit.kvRow(activity, "Min / Max Delay", "${s.minDelay} µs / ${if (Build.VERSION.SDK_INT >= 21) s.maxDelay else 0} µs"))
        box.addView(UiKit.kvRow(activity, "FIFO Max / Reserved", "${s.fifoMaxEventCount} / ${s.fifoReservedEventCount}"))

        val listener = object : SensorEventListener {
            var lastUi = 0L
            override fun onSensorChanged(event: SensorEvent) {
                val now = System.currentTimeMillis()
                if (now - lastUi < 140L) return
                lastUi = now
                val vals = event.values
                val sb = StringBuilder()
                for (i in vals.indices.take(4)) {
                    val axis = arrayOf("X", "Y", "Z", "W")[i]
                    sb.append(String.format(Locale.US, "%s: %+.3f   ", axis, vals[i]))
                }
                val mag = when {
                    vals.size >= 3 -> sqrt(vals[0] * vals[0] + vals[1] * vals[1] + vals[2] * vals[2])
                    vals.isNotEmpty() -> kotlin.math.abs(vals[0])
                    else -> 0f
                }
                val v0 = if (vals.isNotEmpty()) vals[0] else 0f
                liveTv.text = "${sb.toString().trim()}\nMagnitude: ${String.format(Locale.US, "%.3f", mag)}"
                graph.addPoint(v0, mag)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        val dlg = AlertDialog.Builder(activity)
            .setTitle("Live Sensor: ${s.name}")
            .setView(box)
            .setPositiveButton("Close", null)
            .create()
        dlg.setOnShowListener {
            sm.registerListener(listener, s, SensorManager.SENSOR_DELAY_UI)
        }
        dlg.setOnDismissListener {
            sm.unregisterListener(listener)
        }
        dlg.show()
    }

    // =========================================================================
    // 3. CAMERA PRO TAB (Full Camera2 Optics, Sensor Pitch, ISO/Shutter, Caps)
    // =========================================================================

    @JvmStatic
    fun buildCameraProTab(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()

        val cm = activity.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        val ids = try { cm?.cameraIdList ?: emptyArray() } catch (_: Throwable) { emptyArray() }

        var maxMp = 0.0
        var hasRaw = false
        var hasOis = false
        var bestLevel = "LEGACY"

        val camCards = ArrayList<LinearLayout>()
        for (id in ids) {
            try {
                val c = cm!!.getCameraCharacteristics(id)
                val facing = when (c.get(CameraCharacteristics.LENS_FACING)) {
                    CameraCharacteristics.LENS_FACING_BACK -> "Rear (Back)"
                    CameraCharacteristics.LENS_FACING_FRONT -> "Front (Selfie)"
                    CameraCharacteristics.LENS_FACING_EXTERNAL -> "External USB"
                    else -> "Unknown"
                }
                val arr = c.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
                val mp = if (arr != null) (arr.width.toDouble() * arr.height.toDouble()) / 1_000_000.0 else 0.0
                if (mp > maxMp) maxMp = mp

                val phys = c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                val pitchUm = if (arr != null && phys != null && arr.width > 0) (phys.width * 1000.0) / arr.width else 0.0
                val focals = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                val apertures = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
                val isoRange = c.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
                val expRange = c.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
                val maxZoom = c.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1f
                val flash = c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val oisModes = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
                val ois = oisModes != null && oisModes.any { it == CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_ON }
                if (ois) hasOis = true

                val hwLvl = when (c.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3 (Pro)"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
                    else -> "LEGACY"
                }
                if (hwLvl.startsWith("LEVEL_3")) bestLevel = "LEVEL_3"
                else if (hwLvl == "FULL" && bestLevel != "LEVEL_3") bestLevel = "FULL"

                val caps = c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: IntArray(0)
                val capNames = ArrayList<String>()
                for (cap in caps) {
                    when (cap) {
                        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW -> { capNames.add("RAW DNG"); hasRaw = true }
                        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR -> capNames.add("Manual ISO/Shutter")
                        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_POST_PROCESSING -> capNames.add("Manual WB")
                        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_BURST_CAPTURE -> capNames.add("ZSL Burst")
                        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_CONSTRAINED_HIGH_SPEED_VIDEO -> capNames.add("High-Speed SloMo")
                        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT -> capNames.add("Depth")
                        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA -> capNames.add("Multi-Cam")
                    }
                }

                val card = UiKit.card(activity, sec)
                card.addView(UiKit.cardTitle(activity, "CAMERA $id — $facing (${String.format(Locale.US, "%.1f MP", mp)})", sec))
                card.addView(UiKit.kvRow(activity, "Camera2 API Level", hwLvl, if (hwLvl.startsWith("LEVEL_3") || hwLvl == "FULL") green else accent))
                if (arr != null) card.addView(UiKit.kvRow(activity, "Pixel Array", "${arr.width} × ${arr.height} (${String.format(Locale.US, "%.1f MP", mp)})"))
                if (phys != null) card.addView(UiKit.kvRow(activity, "Sensor Size / Pitch", String.format(Locale.US, "%.2f × %.2f mm  •  %.2f µm", phys.width, phys.height, pitchUm)))
                if (focals != null && focals.isNotEmpty()) card.addView(UiKit.kvRow(activity, "Focal Lengths", focals.joinToString(", ") { String.format(Locale.US, "%.2f mm", it) }))
                if (apertures != null && apertures.isNotEmpty()) card.addView(UiKit.kvRow(activity, "Apertures", apertures.joinToString(", ") { String.format(Locale.US, "f/%.2f", it) }, accent))
                if (isoRange != null) card.addView(UiKit.kvRow(activity, "ISO Range", "${isoRange.lower} – ${isoRange.upper}"))
                if (expRange != null) {
                    val minMs = expRange.lower / 1_000_000.0
                    val maxS = expRange.upper / 1_000_000_000.0
                    card.addView(UiKit.kvRow(activity, "Shutter Range", String.format(Locale.US, "%.3f ms – %.2f s", minMs, maxS)))
                }
                card.addView(UiKit.kvRow(activity, "Max Digital Zoom", String.format(Locale.US, "%.1fx", maxZoom)))
                card.addView(UiKit.kvRow(activity, "OIS / Flash", "${if (ois) "Optical OIS" else "EIS / None"}  •  ${if (flash) "Flash LED" else "No Flash"}", if (ois) green else UiKit.textPrimary(activity)))
                if (capNames.isNotEmpty()) card.addView(UiKit.kvRow(activity, "Capabilities", capNames.joinToString(", "), accent))
                camCards.add(card)
            } catch (_: Throwable) {}
        }

        val hero = UiKit.card(activity, accent)
        hero.addView(UiKit.cardTitle(activity, "CAMERA2 OPTICS & CAPABILITIES", accent))
        hero.addView(UiKit.buttonRow(activity,
            UiKit.kpiTile(activity, "Exposed Lenses", "${ids.size} IDs", accent),
            UiKit.kpiTile(activity, "Max Sensor", String.format(Locale.US, "%.1f MP", maxMp), sec)
        ))
        hero.addView(UiKit.buttonRow(activity,
            UiKit.kpiTile(activity, "API Level", bestLevel, green),
            UiKit.kpiTile(activity, "RAW / OIS", "${if (hasRaw) "RAW" else "No RAW"} • ${if (hasOis) "OIS" else "No OIS"}", if (hasRaw || hasOis) green else UiKit.amber())
        ))
        root.addView(hero)
        for (c in camCards) root.addView(c)
        return root
    }

    // =========================================================================
    // 4. NETWORK PRO TAB (Full Transport, Link Mbps, Cellular, Interfaces, DNS)
    // =========================================================================

    @JvmStatic
    fun buildNetworkProTab(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()
        val safe = UiKit.prefs(activity).getBoolean("privacy_safe_mode", false)

        val netMap = HardwareCollector.getNetworkInfo(activity)
        val cm = activity.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNet = if (Build.VERSION.SDK_INT >= 23) cm?.activeNetwork else null
        val caps = if (activeNet != null) cm?.getNetworkCapabilities(activeNet) else null
        val lp = if (activeNet != null) cm?.getLinkProperties(activeNet) else null

        val downMbps = if (caps != null) caps.linkDownstreamBandwidthKbps / 1000 else 0
        val upMbps = if (caps != null) caps.linkUpstreamBandwidthKbps / 1000 else 0
        val isVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        val isMetered = cm?.isActiveNetworkMetered == true

        val hero = UiKit.card(activity, accent)
        hero.addView(UiKit.cardTitle(activity, "NETWORK & RADIO TELEMETRY", accent))
        hero.addView(UiKit.buttonRow(activity,
            UiKit.kpiTile(activity, "Active Link", netMap["Active Connection"] ?: "Offline", green),
            UiKit.kpiTile(activity, "Link Capacity", if (downMbps > 0) "↓$downMbps / ↑$upMbps Mbps" else "—", accent)
        ))
        hero.addView(UiKit.buttonRow(activity,
            UiKit.kpiTile(activity, "Wi-Fi Standard", netMap["Wi-Fi Standard"] ?: "N/A", sec),
            UiKit.kpiTile(activity, "VPN / Metered", "${if (isVpn) "VPN ON" else "Direct"} • ${if (isMetered) "Metered" else "Unmetered"}", if (isVpn) green else accent)
        ))
        root.addView(hero)

        // Core Wi-Fi & Radio Card
        val coreCard = UiKit.card(activity, sec)
        coreCard.addView(UiKit.cardTitle(activity, "WI-FI, DNS & LINK PROPERTIES", sec))
        for ((k, v) in netMap) {
            val kl = k.lowercase(Locale.US)
            val displayV = if (safe && (kl.contains("ip") || kl.contains("ssid") || kl.contains("bssid") || kl.contains("mac"))) "•••••• (Hidden)" else v
            coreCard.addView(UiKit.kvRow(activity, k, displayV))
        }
        if (lp != null) {
            coreCard.addView(UiKit.kvRow(activity, "Interface Name", lp.interfaceName ?: "N/A", accent))
            val dnsStr = lp.dnsServers.joinToString(", ") { it.hostAddress ?: "" }
            if (dnsStr.isNotEmpty()) coreCard.addView(UiKit.kvRow(activity, "Active DNS Servers", if (safe) "•••••• (Hidden)" else dnsStr, green))
            if (Build.VERSION.SDK_INT >= 28) {
                coreCard.addView(UiKit.kvRow(activity, "Private DNS (DoT)", if (lp.isPrivateDnsActive) (lp.privateDnsServerName ?: "Auto (Encrypted)") else "Off"))
            }
            if (Build.VERSION.SDK_INT >= 29 && lp.mtu > 0) {
                coreCard.addView(UiKit.kvRow(activity, "Link MTU", "${lp.mtu} bytes"))
            }
        }
        root.addView(coreCard)

        // Cellular & SIM Card
        val tm = activity.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        if (tm != null) {
            val cellCard = UiKit.card(activity, green)
            cellCard.addView(UiKit.cardTitle(activity, "CELLULAR & SIM STACK", green))
            val hasPhonePermission = Build.VERSION.SDK_INT < 23 ||
                    activity.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
            if (!hasPhonePermission) {
                cellCard.addView(UiKit.kvRow(activity, "Phone State", "Optional permission not granted"))
            } else {
                try {
                    cellCard.addView(UiKit.kvRow(activity, "Network Operator", tm.networkOperatorName.ifEmpty { "None / No SIM" }, green))
                    cellCard.addView(UiKit.kvRow(activity, "SIM Operator", tm.simOperatorName.ifEmpty { "None" }))
                    cellCard.addView(UiKit.kvRow(activity, "Country ISO", tm.networkCountryIso.uppercase(Locale.US).ifEmpty { "N/A" }))
                    cellCard.addView(UiKit.kvRow(activity, "SIM State", when (tm.simState) {
                        TelephonyManager.SIM_STATE_READY -> "READY"
                        TelephonyManager.SIM_STATE_ABSENT -> "ABSENT"
                        TelephonyManager.SIM_STATE_PIN_REQUIRED -> "PIN REQUIRED"
                        else -> "State ${tm.simState}"
                    }))
                    cellCard.addView(UiKit.kvRow(activity, "Roaming", if (tm.isNetworkRoaming) "Yes (Roaming)" else "No (Home Network)"))
                    if (Build.VERSION.SDK_INT >= 23) {
                        val slotCount = if (Build.VERSION.SDK_INT >= 30) tm.activeModemCount else {
                            @Suppress("DEPRECATION")
                            tm.phoneCount
                        }
                        cellCard.addView(UiKit.kvRow(activity, "Active SIM Slots", "$slotCount slot(s)"))
                    }
                } catch (_: SecurityException) {
                    cellCard.addView(UiKit.kvRow(activity, "Phone State", "Access restricted by Android"))
                }
            }
            root.addView(cellCard)
        }

        // Active Linux Network Interfaces Card
        val ifCard = UiKit.card(activity, accent)
        ifCard.addView(UiKit.cardTitle(activity, "ACTIVE LINUX INTERFACES", accent))
        var ifCount = 0
        try {
            val nis = NetworkInterface.getNetworkInterfaces()
            while (nis != null && nis.hasMoreElements()) {
                val ni = nis.nextElement()
                if (!ni.isUp || ni.isLoopback) continue
                val addrs = ni.inetAddresses.toList().mapNotNull { a ->
                    when (a) {
                        is Inet4Address -> a.hostAddress
                        is Inet6Address -> a.hostAddress?.substringBefore('%')
                        else -> null
                    }
                }
                if (addrs.isEmpty()) continue
                val valStr = if (safe) "UP • MTU ${ni.mtu} • ${addrs.size} addr(s)" else "${addrs.first()} (MTU ${ni.mtu})"
                ifCard.addView(UiKit.kvRow(activity, ni.name, valStr, accent))
                ifCount++
                if (ifCount >= 12) break
            }
        } catch (_: Throwable) {}
        if (ifCount == 0) ifCard.addView(UiKit.kvRow(activity, "Interfaces", "No active non-loopback interfaces"))
        root.addView(ifCard)

        return root
    }

    // =========================================================================
    // 5. DISPLAY PRO TAB (All Modes, HDR Formats, Exact Physical Size & PPI)
    // =========================================================================

    @JvmStatic
    fun buildDisplayProTab(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()

        val dispMap = HardwareCollector.getDisplayInfo(activity)
        val dm = DisplayMetrics()
        val wm = activity.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        val display = if (Build.VERSION.SDK_INT >= 30) activity.display ?: wm.defaultDisplay else wm.defaultDisplay
        @Suppress("DEPRECATION")
        display.getRealMetrics(dm)

        val widthIn = dm.widthPixels / dm.xdpi.coerceAtLeast(1f)
        val heightIn = dm.heightPixels / dm.ydpi.coerceAtLeast(1f)
        val diagIn = hypot(widthIn.toDouble(), heightIn.toDouble())
        val aspect = maxOf(dm.widthPixels, dm.heightPixels).toDouble() / minOf(dm.widthPixels, dm.heightPixels).coerceAtLeast(1)

        val hdrList = ArrayList<String>()
        var minNits = 0f
        var maxNits = 0f
        if (Build.VERSION.SDK_INT >= 24) {
            val hc = display.hdrCapabilities
            if (hc != null) {
                minNits = hc.desiredMinLuminance
                maxNits = hc.desiredMaxLuminance
                @Suppress("DEPRECATION")
                for (t in hc.supportedHdrTypes) {
                    when (t) {
                        Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> hdrList.add("Dolby Vision")
                        Display.HdrCapabilities.HDR_TYPE_HDR10 -> hdrList.add("HDR10")
                        Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> hdrList.add("HDR10+")
                        Display.HdrCapabilities.HDR_TYPE_HLG -> hdrList.add("HLG")
                    }
                }
            }
        }
        val wideGamut = if (Build.VERSION.SDK_INT >= 26) display.isWideColorGamut else false

        val hero = UiKit.card(activity, accent)
        hero.addView(UiKit.cardTitle(activity, "DISPLAY PANEL & HDR OPTICS", accent))
        hero.addView(UiKit.buttonRow(activity,
            UiKit.kpiTile(activity, "Resolution", "${dm.widthPixels}×${dm.heightPixels}", accent),
            UiKit.kpiTile(activity, "Refresh Rate", dispMap["Refresh Rate"] ?: "60 Hz", sec)
        ))
        hero.addView(UiKit.buttonRow(activity,
            UiKit.kpiTile(activity, "Physical Size", String.format(Locale.US, "%.2f\" (%.2f:1)", diagIn, aspect), green),
            UiKit.kpiTile(activity, "HDR & Gamut", if (hdrList.isNotEmpty()) "${hdrList.size} HDR Modes" else if (wideGamut) "Wide Gamut" else "SDR", accent)
        ))
        root.addView(hero)

        val specCard = UiKit.card(activity, sec)
        specCard.addView(UiKit.cardTitle(activity, "PANEL GEOMETRY & COLOR", sec))
        for ((k, v) in dispMap) specCard.addView(UiKit.kvRow(activity, k, v))
        specCard.addView(UiKit.kvRow(activity, "Exact Physical PPI", String.format(Locale.US, "X: %.1f ppi  •  Y: %.1f ppi", dm.xdpi, dm.ydpi)))
        specCard.addView(UiKit.kvRow(activity, "Wide Color Gamut", if (wideGamut) "Supported (DCI-P3)" else "sRGB Standard", if (wideGamut) green else UiKit.textPrimary(activity)))
        specCard.addView(UiKit.kvRow(activity, "HDR Formats", if (hdrList.isNotEmpty()) hdrList.joinToString(", ") else "None (SDR)", if (hdrList.isNotEmpty()) green else UiKit.textSecondary(activity)))
        if (maxNits > 0f) {
            specCard.addView(UiKit.kvRow(activity, "HDR Luminance Range", String.format(Locale.US, "%.2f – %.0f nits", minNits, maxNits), accent))
        }
        root.addView(specCard)

        if (Build.VERSION.SDK_INT >= 23) {
            val modes = display.supportedModes
            val mCard = UiKit.card(activity, green)
            mCard.addView(UiKit.cardTitle(activity, "SUPPORTED HARDWARE DISPLAY MODES (${modes.size})", green))
            val activeId = display.mode.modeId
            for (m in modes) {
                val tag = if (m.modeId == activeId) " (ACTIVE)" else ""
                mCard.addView(UiKit.kvRow(
                    activity,
                    "Mode #${m.modeId}$tag",
                    String.format(Locale.US, "%d × %d  @  %.2f Hz", m.physicalWidth, m.physicalHeight, m.refreshRate),
                    if (m.modeId == activeId) green else UiKit.textPrimary(activity)
                ))
            }
            root.addView(mCard)
        }

        return root
    }

    // =========================================================================
    // 6. USB & AUDIO PRO TAB (USB OTG Devices + Full AudioDeviceInfo Endpoints)
    // =========================================================================

    @JvmStatic
    fun buildUsbAudioProTab(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()
        val amber = UiKit.amber()

        val usbCard = UiKit.card(activity, amber)
        usbCard.addView(UiKit.cardTitle(activity, "USB OTG & CHARGING PROTOCOL", amber))
        for ((k, v) in AdvancedHardwareKt.getUsbAndCharging(activity)) {
            usbCard.addView(UiKit.kvRow(activity, k, v))
        }
        val um = activity.getSystemService(Context.USB_SERVICE) as? UsbManager
        val devs = um?.deviceList ?: emptyMap()
        usbCard.addView(UiKit.kvRow(activity, "Attached USB OTG Devices", "${devs.size} device(s)", if (devs.isNotEmpty()) green else UiKit.textSecondary(activity)))
        for ((_, d) in devs) {
            val name = if (Build.VERSION.SDK_INT >= 21) (d.productName ?: d.deviceName) else d.deviceName
            usbCard.addView(UiKit.kvRow(activity, name, String.format(Locale.US, "VID:%04X PID:%04X • %d ifaces", d.vendorId, d.productId, d.interfaceCount), accent))
        }
        root.addView(usbCard)

        val audioCard = UiKit.card(activity, sec)
        audioCard.addView(UiKit.cardTitle(activity, "AUDIO ENGINE & HI-RES / DOLBY", sec))
        for ((k, v) in AdvancedHardwareKt.getAudioCapabilities(activity)) {
            audioCard.addView(UiKit.kvRow(activity, k, v))
        }
        root.addView(audioCard)

        if (Build.VERSION.SDK_INT >= 23) {
            val am = activity.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val endpoints = am?.getDevices(AudioManager.GET_DEVICES_ALL) ?: emptyArray()
            val epCard = UiKit.card(activity, green)
            epCard.addView(UiKit.cardTitle(activity, "HARDWARE AUDIO ENDPOINTS (${endpoints.size})", green))
            for (ep in endpoints.take(18)) {
                val dir = if (ep.isSink) "OUT" else "IN"
                val typeName = when (ep.type) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Built-in Speaker"
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
                    AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Built-in Mic"
                    AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset"
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth SCO"
                    AudioDeviceInfo.TYPE_USB_DEVICE -> "USB Audio DAC"
                    AudioDeviceInfo.TYPE_USB_HEADSET -> "USB-C Headset"
                    AudioDeviceInfo.TYPE_TELEPHONY -> "Telephony"
                    else -> "Audio Type #${ep.type}"
                }
                val rates = ep.sampleRates
                val rateStr = if (rates.isNotEmpty()) "${rates.maxOrNull()!! / 1000} kHz" else "Auto"
                val chs = ep.channelCounts
                val chStr = if (chs.isNotEmpty()) "${chs.maxOrNull()}ch" else ""
                epCard.addView(UiKit.kvRow(activity, "[$dir] $typeName", "$rateStr $chStr • ${ep.productName}".trim(), if (ep.isSink) accent else green))
            }
            root.addView(epCard)
        }

        return root
    }

    private fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val mb = bytes / (1024.0 * 1024.0)
        return when {
            mb >= 1024.0 -> String.format(Locale.US, "%.2f GB", mb / 1024.0)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            else -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        }
    }
}
