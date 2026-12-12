package com.speclab.app.kt

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.speclab.app.UiKit
import java.util.Locale
import kotlin.math.abs

object UsbOtgLabKt {

    private var gamepadCaptureActive = false
    private var stickViewRef: GamepadRadarView? = null
    private var buttonLogRef: TextView? = null
    private var triggerInfoRef: TextView? = null

    private var lx = 0f
    private var ly = 0f
    private var rx = 0f
    private var ry = 0f
    private var l2 = 0f
    private var r2 = 0f

    private val profilerHandler = Handler(Looper.getMainLooper())
    private var profilerRunnable: Runnable? = null

    private val usbVendors = mapOf(
        0x18D1 to "Google",
        0x04E8 to "Samsung",
        0x0E8D to "MediaTek",
        0x05C6 to "Qualcomm",
        0x2717 to "Xiaomi",
        0x2A70 to "OnePlus",
        0x054C to "Sony",
        0x05AC to "Apple",
        0x046D to "Logitech",
        0x045E to "Microsoft / Xbox",
        0x057E to "Nintendo",
        0x0781 to "SanDisk",
        0x0951 to "Kingston",
        0x0BDA to "Realtek",
        0x0403 to "FTDI Serial",
        0x10C4 to "Silicon Labs CP210x",
        0x1A86 to "WCH CH340/CH341",
        0x2341 to "Arduino",
        0x1D6B to "Linux Foundation Hub",
        0x2B89 to "Ugreen",
        0x291A to "Anker",
        0x1532 to "Razer",
        0x0B05 to "ASUS"
    )

    @JvmStatic
    fun stopAll() {
        gamepadCaptureActive = false
        stickViewRef = null
        buttonLogRef = null
        triggerInfoRef = null
        profilerRunnable?.let { profilerHandler.removeCallbacks(it) }
        profilerRunnable = null
    }

    @JvmStatic
    fun isGamepadActive(): Boolean = gamepadCaptureActive

    @JvmStatic
    fun onGamepadKey(event: KeyEvent): Boolean {
        if (!gamepadCaptureActive) return false
        val src = event.source
        val isPad = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        if (!isPad) return false
        if (event.keyCode == KeyEvent.KEYCODE_BACK) return false
        val action = if (event.action == KeyEvent.ACTION_DOWN) "DOWN" else "UP"
        val name = KeyEvent.keyCodeToString(event.keyCode).removePrefix("KEYCODE_")
        buttonLogRef?.text = "Last Button: $name ($action) • Device: ${event.device?.name ?: "Gamepad"}"
        return true
    }

    @JvmStatic
    fun onGamepadMotion(event: MotionEvent): Boolean {
        if (!gamepadCaptureActive) return false
        if ((event.source and InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK &&
            (event.source and InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD) return false
        lx = event.getAxisValue(MotionEvent.AXIS_X)
        ly = event.getAxisValue(MotionEvent.AXIS_Y)
        rx = event.getAxisValue(MotionEvent.AXIS_Z)
        ry = event.getAxisValue(MotionEvent.AXIS_RZ)
        l2 = event.getAxisValue(MotionEvent.AXIS_LTRIGGER).coerceAtLeast(event.getAxisValue(MotionEvent.AXIS_BRAKE))
        r2 = event.getAxisValue(MotionEvent.AXIS_RTRIGGER).coerceAtLeast(event.getAxisValue(MotionEvent.AXIS_GAS))
        stickViewRef?.invalidate()
        triggerInfoRef?.text = String.format(
            Locale.US,
            "L-Stick (%.2f, %.2f)  •  R-Stick (%.2f, %.2f)\nTriggers: L2 %.0f%%  •  R2 %.0f%%",
            lx, ly, rx, ry, l2 * 100f, r2 * 100f
        )
        return true
    }

    @JvmStatic
    fun buildUsbOtgView(activity: Activity): View {
        stopAll()
        val root = LinearLayout(activity)
        root.orientation = LinearLayout.VERTICAL

        // 1. Live USB OTG Host Device Inspector
        val usbCard = UiKit.card(activity, UiKit.accentPrimary(activity))
        usbCard.addView(UiKit.cardTitle(activity, "LIVE USB-C / OTG DEVICE INSPECTOR", UiKit.accentPrimary(activity)))
        val usbBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        usbCard.addView(usbBox)
        populateUsbDevices(activity, usbBox)
        usbCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Scan USB OTG Bus", UiKit.accentPrimary(activity)) {
                populateUsbDevices(activity, usbBox)
            }
        ))
        root.addView(usbCard)

        // 1B. Bootable USB OS Flasher & OTG Fastboot Flasher
        UsbFlashLabKt.appendUsbFlashCards(activity, root)

        // 2. Gamepad / HID Controller Tester
        val padCard = UiKit.card(activity, UiKit.green())
        padCard.addView(UiKit.cardTitle(activity, "GAMEPAD & CONTROLLER TESTER", UiKit.green()))
        val padListTv = TextView(activity).apply {
            text = findConnectedGamepads()
            setTextColor(UiKit.textSecondary(activity))
            textSize = 11.5f
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        padCard.addView(padListTv)

        val radar = GamepadRadarView(activity)
        val rlp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 145))
        rlp.bottomMargin = UiKit.dp(activity, 8)
        radar.layoutParams = rlp
        stickViewRef = radar
        padCard.addView(radar)

        val trigTv = TextView(activity).apply {
            text = "L-Stick (0.00, 0.00)  •  R-Stick (0.00, 0.00)\nTriggers: L2 0%  •  R2 0%"
            setTextColor(UiKit.textPrimary(activity))
            textSize = 11.5f
        }
        triggerInfoRef = trigTv
        padCard.addView(trigTv)

        val btnTv = TextView(activity).apply {
            text = "Tap 'Start Live Capture' then press buttons or move sticks."
            setTextColor(UiKit.amber())
            textSize = 11.5f
            setPadding(0, UiKit.dp(activity, 4), 0, UiKit.dp(activity, 8))
        }
        buttonLogRef = btnTv
        padCard.addView(btnTv)

        val capBtn = UiKit.neonButton(activity, "Start Live Capture", UiKit.green()) {}
        capBtn.setOnClickListener {
            gamepadCaptureActive = !gamepadCaptureActive
            capBtn.text = if (gamepadCaptureActive) "Stop Capture" else "Start Live Capture"
            btnTv.text = if (gamepadCaptureActive) "Listening for Bluetooth/USB Gamepad input..." else "Capture paused."
            padListTv.text = findConnectedGamepads()
        }
        val resBtn = UiKit.neonButton(activity, "Reset Axes", UiKit.textSecondary(activity)) {
            lx = 0f; ly = 0f; rx = 0f; ry = 0f; l2 = 0f; r2 = 0f
            radar.invalidate()
            trigTv.text = "L-Stick (0.00, 0.00)  •  R-Stick (0.00, 0.00)\nTriggers: L2 0%  •  R2 0%"
        }
        padCard.addView(UiKit.buttonRow(activity, capBtn, resBtn))
        root.addView(padCard)

        // 3. Charger & USB Cable Profiler
        val chgCard = UiKit.card(activity, UiKit.amber())
        chgCard.addView(UiKit.cardTitle(activity, "CHARGER & USB CABLE PROFILER", UiKit.amber()))
        val chgOut = TextView(activity).apply {
            text = readChargerSnapshot(activity, 0.0, 0)
            setTextColor(UiKit.textPrimary(activity))
            textSize = 12f
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        chgCard.addView(chgOut)
        chgCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Run 10s Cable Profile", UiKit.amber()) {
                profilerRunnable?.let { profilerHandler.removeCallbacks(it) }
                var step = 0
                var maxW = 0.0
                val r = object : Runnable {
                    override fun run() {
                        step++
                        val w = BatteryProKt.getLiveBatteryWatts(activity).toDouble()
                        if (w > maxW) maxW = w
                        chgOut.text = readChargerSnapshot(activity, maxW, step)
                        if (step < 10 && chgOut.isAttachedToWindow) {
                            profilerHandler.postDelayed(this, 1000L)
                        }
                    }
                }
                profilerRunnable = r
                profilerHandler.post(r)
            }
        ))
        root.addView(chgCard)

        return root
    }

    private fun populateUsbDevices(activity: Activity, box: LinearLayout) {
        box.removeAllViews()
        val um = activity.getSystemService(Context.USB_SERVICE) as? UsbManager
        val list = try { um?.deviceList?.values?.toList() ?: emptyList() } catch (_: Throwable) { emptyList() }
        if (list.isEmpty()) {
            box.addView(UiKit.kvRow(activity, "USB Host Status", "No OTG device attached", UiKit.textSecondary(activity)))
            val hint = TextView(activity).apply {
                text = "Plug in a USB-C flash drive, audio DAC, mouse, keyboard, serial adapter, or controller via OTG, then tap Scan."
                setTextColor(UiKit.textSecondary(activity))
                textSize = 11.5f
                setPadding(0, UiKit.dp(activity, 4), 0, UiKit.dp(activity, 6))
            }
            box.addView(hint)
            return
        }
        for (dev in list) {
            val vidHex = String.format(Locale.US, "0x%04X", dev.vendorId)
            val pidHex = String.format(Locale.US, "0x%04X", dev.productId)
            val vendor = usbVendors[dev.vendorId] ?: (dev.manufacturerName ?: "Unknown Vendor")
            val prod = dev.productName ?: dev.deviceName
            val cls = usbClassName(dev.deviceClass, dev)
            var epCount = 0
            var maxPkt = 0
            for (i in 0 until dev.interfaceCount) {
                val intf = dev.getInterface(i)
                epCount += intf.endpointCount
                for (e in 0 until intf.endpointCount) {
                    maxPkt = maxPkt.coerceAtLeast(intf.getEndpoint(e).maxPacketSize)
                }
            }
            box.addView(UiKit.kvRow(activity, prod, "$vendor ($vidHex:$pidHex)", UiKit.green()))
            box.addView(UiKit.kvRow(activity, "Class / Endpoints", "$cls • ${dev.interfaceCount} IF / $epCount EP (Max ${maxPkt}B)"))
        }
    }

    private fun usbClassName(cls: Int, dev: UsbDevice): String {
        val c = if (cls == 0 && dev.interfaceCount > 0) dev.getInterface(0).interfaceClass else cls
        return when (c) {
            UsbConstants.USB_CLASS_MASS_STORAGE -> "Mass Storage"
            UsbConstants.USB_CLASS_AUDIO -> "Audio / DAC"
            UsbConstants.USB_CLASS_HID -> "HID (Mouse/KB/Pad)"
            UsbConstants.USB_CLASS_COMM, UsbConstants.USB_CLASS_CDC_DATA -> "Serial / CDC"
            UsbConstants.USB_CLASS_HUB -> "USB Hub"
            UsbConstants.USB_CLASS_VIDEO -> "Video / Webcam"
            UsbConstants.USB_CLASS_WIRELESS_CONTROLLER -> "Wireless / BT"
            else -> "Class $c"
        }
    }

    private fun findConnectedGamepads(): String {
        val names = ArrayList<String>()
        for (id in InputDevice.getDeviceIds()) {
            val dev = InputDevice.getDevice(id) ?: continue
            val src = dev.sources
            if ((src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK) {
                names.add(dev.name)
            }
        }
        return if (names.isEmpty()) "Connected Gamepads: None detected (pair BT or plug USB controller)"
        else "Connected Gamepads: ${names.joinToString(", ")}"
    }

    private fun readChargerSnapshot(ctx: Context, peakW: Double, sec: Int): String {
        val bi = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val mv = bi?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val plugged = bi?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val curUa = bm?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0L
        val curMa = if (abs(curUa) > 10000L) curUa / 1000L else curUa
        val w = abs((mv / 1000.0) * (curMa / 1000.0))
        val pk = peakW.coerceAtLeast(w)
        val proto = when {
            plugged == 0 -> "Unplugged (On Battery)"
            pk >= 45.0 -> "HyperCharge / SuperVOOC / PPS (45W+)"
            pk >= 18.0 -> "USB-PD / Fast Charge (18–44W)"
            pk >= 9.0 -> "Standard Fast (10–17W)"
            plugged == BatteryManager.BATTERY_PLUGGED_USB -> "PC / Slow USB (2.5–5W)"
            else -> "Slow / Throttled Cable (<9W)"
        }
        val tag = if (sec > 0) "Profiling: ${sec}/10s\n" else ""
        return "${tag}Voltage: ${mv} mV  •  Current: ${curMa} mA\nLive Power: ${String.format(Locale.US, "%.2f W", w)}  •  Peak: ${String.format(Locale.US, "%.2f W", pk)}\nEstimated Protocol: $proto"
    }

    private class GamepadRadarView(ctx: Context) : View(ctx) {
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = UiKit.borderColor(ctx)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        private val deadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(60, 148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = UiKit.green()
            style = Paint.Style.FILL
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = UiKit.textSecondary(ctx)
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val r = (h * 0.36f).coerceAtMost(w * 0.2f)
            val cy = h * 0.52f
            drawStick(canvas, w * 0.28f, cy, r, lx, ly, "LEFT")
            drawStick(canvas, w * 0.72f, cy, r, rx, ry, "RIGHT")
        }

        private fun drawStick(c: Canvas, cx: Float, cy: Float, r: Float, x: Float, y: Float, label: String) {
            c.drawCircle(cx, cy, r, ringPaint)
            c.drawCircle(cx, cy, r * 0.2f, deadPaint)
            c.drawLine(cx - r, cy, cx + r, cy, deadPaint)
            c.drawLine(cx, cy - r, cx, cy + r, deadPaint)
            c.drawCircle(cx + x * r, cy + y * r, 11f, dotPaint)
            c.drawText(label, cx, cy - r - 10f, textPaint)
        }
    }
}
