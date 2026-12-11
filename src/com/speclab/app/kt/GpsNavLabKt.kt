package com.speclab.app.kt

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.UiKit
import java.util.Locale
import kotlin.math.abs

object GpsNavLabKt {

    private var locMgr: LocationManager? = null
    private var listener: LocationListener? = null
    private var lastLoc: Location? = null
    private var peakKmh = 0.0
    private var tripMeters = 0.0
    private var accelStartMs = 0L
    private var time0to60 = -1.0
    private var time0to100 = -1.0

    @JvmStatic
    fun stopAll() {
        try {
            listener?.let { locMgr?.removeUpdates(it) }
        } catch (_: Throwable) {}
        listener = null
    }

    @SuppressLint("MissingPermission")
    @JvmStatic
    fun buildGpsNavView(activity: Activity): View {
        stopAll()
        val root = LinearLayout(activity)
        root.orientation = LinearLayout.VERTICAL

        val hasPerm = Build.VERSION.SDK_INT < 23 ||
                activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

        // 1. Live GPS Speedometer & 0-60 / 0-100 Timer
        val spdCard = UiKit.card(activity, UiKit.green())
        spdCard.addView(UiKit.cardTitle(activity, "GPS SPEEDOMETER & TRIP COMPUTER", UiKit.green()))

        val bigSpeed = TextView(activity).apply {
            text = "0.0 km/h"
            textSize = 32f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(UiKit.green())
        }
        val subSpeed = TextView(activity).apply {
            text = if (hasPerm) "Acquiring GPS fix... step near a window or outdoors for live speed."
            else "Location permission required for live GPS speedometer."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, UiKit.dp(activity, 4), 0, UiKit.dp(activity, 8))
        }
        spdCard.addView(bigSpeed)
        spdCard.addView(subSpeed)

        val statsTv = TextView(activity).apply {
            text = "Peak: 0.0 km/h  •  Trip: 0.00 km\n0→60 km/h: --  •  0→100 km/h: --"
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(UiKit.textPrimary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        spdCard.addView(statsTv)

        // 2. Parked-Car / Waypoint Finder & Coordinate Converter
        val wpCard = UiKit.card(activity, UiKit.accentPrimary(activity))
        wpCard.addView(UiKit.cardTitle(activity, "WAYPOINT FINDER & COORDINATES", UiKit.accentPrimary(activity)))
        val coordTv = TextView(activity).apply {
            text = "Current Fix: Waiting for GPS..."
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextColor(UiKit.textPrimary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 6))
        }
        val pinTv = TextView(activity).apply {
            text = formatSavedPin(activity, null)
            textSize = 12f
            setTextColor(UiKit.amber())
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        wpCard.addView(coordTv)
        wpCard.addView(pinTv)

        fun updateUi(loc: Location) {
            val prev = lastLoc
            if (prev != null && loc.accuracy < 35f) {
                val d = prev.distanceTo(loc).toDouble()
                if (d in 1.5..500.0) tripMeters += d
            }
            lastLoc = loc

            val kmh = (loc.speed * 3.6).toDouble().coerceAtLeast(0.0)
            val mph = kmh * 0.621371
            if (kmh > peakKmh) peakKmh = kmh

            // Auto 0-60 / 0-100 acceleration timer
            if (kmh < 2.0) {
                accelStartMs = 0L
            } else if (accelStartMs == 0L && kmh >= 3.0) {
                accelStartMs = System.currentTimeMillis()
                time0to60 = -1.0
                time0to100 = -1.0
            } else if (accelStartMs > 0L) {
                val elapsed = (System.currentTimeMillis() - accelStartMs) / 1000.0
                if (time0to60 < 0 && kmh >= 60.0) time0to60 = elapsed
                if (time0to100 < 0 && kmh >= 100.0) time0to100 = elapsed
            }

            bigSpeed.text = String.format(Locale.US, "%.1f km/h", kmh)
            val heading = bearingToDir(loc.bearing)
            subSpeed.text = String.format(Locale.US, "%.1f mph  •  Alt: %.0f m  •  Heading: %s (%.0f°)  •  ±%.0fm",
                mph, loc.altitude, heading, loc.bearing, loc.accuracy)
            val t60 = if (time0to60 > 0) String.format(Locale.US, "%.1fs", time0to60) else "--"
            val t100 = if (time0to100 > 0) String.format(Locale.US, "%.1fs", time0to100) else "--"
            statsTv.text = String.format(Locale.US, "Peak: %.1f km/h  •  Trip: %.2f km\n0→60 km/h: %s  •  0→100 km/h: %s",
                peakKmh, tripMeters / 1000.0, t60, t100)

            coordTv.text = String.format(
                Locale.US,
                "Decimal: %.6f, %.6f\nDMS:     %s, %s",
                loc.latitude, loc.longitude,
                toDms(loc.latitude, true), toDms(loc.longitude, false)
            )
            pinTv.text = formatSavedPin(activity, loc)
        }

        if (hasPerm) {
            val lm = activity.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            locMgr = lm
            val l = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (!bigSpeed.isAttachedToWindow) { stopAll(); return }
                    updateUi(location)
                }
                @Deprecated("Deprecated in Java") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            listener = l
            try {
                if (lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true) {
                    lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 750L, 0f, l)
                }
                if (lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true) {
                    lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2500L, 5f, l)
                }
                val last = lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                if (last != null) updateUi(last)
            } catch (_: Throwable) {}
        }

        spdCard.addView(UiKit.buttonRow(activity,
            if (!hasPerm) UiKit.neonButton(activity, "Grant Location", UiKit.green()) {
                if (Build.VERSION.SDK_INT >= 23) {
                    activity.requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 219)
                }
            } else UiKit.neonButton(activity, "Reset Trip & Peak", UiKit.amber()) {
                peakKmh = 0.0; tripMeters = 0.0; accelStartMs = 0L; time0to60 = -1.0; time0to100 = -1.0
                statsTv.text = "Peak: 0.0 km/h  •  Trip: 0.00 km\n0→60 km/h: --  •  0→100 km/h: --"
            }
        ))

        wpCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Save Parked Pin", UiKit.green()) {
                val cur = lastLoc
                if (cur == null) {
                    Toast.makeText(activity, "Waiting for GPS fix first...", Toast.LENGTH_SHORT).show()
                } else {
                    UiKit.prefs(activity).edit()
                        .putString("saved_pin_lat", cur.latitude.toString())
                        .putString("saved_pin_lon", cur.longitude.toString())
                        .apply()
                    pinTv.text = formatSavedPin(activity, cur)
                    Toast.makeText(activity, "Waypoint pin saved!", Toast.LENGTH_SHORT).show()
                }
            },
            UiKit.neonButton(activity, "Open Pin in Maps", UiKit.accentPrimary(activity)) {
                val pLat = UiKit.prefs(activity).getString("saved_pin_lat", null)
                val pLon = UiKit.prefs(activity).getString("saved_pin_lon", null)
                if (pLat != null && pLon != null) {
                    try {
                        activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$pLat,$pLon?q=$pLat,$pLon(Saved+Pin)")))
                    } catch (_: Throwable) {
                        Toast.makeText(activity, "No Maps app found", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(activity, "Save a pin first", Toast.LENGTH_SHORT).show()
                }
            },
            UiKit.neonButton(activity, "Copy Coords", UiKit.accentSecondary(activity)) {
                val cur = lastLoc
                if (cur != null) {
                    val txt = String.format(Locale.US, "%.6f, %.6f", cur.latitude, cur.longitude)
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("GPS Coordinates", txt))
                    Toast.makeText(activity, "Copied $txt", Toast.LENGTH_SHORT).show()
                }
            }
        ))

        root.addView(spdCard)
        root.addView(wpCard)
        return root
    }

    private fun formatSavedPin(ctx: Context, cur: Location?): String {
        val lat = UiKit.prefs(ctx).getString("saved_pin_lat", null)?.toDoubleOrNull()
        val lon = UiKit.prefs(ctx).getString("saved_pin_lon", null)?.toDoubleOrNull()
        if (lat == null || lon == null) return "Saved Waypoint: None yet (tap 'Save Parked Pin')."
        if (cur == null) return String.format(Locale.US, "Saved Pin: %.5f, %.5f (waiting for current fix)", lat, lon)
        val res = FloatArray(2)
        Location.distanceBetween(cur.latitude, cur.longitude, lat, lon, res)
        val distStr = if (res[0] >= 1000f) String.format(Locale.US, "%.2f km", res[0] / 1000f)
        else String.format(Locale.US, "%.0f m", res[0])
        val bear = ((res[1] + 360f) % 360f)
        return "Saved Pin: $distStr away • Bearing ${bearingToDir(bear)} (${bear.toInt()}°)"
    }

    private fun bearingToDir(deg: Float): String {
        val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val idx = (((deg + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)
        return dirs[idx]
    }

    private fun toDms(value: Double, isLat: Boolean): String {
        val hemi = if (isLat) (if (value >= 0) "N" else "S") else (if (value >= 0) "E" else "W")
        val a = abs(value)
        val d = a.toInt()
        val mFull = (a - d) * 60.0
        val m = mFull.toInt()
        val s = (mFull - m) * 60.0
        return String.format(Locale.US, "%d°%02d'%04.1f\"%s", d, m, s, hemi)
    }
}
