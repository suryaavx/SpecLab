package com.speclab.app.kt

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import com.speclab.app.UiKit
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale

object OfflineHardwareDbKt {

    @Volatile private var ouiCache: List<Pair<String, String>>? = null
    @Volatile private var usbCache: List<Pair<String, String>>? = null
    @Volatile private var socCache: List<Map<String, String>>? = null

    private fun ensureLoaded(ctx: Context, onReady: () -> Unit) {
        if (ouiCache != null && usbCache != null && socCache != null) {
            onReady()
            return
        }
        Thread {
            if (ouiCache == null) {
                val list = ArrayList<Pair<String, String>>(42000)
                try {
                    BufferedReader(InputStreamReader(ctx.assets.open("databases/mac_oui.tsv"))).use { br ->
                        var line = br.readLine()
                        while (line != null) {
                            val tab = line.indexOf('\t')
                            if (tab > 0) list.add(line.substring(0, tab) to line.substring(tab + 1))
                            line = br.readLine()
                        }
                    }
                } catch (_: Throwable) {}
                ouiCache = list
            }
            if (usbCache == null) {
                val list = ArrayList<Pair<String, String>>(26000)
                try {
                    BufferedReader(InputStreamReader(ctx.assets.open("databases/usb_ids.txt"))).use { br ->
                        var curVendor = ""
                        var line = br.readLine()
                        while (line != null) {
                            if (line.isNotEmpty() && !line.startsWith("#")) {
                                if (line.startsWith("\t") && !line.startsWith("\t\t") && curVendor.isNotEmpty()) {
                                    val t = line.trim()
                                    if (t.length > 6) {
                                        val pid = t.substring(0, 4).uppercase(Locale.US)
                                        val pname = t.substring(4).trim()
                                        list.add("$curVendor:$pid" to pname)
                                    }
                                } else if (!line.startsWith("\t") && line.length > 6 && line[0].isLetterOrDigit()) {
                                    val vid = line.substring(0, 4).uppercase(Locale.US)
                                    val vname = line.substring(4).trim()
                                    curVendor = vid
                                    list.add(vid to vname)
                                }
                            }
                            line = br.readLine()
                        }
                    }
                } catch (_: Throwable) {}
                usbCache = list
            }
            if (socCache == null) {
                val list = ArrayList<Map<String, String>>()
                try {
                    val txt = ctx.assets.open("databases/soc_catalog.json").bufferedReader().use { it.readText() }
                    val arr = JSONArray(txt)
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val m = LinkedHashMap<String, String>()
                        m["name"] = o.optString("name")
                        m["codename"] = o.optString("codename")
                        m["vendor"] = o.optString("vendor")
                        m["year"] = o.optString("year")
                        m["node"] = o.optString("node")
                        m["cpu"] = o.optString("cpu")
                        m["gpu"] = o.optString("gpu")
                        m["npu"] = o.optString("npu")
                        m["memory"] = o.optString("memory")
                        m["storage"] = o.optString("storage")
                        m["modem"] = o.optString("modem")
                        m["isp"] = o.optString("isp")
                        m["tier"] = o.optString("tier")
                        m["score"] = o.optInt("score").toString()
                        list.add(m)
                    }
                } catch (_: Throwable) {}
                socCache = list
            }
            onReady()
        }.start()
    }

    private fun showChipSpecDialog(activity: Activity, m: Map<String, String>) {
        val accent = UiKit.accentPrimary(activity)
        val green = UiKit.green()
        val scroll = ScrollView(activity)
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = UiKit.dp(activity, 16)
            setPadding(p, p, p, p)
        }
        box.addView(UiKit.kvRow(activity, "Vendor", m["vendor"] ?: "—", accent))
        box.addView(UiKit.kvRow(activity, "Codename", m["codename"]?.ifEmpty { "—" } ?: "—"))
        box.addView(UiKit.kvRow(activity, "Year & Tier", "${m["year"] ?: "—"} • ${m["tier"] ?: "—"}", green))
        box.addView(UiKit.kvRow(activity, "Process Node", m["node"] ?: "—", accent))
        box.addView(UiKit.rowDivider(activity))
        box.addView(UiKit.kvRow(activity, "CPU Architecture", m["cpu"] ?: "—"))
        box.addView(UiKit.kvRow(activity, "GPU", m["gpu"] ?: "—"))
        box.addView(UiKit.kvRow(activity, "NPU / AI Engine", m["npu"] ?: "—"))
        box.addView(UiKit.rowDivider(activity))
        box.addView(UiKit.kvRow(activity, "Memory Support", m["memory"]?.ifEmpty { "—" } ?: "—"))
        box.addView(UiKit.kvRow(activity, "Storage Bus", m["storage"]?.ifEmpty { "—" } ?: "—"))
        box.addView(UiKit.kvRow(activity, "5G / Cellular Modem", m["modem"]?.ifEmpty { "—" } ?: "—"))
        box.addView(UiKit.kvRow(activity, "ISP / Camera", m["isp"]?.ifEmpty { "—" } ?: "—"))
        box.addView(UiKit.rowDivider(activity))
        box.addView(UiKit.kvRow(activity, "Reference Score", "~${m["score"] ?: "0"} pts", green))
        scroll.addView(box)

        AlertDialog.Builder(activity)
            .setTitle(m["name"] ?: "Chip Spec Sheet")
            .setView(scroll)
            .setPositiveButton("Close", null)
            .show()
    }

    @JvmStatic
    fun buildHardwareDbView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()
        val uiHandler = Handler(Looper.getMainLooper())

        val hero = UiKit.card(activity, accent)
        hero.addView(UiKit.cardTitle(activity, "OFFLINE HARDWARE ENCYCLOPEDIA", accent))
        val kpiHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        hero.addView(kpiHost)

        var tabIdx = 0 // 0=MAC OUI, 1=USB VID:PID, 2=SoC Silicon
        val tabHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        hero.addView(tabHost)

        val searchEt = EditText(activity).apply {
            hint = "Search MAC (28:CF:E9), USB ID (18D1), or SoC (Dimensity, 8 Elite, SM8750)..."
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 12.5f
            val p = UiKit.dp(activity, 10)
            setPadding(p, p, p, p)
            background = UiKit.roundedRect(UiKit.bgColor(activity), UiKit.borderColor(activity), 12, 1, activity)
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.topMargin = UiKit.dp(activity, 8)
            layoutParams = lp
        }
        hero.addView(searchEt)
        root.addView(hero)

        val resultsCard = UiKit.card(activity, sec)
        val resultsHdrHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        resultsCard.addView(resultsHdrHost)
        val resultsBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        resultsCard.addView(resultsBox)
        root.addView(resultsCard)

        var pending: Runnable? = null

        fun renderResults() {
            val q = searchEt.text?.toString()?.trim()?.lowercase(Locale.US) ?: ""
            resultsBox.removeAllViews()
            resultsHdrHost.removeAllViews()

            when (tabIdx) {
                0 -> {
                    val data = ouiCache ?: emptyList()
                    val normQ = q.replace("-", ":")
                    val matches = if (normQ.isEmpty()) data.take(35) else data.asSequence()
                        .filter { it.first.lowercase(Locale.US).contains(normQ) || it.second.lowercase(Locale.US).contains(normQ) }
                        .take(45).toList()
                    resultsHdrHost.addView(UiKit.cardTitle(activity, "IEEE MAC OUI VENDORS (${matches.size} SHOWN / ${data.size} TOTAL)", sec))
                    for ((k, v) in matches) resultsBox.addView(UiKit.kvRow(activity, k, v, accent))
                }
                1 -> {
                    val data = usbCache ?: emptyList()
                    val matches = if (q.isEmpty()) data.take(35) else data.asSequence()
                        .filter { it.first.lowercase(Locale.US).contains(q) || it.second.lowercase(Locale.US).contains(q) }
                        .take(45).toList()
                    resultsHdrHost.addView(UiKit.cardTitle(activity, "USB VID:PID REGISTRY (${matches.size} SHOWN / ${data.size} TOTAL)", sec))
                    for ((k, v) in matches) resultsBox.addView(UiKit.kvRow(activity, k, v, green))
                }
                else -> {
                    val data = socCache ?: emptyList()
                    val matches = if (q.isEmpty()) data else data.filter { m ->
                        m.values.any { it.lowercase(Locale.US).contains(q) }
                    }
                    resultsHdrHost.addView(UiKit.cardTitle(activity, "MOBILE SOC SILICON CATALOG (${matches.size} CHIPS • TAP FOR FULL SPECS)", sec))
                    for (m in matches) {
                        val row = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            isClickable = true
                            isFocusable = true
                            val vp = UiKit.dp(activity, 6)
                            setPadding(0, vp, 0, vp)
                            setOnClickListener { showChipSpecDialog(activity, m) }
                        }
                        val codename = m["codename"]?.takeIf { it.isNotEmpty() }?.let { " ($it)" } ?: ""
                        row.addView(UiKit.kvRow(activity, "${m["name"] ?: ""}$codename", "${m["node"]} • ${m["year"]} • ${m["tier"]}", accent))
                        row.addView(UiKit.kvRow(activity, "CPU / GPU", "${m["cpu"]} | ${m["gpu"]}"))
                        row.addView(UiKit.kvRow(activity, "RAM / Modem", "${m["memory"] ?: "—"} | ${m["modem"] ?: "—"}"))
                        row.addView(UiKit.kvRow(activity, "NPU / Ref Score", "${m["npu"]} • ~${m["score"]} pts  ▸", green))
                        resultsBox.addView(row)
                        resultsBox.addView(UiKit.rowDivider(activity))
                    }
                }
            }
            if (resultsBox.childCount == 0) {
                resultsBox.addView(UiKit.kvRow(activity, "No Matches", "Try another prefix, hex ID, codename, or manufacturer."))
            }
        }

        fun rebuildTabs() {
            tabHost.removeAllViews()
            tabHost.addView(UiKit.subLabel(activity, "Database"))
            tabHost.addView(UiKit.segmentedControl(
                activity,
                arrayOf("MAC OUI (40K)", "USB IDs (25K)", "SoC DB (${socCache?.size ?: 64})"),
                tabIdx, accent
            ) { idx ->
                tabIdx = idx
                rebuildTabs()
                renderResults()
            })
        }

        searchEt.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                pending?.let { uiHandler.removeCallbacks(it) }
                val r = Runnable { renderResults() }
                pending = r
                uiHandler.postDelayed(r, 150L)
            }
        })

        rebuildTabs()
        resultsHdrHost.addView(UiKit.cardTitle(activity, "INDEXING OFFLINE DATABASES...", sec))
        resultsBox.addView(UiKit.kvRow(activity, "Status", "Loading 65,000+ offline hardware records..."))

        ensureLoaded(activity) {
            activity.runOnUiThread {
                kpiHost.removeAllViews()
                kpiHost.addView(UiKit.buttonRow(activity,
                    UiKit.kpiTile(activity, "IEEE MAC OUI", "${ouiCache?.size ?: 0}", accent),
                    UiKit.kpiTile(activity, "USB VID:PID", "${usbCache?.size ?: 0}", green),
                    UiKit.kpiTile(activity, "SoC SILICON", "${socCache?.size ?: 64} chips", sec)
                ))
                rebuildTabs()
                renderResults()
            }
        }

        return root
    }
}
