package com.speclab.app.kt

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.R
import com.speclab.app.UiKit
import java.util.Locale

/**
 * SpecLab Onboarding, 18-Language Localization & Country Picker.
 */
object OnboardingLangKt {

    const val REQ_SETUP_PERMS = 412

    @JvmStatic
    fun onPermissionsResult() {
        // Permissions are requested on-demand by individual tools.
    }

    data class LangPack(
        val code: String,
        val nativeName: String,
        val englishName: String,
        val navInfo: String,
        val navTests: String,
        val navTools: String,
        val navSettings: String,
        val allToolsBack: String
    )

    private val packs = listOf(
        LangPack("en", "English", "English", "Info", "Tests", "Tools", "Settings", "← All Tools"),
        LangPack("ta", "தமிழ்", "Tamil", "விவரம்", "சோதனை", "கருவிகள்", "அமைப்பு", "← கருவிகள்"),
        LangPack("hi", "हिन्दी", "Hindi", "जानकारी", "टेस्ट", "टूल्स", "सेटिंग्स", "← सभी टूल्स"),
        LangPack("te", "తెలుగు", "Telugu", "సమాచారం", "టెస్ట్స్", "టూల్స్", "సెట్టింగ్స్", "← అన్ని టూల్స్"),
        LangPack("kn", "ಕನ್ನಡ", "Kannada", "ಮಾಹಿತಿ", "ಪರೀಕ್ಷೆ", "ಸಾಧನ", "ಸೆಟ್ಟಿಂಗ್", "← ಸಾಧನಗಳು"),
        LangPack("ml", "മലയാളം", "Malayalam", "വിവരം", "ടെസ്റ്റ്", "ടൂളുകൾ", "സെറ്റിംഗ്സ്", "← ടൂളുകൾ"),
        LangPack("bn", "বাংলা", "Bengali", "তথ্য", "টেস্ট", "টুলস", "সেটিংস", "← সব টুলস"),
        LangPack("mr", "मराठी", "Marathi", "माहिती", "चाचणी", "साधने", "सेटिंग्ज", "← साधने"),
        LangPack("es", "Español", "Spanish", "Info", "Pruebas", "Herram.", "Ajustes", "← Herramientas"),
        LangPack("fr", "Français", "French", "Infos", "Tests", "Outils", "Réglages", "← Outils"),
        LangPack("de", "Deutsch", "German", "Info", "Tests", "Tools", "Setup", "← Alle Tools"),
        LangPack("pt", "Português", "Portuguese", "Info", "Testes", "Tools", "Ajustes", "← Ferramentas"),
        LangPack("it", "Italiano", "Italian", "Info", "Test", "Strum.", "Opzioni", "← Strumenti"),
        LangPack("ru", "Русский", "Russian", "Инфо", "Тесты", "Инстр.", "Настр.", "← Инструменты"),
        LangPack("ja", "日本語", "Japanese", "情報", "テスト", "ツール", "設定", "← ツール"),
        LangPack("ko", "한국어", "Korean", "정보", "테스트", "도구", "설정", "← 도구"),
        LangPack("zh", "中文", "Chinese", "信息", "测试", "工具", "设置", "← 全部工具"),
        LangPack("ar", "العربية", "Arabic", "معلومات", "اختبار", "أدوات", "إعدادات", "← الأدوات")
    )

    data class CountryEntry(
        val iso: String,
        val name: String,
        val flag: String
    )

    private fun isoToFlag(iso: String): String {
        if (iso.length != 2) return ""
        val c1 = Character.codePointAt(iso, 0) - 0x41 + 0x1F1E6
        val c2 = Character.codePointAt(iso, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(c1)) + String(Character.toChars(c2))
    }

    private fun allCountries(): List<CountryEntry> {
        return Locale.getISOCountries()
            .filter { it.length == 2 }
            .map { code ->
                val upper = code.uppercase(Locale.US)
                val displayName = Locale("", upper).getDisplayCountry(Locale.ENGLISH)
                CountryEntry(upper, displayName.ifBlank { upper }, isoToFlag(upper))
            }
            .sortedBy { it.name.lowercase(Locale.US) }
    }

    private fun selectedCountry(ctx: Context, list: List<CountryEntry>): CountryEntry {
        val saved = UiKit.prefs(ctx).getString("user_country", null)
            ?: Locale.getDefault().country.uppercase(Locale.US).ifBlank { "IN" }
        return list.firstOrNull { it.iso == saved }
            ?: list.firstOrNull { it.iso == "IN" }
            ?: list.first()
    }

    @JvmStatic
    fun current(ctx: Context): LangPack {
        val code = UiKit.prefs(ctx).getString("app_lang", "en") ?: "en"
        return packs.firstOrNull { it.code == code } ?: packs[0]
    }

    @JvmStatic
    fun setLang(ctx: Context, code: String) {
        UiKit.prefs(ctx).edit().putString("app_lang", code).commit()
    }

    @JvmStatic
    fun navLabels(ctx: Context): Array<String> {
        val p = current(ctx)
        return arrayOf(p.navInfo, p.navTests, p.navTools, p.navSettings)
    }

    @JvmStatic
    fun allToolsBackLabel(ctx: Context): String = current(ctx).allToolsBack

    @JvmStatic
    fun animateContentEntrance(container: ViewGroup) {
        MotionKitKt.animateCardCascade(container)
    }

    @JvmStatic
    fun attachPressBounce(view: View) {
        MotionKitKt.attachSpringPress(view, 0.96f)
    }

    @JvmStatic
    fun animateTabSlide(container: ViewGroup, direction: Int) {
        MotionKitKt.animateTabChoreography(container, direction)
    }

    @JvmStatic
    fun animatePillPop(view: View) {
        MotionKitKt.popView(view)
    }

    /**
     * One-time Welcome screen: Country selection + Terms & Conditions only.
     */
    @JvmStatic
    fun showWelcomeWizard(activity: Activity, onComplete: Runnable?) {
        val isLight = UiKit.isLight(activity)
        val dialog = Dialog(
            activity,
            if (isLight) android.R.style.Theme_Material_Light_NoActionBar else android.R.style.Theme_Material_NoActionBar
        )
        dialog.setCancelable(false)
        dialog.window?.apply {
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            statusBarColor = UiKit.bgColor(activity)
            navigationBarColor = UiKit.bgColor(activity)
            if (Build.VERSION.SDK_INT >= 23) {
                var flags = decorView.systemUiVisibility
                flags = if (isLight) (flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR) else (flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv())
                decorView.systemUiVisibility = flags
            }
        }

        val acc = UiKit.accentPrimary(activity)
        val countries = allCountries()
        var currentCountry = selectedCountry(activity, countries)
        var agreed = UiKit.prefs(activity).getBoolean("terms_accepted", false)

        val shell = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setBackgroundColor(UiKit.bgColor(activity))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        val bodyScroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            isFillViewport = true
        }
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val px = UiKit.dp(activity, 24)
            setPadding(px, UiKit.dp(activity, 36), px, UiKit.dp(activity, 20))
        }
        bodyScroll.addView(body)

        val iconView = ImageView(activity).apply {
            setImageResource(R.mipmap.ic_launcher)
            val sz = UiKit.dp(activity, 64)
            layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                bottomMargin = UiKit.dp(activity, 16)
            }
        }
        body.addView(iconView)

        body.addView(TextView(activity).apply {
            text = "Welcome to SpecLab"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(UiKit.textPrimary(activity))
        })
        body.addView(TextView(activity).apply {
            text = "Hardware diagnostics, benchmarks, and system utilities."
            textSize = 14f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, UiKit.dp(activity, 6), 0, UiKit.dp(activity, 22))
        })

        // 1. Country Selection Card
        val countryCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = UiKit.dp(activity, 16)
            setPadding(p, p, p, p)
            background = UiKit.roundedRect(UiKit.cardColor(activity), UiKit.borderColor(activity), 14, 1, activity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = UiKit.dp(activity, 14)
            }
        }
        countryCard.addView(TextView(activity).apply {
            text = "Country / Region"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(UiKit.textSecondary(activity))
        })

        val countryRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, UiKit.dp(activity, 8), 0, 0)
        }
        val countryText = TextView(activity).apply {
            text = "${currentCountry.flag}  ${currentCountry.name}"
            textSize = 15.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(UiKit.textPrimary(activity))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val changeBtn = TextView(activity).apply {
            text = "Change"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(acc)
            setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 6), UiKit.dp(activity, 12), UiKit.dp(activity, 6))
            background = UiKit.roundedRect(
                Color.argb(24, Color.red(acc), Color.green(acc), Color.blue(acc)),
                acc, 16, 1, activity
            )
            setOnClickListener {
                showCountryPicker(activity, countries, currentCountry.iso) { picked ->
                    currentCountry = picked
                    UiKit.prefs(activity).edit().putString("user_country", picked.iso).commit()
                    countryText.text = "${picked.flag}  ${picked.name}"
                }
            }
        }
        countryRow.addView(countryText)
        countryRow.addView(changeBtn)
        countryCard.addView(countryRow)
        body.addView(countryCard)

        // 2. Terms & Conditions Card
        val termsCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = UiKit.dp(activity, 16)
            setPadding(p, p, p, p)
            background = UiKit.roundedRect(UiKit.cardColor(activity), UiKit.borderColor(activity), 14, 1, activity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = UiKit.dp(activity, 16)
            }
        }
        termsCard.addView(TextView(activity).apply {
            text = "Terms & Conditions"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(UiKit.textPrimary(activity))
        })
        termsCard.addView(TextView(activity).apply {
            text = "1. Local diagnostics: Hardware telemetry, benchmarks, and logs are processed on your device. SpecLab does not require an account or upload personal data.\n\n" +
                "2. Optional permissions: Camera, location, Bluetooth, phone state, and microphone access are requested only when you use a feature that needs them.\n\n" +
                "3. Responsible use: Diagnostic tools, network scanners, and the built-in shell are provided as-is for lawful testing on devices and networks you own or have permission to inspect."
            textSize = 12.5f
            setTextColor(UiKit.textSecondary(activity))
            setLineSpacing(0f, 1.2f)
            setPadding(0, UiKit.dp(activity, 8), 0, 0)
        })
        body.addView(termsCard)

        val agreeBox = CheckBox(activity).apply {
            text = "I agree to the Terms & Conditions"
            isChecked = agreed
            textSize = 13.5f
            setTextColor(UiKit.textPrimary(activity))
            setPadding(UiKit.dp(activity, 6), UiKit.dp(activity, 6), 0, UiKit.dp(activity, 6))
        }
        body.addView(agreeBox)

        val footer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val px = UiKit.dp(activity, 24)
            setPadding(px, UiKit.dp(activity, 12), px, UiKit.dp(activity, 22))
            setBackgroundColor(UiKit.bgColor(activity))
        }

        val onAccent = if (isLight) Color.WHITE else Color.parseColor("#081014")
        val continueBtn = TextView(activity).apply {
            text = "Continue"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(UiKit.dp(activity, 20), UiKit.dp(activity, 14), UiKit.dp(activity, 20), UiKit.dp(activity, 14))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        fun updateContinueState() {
            continueBtn.isEnabled = agreed
            continueBtn.setTextColor(if (agreed) onAccent else UiKit.textSecondary(activity))
            val fill = if (agreed) acc else UiKit.borderColor(activity)
            continueBtn.background = UiKit.roundedRect(fill, fill, 24, 0, activity)
        }
        updateContinueState()

        agreeBox.setOnCheckedChangeListener { _, checked ->
            agreed = checked
            updateContinueState()
        }

        continueBtn.setOnClickListener {
            if (!agreed) return@setOnClickListener
            UiKit.prefs(activity).edit()
                .putString("user_country", currentCountry.iso)
                .putBoolean("terms_accepted", true)
                .putBoolean("onboarding_done", true)
                .commit()
            dialog.dismiss()
            onComplete?.run()
        }

        footer.addView(continueBtn)
        shell.addView(bodyScroll)
        shell.addView(footer)
        dialog.setContentView(shell)
        dialog.show()
    }

    /**
     * Theme-aware searchable picker dialog that works reliably across Light, Obsidian, AMOLED, and Midnight themes.
     */
    private fun showThemedSearchPicker(
        activity: Activity,
        title: String,
        searchHint: String,
        items: List<Triple<String, String, String>>, // (id, primaryLabel, secondaryLabel)
        selectedId: String,
        onPicked: (String) -> Unit
    ) {
        val isLight = UiKit.isLight(activity)
        val acc = UiKit.accentPrimary(activity)
        val dlg = Dialog(
            activity,
            if (isLight) android.R.style.Theme_Material_Light_Dialog_NoActionBar else android.R.style.Theme_Material_Dialog_NoActionBar
        )

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = UiKit.dp(activity, 16)
            setPadding(p, p, p, p)
            background = UiKit.roundedRect(UiKit.cardColor(activity), UiKit.borderColor(activity), 18, 1, activity)
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        val headerRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, UiKit.dp(activity, 10))
        }
        headerRow.addView(TextView(activity).apply {
            text = title
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(UiKit.textPrimary(activity))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        headerRow.addView(TextView(activity).apply {
            text = "Close"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(UiKit.textSecondary(activity))
            setPadding(UiKit.dp(activity, 8), UiKit.dp(activity, 4), UiKit.dp(activity, 4), UiKit.dp(activity, 4))
            setOnClickListener { dlg.dismiss() }
        })
        root.addView(headerRow)

        val searchInput = EditText(activity).apply {
            hint = searchHint
            setHintTextColor(UiKit.textSecondary(activity))
            setTextColor(UiKit.textPrimary(activity))
            textSize = 14f
            isSingleLine = true
            setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 10), UiKit.dp(activity, 12), UiKit.dp(activity, 10))
            background = UiKit.roundedRect(UiKit.bgColor(activity), UiKit.borderColor(activity), 12, 1, activity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = UiKit.dp(activity, 10)
            }
        }
        root.addView(searchInput)

        val scroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 360))
        }
        val listCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(listCol)
        root.addView(scroll)

        fun renderRows(query: String) {
            listCol.removeAllViews()
            val q = query.trim().lowercase(Locale.US)
            var shown = 0
            for ((id, primary, secondary) in items) {
                if (q.isNotEmpty() &&
                    !primary.lowercase(Locale.US).contains(q) &&
                    !secondary.lowercase(Locale.US).contains(q) &&
                    !id.lowercase(Locale.US).contains(q)
                ) continue

                val isSel = id == selectedId
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 11), UiKit.dp(activity, 12), UiKit.dp(activity, 11))
                    if (isSel) {
                        background = UiKit.roundedRect(
                            Color.argb(26, Color.red(acc), Color.green(acc), Color.blue(acc)),
                            acc, 10, 1, activity
                        )
                    }
                    isClickable = true
                    setOnClickListener {
                        dlg.dismiss()
                        onPicked(id)
                    }
                }
                val textCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                textCol.addView(TextView(activity).apply {
                    text = primary
                    textSize = 14.5f
                    typeface = if (isSel) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    setTextColor(if (isSel) acc else UiKit.textPrimary(activity))
                })
                if (secondary.isNotEmpty() && secondary != primary) {
                    textCol.addView(TextView(activity).apply {
                        text = secondary
                        textSize = 11.5f
                        setTextColor(UiKit.textSecondary(activity))
                    })
                }
                row.addView(textCol)
                if (isSel) {
                    row.addView(TextView(activity).apply {
                        text = "✓"
                        textSize = 15f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(acc)
                    })
                }
                listCol.addView(row)
                shown++
                if (shown >= 120 && q.isEmpty()) break
            }
        }

        renderRows("")
        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderRows(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        dlg.setContentView(root)
        dlg.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dlg.window?.setLayout((activity.resources.displayMetrics.widthPixels * 0.90f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
        dlg.show()
    }

    private fun showCountryPicker(
        activity: Activity,
        countries: List<CountryEntry>,
        selectedIso: String,
        onPicked: (CountryEntry) -> Unit
    ) {
        val rows = countries.map { Triple(it.iso, "${it.flag}  ${it.name}", it.iso) }
        showThemedSearchPicker(activity, "Select Country", "Search country...", rows, selectedIso) { pickedIso ->
            countries.firstOrNull { it.iso == pickedIso }?.let(onPicked)
        }
    }

    private fun showLanguagePicker(
        activity: Activity,
        selectedCode: String,
        onPicked: (LangPack) -> Unit
    ) {
        val rows = packs.map { Triple(it.code, it.nativeName, it.englishName) }
        showThemedSearchPicker(activity, "Select Language (${packs.size})", "Search language...", rows, selectedCode) { pickedCode ->
            packs.firstOrNull { it.code == pickedCode }?.let(onPicked)
        }
    }

    @JvmStatic
    fun appendSettingsLanguageAndPerms(activity: Activity, container: LinearLayout, onLanguageChanged: Runnable) {
        val lp = current(activity)
        val countries = allCountries()
        val selC = selectedCountry(activity, countries)
        val acc = UiKit.accentPrimary(activity)
        val card = UiKit.card(activity, acc)
        card.addView(UiKit.cardTitle(activity, AppStringsKt.tr(activity, "lang_region"), acc))
        card.addView(UiKit.kvRow(activity, AppStringsKt.tr(activity, "language"), "${lp.nativeName} (${lp.englishName})", acc))
        card.addView(UiKit.kvRow(activity, AppStringsKt.tr(activity, "country"), "${selC.flag} ${selC.name}"))
        card.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, AppStringsKt.tr(activity, "language") + " (${packs.size})", acc) {
                showLanguagePicker(activity, lp.code) { picked ->
                    setLang(activity, picked.code)
                    AppStringsKt.applyLayoutDirection(activity)
                    Toast.makeText(activity, "${picked.nativeName} (${picked.englishName})", Toast.LENGTH_SHORT).show()
                    activity.runOnUiThread { onLanguageChanged.run() }
                }
            },
            UiKit.neonButton(activity, AppStringsKt.tr(activity, "country"), UiKit.green()) {
                showCountryPicker(activity, countries, selC.iso) { picked ->
                    UiKit.prefs(activity).edit().putString("user_country", picked.iso).commit()
                    Toast.makeText(activity, "${picked.flag} ${picked.name}", Toast.LENGTH_SHORT).show()
                    activity.runOnUiThread { onLanguageChanged.run() }
                }
            }
        ))
        container.addView(card)
    }
}
