package com.speclab.app.kt

import android.app.Activity
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.UiKit
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.zip.ZipInputStream

class ApkFileProvider : ContentProvider() {
    companion object {
        const val AUTHORITY = "com.speclab.app.apkprovider"
        fun getUriForApk(fileName: String): Uri = Uri.parse("content://$AUTHORITY/$fileName")
    }

    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String = "application/vnd.android.package-archive"

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val cursor = MatrixCursor(cols)
        val file = resolveFile(uri)
        val row = arrayOfNulls<Any>(cols.size)
        for (i in cols.indices) {
            row[i] = when (cols[i]) {
                OpenableColumns.DISPLAY_NAME -> file?.name ?: "SpecLab-update.apk"
                OpenableColumns.SIZE -> file?.length() ?: 0L
                else -> null
            }
        }
        cursor.addRow(row)
        return cursor
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val file = resolveFile(uri) ?: return null
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    private fun resolveFile(uri: Uri): File? {
        val name = uri.lastPathSegment ?: return null
        if (name.isEmpty() || name.contains("/") || name.contains("\\") || name.contains("..")) return null
        val ctx = context ?: return null
        return try {
            val dir = File(ctx.cacheDir, "updates").canonicalFile
            val f = File(dir, name).canonicalFile
            if (f.path.startsWith(dir.path + File.separator) && f.exists()) f else null
        } catch (_: Throwable) {
            null
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}

object AutoUpdaterKt {

    private const val RELEASES_LATEST_API = "https://api.github.com/repos/suryaavx/SpecLab/releases/latest"
    private const val RELEASES_LIST_API = "https://api.github.com/repos/suryaavx/SpecLab/releases?per_page=1"
    private val ui = Handler(Looper.getMainLooper())
    private var popupShownThisSession = false
    @Volatile private var pendingInstallApk: File? = null

    interface UpdateBannerListener {
        fun onUpdateAvailable(latestTag: String)
    }

    private var bannerListener: UpdateBannerListener? = null

    @JvmStatic
    fun setBannerListener(listener: UpdateBannerListener?) {
        bannerListener = listener
    }

    @JvmStatic
    fun resumePendingInstall(activity: Activity) {
        val apk = pendingInstallApk ?: return
        if (!apk.exists()) {
            pendingInstallApk = null
            return
        }
        if (Build.VERSION.SDK_INT < 26 || activity.packageManager.canRequestPackageInstalls()) {
            pendingInstallApk = null
            triggerApkInstall(activity, apk)
        }
    }

    @JvmStatic
    fun getCachedUpdateTag(ctx: Context): String? {
        val prefs = UiKit.prefs(ctx)
        val tag = prefs.getString("upd_latest_tag", "") ?: ""
        if (tag.isEmpty()) return null
        val currentVer = getInstalledVersion(ctx)
        val clean = tag.removePrefix("v").removePrefix("V")
        return if (clean.isNotEmpty() && compareSemVer(clean, currentVer) > 0) tag else null
    }

    @JvmStatic
    fun openCachedOrCheckUpdate(activity: Activity) {
        val prefs = UiKit.prefs(activity)
        val tag = prefs.getString("upd_latest_tag", "") ?: ""
        val currentVer = getInstalledVersion(activity)
        val clean = tag.removePrefix("v").removePrefix("V")
        if (clean.isNotEmpty() && compareSemVer(clean, currentVer) > 0) {
            showUpdateReminderDialog(
                activity = activity,
                currentVer = currentVer,
                latestTag = tag,
                relName = prefs.getString("upd_latest_name", tag) ?: tag,
                notes = prefs.getString("upd_latest_body", "") ?: "",
                apkUrl = prefs.getString("upd_latest_apk_url", "") ?: "",
                apkName = prefs.getString("upd_latest_apk_name", "SpecLab-$tag.apk") ?: "SpecLab-$tag.apk",
                apkSize = prefs.getLong("upd_latest_apk_size", 0L),
                htmlUrl = prefs.getString("upd_latest_html_url", "https://github.com/suryaavx/SpecLab/releases")
                    ?: "https://github.com/suryaavx/SpecLab/releases"
            )
        } else {
            checkForUpdates(activity, false)
        }
    }

    @JvmStatic
    fun autoCheckOnLaunch(activity: Activity) {
        val prefs = UiKit.prefs(activity)
        if (!prefs.getBoolean("auto_check_updates", true)) return
        ui.postDelayed({
            if (UiKit.isActivityAlive(activity)) {
                checkForUpdates(activity, silentIfUpToDate = true)
            }
        }, 1200L)
    }

    private fun isTrustedDownloadUrl(urlStr: String): Boolean {
        return try {
            val u = URL(urlStr)
            val host = u.host.lowercase(Locale.US)
            u.protocol.equals("https", ignoreCase = true) && (
                host == "github.com" ||
                host.endsWith(".github.com") ||
                host.endsWith(".githubusercontent.com")
            )
        } catch (_: Throwable) {
            false
        }
    }

    private fun safeOpenUrl(activity: Activity, url: String) {
        try {
            val parsed = Uri.parse(url)
            if (!"https".equals(parsed.scheme, ignoreCase = true)) {
                Toast.makeText(activity, "Blocked non-HTTPS link", Toast.LENGTH_SHORT).show()
                return
            }
            activity.startActivity(Intent(Intent.ACTION_VIEW, parsed))
        } catch (_: Throwable) {
            Toast.makeText(activity, "Could not open browser for link", Toast.LENGTH_SHORT).show()
        }
    }

    private fun fetchLatestReleaseJson(): JSONObject {
        val conn = (URL(RELEASES_LATEST_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "SpecLab-Android")
        }
        val code: Int
        try {
            code = conn.responseCode
            if (code == 200) {
                val txt = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                return JSONObject(txt)
            }
        } finally {
            conn.disconnect()
        }

        if (code == 404) {
            val c2 = (URL(RELEASES_LIST_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "SpecLab-Android")
            }
            try {
                if (c2.responseCode == 200) {
                    val txt2 = BufferedReader(InputStreamReader(c2.inputStream)).use { it.readText() }
                    val arr = JSONArray(txt2)
                    if (arr.length() > 0) return arr.getJSONObject(0)
                }
            } finally {
                c2.disconnect()
            }
            throw Exception("No GitHub Releases published yet")
        }
        if (code == 403) throw Exception("GitHub API rate limit reached — try again shortly")
        throw Exception("HTTP $code")
    }

    @JvmStatic
    fun checkForUpdates(activity: Activity, silentIfUpToDate: Boolean) {
        if (!silentIfUpToDate) {
            Toast.makeText(activity, AppStringsKt.tr(activity, "upd_checking"), Toast.LENGTH_SHORT).show()
        }
        Thread {
            val currentVer = getInstalledVersion(activity)
            try {
                val obj = fetchLatestReleaseJson()
                val latestTag = obj.optString("tag_name", "").trim()
                val relName = obj.optString("name", latestTag).trim()
                var notes = obj.optString("body", "").trim()
                if (notes.length > 4000) notes = notes.substring(0, 4000).trimEnd() + "\n..."
                val htmlUrl = obj.optString("html_url", "https://github.com/suryaavx/SpecLab/releases")

                // Prefer direct .apk asset; fallback to *-APK.zip (auto-extracted on device)
                var assetUrl = ""
                var assetName = "SpecLab-$latestTag.apk"
                var assetSize = 0L
                val assets: JSONArray? = obj.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.optJSONObject(i) ?: continue
                        val n = a.optString("name", "")
                        if (n.lowercase(Locale.US).endsWith(".apk")) {
                            assetUrl = a.optString("browser_download_url", "")
                            assetName = n
                            assetSize = a.optLong("size", 0L)
                            break
                        }
                    }
                    if (assetUrl.isEmpty()) {
                        for (i in 0 until assets.length()) {
                            val a = assets.optJSONObject(i) ?: continue
                            val n = a.optString("name", "")
                            val nl = n.lowercase(Locale.US)
                            if (nl.endsWith(".zip") && nl.contains("apk")) {
                                assetUrl = a.optString("browser_download_url", "")
                                assetName = n
                                assetSize = a.optLong("size", 0L)
                                break
                            }
                        }
                    }
                }

                val cleanLatest = latestTag.removePrefix("v").removePrefix("V")
                val newer = cleanLatest.isNotEmpty() && compareSemVer(cleanLatest, currentVer) > 0

                val prefs = UiKit.prefs(activity)
                if (newer) {
                    prefs.edit()
                        .putString("upd_latest_tag", latestTag)
                        .putString("upd_latest_name", relName)
                        .putString("upd_latest_body", notes)
                        .putString("upd_latest_apk_url", assetUrl)
                        .putString("upd_latest_apk_name", assetName)
                        .putLong("upd_latest_apk_size", assetSize)
                        .putString("upd_latest_html_url", htmlUrl)
                        .apply()
                } else {
                    prefs.edit().remove("upd_latest_tag").apply()
                }

                ui.post {
                    if (!UiKit.isActivityAlive(activity)) return@post
                    if (newer) {
                        bannerListener?.onUpdateAvailable(latestTag)
                        if (!silentIfUpToDate || !popupShownThisSession) {
                            popupShownThisSession = true
                            showUpdateReminderDialog(
                                activity, currentVer, latestTag, relName, notes,
                                assetUrl, assetName, assetSize, htmlUrl
                            )
                        }
                    } else if (!silentIfUpToDate) {
                        UiKit.dialogBuilder(activity)
                            .setTitle(AppStringsKt.tr(activity, "upd_uptodate_title"))
                            .setMessage("v$currentVer  •  GitHub: ${latestTag.ifEmpty { "v$currentVer" }}")
                            .setPositiveButton(AppStringsKt.tr(activity, "upd_rel_page")) { _, _ ->
                                safeOpenUrl(activity, htmlUrl)
                            }
                            .setNegativeButton("OK", null)
                            .show()
                    }
                }
            } catch (t: Throwable) {
                ui.post {
                    if (!UiKit.isActivityAlive(activity)) return@post
                    val cachedTag = getCachedUpdateTag(activity)
                    if (silentIfUpToDate && cachedTag != null) {
                        bannerListener?.onUpdateAvailable(cachedTag)
                        if (!popupShownThisSession) {
                            popupShownThisSession = true
                            openCachedOrCheckUpdate(activity)
                        }
                    } else if (!silentIfUpToDate) {
                        Toast.makeText(activity, "Update check: ${t.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }.start()
    }

    /**
     * Converts GitHub Markdown release notes (## headings, ### subheadings, dash/asterisk bullets,
     * **bold**, and `inline code`) into clean styled Android text with zero raw Markdown symbols.
     */
    private fun formatReleaseNotesMarkdown(
        ctx: Context,
        rawNotes: String,
        relName: String
    ): CharSequence {
        val sb = SpannableStringBuilder()
        val textPri = UiKit.textPrimary(ctx)
        val accent = UiKit.accentPrimary(ctx)
        val textSec = UiKit.textSecondary(ctx)

        val cleaned = rawNotes.replace("\r\n", "\n").replace("\r", "\n").trim()
        val lines = if (cleaned.isNotEmpty()) cleaned.split("\n") else emptyList()

        // Only prepend relName if the body doesn't already start with a Markdown heading
        val firstNonEmpty = lines.firstOrNull { it.trim().isNotEmpty() }?.trim() ?: ""
        if (relName.isNotEmpty() && !firstNonEmpty.startsWith("#")) {
            val s = sb.length
            sb.append(relName)
            sb.setSpan(StyleSpan(Typeface.BOLD), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(RelativeSizeSpan(1.08f), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(ForegroundColorSpan(textPri), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (lines.isNotEmpty()) sb.append("\n\n")
        }

        var prevBlank = true
        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                if (!prevBlank && sb.isNotEmpty()) {
                    sb.append("\n")
                    prevBlank = true
                }
                continue
            }
            // Skip horizontal rules
            if (trimmed == "---" || trimmed == "***" || trimmed == "___") continue

            if (sb.isNotEmpty() && !sb.endsWith("\n")) sb.append("\n")

            when {
                trimmed.startsWith("### ") -> {
                    if (!prevBlank && sb.isNotEmpty()) sb.append("\n")
                    val content = trimmed.removePrefix("### ").trim()
                    val s = sb.length
                    appendInlineMarkdown(sb, content, accent, accent)
                    sb.setSpan(StyleSpan(Typeface.BOLD), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(RelativeSizeSpan(1.04f), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(ForegroundColorSpan(accent), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    prevBlank = false
                }
                trimmed.startsWith("## ") -> {
                    if (!prevBlank && sb.isNotEmpty()) sb.append("\n")
                    val content = trimmed.removePrefix("## ").trim()
                    val s = sb.length
                    appendInlineMarkdown(sb, content, textPri, accent)
                    sb.setSpan(StyleSpan(Typeface.BOLD), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(RelativeSizeSpan(1.10f), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(ForegroundColorSpan(textPri), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    prevBlank = false
                }
                trimmed.startsWith("# ") -> {
                    if (!prevBlank && sb.isNotEmpty()) sb.append("\n")
                    val content = trimmed.removePrefix("# ").trim()
                    val s = sb.length
                    appendInlineMarkdown(sb, content, textPri, accent)
                    sb.setSpan(StyleSpan(Typeface.BOLD), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(RelativeSizeSpan(1.14f), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(ForegroundColorSpan(textPri), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    prevBlank = false
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                    val content = trimmed.substring(2).trim()
                    val bs = sb.length
                    sb.append("•  ")
                    sb.setSpan(ForegroundColorSpan(accent), bs, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(StyleSpan(Typeface.BOLD), bs, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    appendInlineMarkdown(sb, content, textPri, accent)
                    prevBlank = false
                }
                else -> {
                    appendInlineMarkdown(sb, trimmed, textSec, accent)
                    prevBlank = false
                }
            }
        }
        return sb
    }

    private fun appendInlineMarkdown(
        sb: SpannableStringBuilder,
        text: String,
        baseColor: Int,
        codeColor: Int
    ) {
        var i = 0
        val n = text.length
        while (i < n) {
            if (i + 1 < n && text[i] == '*' && text[i + 1] == '*') {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    val start = sb.length
                    sb.append(text.substring(i + 2, end))
                    sb.setSpan(StyleSpan(Typeface.BOLD), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(ForegroundColorSpan(baseColor), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    i = end + 2
                    continue
                }
            }
            if (text[i] == '`') {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    val start = sb.length
                    sb.append(text.substring(i + 1, end))
                    sb.setSpan(TypefaceSpan("monospace"), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(ForegroundColorSpan(codeColor), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(RelativeSizeSpan(0.95f), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    i = end + 1
                    continue
                }
            }
            val start = sb.length
            sb.append(text[i])
            sb.setSpan(ForegroundColorSpan(baseColor), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            i++
        }
    }

    private fun showUpdateReminderDialog(
        activity: Activity,
        currentVer: String,
        latestTag: String,
        relName: String,
        notes: String,
        apkUrl: String,
        apkName: String,
        apkSize: Long,
        htmlUrl: String
    ) {
        if (!UiKit.isActivityAlive(activity)) return
        val accent = UiKit.accentPrimary(activity)
        val coral = UiKit.accentSecondary(activity)
        val cardBg = UiKit.cardColor(activity)
        val tileBg = UiKit.tileColor(activity)
        val border = UiKit.borderColor(activity)
        val textPri = UiKit.textPrimary(activity)
        val textSec = UiKit.textSecondary(activity)

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = UiKit.dp(activity, 20)
            setPadding(p, p, p, UiKit.dp(activity, 14))
            background = UiKit.roundedRect(cardBg, border, 20, 1, activity)
        }

        val badge = TextView(activity).apply {
            text = AppStringsKt.tr(activity, "upd_badge")
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
            setTextColor(coral)
            setPadding(UiKit.dp(activity, 10), UiKit.dp(activity, 4), UiKit.dp(activity, 10), UiKit.dp(activity, 4))
            background = UiKit.roundedRect(
                Color.argb(28, Color.red(coral), Color.green(coral), Color.blue(coral)),
                Color.argb(120, Color.red(coral), Color.green(coral), Color.blue(coral)),
                16, 1, activity
            )
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = UiKit.dp(activity, 10) }
        }
        root.addView(badge)

        val titleTv = TextView(activity).apply {
            text = AppStringsKt.tr(activity, "upd_title")
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(textPri)
        }
        root.addView(titleTv)

        val subTv = TextView(activity).apply {
            text = AppStringsKt.tr(activity, "upd_sub")
            textSize = 12.5f
            setTextColor(textSec)
            setPadding(0, UiKit.dp(activity, 4), 0, UiKit.dp(activity, 12))
        }
        root.addView(subTv)

        val verBox = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val vp = UiKit.dp(activity, 12)
            setPadding(vp, UiKit.dp(activity, 10), vp, UiKit.dp(activity, 10))
            background = UiKit.roundedRect(tileBg, border, 14, 1, activity)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = UiKit.dp(activity, 12) }
        }
        val oldVerTv = TextView(activity).apply {
            text = "${AppStringsKt.tr(activity, "upd_installed")}\nv$currentVer"
            textSize = 12f
            setTextColor(textSec)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val arrowTv = TextView(activity).apply {
            text = "  →  "
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accent)
        }
        val sizeStr = if (apkSize > 0L) String.format(Locale.US, " (%.1f MB)", apkSize / (1024.0 * 1024.0)) else ""
        val newVerTv = TextView(activity).apply {
            text = "${AppStringsKt.tr(activity, "upd_latest")}$sizeStr\n$latestTag"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accent)
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        verBox.addView(oldVerTv)
        verBox.addView(arrowTv)
        verBox.addView(newVerTv)
        root.addView(verBox)

        if (notes.isNotEmpty() || relName.isNotEmpty()) {
            val screenH = activity.resources.displayMetrics.heightPixels
            val notesHeight = minOf(UiKit.dp(activity, 230), (screenH * 0.28f).toInt().coerceAtLeast(UiKit.dp(activity, 150)))
            val notesScroll = ScrollView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, notesHeight
                ).apply { bottomMargin = UiKit.dp(activity, 14) }
                background = UiKit.roundedRect(UiKit.bgColor(activity), border, 12, 1, activity)
                val np = UiKit.dp(activity, 14)
                setPadding(np, UiKit.dp(activity, 12), np, UiKit.dp(activity, 12))
                isVerticalScrollBarEnabled = true
                isScrollbarFadingEnabled = false
                clipToPadding = false
            }
            val notesTv = TextView(activity).apply {
                text = formatReleaseNotesMarkdown(activity, notes, relName)
                textSize = 12.5f
                setTextColor(textPri)
                setLineSpacing(UiKit.dp(activity, 2).toFloat(), 1.22f)
            }
            notesScroll.addView(notesTv)
            root.addView(notesScroll)
        }

        val dlg = UiKit.dialogBuilder(activity)
            .setView(root)
            .setCancelable(true)
            .create()

        val updateBtn = TextView(activity).apply {
            text = if (apkUrl.isNotEmpty()) AppStringsKt.tr(activity, "upd_download_btn") else AppStringsKt.tr(activity, "upd_open_gh")
            gravity = Gravity.CENTER
            textSize = 13.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (UiKit.isLight(activity)) Color.WHITE else Color.parseColor("#081014"))
            val vp = UiKit.dp(activity, 13)
            setPadding(UiKit.dp(activity, 16), vp, UiKit.dp(activity, 16), vp)
            background = UiKit.roundedRect(accent, accent, 24, 0, activity)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = UiKit.dp(activity, 8) }
            setOnClickListener {
                dlg.dismiss()
                if (apkUrl.isNotEmpty()) {
                    downloadAndInstallApk(activity, apkUrl, apkName, apkSize)
                } else {
                    safeOpenUrl(activity, htmlUrl)
                }
            }
        }
        root.addView(updateBtn)

        val secondaryRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val relBtn = TextView(activity).apply {
            text = AppStringsKt.tr(activity, "upd_rel_page")
            gravity = Gravity.CENTER
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accent)
            setPadding(UiKit.dp(activity, 10), UiKit.dp(activity, 10), UiKit.dp(activity, 10), UiKit.dp(activity, 10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                dlg.dismiss()
                safeOpenUrl(activity, htmlUrl)
            }
        }
        val laterBtn = TextView(activity).apply {
            text = AppStringsKt.tr(activity, "upd_remind_later")
            gravity = Gravity.CENTER
            textSize = 12f
            setTextColor(textSec)
            setPadding(UiKit.dp(activity, 10), UiKit.dp(activity, 10), UiKit.dp(activity, 10), UiKit.dp(activity, 10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { dlg.dismiss() }
        }
        secondaryRow.addView(relBtn)
        secondaryRow.addView(laterBtn)
        root.addView(secondaryRow)

        dlg.show()
        dlg.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    }

    private fun downloadAndInstallApk(activity: Activity, apkUrl: String, fileName: String, expectedSize: Long) {
        if (!UiKit.isActivityAlive(activity)) return
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = UiKit.dp(activity, 20)
            setPadding(p, p, p, p)
        }
        val statusTv = TextView(activity).apply {
            text = "Connecting to GitHub Releases..."
            textSize = 13f
            setTextColor(UiKit.textPrimary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 10))
        }
        val pb = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
        }
        box.addView(statusTv)
        box.addView(pb)

        val cancelled = java.util.concurrent.atomic.AtomicBoolean(false)
        val dlg = UiKit.dialogBuilder(activity)
            .setTitle("Downloading Update")
            .setView(box)
            .setCancelable(false)
            .setNegativeButton("Cancel") { d, _ ->
                cancelled.set(true)
                d.dismiss()
            }
            .create()
        dlg.show()

        Thread {
            var conn: HttpURLConnection? = null
            try {
                val updatesDir = File(activity.cacheDir, "updates").apply { mkdirs() }
                updatesDir.listFiles()?.forEach { it.delete() }
                val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val downloadedFile = File(updatesDir, safeName)

                val maxAssetBytes = 250L * 1024L * 1024L
                var currentUrl = apkUrl
                var redirects = 0
                while (true) {
                    if (!isTrustedDownloadUrl(currentUrl)) {
                        throw Exception("Blocked untrusted download URL")
                    }
                    val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = false
                        connectTimeout = 12000
                        readTimeout = 25000
                        setRequestProperty("User-Agent", "SpecLab-Android")
                    }
                    conn = c
                    val code = c.responseCode
                    if (code in 300..399 && redirects < 6) {
                        val loc = c.getHeaderField("Location") ?: break
                        c.disconnect()
                        currentUrl = URL(URL(currentUrl), loc).toString()
                        redirects++
                    } else break
                }
                val activeConn = conn ?: throw Exception("Connection failed")
                if (activeConn.responseCode != 200) throw Exception("HTTP ${activeConn.responseCode}")
                val total = activeConn.contentLengthLong.takeIf { it > 0 } ?: expectedSize
                if (total > maxAssetBytes) throw Exception("Update file exceeds size limit")

                val startMs = System.currentTimeMillis()
                BufferedInputStream(activeConn.inputStream).use { input ->
                    FileOutputStream(downloadedFile).use { output ->
                        val buf = ByteArray(16384)
                        var downloaded = 0L
                        var lastUiMs = 0L
                        while (true) {
                            if (cancelled.get()) {
                                downloadedFile.delete()
                                return@Thread
                            }
                            val n = input.read(buf)
                            if (n <= 0) break
                            downloaded += n
                            if (downloaded > maxAssetBytes) {
                                downloadedFile.delete()
                                throw Exception("Update file exceeds size limit")
                            }
                            output.write(buf, 0, n)
                            val now = System.currentTimeMillis()
                            if (now - lastUiMs > 120L) {
                                lastUiMs = now
                                val pct = if (total > 0) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                                val mbDone = downloaded / (1024.0 * 1024.0)
                                val mbTot = total / (1024.0 * 1024.0)
                                val sec = ((now - startMs).coerceAtLeast(100L)) / 1000.0
                                val speed = mbDone / sec
                                ui.post {
                                    pb.progress = pct
                                    statusTv.text = if (total > 0)
                                        String.format(Locale.US, "%.1f / %.1f MB (%d%%) • %.1f MB/s", mbDone, mbTot, pct, speed)
                                    else
                                        String.format(Locale.US, "%.1f MB • %.1f MB/s", mbDone, speed)
                                }
                            }
                        }
                    }
                }

                // If release asset was a *-APK.zip, extract the .apk safely with canonical-path and size bounds
                var finalApk = downloadedFile
                if (safeName.lowercase(Locale.US).endsWith(".zip")) {
                    ui.post { statusTv.text = "Extracting APK from ZIP archive..." }
                    val updatesCanon = updatesDir.canonicalFile
                    var extracted: File? = null
                    ZipInputStream(BufferedInputStream(FileInputStream(downloadedFile))).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (cancelled.get()) {
                                downloadedFile.delete()
                                return@Thread
                            }
                            if (!entry.isDirectory && entry.name.lowercase(Locale.US).endsWith(".apk")) {
                                val outName = File(entry.name).name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                                val target = File(updatesCanon, outName).canonicalFile
                                if (!target.path.startsWith(updatesCanon.path + File.separator)) {
                                    throw Exception("Invalid APK path inside ZIP")
                                }
                                var extractedBytes = 0L
                                FileOutputStream(target).use { fos ->
                                    val b = ByteArray(16384)
                                    var r: Int
                                    while (zis.read(b).also { r = it } > 0) {
                                        if (cancelled.get()) {
                                            target.delete()
                                            downloadedFile.delete()
                                            return@Thread
                                        }
                                        extractedBytes += r
                                        if (extractedBytes > maxAssetBytes) {
                                            target.delete()
                                            throw Exception("Extracted APK exceeds size limit")
                                        }
                                        fos.write(b, 0, r)
                                    }
                                }
                                extracted = target
                                break
                            }
                            entry = zis.nextEntry
                        }
                    }
                    downloadedFile.delete()
                    finalApk = extracted ?: throw Exception("No .apk file found inside downloaded ZIP")
                }

                // Verify APK integrity (ZIP magic PK\x03\x04 and > 1 MB)
                val hdr = ByteArray(4)
                FileInputStream(finalApk).use { it.read(hdr) }
                val validZip = hdr[0] == 0x50.toByte() && hdr[1] == 0x4B.toByte() && hdr[2] == 0x03.toByte() && hdr[3] == 0x04.toByte()
                if (!validZip || finalApk.length() < 1_000_000L) {
                    finalApk.delete()
                    throw Exception("Downloaded file is not a valid Android APK")
                }

                ui.post {
                    if (dlg.isShowing) dlg.dismiss()
                    if (UiKit.isActivityAlive(activity)) triggerApkInstall(activity, finalApk)
                }
            } catch (t: Throwable) {
                ui.post {
                    if (dlg.isShowing) dlg.dismiss()
                    if (!cancelled.get() && UiKit.isActivityAlive(activity)) {
                        Toast.makeText(activity, "Update download failed: ${t.message}", Toast.LENGTH_LONG).show()
                    }
                }
            } finally {
                try { conn?.disconnect() } catch (_: Throwable) {}
            }
        }.start()
    }

    private fun triggerApkInstall(activity: Activity, apkFile: File) {
        if (!UiKit.isActivityAlive(activity)) return
        if (Build.VERSION.SDK_INT >= 26 && !activity.packageManager.canRequestPackageInstalls()) {
            pendingInstallApk = apkFile
            UiKit.dialogBuilder(activity)
                .setTitle("Allow SpecLab to Install Updates")
                .setMessage("Android requires a one-time permission so SpecLab can install the downloaded update. Tap Open Settings, allow SpecLab, then press Back — installation will resume automatically.")
                .setPositiveButton("Open Settings") { _, _ ->
                    try {
                        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}"))
                        activity.startActivity(intent)
                    } catch (_: Throwable) {
                        Toast.makeText(activity, "Enable 'Install unknown apps' for SpecLab in Settings.", Toast.LENGTH_LONG).show()
                    }
                }
                .setNegativeButton("Cancel") { _, _ -> pendingInstallApk = null }
                .show()
            return
        }

        try {
            val uri = if (Build.VERSION.SDK_INT >= 24) ApkFileProvider.getUriForApk(apkFile.name) else Uri.fromFile(apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(intent)
        } catch (t: Throwable) {
            Toast.makeText(activity, "Could not launch installer: ${t.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun getInstalledVersion(ctx: Context): String = UiKit.appVersionName(ctx)

    private fun compareSemVer(a: String, b: String): Int {
        val pa = a.replace(Regex("[^0-9.]"), "").split(".")
        val pb = b.replace(Regex("[^0-9.]"), "").split(".")
        val len = maxOf(pa.size, pb.size)
        for (i in 0 until len) {
            val va = if (i < pa.size && pa[i].isNotEmpty()) pa[i].toIntOrNull() ?: 0 else 0
            val vb = if (i < pb.size && pb[i].isNotEmpty()) pb[i].toIntOrNull() ?: 0 else 0
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
