package com.speclab.app.kt

import android.app.Activity
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.speclab.app.UiKit
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

object NetProLabKt {
    private val handler = Handler(Looper.getMainLooper())

    @JvmStatic
    fun buildNetProView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)

        // 1. WAKE-ON-LAN (WoL) MAGIC PACKET SENDER
        val wolCard = UiKit.card(activity, accent)
        wolCard.addView(UiKit.cardTitle(activity, "WAKE-ON-LAN (WoL) MAGIC PACKET", accent))
        val savedMac = UiKit.prefs(activity).getString("last_wol_mac", "AA:BB:CC:DD:EE:FF") ?: ""
        val macInput = makeInput(activity, "Target MAC (e.g. AA:BB:CC:DD:EE:FF)", savedMac)
        val bcastInput = makeInput(activity, "Broadcast IP (default 255.255.255.255)", "255.255.255.255")
        val wolOut = TextView(activity).apply {
            text = "Sends a 102-byte UDP Magic Packet on port 9 to wake your PC/NAS on local Wi-Fi."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        wolCard.addView(macInput)
        wolCard.addView(bcastInput)
        wolCard.addView(wolOut)
        wolCard.addView(UiKit.neonButton(activity, "Send WoL Magic Packet", accent) {
            val macStr = macInput.text.toString().trim()
            val ipStr = bcastInput.text.toString().trim().ifEmpty { "255.255.255.255" }
            sendWolPacket(activity, macStr, ipStr, wolOut)
        })
        root.addView(wolCard)

        // 2. HTTP / HTTPS & SSL CERTIFICATE INSPECTOR
        val httpCard = UiKit.card(activity, sec)
        httpCard.addView(UiKit.cardTitle(activity, "HTTP / SSL CERTIFICATE INSPECTOR", sec))
        val urlInput = makeInput(activity, "https://example.com", "https://www.google.com")
        val httpOut = TextView(activity).apply {
            text = "Tests HTTP status, response latency (ms), server header, and TLS/SSL cert expiry."
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(UiKit.textPrimary(activity))
            setPadding(0, UiKit.dp(activity, 4), 0, UiKit.dp(activity, 8))
        }
        httpCard.addView(urlInput)
        httpCard.addView(httpOut)
        httpCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Inspect GET + SSL", sec) {
                inspectHttp(urlInput.text.toString().trim(), "GET", httpOut, activity)
            },
            UiKit.neonButton(activity, "HEAD Only", accent) {
                inspectHttp(urlInput.text.toString().trim(), "HEAD", httpOut, activity)
            }
        ))
        root.addView(httpCard)

        // 3. OFFLINE IPV4 SUBNET & CIDR CALCULATOR
        val subCard = UiKit.card(activity, UiKit.green())
        subCard.addView(UiKit.cardTitle(activity, "OFFLINE IPv4 SUBNET & CIDR CALCULATOR", UiKit.green()))
        val cidrInput = makeInput(activity, "IP/CIDR (e.g. 192.168.1.10/24)", "192.168.1.10/24")
        val cidrOut = TextView(activity).apply {
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(UiKit.textPrimary(activity))
            setPadding(0, UiKit.dp(activity, 4), 0, UiKit.dp(activity, 8))
        }
        fun calcCidr() {
            val raw = cidrInput.text.toString().trim()
            val parts = raw.split("/")
            if (parts.size != 2) {
                cidrOut.text = "Use format IP/CIDR (e.g. 192.168.1.10/24)"
                cidrOut.setTextColor(UiKit.amber())
                return
            }
            val octs = parts[0].split(".").mapNotNull { it.toIntOrNull() }
            val prefix = parts[1].toIntOrNull()
            if (octs.size != 4 || octs.any { it !in 0..255 } || prefix == null || prefix !in 0..32) {
                cidrOut.text = "Invalid IPv4 address or prefix (0–32)."
                cidrOut.setTextColor(UiKit.red())
                return
            }
            val ip = ((octs[0].toLong() shl 24) or (octs[1].toLong() shl 16) or (octs[2].toLong() shl 8) or octs[3].toLong())
            val mask = if (prefix == 0) 0L else (0xFFFFFFFFL shl (32 - prefix)) and 0xFFFFFFFFL
            val wildcard = mask.inv() and 0xFFFFFFFFL
            val net = ip and mask
            val bcast = net or wildcard
            val hosts = if (prefix >= 31) (if (prefix == 32) 1L else 2L) else (bcast - net - 1L)
            val first = if (prefix >= 31) net else net + 1L
            val last = if (prefix >= 31) bcast else bcast - 1L
            cidrOut.text = buildString {
                append("Network:   ${longToIp(net)}/$prefix\n")
                append("Netmask:   ${longToIp(mask)}\n")
                append("Wildcard:  ${longToIp(wildcard)}\n")
                append("Broadcast: ${longToIp(bcast)}\n")
                append("Range:     ${longToIp(first)} – ${longToIp(last)}\n")
                append("Usable:    %,d host(s)".format(Locale.US, hosts))
            }
            cidrOut.setTextColor(UiKit.textPrimary(activity))
        }
        calcCidr()
        subCard.addView(cidrInput)
        subCard.addView(UiKit.neonButton(activity, "Calculate Subnet", UiKit.green()) { calcCidr() })
        subCard.addView(cidrOut)
        root.addView(subCard)

        return root
    }

    private fun sendWolPacket(activity: Activity, macStr: String, ipStr: String, out: TextView) {
        val hex = macStr.replace(":", "").replace("-", "").trim()
        if (hex.length != 12 || !hex.matches(Regex("[0-9a-fA-F]{12}"))) {
            out.text = "Invalid MAC format — use AA:BB:CC:DD:EE:FF"
            out.setTextColor(UiKit.red())
            return
        }
        UiKit.prefs(activity).edit().putString("last_wol_mac", macStr).apply()
        out.text = "Sending Magic Packet to $macStr via $ipStr:9..."
        Thread {
            try {
                val macBytes = ByteArray(6) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
                val packet = ByteArray(102)
                for (i in 0 until 6) packet[i] = 0xFF.toByte()
                for (i in 6 until 102 step 6) System.arraycopy(macBytes, 0, packet, i, 6)
                DatagramSocket().use { sock ->
                    sock.broadcast = true
                    val addr = InetAddress.getByName(ipStr)
                    sock.send(DatagramPacket(packet, packet.size, addr, 9))
                }
                handler.post {
                    out.text = "PASS — 102-byte WoL Magic Packet sent to $macStr ($ipStr:9)!"
                    out.setTextColor(UiKit.green())
                }
            } catch (e: Throwable) {
                handler.post {
                    out.text = "WoL failed: ${e.message}"
                    out.setTextColor(UiKit.red())
                }
            }
        }.start()
    }

    private fun inspectHttp(rawUrl: String, method: String, out: TextView, activity: Activity) {
        val fixedUrl = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) rawUrl else "https://$rawUrl"
        out.text = "Probing $method $fixedUrl..."
        out.setTextColor(UiKit.accentPrimary(activity))
        Thread {
            try {
                val t0 = System.nanoTime()
                val conn = URL(fixedUrl).openConnection() as HttpURLConnection
                conn.requestMethod = method
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.instanceFollowRedirects = true
                conn.connect()
                val code = conn.responseCode
                val msg = conn.responseMessage ?: ""
                val ms = (System.nanoTime() - t0) / 1_000_000L
                val server = conn.getHeaderField("Server") ?: "Hidden"
                val ct = conn.contentType ?: "N/A"
                val sb = StringBuilder()
                sb.append("Status:  $code $msg  (${ms} ms)\n")
                sb.append("Server:  $server\n")
                sb.append("Type:    $ct\n")
                if (conn is HttpsURLConnection) {
                    try {
                        val cert = conn.serverCertificates?.firstOrNull() as? X509Certificate
                        if (cert != null) {
                            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                            sb.append("TLS:     ${conn.cipherSuite}\n")
                            sb.append("Issuer:  ${cert.issuerX500Principal.name.take(52)}\n")
                            sb.append("Expires: ${fmt.format(cert.notAfter)}")
                        }
                    } catch (_: Throwable) {}
                }
                conn.disconnect()
                handler.post {
                    out.text = sb.toString().trim()
                    out.setTextColor(if (code in 200..399) UiKit.green() else UiKit.amber())
                }
            } catch (e: Throwable) {
                handler.post {
                    out.text = "HTTP probe error: ${e.message}"
                    out.setTextColor(UiKit.red())
                }
            }
        }.start()
    }

    private fun longToIp(v: Long): String = "${(v shr 24) and 255}.${(v shr 16) and 255}.${(v shr 8) and 255}.${v and 255}"

    private fun makeInput(activity: Activity, hintText: String, initial: String): EditText {
        return EditText(activity).apply {
            hint = hintText
            setText(initial)
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            setSingleLine(true)
            setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 8), UiKit.dp(activity, 12), UiKit.dp(activity, 8))
            background = UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 10, 1, activity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = UiKit.dp(activity, 8)
            }
        }
    }
}
