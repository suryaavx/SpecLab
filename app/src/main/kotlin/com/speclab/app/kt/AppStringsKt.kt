package com.speclab.app.kt

import android.app.Activity
import android.content.Context
import android.os.Build
import android.view.View
import com.speclab.app.UiKit

object AppStringsKt {

    @JvmStatic
    fun lang(ctx: Context): String =
        UiKit.prefs(ctx).getString("app_lang", "en") ?: "en"

    @JvmStatic
    fun applyLayoutDirection(activity: Activity) {
        if (Build.VERSION.SDK_INT >= 17) {
            val dir = if (lang(activity) == "ar") View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            try {
                activity.window?.decorView?.layoutDirection = dir
            } catch (_: Throwable) {}
        }
    }

    @JvmStatic
    fun infoSubTabs(ctx: Context): Array<String> = when (lang(ctx)) {
        "ta" -> arrayOf("கண்ணோட்டம்", "அனைத்தும்", "CPU", "வெப்பம்", "GPU", "நினைவகம்", "பேட்டரி", "திரை", "கேமரா", "நெட்வொர்க்", "சென்சார்", "ஆப்ஸ்", "USB & ஆடியோ")
        "hi" -> arrayOf("सारांश", "सभी स्पेक्स", "CPU", "थर्मल", "GPU", "मेमोरी", "बैटरी", "डिस्प्ले", "कैमरा", "नेटवर्क", "सेंसर", "ऐप्स", "USB व ऑडियो")
        "te" -> arrayOf("అవలోకనం", "అన్నీ", "CPU", "థర్మల్", "GPU", "మెమరీ", "బ్యాటరీ", "డిస్ప్లే", "కెమెరా", "నెట్‌వర్క్", "సెన్సార్లు", "యాప్స్", "USB & ఆడియో")
        "kn" -> arrayOf("ಅವಲೋಕನ", "ಎಲ್ಲಾ", "CPU", "ತಾಪಮಾನ", "GPU", "ಮೆಮೊರಿ", "ಬ್ಯಾಟರಿ", "ಡಿಸ್‌ಪ್ಲೇ", "ಕ್ಯಾಮೆರಾ", "ನೆಟ್‌ವರ್ಕ್", "ಸೆನ್ಸರ್", "ಆ್ಯಪ್ಸ್", "USB & ಆಡಿಯೊ")
        "ml" -> arrayOf("അവലോകനം", "എല്ലാം", "CPU", "താപം", "GPU", "മെമ്മറി", "ബാറ്ററി", "ഡിസ്പ്ലേ", "ക്യാമറ", "നെറ്റ്‌വർക്ക്", "സെൻസറുകൾ", "ആപ്പുകൾ", "USB & ഓഡിയോ")
        "bn" -> arrayOf("সারসংক্ষেপ", "সব স্পেকস", "CPU", "থার্মাল", "GPU", "মেমরি", "ব্যাটারি", "ডিসপ্লে", "ক্যামেরা", "নেটওয়ার্ক", "সেন্সর", "অ্যাপস", "USB ও অডিও")
        "mr" -> arrayOf("आढावा", "सर्व", "CPU", "थर्मल", "GPU", "मेमरी", "बॅटरी", "डिस्प्ले", "कॅमेरा", "नेटवर्क", "सेन्सर", "अ‍ॅप्स", "USB व ऑडिओ")
        "es" -> arrayOf("Resumen", "Todo", "CPU", "Térmico", "GPU", "Memoria", "Batería", "Pantalla", "Cámara", "Red", "Sensores", "Apps", "USB y Audio")
        "fr" -> arrayOf("Aperçu", "Tout", "CPU", "Thermique", "GPU", "Mémoire", "Batterie", "Écran", "Caméra", "Réseau", "Capteurs", "Apps", "USB & Audio")
        "de" -> arrayOf("Übersicht", "Alle", "CPU", "Thermal", "GPU", "Speicher", "Akku", "Display", "Kamera", "Netzwerk", "Sensoren", "Apps", "USB & Audio")
        "pt" -> arrayOf("Resumo", "Tudo", "CPU", "Térmico", "GPU", "Memória", "Bateria", "Tela", "Câmera", "Rede", "Sensores", "Apps", "USB e Áudio")
        "it" -> arrayOf("Panoramica", "Tutto", "CPU", "Termico", "GPU", "Memoria", "Batteria", "Schermo", "Fotocamera", "Rete", "Sensori", "App", "USB e Audio")
        "ru" -> arrayOf("Обзор", "Всё", "CPU", "Нагрев", "GPU", "Память", "Батарея", "Экран", "Камера", "Сеть", "Датчики", "Прилож.", "USB и Аудио")
        "ja" -> arrayOf("概要", "全スペック", "CPU", "温度", "GPU", "メモリ", "バッテリー", "画面", "カメラ", "通信", "センサー", "アプリ", "USB・音声")
        "ko" -> arrayOf("개요", "전체", "CPU", "온도", "GPU", "메모리", "배터리", "화면", "카메라", "네트워크", "센서", "앱", "USB·오디오")
        "zh" -> arrayOf("概览", "全部", "CPU", "温度", "GPU", "内存", "电池", "屏幕", "相机", "网络", "传感器", "应用", "USB与音频")
        "ar" -> arrayOf("نظرة عامة", "الكل", "المعالج", "الحرارة", "الرسوميات", "الذاكرة", "البطارية", "الشاشة", "الكاميرا", "الشبكة", "المستشعرات", "التطبيقات", "USB والصوت")
        else -> arrayOf("Overview", "All Specs", "CPU", "Thermal", "GPU", "Memory", "Battery", "Display", "Camera", "Network", "Sensors", "Apps", "USB & Audio")
    }

    @JvmStatic
    fun toolFilterLabels(ctx: Context): Array<String> = when (lang(ctx)) {
        "ta" -> arrayOf("அனைத்தும் (45)", "ரூட் & சிஸ்டம்", "ஹார்டுவேர்", "நெட்வொர்க்", "கருவிகள்")
        "hi" -> arrayOf("सभी (45)", "रूट व सिस्टम", "हार्डवेयर", "नेटवर्क", "उपयोगिताएँ")
        "te" -> arrayOf("అన్నీ (45)", "రూట్ & సిస్టమ్", "హార్డ్‌వేర్", "నెట్‌వర్క్", "టూల్స్")
        "kn" -> arrayOf("ಎಲ್ಲಾ (45)", "ರೂಟ್ & ಸಿಸ್ಟಮ್", "ಹಾರ್ಡ್‌ವೇರ್", "ನೆಟ್‌ವರ್ಕ್", "ಸಾಧನಗಳು")
        "ml" -> arrayOf("എല്ലാം (45)", "റൂട്ട് & സിസ്റ്റം", "ഹാർഡ്‌വെയർ", "നെറ്റ്‌വർക്ക്", "ടൂളുകൾ")
        "bn" -> arrayOf("সব (45)", "রুট ও সিস্টেম", "হার্ডওয়্যার", "নেটওয়ার্ক", "টুলস")
        "mr" -> arrayOf("सर्व (45)", "रूट व सिस्टीम", "हार्डवेअर", "नेटवर्क", "साधने")
        "es" -> arrayOf("Todos (45)", "Root y Sistema", "Hardware", "Red", "Utilidades")
        "fr" -> arrayOf("Tous (45)", "Root & Système", "Matériel", "Réseau", "Utilitaires")
        "de" -> arrayOf("Alle (45)", "Root & System", "Hardware", "Netzwerk", "Werkzeuge")
        "pt" -> arrayOf("Todos (45)", "Root e Sistema", "Hardware", "Rede", "Utilitários")
        "it" -> arrayOf("Tutti (45)", "Root e Sistema", "Hardware", "Rete", "Utilità")
        "ru" -> arrayOf("Все (45)", "Root и Система", "Железо", "Сеть", "Утилиты")
        "ja" -> arrayOf("すべて (45)", "Root・システム", "ハードウェア", "ネットワーク", "ユーティリティ")
        "ko" -> arrayOf("전체 (45)", "루트·시스템", "하드웨어", "네트워크", "유틸리티")
        "zh" -> arrayOf("全部 (45)", "Root与系统", "硬件", "网络", "实用工具")
        "ar" -> arrayOf("الكل (45)", "النظام والروت", "العتاد", "الشبكة", "أدوات")
        else -> arrayOf("All (45)", "Root & System", "Hardware", "Network", "Utilities")
    }

    @JvmStatic
    fun tr(ctx: Context, key: String): String {
        val l = lang(ctx)
        return when (key) {
            "guide" -> when (l) {
                "ta" -> "வழிகாட்டி"; "hi" -> "गाइड"; "te" -> "గైడ్"; "kn" -> "ಮಾರ್ಗದರ್ಶಿ"; "ml" -> "ഗൈഡ്"
                "bn" -> "গাইড"; "mr" -> "मार्गदर्शक"; "es" -> "Guía"; "fr" -> "Guide"; "de" -> "Hilfe"
                "pt" -> "Guia"; "it" -> "Guida"; "ru" -> "Справка"; "ja" -> "ガイド"; "ko" -> "가이드"
                "zh" -> "指南"; "ar" -> "دليل"; else -> "Guide"
            }
            "live_telemetry" -> when (l) {
                "ta" -> "நேரடி டெலிமெட்ரி"; "hi" -> "लाइव टेलीमेट्री"; "te" -> "లైవ్ టెలిమెట్రీ"; "kn" -> "ಲೈವ್ ಟೆಲಿಮೆಟ್ರಿ"; "ml" -> "ലൈവ് ടെലിമെട്രി"
                "bn" -> "লাইভ টেলিমেট্রি"; "mr" -> "लाइव्ह टेलीमेट्री"; "es" -> "TELEMETRÍA EN VIVO"; "fr" -> "TÉLÉMÉTRIE EN DIRECT"; "de" -> "LIVE-TELEMETRIE"
                "pt" -> "TELEMETRIA AO VIVO"; "it" -> "TELEMETRIA LIVE"; "ru" -> "ТЕЛЕМЕТРИЯ"; "ja" -> "ライブテレメトリ"; "ko" -> "실시간 텔레메트리"
                "zh" -> "实时遥测"; "ar" -> "القياس المباشر"; else -> "LIVE TELEMETRY"
            }
            "appearance" -> when (l) {
                "ta" -> "தோற்றம் & தீம்கள்"; "hi" -> "दिखावट और थीम"; "te" -> "రూపం & థీమ్స్"; "kn" -> "ವಿನ್ಯಾಸ & ಥೀಮ್"; "ml" -> "രൂപവും തീമും"
                "bn" -> "থিম ও ডিজাইন"; "mr" -> "देखावा आणि थीम"; "es" -> "APARIENCIA Y TEMAS"; "fr" -> "APPARENCE ET THÈMES"; "de" -> "DESIGN & THEMEN"
                "pt" -> "APARÊNCIA E TEMAS"; "it" -> "ASPETTO E TEMI"; "ru" -> "ВНЕШНИЙ ВИД"; "ja" -> "外観とテーマ"; "ko" -> "외관 및 테마"
                "zh" -> "外观与主题"; "ar" -> "المظهر والسمات"; else -> "APPEARANCE & THEMES"
            }
            "lang_region" -> when (l) {
                "ta" -> "மொழி & நாடு"; "hi" -> "भाषा और देश"; "te" -> "భాష & దేశం"; "kn" -> "ಭಾಷೆ & ದೇಶ"; "ml" -> "ഭാഷയും രാജ്യവും"
                "bn" -> "ভাষা ও দেশ"; "mr" -> "भाषा आणि देश"; "es" -> "IDIOMA Y REGIÓN"; "fr" -> "LANGUE ET RÉGION"; "de" -> "SPRACHE & REGION"
                "pt" -> "IDIOMA E REGIÃO"; "it" -> "LINGUA E REGIONE"; "ru" -> "ЯЗЫК И РЕГИОН"; "ja" -> "言語と地域"; "ko" -> "언어 및 지역"
                "zh" -> "语言与地区"; "ar" -> "اللغة والمنطقة"; else -> "LANGUAGE & REGION"
            }
            "language" -> when (l) {
                "ta" -> "மொழி"; "hi" -> "भाषा"; "te" -> "భాష"; "kn" -> "ಭಾಷೆ"; "ml" -> "ഭാഷ"
                "bn" -> "ভাষা"; "mr" -> "भाषा"; "es" -> "Idioma"; "fr" -> "Langue"; "de" -> "Sprache"
                "pt" -> "Idioma"; "it" -> "Lingua"; "ru" -> "Язык"; "ja" -> "言語"; "ko" -> "언어"
                "zh" -> "语言"; "ar" -> "اللغة"; else -> "Language"
            }
            "country" -> when (l) {
                "ta" -> "நாடு"; "hi" -> "देश"; "te" -> "దేశం"; "kn" -> "ದೇಶ"; "ml" -> "രാജ്യം"
                "bn" -> "দেশ"; "mr" -> "देश"; "es" -> "País"; "fr" -> "Pays"; "de" -> "Land"
                "pt" -> "País"; "it" -> "Paese"; "ru" -> "Страна"; "ja" -> "国・地域"; "ko" -> "국가"
                "zh" -> "国家/地区"; "ar" -> "الدولة"; else -> "Country"
            }
            "display_behavior" -> when (l) {
                "ta" -> "திரை & செயல்பாடு"; "hi" -> "डिस्प्ले और व्यवहार"; "te" -> "డిస్ప్లే & ప్రవర్తన"; "kn" -> "ಡಿಸ್‌ಪ್ಲೇ & ವರ್ತನೆ"; "ml" -> "ഡിസ്പ്ലേ & പെരുമാറ്റം"
                "bn" -> "ডিসপ্লে ও আচরণ"; "mr" -> "डिस्प्ले आणि वर्तन"; "es" -> "PANTALLA Y COMPORTAMIENTO"; "fr" -> "AFFICHAGE ET COMPORTEMENT"; "de" -> "ANZEIGE & VERHALTEN"
                "pt" -> "TELA E COMPORTAMENTO"; "it" -> "SCHERMO E COMPORTAMENTO"; "ru" -> "ЭКРАН И ПОВЕДЕНИЕ"; "ja" -> "表示と動作"; "ko" -> "화면 및 동작"
                "zh" -> "显示与行为"; "ar" -> "العرض والسلوك"; else -> "DISPLAY & BEHAVIOR"
            }
            "home_layout" -> when (l) {
                "ta" -> "முகப்பு அமைப்பு"; "hi" -> "होम डैशबोर्ड लेआउट"; "te" -> "హోమ్ లేఅవుట్"; "kn" -> "ಹೋಮ್ ವಿನ್ಯಾಸ"; "ml" -> "ഹോം ലേഔട്ട്"
                "bn" -> "হোম লেআউট"; "mr" -> "होम लेआउट"; "es" -> "DISEÑO DE INICIO"; "fr" -> "DISPOSITION ACCUEIL"; "de" -> "STARTSEITE"
                "pt" -> "LAYOUT INICIAL"; "it" -> "LAYOUT HOME"; "ru" -> "ГЛАВНЫЙ ЭКРАН"; "ja" -> "ホーム画面レイアウト"; "ko" -> "홈 화면 구성"
                "zh" -> "主页布局"; "ar" -> "تخطيط الرئيسية"; else -> "HOME DASHBOARD LAYOUT"
            }
            "privacy_about" -> when (l) {
                "ta" -> "தனியுரிமை & விவரம்"; "hi" -> "गोपनीयता और जानकारी"; "te" -> "గోప్యత & గురించి"; "kn" -> "ಗೌಪ್ಯತೆ & ಮಾಹಿತಿ"; "ml" -> "സ്വകാര്യത & വിവരം"
                "bn" -> "গোপনীয়তা ও তথ্য"; "mr" -> "गोपनीयता आणि माहिती"; "es" -> "PRIVACIDAD E INFO"; "fr" -> "CONFIDENTIALITÉ ET À PROPOS"; "de" -> "DATENSCHUTZ & INFO"
                "pt" -> "PRIVACIDADE E SOBRE"; "it" -> "PRIVACY E INFO"; "ru" -> "КОНФИДЕНЦИАЛЬНОСТЬ"; "ja" -> "プライバシーと情報"; "ko" -> "개인정보 및 정보"
                "zh" -> "隐私与关于"; "ar" -> "الخصوصية وحول التطبيق"; else -> "PRIVACY, DATA & ABOUT"
            }
            "auto_check_updates" -> when (l) {
                "ta" -> "தானியங்கி புதுப்பிப்பு சரிபார்ப்பு"; "hi" -> "स्वतः अपडेट जाँच"; "te" -> "ఆటో అప్‌డేట్ చెక్"; "kn" -> "ಸ್ವಯಂ ಅಪ್‌ಡೇಟ್ ಪರಿಶೀಲನೆ"; "ml" -> "ഓട്ടോ അപ്‌ഡേറ്റ് പരിശോധന"
                "bn" -> "অটো আপডেট চেক"; "mr" -> "स्वयं अपडेट तपासणी"; "es" -> "Buscar actualizaciones automáticamente"; "fr" -> "Vérification auto des mises à jour"; "de" -> "Automatische Update-Prüfung"
                "pt" -> "Verificar atualizações automaticamente"; "it" -> "Controllo automatico aggiornamenti"; "ru" -> "Автопроверка обновлений"; "ja" -> "自動アップデート確認"; "ko" -> "자동 업데이트 확인"
                "zh" -> "自动检查更新"; "ar" -> "فحص التحديثات تلقائيًا"; else -> "Auto-Check Updates"
            }
            "auto_check_sub" -> when (l) {
                "ta" -> "புதிய பதிப்பு வெளியிடப்பட்டால் அறிவிக்கும்"; "hi" -> "नया वर्ज़न आने पर सूचित करें"; "te" -> "కొత్త వెర్షన్ వచ్చినప్పుడు తెలియజేయండి"
                "kn" -> "ಹೊಸ ಆವೃತ್ತಿ ಬಂದಾಗ ತಿಳಿಸಿ"; "ml" -> "പുതിയ പതിപ്പ് വരുമ്പോൾ അറിയിക്കുക"; "bn" -> "নতুন ভার্সন এলে জানান"
                "mr" -> "नवीन आवृत्ती आल्यावर कळवा"; "es" -> "Avisar cuando haya una nueva versión"; "fr" -> "Notifier dès qu'une nouvelle version sort"
                "de" -> "Bei neuer Version benachrichtigen"; "pt" -> "Avisar quando houver nova versão"; "it" -> "Avvisa quando esce una nuova versione"
                "ru" -> "Уведомлять о новых версиях"; "ja" -> "新しいリリースがある場合に通知"; "ko" -> "새 버전 출시 시 알림"
                "zh" -> "有新版本发布时提醒"; "ar" -> "إشعار عند توفر إصدار جديد"; else -> "Notify on launch when a newer release is available"
            }
            "check_updates" -> when (l) {
                "ta" -> "புதுப்பிப்பு பார்"; "hi" -> "अपडेट जाँचें"; "te" -> "అప్‌డేట్ చెక్"; "kn" -> "ಅಪ್‌ಡೇಟ್"; "ml" -> "അപ്‌ഡേറ്റ്"
                "bn" -> "আপডেট"; "mr" -> "अपडेट"; "es" -> "Buscar Updates"; "fr" -> "Mises à jour"; "de" -> "Updates prüfen"
                "pt" -> "Atualizações"; "it" -> "Aggiornamenti"; "ru" -> "Обновления"; "ja" -> "更新を確認"; "ko" -> "업데이트 확인"
                "zh" -> "检查更新"; "ar" -> "فحص التحديثات"; else -> "Check Updates"
            }
            "upd_badge" -> when (l) {
                "ta" -> "புதுப்பிப்பு உள்ளது"; "hi" -> "अपडेट उपलब्ध"; "te" -> "అప్‌డేట్ ఉంది"; "kn" -> "ಅಪ್‌ಡೇಟ್ ಲಭ್ಯ"; "ml" -> "അപ്‌ഡേറ്റ് ലഭ്യം"
                "bn" -> "আপডেট উপলব্ধ"; "mr" -> "अपडेट उपलब्ध"; "es" -> "ACTUALIZACIÓN"; "fr" -> "MISE À JOUR"; "de" -> "UPDATE VERFÜGBAR"
                "pt" -> "ATUALIZAÇÃO"; "it" -> "AGGIORNAMENTO"; "ru" -> "ОБНОВЛЕНИЕ"; "ja" -> "アップデート"; "ko" -> "업데이트 알림"
                "zh" -> "发现更新"; "ar" -> "تحديث متاح"; else -> "UPDATE AVAILABLE"
            }
            "upd_banner" -> when (l) {
                "ta" -> "புதிய பதிப்பு வெளியிடப்பட்டுள்ளது"; "hi" -> "नया वर्ज़न उपलब्ध है"; "es" -> "Nueva versión disponible"
                "fr" -> "Nouvelle version disponible"; "de" -> "Neue Version verfügbar"; "ja" -> "新しいバージョンがあります"
                "zh" -> "有新版本可用"; "ar" -> "يتوفر إصدار جديد"; else -> "New release available"
            }
            "upd_now" -> when (l) {
                "ta" -> "புதுப்பி"; "hi" -> "अपडेट"; "es" -> "Actualizar"; "fr" -> "Mettre à jour"; "de" -> "Update"
                "ja" -> "更新"; "zh" -> "更新"; "ar" -> "تحديث"; else -> "Update"
            }
            "upd_title" -> when (l) {
                "ta" -> "புதிய பதிப்பு கிடைக்கிறது"
                "hi" -> "नया वर्ज़न उपलब्ध है"
                "es" -> "Nueva versión disponible"
                "fr" -> "Nouvelle version disponible"
                "de" -> "Neue Version verfügbar"
                "ja" -> "新しいバージョンがあります"
                "ar" -> "يتوفر إصدار جديد"
                else -> "New Version Available"
            }
            "upd_sub" -> when (l) {
                "ta" -> "நீங்கள் பழைய SpecLab பதிப்பைப் பயன்படுத்துகிறீர்கள். புதிய கருவிகள் மற்றும் திருத்தங்களுக்கு இப்போதே புதுப்பிக்கவும்."
                "hi" -> "आप SpecLab का पुराना वर्ज़न उपयोग कर रहे हैं। नए टूल्स और सुधारों के लिए अभी अपडेट करें।"
                "es" -> "Estás usando una versión anterior de SpecLab. Actualiza ahora para obtener las últimas herramientas y mejoras."
                "fr" -> "Vous utilisez une ancienne version de SpecLab. Mettez à jour pour profiter des derniers outils et correctifs."
                "de" -> "Du nutzt eine ältere Version von SpecLab. Aktualisiere jetzt für neue Tools und Verbesserungen."
                "ja" -> "古いバージョンの SpecLab を使用しています。最新のツールと修正を利用するためにアップデートしてください。"
                "ar" -> "أنت تستخدم إصدارًا أقدم من SpecLab. حدّث الآن للحصول على أحدث الأدوات والإصلاحات."
                else -> "You're running an older version of SpecLab. Update now for the latest tools, chip database, and fixes."
            }
            "upd_installed" -> when (l) {
                "ta" -> "நிறுவப்பட்டது"
                "hi" -> "इंस्टॉल किया गया"
                "es" -> "Instalada"
                "fr" -> "Installée"
                "de" -> "Installiert"
                "ja" -> "現在"
                "ar" -> "المثبّت"
                else -> "Installed"
            }
            "upd_latest" -> when (l) {
                "ta" -> "புதியது"
                "hi" -> "नवीनतम"
                "es" -> "Última"
                "fr" -> "Dernière"
                "de" -> "Aktuell"
                "ja" -> "最新"
                "ar" -> "الأحدث"
                else -> "Latest"
            }
            "upd_download_btn" -> when (l) {
                "ta" -> "பதிவிறக்கி இப்போதே புதுப்பி"
                "hi" -> "डाउनलोड करें और अभी अपडेट करें"
                "es" -> "Descargar y actualizar ahora"
                "fr" -> "Télécharger et mettre à jour"
                "de" -> "Jetzt herunterladen & updaten"
                "ja" -> "ダウンロードして今すぐ更新"
                "ar" -> "تنزيل وتحديث الآن"
                else -> "Download & Update Now"
            }
            "upd_open_gh" -> when (l) {
                "ta" -> "GitHub-இல் திற"
                "hi" -> "GitHub रिलीज़ खोलें"
                "es" -> "Abrir en GitHub"
                "fr" -> "Ouvrir sur GitHub"
                "de" -> "Auf GitHub öffnen"
                "ja" -> "GitHub リリースを開く"
                "ar" -> "فتح على GitHub"
                else -> "Open GitHub Release"
            }
            "upd_rel_page" -> when (l) {
                "ta" -> "வெளியீட்டு பக்கம்"
                "hi" -> "रिलीज़ पेज"
                "es" -> "Ver notas"
                "fr" -> "Notes de version"
                "de" -> "Release-Seite"
                "ja" -> "リリースページ"
                "ar" -> "صفحة الإصدار"
                else -> "Release Page"
            }
            "upd_remind_later" -> when (l) {
                "ta" -> "பின்னர் நினைவூட்டு"
                "hi" -> "अगली बार याद दिलाएँ"
                "es" -> "Recordar luego"
                "fr" -> "Me le rappeler"
                "de" -> "Später erinnern"
                "ja" -> "次回また通知"
                "ar" -> "تذكيري لاحقًا"
                else -> "Remind Me Next Time"
            }
            "upd_btn_short" -> when (l) {
                "ta" -> "புதுப்பி ▸"
                "hi" -> "अपडेट ▸"
                "es" -> "Actualizar ▸"
                "fr" -> "Maj ▸"
                "de" -> "Update ▸"
                "ja" -> "更新 ▸"
                "ar" -> "تحديث ◂"
                else -> "Update ▸"
            }
            "upd_banner_prefix" -> when (l) {
                "ta" -> "புதிய பதிப்பு கிடைக்கிறது: "
                "hi" -> "नया अपडेट उपलब्ध: "
                "es" -> "Actualización disponible: "
                "fr" -> "Mise à jour disponible : "
                "de" -> "Neues Update verfügbar: "
                "ja" -> "アップデート可能: "
                "ar" -> "تحديث جديد متاح: "
                else -> "New update available: "
            }
            "upd_checking" -> when (l) {
                "ta" -> "GitHub வெளியீடுகளைச் சரிபார்க்கிறது..."
                "hi" -> "GitHub रिलीज़ जाँच रहा है..."
                "es" -> "Comprobando GitHub Releases..."
                "fr" -> "Vérification des sorties GitHub..."
                "de" -> "Prüfe GitHub Releases..."
                "ja" -> "GitHub リリースを確認中..."
                "ar" -> "جارٍ فحص إصدارات GitHub..."
                else -> "Checking GitHub Releases..."
            }
            "upd_uptodate_title" -> when (l) {
                "ta" -> "SpecLab புதுப்பித்த நிலையில் உள்ளது"
                "hi" -> "SpecLab अप टू डेट है"
                "es" -> "SpecLab está actualizado"
                "fr" -> "SpecLab est à jour"
                "de" -> "SpecLab ist aktuell"
                "ja" -> "SpecLab は最新です"
                "ar" -> "SpecLab محدّث بالكامل"
                else -> "SpecLab is Up to Date"
            }
            else -> key
        }
    }
}
