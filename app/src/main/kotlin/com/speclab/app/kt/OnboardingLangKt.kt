package com.speclab.app.kt

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.text.Editable
import android.text.TextWatcher
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale
import com.speclab.app.R
import com.speclab.app.UiKit

object OnboardingLangKt {

    const val REQ_SETUP_PERMS = 412
    private var activePermRefresh: (() -> Unit)? = null

    @JvmStatic
    fun onPermissionsResult() {
        activePermRefresh?.invoke()
    }

    data class LangPack(
        val code: String,
        val nativeName: String,
        val welcomeTitle: String,
        val welcomeTagline: String,
        val chooseLang: String,
        val chooseRegion: String,
        val termsTitle: String,
        val termsSub: String,
        val agreeTerms: String,
        val agreePrivacy: String,
        val permTitle: String,
        val permSub: String,
        val allowSelected: String,
        val allowed: String,
        val askLabel: String,
        val navInfo: String,
        val navTests: String,
        val navTools: String,
        val navSettings: String,
        val allToolsBack: String,
        val langSectionTitle: String
    )

    private val packs = listOf(
        LangPack(
            "en", "English",
            "Welcome to SpecLab",
            "Precision offline hardware diagnostics, live telemetry graphs, and 44 built-in engineering tools.",
            "Choose Language",
            "Select Your Region",
            "Terms & Privacy Agreement",
            "Please review our Terms of Usage and regional privacy commitments before continuing.",
            "I agree to the Terms & Conditions and Terms of Usage",
            "I acknowledge the Regional Privacy Policy (EU / EEA, India, US & Rest of World)",
            "App Permissions",
            "Select the optional hardware permissions you want to grant now. You can change them anytime.",
            "Allow Selected",
            "Allowed",
            "Optional",
            "Info", "Tests", "Tools", "Settings",
            "← All Tools",
            "LANGUAGE, TERMS & PERMISSIONS"
        ),
        LangPack(
            "ta", "தமிழ்",
            "SpecLab-க்கு வரவேற்கிறோம்",
            "துல்லியமான ஆஃப்லைன் ஹார்டுவேர் பரிசோதனை, நேரடி கிராஃப்கள் மற்றும் 44 கருவிகள்.",
            "மொழியைத் தேர்ந்தெடுக்கவும்",
            "உங்கள் பகுதியைத் தேர்ந்தெடுக்கவும்",
            "விதிமுறைகள் & தனியுரிமை ஒப்பந்தம்",
            "தொடர்வதற்கு முன் பயன்பாட்டு விதிமுறைகள் மற்றும் தனியுரிமைக் கொள்கையைப் படிக்கவும்.",
            "பயன்பாட்டு விதிமுறைகள் மற்றும் நிபந்தனைகளை ஏற்கிறேன்",
            "பிராந்திய தனியுரிமைக் கொள்கையை (EU, இந்தியா, உலகம்) ஏற்கிறேன்",
            "ஆப் அனுமதிகள்",
            "நீங்கள் பயன்படுத்த விரும்பும் ஹார்டுவேர் அனுமதிகளை மட்டும் தேர்ந்தெடுத்து வழங்கவும்.",
            "தேர்ந்தெடுத்தவற்றை அனுமதி",
            "அனுமதிக்கப்பட்டது",
            "விருப்பம்",
            "தகவல்", "சோதனை", "கருவிகள்", "அமைப்புகள்",
            "← அனைத்து கருவிகள்",
            "மொழி, விதிமுறைகள் & அனுமதிகள்"
        ),
        LangPack(
            "hi", "हिन्दी",
            "SpecLab में आपका स्वागत है",
            "सटीक ऑफ़लाइन हार्डवेयर डायग्नोस्टिक्स, लाइव ग्राफ़ और 44 इंजीनियरिंग टूल्स।",
            "भाषा चुनें",
            "अपना क्षेत्र चुनें",
            "नियम, शर्तें और गोपनीयता",
            "आगे बढ़ने से पहले उपयोग की शर्तें और क्षेत्रीय गोपनीयता नीति पढ़ें।",
            "मैं नियम, शर्तें और उपयोग की शर्तों से सहमत हूँ",
            "मैं क्षेत्रीय गोपनीयता नीति (EU, भारत, US और शेष विश्व) स्वीकार करता हूँ",
            "ऐप अनुमतियाँ",
            "वे वैकल्पिक हार्डवेयर अनुमतियाँ चुनें जिन्हें आप अभी देना चाहते हैं।",
            "चयनित को अनुमति दें",
            "अनुमत",
            "वैकल्पिक",
            "जानकारी", "टेस्ट", "टूल्स", "सेटिंग्स",
            "← सभी टूल्स",
            "भाषा, शर्तें और अनुमतियाँ"
        ),
        LangPack(
            "es", "Español",
            "Bienvenido a SpecLab",
            "Diagnóstico de hardware sin conexión, gráficos en vivo y 44 herramientas técnicas.",
            "Elegir idioma",
            "Selecciona tu región",
            "Términos y Privacidad",
            "Revisa nuestros Términos de Uso y avisos regionales de privacidad antes de continuar.",
            "Acepto los Términos y Condiciones y Términos de Uso",
            "Acepto la Política de Privacidad Regional (UE/EEE, India, EE. UU. y Resto del Mundo)",
            "Permisos de la App",
            "Selecciona los permisos opcionales de hardware que deseas conceder ahora.",
            "Permitir Seleccionados",
            "Permitido",
            "Opcional",
            "Info", "Pruebas", "Herram.", "Ajustes",
            "← Herramientas",
            "IDIOMA, TÉRMINOS Y PERMISOS"
        ),
        LangPack(
            "fr", "Français",
            "Bienvenue sur SpecLab",
            "Diagnostics matériels hors ligne, graphiques en direct et 44 outils d'ingénierie.",
            "Choisir la langue",
            "Sélectionner votre région",
            "Conditions et Confidentialité",
            "Veuillez lire nos Conditions d'utilisation et règles régionales avant de continuer.",
            "J'accepte les Conditions générales et Conditions d'utilisation",
            "Je reconnais la Politique de confidentialité régionale (UE/EEE, Inde, US et Monde)",
            "Autorisations de l'App",
            "Sélectionnez les autorisations matérielles optionnelles à accorder maintenant.",
            "Autoriser la sélection",
            "Autorisé",
            "Optionnel",
            "Infos", "Tests", "Outils", "Réglages",
            "← Tous les Outils",
            "LANGUE, CONDITIONS ET ACCÈS"
        ),
        LangPack(
            "de", "Deutsch",
            "Willkommen bei SpecLab",
            "Präzise Offline-Hardwarediagnose, Live-Graphen und 44 Profi-Werkzeuge.",
            "Sprache wählen",
            "Region auswählen",
            "Nutzungsbedingungen & Datenschutz",
            "Bitte lies die Nutzungsbedingungen und regionalen Datenschutzhinweise vor dem Start.",
            "Ich stimme den AGB und Nutzungsbedingungen zu",
            "Ich bestätige die regionale Datenschutzerklärung (EU/EWR, Indien, USA & Welt)",
            "App-Berechtigungen",
            "Wähle die optionalen Hardware-Berechtigungen aus, die du jetzt erteilen möchtest.",
            "Ausgewählte erlauben",
            "Erlaubt",
            "Optional",
            "Info", "Tests", "Tools", "Einstell.",
            "← Alle Tools",
            "SPRACHE, AGB & RECHTE"
        ),
        LangPack(
            "ja", "日本語",
            "SpecLab へようこそ",
            "完全オフラインのハードウェア診断、リアルタイムグラフ、44種類のプロ向けツール。",
            "言語を選択",
            "地域を選択",
            "利用規約とプライバシー",
            "続行する前に利用規約および地域別のプライバシー規約をご確認ください。",
            "利用規約および使用条件に同意します",
            "地域別プライバシーポリシー（EU/EEA・インド・米国・その他地域）を確認しました",
            "アプリの権限",
            "今すぐ許可するオプションのハードウェア権限を選択してください。",
            "選択した権限を許可",
            "許可済み",
            "任意",
            "情報", "テスト", "ツール", "設定",
            "← ツール一覧",
            "言語・規約・権限"
        ),
        LangPack(
            "ar", "العربية",
            "مرحبًا بك في SpecLab",
            "تشخيص دقيق للأجهزة بدون إنترنت، رسوم بيانية مباشرة، و44 أداة هندسية متكاملة.",
            "اختر اللغة",
            "اختر منطقتك",
            "الشروط والأحكام والخصوصية",
            "يرجى مراجعة شروط الاستخدام وسياسة الخصوصية الإقليمية قبل المتابعة.",
            "أوافق على الشروط والأحكام وشروط الاستخدام",
            "أقرّ بسياسة الخصوصية الإقليمية (الاتحاد الأوروبي، الهند، أمريكا وبقية العالم)",
            "أذونات التطبيق",
            "حدد أذونات الجهاز الاختيارية التي ترغب في منحها الآن.",
            "السماح للمحدد",
            "مسموح",
            "اختياري",
            "معلومات", "اختبارات", "أدوات", "إعدادات",
            "← كل الأدوات",
            "اللغة والشروط والأذونات"
        )
    )

    data class CountryEntry(
        val iso: String,
        val name: String,
        val flag: String,
        val framework: String
    )

    private val euEeaUkCodes = setOf(
        "AT", "BE", "BG", "HR", "CY", "CZ", "DK", "EE", "FI", "FR",
        "DE", "GR", "HU", "IE", "IT", "LV", "LT", "LU", "MT", "NL",
        "PL", "PT", "RO", "SK", "SI", "ES", "SE",
        "IS", "LI", "NO", "GB", "CH"
    )

    private fun isoToFlag(iso: String): String {
        if (iso.length != 2) return ""
        val c1 = Character.codePointAt(iso, 0) - 0x41 + 0x1F1E6
        val c2 = Character.codePointAt(iso, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(c1)) + String(Character.toChars(c2))
    }

    private fun frameworkForCountry(iso: String): String = when {
        iso in euEeaUkCodes -> "GDPR / UK GDPR"
        iso == "IN" -> "DPDP Act"
        iso == "US" -> "CCPA / CPRA"
        iso == "BR" -> "LGPD"
        iso == "CA" -> "PIPEDA"
        iso == "AU" -> "Privacy Act"
        iso == "JP" -> "APPI"
        else -> "Global Privacy"
    }

    private fun allCountries(): List<CountryEntry> {
        return Locale.getISOCountries()
            .filter { it.length == 2 }
            .map { code ->
                val upper = code.uppercase(Locale.US)
                val displayName = Locale("", upper).getDisplayCountry(Locale.ENGLISH)
                CountryEntry(upper, displayName.ifBlank { upper }, isoToFlag(upper), frameworkForCountry(upper))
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
        UiKit.prefs(ctx).edit().putString("app_lang", code).apply()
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
        if (!UiKit.prefs(container.context).getBoolean("smooth_animations", true)) return
        // Animate only top 6 visible items with GPU hardware layers — zero jank even on 26-card grids
        val count = container.childCount.coerceAtMost(6)
        val dy = UiKit.dp(container.context, 10).toFloat()
        val interp = DecelerateInterpolator(1.6f)
        for (i in 0 until count) {
            val v = container.getChildAt(i) ?: continue
            v.animate().cancel()
            v.alpha = 0f
            v.translationY = dy
            v.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(i * 18L)
                .setDuration(165L)
                .setInterpolator(interp)
                .withLayer()
                .start()
        }
    }

    @JvmStatic
    fun attachPressBounce(view: View) {
        view.setOnTouchListener { v, ev ->
            if (!UiKit.prefs(v.context).getBoolean("smooth_animations", true)) return@setOnTouchListener false
            when (ev.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(65L).withLayer().start()
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(120L)
                        .setInterpolator(DecelerateInterpolator(1.5f)).withLayer().start()
                }
            }
            false
        }
    }

    @JvmStatic
    fun animateTabSlide(container: ViewGroup, direction: Int) {
        if (!UiKit.prefs(container.context).getBoolean("smooth_animations", true)) return
        val count = container.childCount.coerceAtMost(6)
        val dx = UiKit.dp(container.context, 16).toFloat() * (if (direction >= 0) 1f else -1f)
        val interp = DecelerateInterpolator(1.8f)
        for (i in 0 until count) {
            val v = container.getChildAt(i) ?: continue
            v.animate().cancel()
            v.alpha = 0f
            v.translationX = dx
            v.translationY = 0f
            v.animate()
                .alpha(1f)
                .translationX(0f)
                .setStartDelay(i * 14L)
                .setDuration(170L)
                .setInterpolator(interp)
                .withLayer()
                .start()
        }
    }

    @JvmStatic
    fun animatePillPop(view: View) {
        if (!UiKit.prefs(view.context).getBoolean("smooth_animations", true)) return
        view.animate().cancel()
        view.scaleX = 0.90f
        view.scaleY = 0.90f
        view.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(180L)
            .setInterpolator(OvershootInterpolator(1.8f))
            .withLayer()
            .start()
    }

    /**
     * Full-Screen 4-Step OOBE Setup Wizard:
     * Step 0: Welcome Screen + Round Arrow Button (→)
     * Step 1: Language & Region Selection (EU / India / US / Rest of World) + Round Arrow Button (→)
     * Step 2: Terms & Conditions, Terms of Usage & Regional Privacy Agreement + Checkboxes + Round Arrow Button (→)
     * Step 3: App Permissions Request Screen (Interactive selection) + Final Round Check Button (✓)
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

        val shell = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(UiKit.bgColor(activity))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        val bodyScroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            isFillViewport = true
        }
        val bodyContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = UiKit.dp(activity, 24)
            setPadding(p, UiKit.dp(activity, 28), p, UiKit.dp(activity, 20))
        }
        bodyScroll.addView(bodyContainer)

        val footer = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val px = UiKit.dp(activity, 24)
            val py = UiKit.dp(activity, 18)
            setPadding(px, py, px, py)
            setBackgroundColor(UiKit.bgColor(activity))
        }

        shell.addView(bodyScroll)
        shell.addView(footer)
        dialog.setContentView(shell)

        var step = 0
        val alreadyAccepted = UiKit.prefs(activity).getBoolean("terms_accepted", false)
        var termsAccepted = alreadyAccepted
        var privacyAccepted = alreadyAccepted
        val selectedPerms = HashSet<String>()
        for (it in hardwarePermissions()) selectedPerms.add(it.perm)

        lateinit var renderStep: () -> Unit

        fun makeActionPillButton(label: String, enabled: Boolean, bgColor: Int, onClick: () -> Unit): TextView {
            val onAccent = if (UiKit.isLight(activity)) Color.WHITE else Color.parseColor("#081014")
            return TextView(activity).apply {
                text = label
                textSize = 14.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(if (enabled) onAccent else UiKit.textSecondary(activity))
                val fill = if (enabled) bgColor else UiKit.borderColor(activity)
                background = UiKit.roundedRect(fill, fill, 26, 0, activity)
                setPadding(UiKit.dp(activity, 20), UiKit.dp(activity, 13), UiKit.dp(activity, 20), UiKit.dp(activity, 13))
                elevation = if (enabled) UiKit.dp(activity, 3).toFloat() else 0f
                minWidth = UiKit.dp(activity, 118)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                isEnabled = enabled
                setOnClickListener {
                    animatePillPop(this)
                    onClick()
                }
            }
        }

        fun renderFooter(canAdvance: Boolean, nextSymbol: String, onNext: () -> Unit) {
            footer.removeAllViews()
            val acc = UiKit.accentPrimary(activity)

            if (step > 0) {
                val backBtn = TextView(activity).apply {
                    text = "← Back"
                    textSize = 14f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(UiKit.textSecondary(activity))
                    setPadding(UiKit.dp(activity, 8), UiKit.dp(activity, 10), UiKit.dp(activity, 12), UiKit.dp(activity, 10))
                    setOnClickListener {
                        step--
                        renderStep()
                    }
                }
                footer.addView(backBtn)
            } else {
                footer.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(UiKit.dp(activity, 56), 1)
                })
            }

            // Step indicator dots
            val dots = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            for (i in 0..3) {
                val active = (i == step)
                val dot = View(activity).apply {
                    val w = UiKit.dp(activity, if (active) 22 else 8)
                    val h = UiKit.dp(activity, 8)
                    val dlp = LinearLayout.LayoutParams(w, h)
                    dlp.leftMargin = UiKit.dp(activity, 4)
                    dlp.rightMargin = UiKit.dp(activity, 4)
                    layoutParams = dlp
                    background = UiKit.roundedRect(
                        if (active) acc else UiKit.borderColor(activity),
                        0, 6, 0, activity
                    )
                }
                dots.addView(dot)
            }
            footer.addView(dots)

            footer.addView(makeActionPillButton(nextSymbol, canAdvance, acc, onNext))
        }

        renderStep = {
            bodyContainer.removeAllViews()
            bodyScroll.scrollTo(0, 0)
            val lp = current(activity)
            val acc = UiKit.accentPrimary(activity)

            when (step) {
                0 -> {
                    // STEP 0: FULL-SCREEN WELCOME SCREEN (v1.3.0.0)
                    bodyContainer.gravity = Gravity.CENTER_HORIZONTAL
                    val spacerTop = View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(1, UiKit.dp(activity, 20))
                    }
                    bodyContainer.addView(spacerTop)

                    val logo = ImageView(activity).apply {
                        setImageResource(R.mipmap.ic_launcher)
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        clipToOutline = true
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, o: Outline) {
                                o.setRoundRect(0, 0, v.width, v.height, UiKit.dp(activity, 24).toFloat())
                            }
                        }
                        val sz = UiKit.dp(activity, 92)
                        val ilp = LinearLayout.LayoutParams(sz, sz)
                        ilp.bottomMargin = UiKit.dp(activity, 14)
                        layoutParams = ilp
                        elevation = UiKit.dp(activity, 6).toFloat()
                    }
                    bodyContainer.addView(logo)
                    animatePillPop(logo)

                    val verBadge = TextView(activity).apply {
                        text = "SpecLab v2.1.0.0  •  Studio Diagnostics Suite"
                        textSize = 11.5f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(acc)
                        setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 5), UiKit.dp(activity, 12), UiKit.dp(activity, 5))
                        background = UiKit.roundedRect(Color.argb(22, Color.red(acc), Color.green(acc), Color.blue(acc)), acc, 16, 1, activity)
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = UiKit.dp(activity, 12)
                        }
                    }
                    bodyContainer.addView(verBadge)

                    val title = TextView(activity).apply {
                        text = lp.welcomeTitle
                        textSize = 28f
                        typeface = Typeface.DEFAULT_BOLD
                        gravity = Gravity.CENTER
                        setTextColor(UiKit.textPrimary(activity))
                    }
                    val tag = TextView(activity).apply {
                        text = lp.welcomeTagline
                        textSize = 14f
                        gravity = Gravity.CENTER
                        setTextColor(UiKit.textSecondary(activity))
                        setPadding(UiKit.dp(activity, 6), UiKit.dp(activity, 8), UiKit.dp(activity, 6), UiKit.dp(activity, 14))
                    }
                    bodyContainer.addView(title)
                    bodyContainer.addView(tag)

                    val devPill = TextView(activity).apply {
                        val cores = Runtime.getRuntime().availableProcessors()
                        text = "Detected: ${Build.MANUFACTURER} ${Build.MODEL}  •  Android ${Build.VERSION.RELEASE}  •  ${cores}-Core"
                        textSize = 11.5f
                        gravity = Gravity.CENTER
                        setTextColor(UiKit.textPrimary(activity))
                        setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 8), UiKit.dp(activity, 12), UiKit.dp(activity, 8))
                        background = UiKit.roundedRect(UiKit.cardColor(activity), UiKit.borderColor(activity), 12, 1, activity)
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = UiKit.dp(activity, 16)
                        }
                    }
                    bodyContainer.addView(devPill)

                    val highlights = listOf(
                        Triple("44 Built-in Studio Modules + Guide", "3D GPU Bench, 64-Chip SoC & 65K+ Hardware DBs, 48 kHz DAC Lab, 4K OLED Charts, Root APK Manager, 5G/Wi-Fi RF & NFC—every module includes a step-by-step guide.", acc),
                        Triple("Deep Hardware Specs & Live Graphs", "CPU clusters, L1–L3 caches, 4KB/16KB kernel page size, Camera2 optics, Battery cycles/power curve, and auto-scaled Bezier graphs.", UiKit.green()),
                        Triple("100% Offline Core & Zero Tracking", "No accounts, no ads, and no cloud trackers. 53 MB of offline reference DBs, lossless WAV/4K calibration assets, and local PDF/TXT/JSON exports.", UiKit.accentSecondary(activity)),
                        Triple("8 Languages, Privacy & Auto-Updates", "Full localization + Arabic RTL, all ISO countries (GDPR, DPDP, CCPA & Global), opt-in hardware permissions, and GitHub Release update checks.", UiKit.amber())
                    )
                    for ((hTitle, hDesc, barCol) in highlights) {
                        val card = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            val p = UiKit.dp(activity, 13)
                            setPadding(p, p, p, p)
                            background = UiKit.roundedRect(UiKit.cardColor(activity), UiKit.borderColor(activity), 16, 1, activity)
                            val clp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                            clp.bottomMargin = UiKit.dp(activity, 9)
                            layoutParams = clp
                        }
                        val bar = View(activity).apply {
                            background = UiKit.roundedRect(barCol, barCol, 4, 0, activity)
                            layoutParams = LinearLayout.LayoutParams(UiKit.dp(activity, 26), UiKit.dp(activity, 3)).apply {
                                bottomMargin = UiKit.dp(activity, 6)
                            }
                        }
                        card.addView(bar)
                        card.addView(TextView(activity).apply {
                            text = hTitle
                            textSize = 13.5f
                            typeface = Typeface.DEFAULT_BOLD
                            setTextColor(UiKit.textPrimary(activity))
                        })
                        card.addView(TextView(activity).apply {
                            text = hDesc
                            textSize = 11.8f
                            setTextColor(UiKit.textSecondary(activity))
                            setLineSpacing(0f, 1.12f)
                            setPadding(0, UiKit.dp(activity, 3), 0, 0)
                        })
                        bodyContainer.addView(card)
                    }

                    renderFooter(true, "Get Started →") {
                        step = 1
                        renderStep()
                    }
                }

                1 -> {
                    // STEP 1: LANGUAGE & REGION SELECTOR
                    bodyContainer.gravity = Gravity.START
                    bodyContainer.addView(TextView(activity).apply {
                        text = lp.chooseLang
                        textSize = 24f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(UiKit.textPrimary(activity))
                        setPadding(0, 0, 0, UiKit.dp(activity, 12))
                    })

                    val gap = UiKit.dp(activity, 10)
                    for (i in packs.indices step 2) {
                        val row = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            val rlp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                            rlp.bottomMargin = gap
                            layoutParams = rlp
                        }
                        for (c in 0..1) {
                            val idx = i + c
                            if (idx >= packs.size) break
                            val item = packs[idx]
                            val sel = item.code == lp.code
                            val chip = TextView(activity).apply {
                                text = item.nativeName
                                textSize = 14f
                                gravity = Gravity.CENTER
                                typeface = Typeface.DEFAULT_BOLD
                                setTextColor(if (sel) (if (UiKit.isLight(activity)) Color.WHITE else Color.parseColor("#081014")) else UiKit.textPrimary(activity))
                                val pv = UiKit.dp(activity, 13)
                                setPadding(UiKit.dp(activity, 10), pv, UiKit.dp(activity, 10), pv)
                                background = UiKit.roundedRect(
                                    if (sel) acc else UiKit.cardColor(activity),
                                    if (sel) acc else UiKit.borderColor(activity),
                                    14, 1, activity
                                )
                                val clp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                                if (c == 0) clp.rightMargin = gap / 2 else clp.leftMargin = gap / 2
                                layoutParams = clp
                                setOnClickListener {
                                    setLang(activity, item.code)
                                    AppStringsKt.applyLayoutDirection(activity)
                                    renderStep()
                                }
                            }
                            row.addView(chip)
                        }
                        bodyContainer.addView(row)
                    }

                    bodyContainer.addView(TextView(activity).apply {
                        text = lp.chooseRegion
                        textSize = 17f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(UiKit.textPrimary(activity))
                        setPadding(0, UiKit.dp(activity, 16), 0, UiKit.dp(activity, 10))
                    })

                    val countries = allCountries()
                    var currentSel = selectedCountry(activity, countries)
                    val filtered = ArrayList<CountryEntry>(countries)

                    val selectedBadge = TextView(activity).apply {
                        text = "${currentSel.flag}  ${currentSel.name}  •  ${currentSel.framework}"
                        textSize = 13.5f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(acc)
                        val p = UiKit.dp(activity, 12)
                        setPadding(p, p, p, p)
                        background = UiKit.roundedRect(UiKit.cardColor(activity), acc, 14, 2, activity)
                        val blp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        blp.bottomMargin = UiKit.dp(activity, 10)
                        layoutParams = blp
                    }
                    bodyContainer.addView(selectedBadge)

                    val searchInput = EditText(activity).apply {
                        hint = "Filter all ${countries.size} countries..."
                        textSize = 14f
                        isSingleLine = true
                        setTextColor(UiKit.textPrimary(activity))
                        setHintTextColor(UiKit.textSecondary(activity))
                        val ph = UiKit.dp(activity, 14)
                        val pv = UiKit.dp(activity, 11)
                        setPadding(ph, pv, ph, pv)
                        background = UiKit.roundedRect(UiKit.cardColor(activity), UiKit.borderColor(activity), 14, 1, activity)
                        val slp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        slp.bottomMargin = UiKit.dp(activity, 10)
                        layoutParams = slp
                    }
                    bodyContainer.addView(searchInput)

                    val listAdapter = object : BaseAdapter() {
                        override fun getCount(): Int = filtered.size
                        override fun getItem(position: Int): CountryEntry = filtered[position]
                        override fun getItemId(position: Int): Long = position.toLong()
                        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                            val item = filtered[position]
                            val isSel = item.iso == currentSel.iso
                            val row = (convertView as? LinearLayout) ?: LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL
                                gravity = Gravity.CENTER_VERTICAL
                                val ph = UiKit.dp(activity, 12)
                                val pv = UiKit.dp(activity, 11)
                                setPadding(ph, pv, ph, pv)
                                addView(TextView(activity).apply {
                                    textSize = 14f
                                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                                })
                                addView(TextView(activity).apply {
                                    textSize = 11f
                                    setPadding(UiKit.dp(activity, 8), 0, 0, 0)
                                })
                            }
                            val nameTv = row.getChildAt(0) as TextView
                            val fwTv = row.getChildAt(1) as TextView
                            nameTv.text = "${if (isSel) "● " else ""}${item.flag}  ${item.name}"
                            nameTv.typeface = if (isSel) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                            nameTv.setTextColor(if (isSel) acc else UiKit.textPrimary(activity))
                            fwTv.text = item.framework
                            fwTv.setTextColor(if (isSel) acc else UiKit.textSecondary(activity))
                            row.setBackgroundColor(if (isSel) Color.argb(24, Color.red(acc), Color.green(acc), Color.blue(acc)) else Color.TRANSPARENT)
                            return row
                        }
                    }

                    val countryListView = ListView(activity).apply {
                        adapter = listAdapter
                        dividerHeight = 1
                        isNestedScrollingEnabled = true
                        background = UiKit.roundedRect(UiKit.cardColor(activity), UiKit.borderColor(activity), 14, 1, activity)
                        val llp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 290))
                        llp.bottomMargin = UiKit.dp(activity, 8)
                        layoutParams = llp
                        setOnTouchListener { v, _ ->
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                            false
                        }
                        setOnItemClickListener { _, _, position, _ ->
                            val picked = filtered[position]
                            currentSel = picked
                            UiKit.prefs(activity).edit()
                                .putString("user_country", picked.iso)
                                .putString("user_region", picked.framework)
                                .apply()
                            selectedBadge.text = "${picked.flag}  ${picked.name}  •  ${picked.framework}"
                            listAdapter.notifyDataSetChanged()
                        }
                    }
                    val initialPos = filtered.indexOfFirst { it.iso == currentSel.iso }
                    if (initialPos >= 0) countryListView.setSelection(initialPos)
                    bodyContainer.addView(countryListView)

                    searchInput.addTextChangedListener(object : TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                            val q = s?.toString()?.trim()?.lowercase(Locale.US) ?: ""
                            filtered.clear()
                            if (q.isEmpty()) {
                                filtered.addAll(countries)
                            } else {
                                for (c in countries) {
                                    if (c.name.lowercase(Locale.US).contains(q) ||
                                        c.iso.lowercase(Locale.US).contains(q) ||
                                        c.framework.lowercase(Locale.US).contains(q)
                                    ) {
                                        filtered.add(c)
                                    }
                                }
                            }
                            listAdapter.notifyDataSetChanged()
                        }
                        override fun afterTextChanged(s: Editable?) {}
                    })

                    renderFooter(true, "Continue →") {
                        step = 2
                        renderStep()
                    }
                }

                2 -> {
                    // STEP 2: FULL TERMS & CONDITIONS, TERMS OF USAGE & REGIONAL PRIVACY (EU / INDIA / US / ROW)
                    bodyContainer.gravity = Gravity.START
                    bodyContainer.addView(TextView(activity).apply {
                        text = lp.termsTitle
                        textSize = 23f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(UiKit.textPrimary(activity))
                    })
                    bodyContainer.addView(TextView(activity).apply {
                        text = lp.termsSub
                        textSize = 13f
                        setTextColor(UiKit.textSecondary(activity))
                        setPadding(0, UiKit.dp(activity, 6), 0, UiKit.dp(activity, 10))
                    })

                    val pickedCountry = selectedCountry(activity, allCountries())
                    bodyContainer.addView(TextView(activity).apply {
                        text = "Country: ${pickedCountry.flag} ${pickedCountry.name}  •  ${pickedCountry.framework}"
                        textSize = 12.5f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(acc)
                        val p = UiKit.dp(activity, 11)
                        setPadding(p, p, p, p)
                        background = UiKit.roundedRect(UiKit.cardColor(activity), acc, 12, 1, activity)
                        val blp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        blp.bottomMargin = UiKit.dp(activity, 12)
                        layoutParams = blp
                    })

                    val sections = listOf(
                        "1. Terms of Usage & Diagnostic Scope" to
                            "SpecLab is an offline hardware diagnostics and engineering utility provided 'as is' for informational, testing, and educational use. Stress tests (CPU throttling, vibration, high-frequency audio tones, flashlight/Morse) consume battery and generate heat—stop immediately if your device becomes hot. Optional Root/SU, ADB, and hidden system menu shortcuts are advanced tools used strictly at your own responsibility.",
                        "2. Local-Only Zero-Collection Architecture" to
                            "SpecLab operates locally on your device with zero user accounts, ad SDKs, or analytics trackers. Optional network requests occur only when checking GitHub Releases for app updates or when you run Speed Test, LAN/DNS, or HTTPS Certificate tools. Exported reports (PDF/TXT/JSON) and QR images are shared only when you explicitly tap Share.",
                        "3. European Union, EEA & UK Users (GDPR / UK GDPR)" to
                            "Under Regulation (EU) 2016/679 (GDPR) and UK GDPR, no personal data is collected, transmitted, or stored on external servers by SpecLab. All hardware telemetry, Wi-Fi/BLE scans, and GPS readings remain strictly in volatile memory or local app storage on your device. You exercise your rights of access, restriction, and erasure at any time by revoking Android permissions, clearing app data, or uninstalling SpecLab.",
                        "4. India Users (DPDP Act)" to
                            "In accordance with India's Digital Personal Data Protection (DPDP) Act, every hardware permission (Location, Nearby Devices, Phone State, Camera, Microphone, Sensors) is strictly opt-in with clear purpose notice. SpecLab never shares or transfers personal data to any third-party Data Fiduciary or Data Processor. You may withdraw consent at any time in Android Settings.",
                        "5. United States (CCPA / CPRA) & Rest of the World" to
                            "For California/US residents (CCPA/CPRA) and users across the Rest of the World: SpecLab does NOT sell, rent, share, or monetize personal information, precise geolocation, or device identifiers. All cryptographic operations (AES-256-GCM vault, file hashing) and offline reference databases execute exclusively on your hardware. By tapping Agree, you confirm you are legally permitted to use this diagnostic software in your jurisdiction."
                    )

                    for ((secTitle, secBody) in sections) {
                        val card = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            val p = UiKit.dp(activity, 14)
                            setPadding(p, p, p, p)
                            background = UiKit.roundedRect(UiKit.cardColor(activity), UiKit.borderColor(activity), 14, 1, activity)
                            val clp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                            clp.bottomMargin = UiKit.dp(activity, 10)
                            layoutParams = clp
                        }
                        card.addView(TextView(activity).apply {
                            text = secTitle
                            textSize = 13.5f
                            typeface = Typeface.DEFAULT_BOLD
                            setTextColor(UiKit.textPrimary(activity))
                        })
                        card.addView(TextView(activity).apply {
                            text = secBody
                            textSize = 12f
                            setTextColor(UiKit.textSecondary(activity))
                            setLineSpacing(0f, 1.15f)
                            setPadding(0, UiKit.dp(activity, 5), 0, 0)
                        })
                        bodyContainer.addView(card)
                    }

                    val cb1 = CheckBox(activity).apply {
                        text = lp.agreeTerms
                        isChecked = termsAccepted
                        textSize = 13f
                        setTextColor(UiKit.textPrimary(activity))
                        setPadding(UiKit.dp(activity, 6), UiKit.dp(activity, 6), 0, UiKit.dp(activity, 6))
                    }
                    val cb2 = CheckBox(activity).apply {
                        text = lp.agreePrivacy
                        isChecked = privacyAccepted
                        textSize = 13f
                        setTextColor(UiKit.textPrimary(activity))
                        setPadding(UiKit.dp(activity, 6), UiKit.dp(activity, 6), 0, UiKit.dp(activity, 6))
                    }
                    cb1.setOnCheckedChangeListener { _, checked ->
                        termsAccepted = checked
                        renderFooter(termsAccepted && privacyAccepted, "Agree →") {
                            UiKit.prefs(activity).edit().putBoolean("terms_accepted", true).apply()
                            step = 3
                            renderStep()
                        }
                    }
                    cb2.setOnCheckedChangeListener { _, checked ->
                        privacyAccepted = checked
                        renderFooter(termsAccepted && privacyAccepted, "Agree →") {
                            UiKit.prefs(activity).edit().putBoolean("terms_accepted", true).apply()
                            step = 3
                            renderStep()
                        }
                    }
                    bodyContainer.addView(cb1)
                    bodyContainer.addView(cb2)

                    renderFooter(termsAccepted && privacyAccepted, "Agree →") {
                        UiKit.prefs(activity).edit().putBoolean("terms_accepted", true).apply()
                        step = 3
                        renderStep()
                    }
                }

                else -> {
                    // STEP 3: FULL-SCREEN APP PERMISSIONS REQUEST
                    bodyContainer.gravity = Gravity.START
                    bodyContainer.addView(TextView(activity).apply {
                        text = lp.permTitle
                        textSize = 24f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(UiKit.textPrimary(activity))
                    })
                    bodyContainer.addView(TextView(activity).apply {
                        text = lp.permSub
                        textSize = 13f
                        setTextColor(UiKit.textSecondary(activity))
                        setPadding(0, UiKit.dp(activity, 6), 0, UiKit.dp(activity, 14))
                    })

                    val items = hardwarePermissions()
                    val toRequest = ArrayList<String>()

                    for (item in items) {
                        val granted = Build.VERSION.SDK_INT < item.minSdk ||
                                activity.checkSelfPermission(item.perm) == PackageManager.PERMISSION_GRANTED
                        if (!granted && selectedPerms.contains(item.perm)) toRequest.add(item.perm)

                        val row = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            val p = UiKit.dp(activity, 12)
                            setPadding(p, p, p, p)
                            background = UiKit.roundedRect(UiKit.cardColor(activity), UiKit.borderColor(activity), 14, 1, activity)
                            val rlp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                            rlp.bottomMargin = UiKit.dp(activity, 8)
                            layoutParams = rlp
                        }

                        val cb = CheckBox(activity).apply {
                            isChecked = granted || selectedPerms.contains(item.perm)
                            isEnabled = !granted
                            setOnCheckedChangeListener { _, checked ->
                                if (checked) selectedPerms.add(item.perm) else selectedPerms.remove(item.perm)
                            }
                        }
                        val col = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            setPadding(UiKit.dp(activity, 6), 0, UiKit.dp(activity, 8), 0)
                        }
                        col.addView(TextView(activity).apply {
                            text = item.title
                            textSize = 13.5f
                            typeface = Typeface.DEFAULT_BOLD
                            setTextColor(if (granted) UiKit.green() else UiKit.textPrimary(activity))
                        })
                        col.addView(TextView(activity).apply {
                            text = item.desc
                            textSize = 11.5f
                            setTextColor(UiKit.textSecondary(activity))
                        })
                        val status = UiKit.badgePill(
                            activity,
                            if (granted) lp.allowed else lp.askLabel,
                            if (granted) UiKit.green() else acc
                        )
                        row.addView(cb)
                        row.addView(col)
                        row.addView(status)
                        bodyContainer.addView(row)
                    }

                    activePermRefresh = {
                        if (dialog.isShowing && step == 3) renderStep()
                    }

                    if (toRequest.isNotEmpty() && Build.VERSION.SDK_INT >= 23) {
                        val reqBtn = UiKit.neonButton(activity, "${lp.allowSelected} (${toRequest.size})", UiKit.green()) {
                            val reqNow = items.filter {
                                selectedPerms.contains(it.perm) &&
                                    (Build.VERSION.SDK_INT >= it.minSdk && activity.checkSelfPermission(it.perm) != PackageManager.PERMISSION_GRANTED)
                            }.map { it.perm }
                            if (reqNow.isNotEmpty()) {
                                activity.requestPermissions(reqNow.toTypedArray(), REQ_SETUP_PERMS)
                            }
                        }
                        val blp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        blp.topMargin = UiKit.dp(activity, 8)
                        reqBtn.layoutParams = blp
                        bodyContainer.addView(reqBtn)
                    }

                    renderFooter(true, "Finish ✓") {
                        activePermRefresh = null
                        UiKit.prefs(activity).edit().putBoolean("onboarding_done", true).apply()
                        dialog.dismiss()
                        onComplete?.run()
                    }
                }
            }
            animateContentEntrance(bodyContainer)
        }

        renderStep()
        dialog.show()
    }

    private data class PermItem(val perm: String, val title: String, val desc: String, val minSdk: Int)

    private fun hardwarePermissions(): List<PermItem> {
        val items = ArrayList<PermItem>()
        items.add(PermItem(Manifest.permission.ACCESS_FINE_LOCATION, "Location (GPS / Wi-Fi)", "Wi-Fi Channels, 5G Tower, GPS Speedometer & Skyplot", 23))
        if (Build.VERSION.SDK_INT >= 31) {
            items.add(PermItem(Manifest.permission.BLUETOOTH_SCAN, "Nearby Bluetooth", "BLE Device & Beacon Scanner", 31))
        }
        if (Build.VERSION.SDK_INT >= 33) {
            items.add(PermItem(Manifest.permission.NEARBY_WIFI_DEVICES, "Nearby Wi-Fi Devices", "Wi-Fi 6/7 Channel & Signal Analyzer", 33))
        }
        items.add(PermItem(Manifest.permission.READ_PHONE_STATE, "Phone & Dual-SIM Radio", "5G NSA/SA, LTE Bands & Live Signal dBm", 23))
        items.add(PermItem(Manifest.permission.CAMERA, "Camera & Flash", "Lens/Sensor Inspector, Loupe & Morse Flash", 23))
        items.add(PermItem(Manifest.permission.RECORD_AUDIO, "Microphone", "dB Sound Level Meter & Audio Spectrum", 23))
        if (Build.VERSION.SDK_INT >= 29) {
            items.add(PermItem(Manifest.permission.ACTIVITY_RECOGNITION, "Motion & Step Counter", "Hardware Step Counter in Motion Lab", 29))
        }
        if (Build.VERSION.SDK_INT >= 33) {
            items.add(PermItem(Manifest.permission.POST_NOTIFICATIONS, "Notifications", "Live Monitor & Charge Limit Alarm", 33))
        }
        return items
    }

    @JvmStatic
    fun appendSettingsLanguageAndPerms(activity: Activity, container: LinearLayout, onLanguageChanged: Runnable) {
        val lp = current(activity)
        val selC = selectedCountry(activity, allCountries()); val regionName = "${selC.flag} ${selC.name} • ${selC.framework}"
        val card = UiKit.card(activity, UiKit.accentPrimary(activity))
        card.addView(UiKit.cardTitle(activity, lp.langSectionTitle, UiKit.accentPrimary(activity)))
        card.addView(UiKit.kvRow(activity, "Active Language", lp.nativeName, UiKit.accentPrimary(activity)))
        card.addView(UiKit.kvRow(activity, "Legal Region", regionName))
        card.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Change Language", UiKit.accentPrimary(activity)) {
                val names = packs.map { it.nativeName }.toTypedArray()
                AlertDialog.Builder(activity)
                    .setTitle(lp.chooseLang)
                    .setItems(names) { _, which ->
                        setLang(activity, packs[which].code)
                        AppStringsKt.applyLayoutDirection(activity)
                        Toast.makeText(activity, "Language: ${packs[which].nativeName}", Toast.LENGTH_SHORT).show()
                        onLanguageChanged.run()
                    }
                    .show()
            },
            UiKit.neonButton(activity, "Welcome & Terms", UiKit.green()) {
                showWelcomeWizard(activity, onLanguageChanged)
            }
        ))
        container.addView(card)
    }
}
