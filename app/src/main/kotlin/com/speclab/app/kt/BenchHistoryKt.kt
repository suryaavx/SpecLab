package com.speclab.app.kt

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.HardwareCollector
import com.speclab.app.UiKit
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BenchHistoryKt {

    data class BenchRun(
        val category: String,      // CPU, STORAGE, THERMAL, SPEED
        val timestamp: Long,
        val primaryVal: Float,
        val primaryUnit: String,
        val secondaryVal: Float,
        val secondaryUnit: String,
        val durationSec: Double,
        val summary: String
    )

    private const val FILE_NAME = "speclab_bench_history.json"

    @JvmStatic
    fun record(
        ctx: Context,
        category: String,
        primaryVal: Float,
        primaryUnit: String,
        secondaryVal: Float,
        secondaryUnit: String,
        durationSec: Double,
        summary: String
    ) {
        try {
            val list = loadRuns(ctx).toMutableList()
            list.add(
                BenchRun(
                    category = category,
                    timestamp = System.currentTimeMillis(),
                    primaryVal = primaryVal,
                    primaryUnit = primaryUnit,
                    secondaryVal = secondaryVal,
                    secondaryUnit = secondaryUnit,
                    durationSec = durationSec,
                    summary = summary
                )
            )
            while (list.size > 60) list.removeAt(0)
            saveRuns(ctx, list)
        } catch (_: Throwable) {}
    }

    fun loadRuns(ctx: Context): List<BenchRun> {
        val out = ArrayList<BenchRun>()
        try {
            val f = File(ctx.filesDir, FILE_NAME)
            if (!f.exists()) return out
            val arr = JSONArray(f.readText())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    BenchRun(
                        category = o.optString("category", "CPU"),
                        timestamp = o.optLong("timestamp", 0L),
                        primaryVal = o.optDouble("primaryVal", 0.0).toFloat(),
                        primaryUnit = o.optString("primaryUnit", ""),
                        secondaryVal = o.optDouble("secondaryVal", 0.0).toFloat(),
                        secondaryUnit = o.optString("secondaryUnit", ""),
                        durationSec = o.optDouble("durationSec", 0.0),
                        summary = o.optString("summary", "")
                    )
                )
            }
        } catch (_: Throwable) {}
        return out
    }

    private fun saveRuns(ctx: Context, list: List<BenchRun>) {
        val arr = JSONArray()
        for (r in list) {
            val o = JSONObject()
            o.put("category", r.category)
            o.put("timestamp", r.timestamp)
            o.put("primaryVal", r.primaryVal.toDouble())
            o.put("primaryUnit", r.primaryUnit)
            o.put("secondaryVal", r.secondaryVal.toDouble())
            o.put("secondaryUnit", r.secondaryUnit)
            o.put("durationSec", r.durationSec)
            o.put("summary", r.summary)
            arr.put(o)
        }
        File(ctx.filesDir, FILE_NAME).writeText(arr.toString())
    }

    @JvmStatic
    fun buildHistoryAndCardView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()
        val amber = UiKit.amber()

        // 1. Shareable PNG Spec Card & Data Export Card
        val cardGen = UiKit.card(activity, accent)
        cardGen.addView(UiKit.cardTitle(activity, "SHAREABLE SPEC CARD (PNG) & EXPORT", accent))
        val genSub = TextView(activity).apply {
            text = "Generate a crisp SpecLab hardware + benchmark PNG card saved straight to your Gallery, or export all benchmark history to CSV/JSON."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        cardGen.addView(genSub)

        cardGen.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Generate Spec Card PNG", accent) {
                val bmp = renderSpecCardBitmap(activity)
                showSpecCardPreviewDialog(activity, bmp)
            },
            UiKit.neonButton(activity, "Copy CSV History", green) {
                val runs = loadRuns(activity)
                if (runs.isEmpty()) {
                    Toast.makeText(activity, "No benchmark runs logged yet.", Toast.LENGTH_SHORT).show()
                } else {
                    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                    val sb = StringBuilder("Timestamp,Category,Primary,Secondary,DurationSec,Summary\n")
                    for (r in runs) {
                        sb.append("${sdf.format(Date(r.timestamp))},${r.category},${r.primaryVal}${r.primaryUnit},${r.secondaryVal}${r.secondaryUnit},${String.format(Locale.US, "%.2f", r.durationSec)},\"${r.summary}\"\n")
                    }
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("SpecLab Benchmark CSV", sb.toString()))
                    Toast.makeText(activity, "Copied ${runs.size} runs as CSV!", Toast.LENGTH_SHORT).show()
                }
            }
        ))
        root.addView(cardGen)

        // 2. Benchmark History & Run Comparison
        var catIdx = 0 // 0=All, 1=CPU, 2=STORAGE, 3=THERMAL, 4=SPEED
        val cats = arrayOf("ALL", "CPU", "STORAGE", "THERMAL", "SPEED")
        val histHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        root.addView(histHost)

        fun renderHistory() {
            histHost.removeAllViews()
            val allRuns = loadRuns(activity)
            val filtered = if (catIdx == 0) allRuns else allRuns.filter { it.category == cats[catIdx] }

            val hCard = UiKit.card(activity, sec)
            hCard.addView(UiKit.cardTitle(activity, "BENCHMARK HISTORY & COMPARISON (${filtered.size} RUNS)", sec))
            hCard.addView(UiKit.segmentedControl(
                activity,
                arrayOf("All", "CPU", "Storage", "Thermal", "Speed"),
                catIdx, sec
            ) { idx ->
                catIdx = idx
                renderHistory()
            })

            if (filtered.isEmpty()) {
                hCard.addView(UiKit.kvRow(activity, "No Runs Yet", "Run CPU Benchmark, Storage, Thermal Stress, or Speed Test to auto-log history here."))
            } else {
                val latest = filtered.last()
                val prev = if (filtered.size >= 2) filtered[filtered.size - 2] else null
                val best = filtered.maxByOrNull { it.primaryVal } ?: latest

                val deltaStr = if (prev != null) {
                    val diff = latest.primaryVal - prev.primaryVal
                    val pct = if (prev.primaryVal > 0f) (diff / prev.primaryVal) * 100f else 0f
                    String.format(Locale.US, "%+.1f (%+.1f%%)", diff, pct)
                } else "First Run"
                val deltaCol = if (prev != null && latest.primaryVal >= prev.primaryVal) green else amber

                hCard.addView(UiKit.buttonRow(activity,
                    UiKit.kpiTile(activity, "Latest Run", String.format(Locale.US, "%.1f%s", latest.primaryVal, latest.primaryUnit), accent),
                    UiKit.kpiTile(activity, "vs Previous", deltaStr, deltaCol)
                ))
                hCard.addView(UiKit.buttonRow(activity,
                    UiKit.kpiTile(activity, "Personal Best", String.format(Locale.US, "%.1f%s", best.primaryVal, best.primaryUnit), green),
                    UiKit.kpiTile(activity, "Total Logged", "${filtered.size} run(s)", sec)
                ))

                if (filtered.size >= 2) {
                    val primPts = filtered.map { it.primaryVal }
                    val secPts = filtered.map { it.secondaryVal }
                    val maxP = (primPts.maxOrNull() ?: 100f) * 1.15f
                    val maxS = (secPts.maxOrNull() ?: 100f).coerceAtLeast(10f) * 1.15f
                    val g = UiKit.TelemetryGraphView(activity).apply {
                        setLabels("Secondary (${latest.secondaryUnit.trim()})", "Primary (${latest.primaryUnit.trim()})")
                        setUnits(latest.secondaryUnit, latest.primaryUnit)
                        setClampBounds(0f, maxS, 0f, maxP)
                        setXLabels("Run #1", "Mid", "Run #${filtered.size}")
                        setAnimateReveal(true)
                        setHistory(secPts, primPts)
                        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 175))
                        lp.topMargin = UiKit.dp(activity, 6)
                        lp.bottomMargin = UiKit.dp(activity, 8)
                        layoutParams = lp
                    }
                    hCard.addView(g)
                }

                val sdf = SimpleDateFormat("MMM dd, HH:mm", Locale.US)
                for (r in filtered.reversed().take(20)) {
                    val left = "[${r.category}] ${sdf.format(Date(r.timestamp))}"
                    val right = "${String.format(Locale.US, "%.1f%s", r.primaryVal, r.primaryUnit)}  •  ${String.format(Locale.US, "%.1fs", r.durationSec)}"
                    hCard.addView(UiKit.kvRow(activity, left, right, if (r == best) green else UiKit.textPrimary(activity)))
                }

                hCard.addView(UiKit.buttonRow(activity,
                    UiKit.neonButton(activity, "Clear History", UiKit.red()) {
                        saveRuns(activity, emptyList())
                        Toast.makeText(activity, "Benchmark history cleared.", Toast.LENGTH_SHORT).show()
                        renderHistory()
                    }
                ))
            }
            histHost.addView(hCard)
        }

        renderHistory()
        return root
    }

    private fun renderSpecCardBitmap(ctx: Context): Bitmap {
        val w = 1080
        val h = 1320
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        // Rich dark gradient background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        bgPaint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(),
            Color.parseColor("#0B1120"), Color.parseColor("#111C33"), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#182540") }
        val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2B3F66")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#38BDF8")
            textSize = 42f
            typeface = Typeface.DEFAULT_BOLD
        }
        val heroP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 62f
            typeface = Typeface.DEFAULT_BOLD
        }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 30f
        }
        val keyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
        }
        val valP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 32f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
        }

        // Header
        c.drawText("SPECLAB  •  DEVICE SPEC CARD", 64f, 108f, titleP)
        c.drawText("${Build.MANUFACTURER.uppercase(Locale.US)} ${Build.MODEL}", 64f, 184f, heroP)
        c.drawText("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})  •  ${Runtime.getRuntime().availableProcessors()} CPU Cores", 64f, 232f, subP)

        // Hardware Specs Box
        val disp = HardwareCollector.getDisplayInfo(ctx)
        val gpu = HardwareCollector.getGpuInfo(ctx)
        val mem = HardwareCollector.getMemoryInfo(ctx)
        val rows = listOf(
            "SoC / Hardware" to (Build.HARDWARE + " / " + Build.BOARD),
            "GPU Renderer" to (gpu["GPU Renderer"] ?: "N/A"),
            "Display Panel" to ((disp["Resolution"] ?: "N/A") + " @ " + (disp["Refresh Rate"] ?: "60 Hz")),
            "RAM Capacity" to (mem["Total RAM"] ?: "${HardwareCollector.getRamUsedPercent(ctx)}% used"),
            "Battery" to "${HardwareCollector.getBatteryLevel(ctx)}%  •  ${UiKit.formatTemp(ctx, HardwareCollector.getBatteryTempCelsius(ctx))}",
            "SoC Temp" to UiKit.formatTemp(ctx, HardwareCollector.getCpuTempCelsius(ctx))
        )

        val r1 = RectF(56f, 276f, w - 56f, 760f)
        c.drawRoundRect(r1, 28f, 28f, cardBg)
        c.drawRoundRect(r1, 28f, 28f, borderP)
        var y = 346f
        for ((k, v) in rows) {
            c.drawText(k, 92f, y, keyP)
            val trimmed = if (v.length > 26) v.substring(0, 25) + "…" else v
            c.drawText(trimmed, w - 92f, y, valP)
            y += 72f
        }

        // Latest Benchmarks Box
        val runs = loadRuns(ctx)
        val r2 = RectF(56f, 800f, w - 56f, 1185f)
        c.drawRoundRect(r2, 28f, 28f, cardBg)
        c.drawRoundRect(r2, 28f, 28f, borderP)
        val bHdr = Paint(titleP).apply { color = Color.parseColor("#22C55E"); textSize = 34f }
        c.drawText("LATEST BENCHMARK SCORES", 92f, 862f, bHdr)

        val cats = listOf("CPU" to "CPU Benchmark", "STORAGE" to "UFS Storage", "THERMAL" to "Thermal Retention", "SPEED" to "Network Speed")
        var by = 934f
        for ((cat, label) in cats) {
            val latest = runs.lastOrNull { it.category == cat }
            c.drawText(label, 92f, by, keyP)
            val txt = if (latest != null) {
                String.format(Locale.US, "%.1f%s (%.1fs)", latest.primaryVal, latest.primaryUnit, latest.durationSec)
            } else "Not run yet"
            c.drawText(txt, w - 92f, by, valP)
            by += 64f
        }

        // Footer
        val footP = Paint(subP).apply { textSize = 26f; textAlign = Paint.Align.CENTER }
        c.drawText("Generated offline by SpecLab v${UiKit.appVersionName(ctx)}  •  github.com/suryaavx/SpecLab", w / 2f, 1265f, footP)
        return bmp
    }

    private fun showSpecCardPreviewDialog(activity: Activity, bmp: Bitmap) {
        val iv = ImageView(activity).apply {
            setImageBitmap(bmp)
            adjustViewBounds = true
            val p = UiKit.dp(activity, 12)
            setPadding(p, p, p, p)
        }
        UiKit.dialogBuilder(activity)
            .setTitle("SpecLab Device Spec Card")
            .setView(iv)
            .setPositiveButton("Save to Gallery") { _, _ ->
                saveBitmapToGallery(activity, bmp)
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun saveBitmapToGallery(ctx: Context, bmp: Bitmap) {
        try {
            val name = "SpecLab_Card_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.png"
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SpecLab")
                }
                val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    ctx.contentResolver.openOutputStream(uri)?.use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    Toast.makeText(ctx, "Saved to Pictures/SpecLab/$name", Toast.LENGTH_LONG).show()
                    return
                }
            }
            val dir = File(ctx.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "SpecLab")
            dir.mkdirs()
            val f = File(dir, name)
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Toast.makeText(ctx, "Saved: ${f.absolutePath}", Toast.LENGTH_LONG).show()
        } catch (t: Throwable) {
            Toast.makeText(ctx, "Save failed: ${t.message}", Toast.LENGTH_LONG).show()
        }
    }
}
