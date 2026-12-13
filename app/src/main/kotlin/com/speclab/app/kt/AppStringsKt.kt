package com.speclab.app.kt

import android.app.Activity
import android.content.Context
import android.os.Build
import android.view.View
import com.speclab.app.UiKit

object AppStringsKt {

    private fun lang(ctx: Context): String =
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
        "es" -> arrayOf("Resumen", "Todo", "CPU", "Térmico", "GPU", "Memoria", "Batería", "Pantalla", "Cámara", "Red", "Sensores", "Apps", "USB y Audio")
        "fr" -> arrayOf("Aperçu", "Tout", "CPU", "Thermique", "GPU", "Mémoire", "Batterie", "Écran", "Caméra", "Réseau", "Capteurs", "Apps", "USB & Audio")
        "de" -> arrayOf("Übersicht", "Alle Daten", "CPU", "Thermal", "GPU", "Speicher", "Akku", "Display", "Kamera", "Netzwerk", "Sensoren", "Apps", "USB & Audio")
        "ja" -> arrayOf("概要", "全スペック", "CPU", "温度", "GPU", "メモリ", "バッテリー", "画面", "カメラ", "通信", "センサー", "アプリ", "USB・音声")
        "ar" -> arrayOf("نظرة عامة", "كل المواصفات", "المعالج", "الحرارة", "الرسوميات", "الذاكرة", "البطارية", "الشاشة", "الكاميرا", "الشبكة", "المستشعرات", "التطبيقات", "USB والصوت")
        else -> arrayOf("Overview", "All Specs", "CPU", "Thermal", "GPU", "Memory", "Battery", "Display", "Camera", "Network", "Sensors", "Apps", "USB & Audio")
    }

    @JvmStatic
    fun toolFilterLabels(ctx: Context): Array<String> = when (lang(ctx)) {
        "ta" -> arrayOf("அனைத்தும் (44)", "ரூட் & சிஸ்டம்", "ஹார்டுவேர்", "நெட்வொர்க்", "கருவிகள்")
        "hi" -> arrayOf("सभी (44)", "रूट व सिस्टम", "हार्डवेयर", "नेटवर्क", "उपयोगिताएँ")
        "es" -> arrayOf("Todos (44)", "Root y Sistema", "Hardware", "Red", "Utilidades")
        "fr" -> arrayOf("Tous (44)", "Root & Système", "Matériel", "Réseau", "Utilitaires")
        "de" -> arrayOf("Alle (44)", "Root & System", "Hardware", "Netzwerk", "Werkzeuge")
        "ja" -> arrayOf("すべて (44)", "Root・システム", "ハードウェア", "ネットワーク", "ユーティリティ")
        "ar" -> arrayOf("الكل (44)", "النظام والروت", "العتاد", "الشبكة", "أدوات مساعدة")
        else -> arrayOf("All (44)", "Root & System", "Hardware", "Network", "Utilities")
    }

    @JvmStatic
    fun tr(ctx: Context, key: String): String {
        val l = lang(ctx)
        return when (key) {
            "guide" -> when (l) {
                "ta" -> "வழிகாட்டி"
                "hi" -> "गाइड"
                "es" -> "Guía"
                "fr" -> "Guide"
                "de" -> "Hilfe"
                "ja" -> "ガイド"
                "ar" -> "دليل"
                else -> "Guide"
            }
            "live_telemetry" -> when (l) {
                "ta" -> "நேரடி டெலிமெட்ரி"
                "hi" -> "लाइव टेलीमेट्री"
                "es" -> "TELEMETRÍA EN VIVO"
                "fr" -> "TÉLÉMÉTRIE EN DIRECT"
                "de" -> "LIVE-TELEMETRIE"
                "ja" -> "ライブテレメトリ"
                "ar" -> "القياس المباشر"
                else -> "LIVE TELEMETRY"
            }
            "appearance" -> when (l) {
                "ta" -> "தோற்றம் & தீம்கள்"
                "hi" -> "दिखावट और थीम"
                "es" -> "APARIENCIA Y TEMAS"
                "fr" -> "APPARENCE ET THÈMES"
                "de" -> "DESIGN & THEMEN"
                "ja" -> "外観とテーマ"
                "ar" -> "المظهر والسمات"
                else -> "APPEARANCE & THEMES"
            }
            "auto_check_updates" -> when (l) {
                "ta" -> "தானியங்கி GitHub புதுப்பிப்பு சரிபார்ப்பு"
                "hi" -> "स्वतः GitHub अपडेट जाँच"
                "es" -> "Buscar actualizaciones automáticamente"
                "fr" -> "Vérification auto des mises à jour"
                "de" -> "Automatische Update-Prüfung"
                "ja" -> "起動時に自動アップデート確認"
                "ar" -> "فحص تحديثات GitHub تلقائيًا"
                else -> "Auto-Check GitHub Updates"
            }
            "auto_check_sub" -> when (l) {
                "ta" -> "ஆப் திறக்கும்போது புதிய APK பதிப்பை தானாக நினைவூட்டும்"
                "hi" -> "ऐप खुलने पर नए APK वर्ज़न का स्वतः रिमाइंडर दिखाएँ"
                "es" -> "Recordar automáticamente cuando haya una nueva APK"
                "fr" -> "Rappeler automatiquement dès qu'une nouvelle APK sort"
                "de" -> "Beim Start automatisch an neuere APK-Versionen erinnern"
                "ja" -> "古いバージョンの場合に起動時アップデートを通知"
                "ar" -> "التذكير تلقائيًا عند توفر إصدار APK أحدث"
                else -> "Automatically remind you on launch when a newer APK is released"
            }
            "check_updates" -> when (l) {
                "ta" -> "புதுப்பிப்பு பார்"
                "hi" -> "अपडेट जाँचें"
                "es" -> "Buscar Updates"
                "fr" -> "Mises à jour"
                "de" -> "Updates prüfen"
                "ja" -> "更新を確認"
                "ar" -> "فحص التحديثات"
                else -> "Check Updates"
            }
            "upd_badge" -> when (l) {
                "ta" -> "புதுப்பிப்பு நினைவூட்டல்"
                "hi" -> "अपडेट रिमाइंडर"
                "es" -> "RECORDATORIO DE ACTUALIZACIÓN"
                "fr" -> "RAPPEL DE MISE À JOUR"
                "de" -> "UPDATE-ERINNERUNG"
                "ja" -> "アップデート通知"
                "ar" -> "تذكير بالتحديث"
                else -> "UPDATE REMINDER"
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
