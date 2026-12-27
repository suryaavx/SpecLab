package com.speclab.app.kt

import android.app.Activity
import android.app.AlertDialog
import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.util.Base64
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.UiKit
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.log2

object CryptoVaultLabKt {

    @JvmStatic
    fun buildCryptoVaultView(activity: Activity): View {
        val root = LinearLayout(activity)
        root.orientation = LinearLayout.VERTICAL

        // 1. Hardware Keystore, StrongBox & Verified Boot Auditor
        val hwCard = UiKit.card(activity, UiKit.green())
        hwCard.addView(UiKit.cardTitle(activity, "HARDWARE SECURITY & STRONGBOX AUDIT", UiKit.green()))
        val pm = activity.packageManager
        val hasStrongBox = Build.VERSION.SDK_INT >= 28 && pm.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)
        val hasBiometric = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) ||
                (Build.VERSION.SDK_INT >= 29 && pm.hasSystemFeature(PackageManager.FEATURE_FACE))
        val km = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val devSecure = Build.VERSION.SDK_INT >= 23 && (km?.isDeviceSecure == true)
        val vbState = readProp("ro.boot.verifiedbootstate").ifEmpty { "unknown" }
        val verity = readProp("ro.boot.veritymode").ifEmpty { "unknown" }

        hwCard.addView(UiKit.buttonRow(activity,
            UiKit.kpiTile(activity, "StrongBox HSM", if (hasStrongBox) "PRESENT" else "TEE Only", if (hasStrongBox) UiKit.green() else UiKit.amber()),
            UiKit.kpiTile(activity, "Verified Boot", vbState.uppercase(Locale.US), if (vbState.equals("green", true)) UiKit.green() else UiKit.amber())
        ))
        hwCard.addView(UiKit.kvRow(activity, "Lock Screen / Keyguard", if (devSecure) "Secured (PIN/Biometric)" else "Unsecured", if (devSecure) UiKit.green() else UiKit.red()))
        hwCard.addView(UiKit.kvRow(activity, "Biometric Hardware", if (hasBiometric) "Available" else "None"))
        hwCard.addView(UiKit.kvRow(activity, "DM-Verity Mode", verity))
        root.addView(hwCard)

        // 2. Offline AES-256-GCM Text Encryptor
        val aesCard = UiKit.card(activity, UiKit.accentPrimary(activity))
        aesCard.addView(UiKit.cardTitle(activity, "OFFLINE AES-256-GCM VAULT", UiKit.accentPrimary(activity)))
        val passEt = EditText(activity).apply {
            hint = "Passphrase (PBKDF2-SHA256 + AES-256-GCM)"
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            val p = UiKit.dp(activity, 10)
            setPadding(p, p, p, p)
            background = UiKit.roundedRect(UiKit.bgColor(activity), UiKit.borderColor(activity), 10, 1, activity)
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.bottomMargin = UiKit.dp(activity, 6)
            layoutParams = lp
        }
        val msgEt = EditText(activity).apply {
            hint = "Enter plaintext to encrypt OR Base64 ciphertext to decrypt..."
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            minLines = 2
            val p = UiKit.dp(activity, 10)
            setPadding(p, p, p, p)
            background = UiKit.roundedRect(UiKit.bgColor(activity), UiKit.borderColor(activity), 10, 1, activity)
        }
        val aesOut = TextView(activity).apply {
            text = "100% local encryption — nothing leaves your device."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setPadding(0, UiKit.dp(activity, 6), 0, UiKit.dp(activity, 6))
        }
        var lastAesResult = ""
        aesCard.addView(passEt)
        aesCard.addView(msgEt)
        aesCard.addView(aesOut)
        aesCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Encrypt", UiKit.green()) {
                val pw = passEt.text.toString()
                val pt = msgEt.text.toString()
                if (pw.isEmpty() || pt.isEmpty()) {
                    Toast.makeText(activity, "Enter passphrase and text", Toast.LENGTH_SHORT).show()
                    return@neonButton
                }
                try {
                    val enc = aesEncrypt(pt, pw)
                    lastAesResult = enc
                    aesOut.text = enc
                    aesOut.setTextColor(UiKit.green())
                } catch (t: Throwable) {
                    aesOut.text = "Encrypt error: ${t.message}"
                    aesOut.setTextColor(UiKit.red())
                }
            },
            UiKit.neonButton(activity, "Decrypt", UiKit.accentPrimary(activity)) {
                val pw = passEt.text.toString()
                val ct = msgEt.text.toString().trim()
                if (pw.isEmpty() || ct.isEmpty()) {
                    Toast.makeText(activity, "Enter passphrase and Base64 ciphertext", Toast.LENGTH_SHORT).show()
                    return@neonButton
                }
                try {
                    val dec = aesDecrypt(ct, pw)
                    lastAesResult = dec
                    aesOut.text = dec
                    aesOut.setTextColor(UiKit.accentPrimary(activity))
                } catch (_: Throwable) {
                    aesOut.text = "Decryption failed (wrong passphrase or corrupted ciphertext)"
                    aesOut.setTextColor(UiKit.red())
                }
            },
            UiKit.neonButton(activity, "Copy", UiKit.amber()) {
                if (lastAesResult.isNotEmpty()) {
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("SpecLab Vault", lastAesResult))
                    Toast.makeText(activity, "Copied!", Toast.LENGTH_SHORT).show()
                }
            }
        ))
        root.addView(aesCard)

        // 3. CSPRNG Password Generator & Entropy Analyzer
        val pwdCard = UiKit.card(activity, UiKit.amber())
        pwdCard.addView(UiKit.cardTitle(activity, "PASSWORD GENERATOR & ENTROPY", UiKit.amber()))
        val pwdTv = TextView(activity).apply {
            textSize = 14f
            typeface = Typeface.MONOSPACE
            setTextColor(UiKit.green())
            setPadding(0, 0, 0, UiKit.dp(activity, 4))
        }
        val entTv = TextView(activity).apply {
            textSize = 11.5f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        var currentPwd = ""
        fun genPwd(len: Int) {
            val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#\$%^&*-_=+"
            val rng = SecureRandom()
            val sb = StringBuilder(len)
            for (i in 0 until len) sb.append(chars[rng.nextInt(chars.length)])
            currentPwd = sb.toString()
            val bits = len * log2(chars.length.toDouble())
            pwdTv.text = currentPwd
            entTv.text = String.format(Locale.US, "Length: %d chars  •  Entropy: %.1f bits (%s)",
                len, bits, if (bits >= 100) "Very Strong (100+ bit)" else if (bits >= 72) "Very Strong" else "Good")
        }
        genPwd(16)
        pwdCard.addView(pwdTv)
        pwdCard.addView(entTv)
        pwdCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "12 ch", UiKit.accentPrimary(activity)) { genPwd(12) },
            UiKit.neonButton(activity, "16 ch", UiKit.green()) { genPwd(16) },
            UiKit.neonButton(activity, "24 ch", UiKit.amber()) { genPwd(24) },
            UiKit.neonButton(activity, "Copy", UiKit.accentSecondary(activity)) {
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Password", currentPwd))
                Toast.makeText(activity, "Password copied!", Toast.LENGTH_SHORT).show()
            }
        ))
        root.addView(pwdCard)

        // 4. App Signing Certificate Inspector
        val certCard = UiKit.card(activity, UiKit.accentSecondary(activity))
        certCard.addView(UiKit.cardTitle(activity, "APP SIGNING CERTIFICATE INSPECTOR", UiKit.accentSecondary(activity)))
        certCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Inspect Installed App Certs", UiKit.accentSecondary(activity)) {
                showAppCertPicker(activity)
            }
        ))
        root.addView(certCard)

        return root
    }

    private fun showAppCertPicker(activity: Activity) {
        val pm = activity.packageManager
        val apps = pm.getInstalledApplications(0)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
            .sortedBy { pm.getApplicationLabel(it).toString().lowercase(Locale.US) }
        val names = apps.map { "${pm.getApplicationLabel(it)} (${it.packageName})" }.toTypedArray()
        UiKit.dialogBuilder(activity)
            .setTitle("Select App to Inspect Signature")
            .setItems(names) { _, which ->
                val app = apps[which]
                val info = inspectAppSignature(pm, app)
                UiKit.dialogBuilder(activity)
                    .setTitle(pm.getApplicationLabel(app))
                    .setMessage(info)
                    .setPositiveButton("Copy") { _, _ ->
                        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("App Cert", info))
                        Toast.makeText(activity, "Certificate details copied!", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("Close", null)
                    .show()
            }
            .show()
    }

    @Suppress("DEPRECATION")
    private fun inspectAppSignature(pm: PackageManager, app: ApplicationInfo): String {
        val sb = StringBuilder()
        sb.append("Package: ").append(app.packageName).append('\n')
        sb.append("Target SDK: API ").append(app.targetSdkVersion).append('\n')
        val dbg = (app.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        sb.append("Debuggable: ").append(if (dbg) "YES (Warning!)" else "No (Release)").append('\n')
        try {
            val pi = if (Build.VERSION.SDK_INT >= 28) {
                pm.getPackageInfo(app.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                pm.getPackageInfo(app.packageName, PackageManager.GET_SIGNATURES)
            }
            val sigs = if (Build.VERSION.SDK_INT >= 28) pi.signingInfo?.apkContentsSigners else pi.signatures
            if (sigs != null && sigs.isNotEmpty()) {
                val sha = MessageDigest.getInstance("SHA-256").digest(sigs[0].toByteArray())
                val hex = sha.joinToString(":") { String.format(Locale.US, "%02X", it) }
                sb.append("\nSHA-256 Signing Cert:\n").append(hex)
            }
        } catch (t: Throwable) {
            sb.append("Cert error: ").append(t.message)
        }
        return sb.toString()
    }

    private fun aesEncrypt(plainText: String, password: String): String {
        val rng = SecureRandom()
        val salt = ByteArray(16).also { rng.nextBytes(it) }
        val iv = ByteArray(12).also { rng.nextBytes(it) }
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ct = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val out = ByteArray(salt.size + iv.size + ct.size)
        System.arraycopy(salt, 0, out, 0, salt.size)
        System.arraycopy(iv, 0, out, salt.size, iv.size)
        System.arraycopy(ct, 0, out, salt.size + iv.size, ct.size)
        return Base64.encodeToString(out, Base64.NO_WRAP)
    }

    private fun aesDecrypt(b64: String, password: String): String {
        val raw = Base64.decode(b64, Base64.DEFAULT)
        require(raw.size > 28) { "Invalid ciphertext" }
        val salt = raw.copyOfRange(0, 16)
        val iv = raw.copyOfRange(16, 28)
        val ct = raw.copyOfRange(28, raw.size)
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, 65536, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    private fun readProp(prop: String): String {
        return try {
            val c = Class.forName("android.os.SystemProperties")
            val m = c.getMethod("get", String::class.java, String::class.java)
            (m.invoke(null, prop, "") as? String) ?: ""
        } catch (_: Throwable) { "" }
    }
}
