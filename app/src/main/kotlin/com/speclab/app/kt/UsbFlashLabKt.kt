package com.speclab.app.kt

import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.UiKit
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min

object UsbFlashLabKt {

    const val REQ_PICK_USB_OS_IMAGE = 315
    const val REQ_PICK_FASTBOOT_IMG = 316

    private const val ACTION_USB_PERM = "com.speclab.app.USB_FLASH_PERMISSION"
    private val handler = Handler(Looper.getMainLooper())
    private val isFlashing = AtomicBoolean(false)
    private val cancelFlash = AtomicBoolean(false)

    private var osImageUri: Uri? = null
    private var osImageName: String = "No image selected"
    private var osImageSize: Long = 0L
    private var osStatusRef: TextView? = null
    private var osProgressRef: ProgressBar? = null

    private var fbImageUri: Uri? = null
    private var fbImageName: String = "No .img selected"
    private var fbImageSize: Long = 0L
    private var fbStatusRef: TextView? = null

    @JvmStatic
    fun onImagePicked(activity: Activity, requestCode: Int, uri: Uri) {
        val (name, size) = queryUriMeta(activity, uri)
        if (requestCode == REQ_PICK_USB_OS_IMAGE) {
            osImageUri = uri
            osImageName = name
            osImageSize = size
            val sizeStr = formatBytes(size)
            osStatusRef?.text = "Selected OS Image: $name ($sizeStr)\nReady — plug in USB flash drive, tap Grant USB, then Flash."
            osStatusRef?.setTextColor(UiKit.green())
            Toast.makeText(activity, "Loaded: $name ($sizeStr)", Toast.LENGTH_SHORT).show()
        } else if (requestCode == REQ_PICK_FASTBOOT_IMG) {
            fbImageUri = uri
            fbImageName = name
            fbImageSize = size
            val sizeStr = formatBytes(size)
            fbStatusRef?.text = "Selected Partition Image: $name ($sizeStr)\nConnect target Android phone in Fastboot mode via USB-C OTG."
            fbStatusRef?.setTextColor(UiKit.green())
            Toast.makeText(activity, "Loaded Fastboot image: $name", Toast.LENGTH_SHORT).show()
        }
    }

    @JvmStatic
    fun appendUsbFlashCards(activity: Activity, parent: LinearLayout) {
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()
        val amber = UiKit.amber()
        val red = UiKit.red()

        // ============================================================
        // CARD 1: BOOTABLE USB OS FLASHER (ISO / IMG -> USB MASS STORAGE)
        // ============================================================
        val osCard = UiKit.card(activity, red)
        osCard.addView(UiKit.cardTitle(activity, "BOOTABLE USB OS FLASHER (OTG RAW WRITE)", red))

        val usbDrive = findMassStorageDevice(activity)
        val driveLabel = if (usbDrive != null) {
            val vid = String.format(Locale.US, "0x%04X", usbDrive.vendorId)
            val pid = String.format(Locale.US, "0x%04X", usbDrive.productId)
            "${usbDrive.productName ?: usbDrive.deviceName} ($vid:$pid)"
        } else {
            "No USB Mass Storage drive detected"
        }
        osCard.addView(UiKit.kvRow(activity, "Target USB Drive", driveLabel, if (usbDrive != null) green else UiKit.textSecondary(activity)))
        osCard.addView(UiKit.kvRow(activity, "Supported Images", "Linux Hybrid .ISO & Raw .IMG (Ubuntu, Debian, Kali, RPi)"))

        val osStatus = TextView(activity).apply {
            text = if (osImageUri != null) {
                "Selected OS Image: $osImageName (${formatBytes(osImageSize)})"
            } else {
                "Pick a Linux .iso or raw .img file. Note: Standard Windows 10/11 ISOs are not raw-bootable."
            }
            textSize = 11.8f
            typeface = Typeface.MONOSPACE
            setTextColor(UiKit.textPrimary(activity))
            setPadding(0, UiKit.dp(activity, 6), 0, UiKit.dp(activity, 6))
        }
        osStatusRef = osStatus
        osCard.addView(osStatus)

        val prog = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 8)).apply {
                bottomMargin = UiKit.dp(activity, 8)
            }
        }
        osProgressRef = prog
        osCard.addView(prog)

        osCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Pick .ISO / .IMG", accent) {
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                activity.startActivityForResult(i, REQ_PICK_USB_OS_IMAGE)
            },
            UiKit.neonButton(activity, "Verify SHA-256", sec) {
                val u = osImageUri
                if (u == null) {
                    Toast.makeText(activity, "Pick an .iso or .img file first", Toast.LENGTH_SHORT).show()
                    return@neonButton
                }
                osStatus.text = "Computing SHA-256 for $osImageName..."
                Thread {
                    val hash = computeSha256(activity, u)
                    handler.post {
                        osStatus.text = "SHA-256 ($osImageName):\n$hash"
                        osStatus.setTextColor(accent)
                    }
                }.start()
            }
        ))

        osCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Grant USB Perm", amber) {
                val dev = findMassStorageDevice(activity)
                if (dev == null) {
                    osStatus.text = "No USB Mass Storage flash drive attached via OTG."
                    osStatus.setTextColor(amber)
                } else {
                    requestUsbPermission(activity, dev)
                    osStatus.text = "Requested USB permission for ${dev.productName ?: dev.deviceName}."
                }
            },
            UiKit.neonButton(activity, "Flash to USB", red) {
                if (isFlashing.get()) {
                    cancelFlash.set(true)
                    osStatus.text = "Cancelling USB write..."
                    return@neonButton
                }
                val u = osImageUri
                if (u == null) {
                    Toast.makeText(activity, "Pick an .iso or .img file first", Toast.LENGTH_SHORT).show()
                    return@neonButton
                }
                val dev = findMassStorageDevice(activity)
                if (dev == null) {
                    osStatus.text = "Attach a USB flash drive via OTG first."
                    osStatus.setTextColor(amber)
                    return@neonButton
                }
                val um = activity.getSystemService(Context.USB_SERVICE) as UsbManager
                if (!um.hasPermission(dev)) {
                    requestUsbPermission(activity, dev)
                    osStatus.text = "Please approve Android's USB permission dialog, then tap Flash again."
                    return@neonButton
                }
                AlertDialog.Builder(activity)
                    .setTitle("Erase & Flash USB Drive?")
                    .setMessage(
                        "Target: ${dev.productName ?: dev.deviceName} " +
                            "(${String.format(Locale.US, "%04X:%04X", dev.vendorId, dev.productId)})\n" +
                            "Image: $osImageName (${formatBytes(osImageSize)})\n\n" +
                            "WARNING: All existing files on this USB drive will be permanently overwritten. Keep the USB cable connected until complete."
                    )
                    .setPositiveButton("Erase & Flash") { _, _ ->
                        startRawUsbFlash(activity, dev, u, osImageSize, osStatus, prog)
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        ))
        parent.addView(osCard)

        // ============================================================
        // CARD 2: ANDROID-TO-ANDROID OTG FASTBOOT FLASHER
        // ============================================================
        val fbCard = UiKit.card(activity, sec)
        fbCard.addView(UiKit.cardTitle(activity, "OTG FASTBOOT FLASHER (PHONE-TO-PHONE)", sec))

        val fbDev = findFastbootDevice(activity)
        val fbLabel = if (fbDev != null) {
            val vid = String.format(Locale.US, "0x%04X", fbDev.vendorId)
            val pid = String.format(Locale.US, "0x%04X", fbDev.productId)
            "${fbDev.productName ?: "Fastboot Target"} ($vid:$pid)"
        } else {
            "No Fastboot target detected via OTG"
        }
        fbCard.addView(UiKit.kvRow(activity, "Fastboot Target", fbLabel, if (fbDev != null) green else UiKit.textSecondary(activity)))

        val partInput = EditText(activity).apply {
            hint = "Target partition (e.g. boot, init_boot, recovery, vbmeta)"
            setText("boot")
            textSize = 12.5f
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 8), UiKit.dp(activity, 12), UiKit.dp(activity, 8))
            background = UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 10, 1, activity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = UiKit.dp(activity, 6)
                bottomMargin = UiKit.dp(activity, 6)
            }
        }
        fbCard.addView(partInput)

        val fbStatus = TextView(activity).apply {
            text = if (fbImageUri != null) {
                "Image: $fbImageName (${formatBytes(fbImageSize)})"
            } else {
                "Connect a second Android phone in Bootloader/Fastboot mode via USB-C to USB-C OTG cable."
            }
            textSize = 11.8f
            typeface = Typeface.MONOSPACE
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        fbStatusRef = fbStatus
        fbCard.addView(fbStatus)

        fbCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Fastboot Info", accent) {
                val dev = findFastbootDevice(activity)
                if (dev == null) {
                    fbStatus.text = "No Fastboot device found. Boot target phone to Fastboot mode and connect via OTG."
                    fbStatus.setTextColor(amber)
                    return@neonButton
                }
                val um = activity.getSystemService(Context.USB_SERVICE) as UsbManager
                if (!um.hasPermission(dev)) {
                    requestUsbPermission(activity, dev)
                    fbStatus.text = "Approve USB permission dialog, then tap Fastboot Info again."
                    return@neonButton
                }
                fbStatus.text = "Querying target Fastboot variables..."
                Thread {
                    val info = queryFastbootInfo(um, dev)
                    handler.post {
                        fbStatus.text = info
                        fbStatus.setTextColor(UiKit.textPrimary(activity))
                    }
                }.start()
            },
            UiKit.neonButton(activity, "Pick .IMG", sec) {
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                activity.startActivityForResult(i, REQ_PICK_FASTBOOT_IMG)
            }
        ))

        fbCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Flash Partition", red) {
                val u = fbImageUri
                val part = partInput.text.toString().trim()
                if (u == null || part.isEmpty()) {
                    Toast.makeText(activity, "Pick a .img file and enter partition name", Toast.LENGTH_SHORT).show()
                    return@neonButton
                }
                val dev = findFastbootDevice(activity)
                if (dev == null) {
                    fbStatus.text = "No Fastboot device connected."
                    fbStatus.setTextColor(amber)
                    return@neonButton
                }
                val um = activity.getSystemService(Context.USB_SERVICE) as UsbManager
                if (!um.hasPermission(dev)) {
                    requestUsbPermission(activity, dev)
                    fbStatus.text = "Approve USB permission dialog, then retry."
                    return@neonButton
                }
                AlertDialog.Builder(activity)
                    .setTitle("Flash '$part' via OTG Fastboot?")
                    .setMessage("Target: ${dev.productName ?: "Fastboot Device"}\nPartition: $part\nImage: $fbImageName (${formatBytes(fbImageSize)})\n\nEnsure the image matches the target device and slot.")
                    .setPositiveButton("Flash Now") { _, _ ->
                        fbStatus.text = "Flashing $fbImageName to '$part'..."
                        Thread {
                            val res = flashFastbootPartition(activity, um, dev, part, u, fbImageSize)
                            handler.post {
                                fbStatus.text = res
                                fbStatus.setTextColor(if (res.startsWith("SUCCESS")) green else amber)
                            }
                        }.start()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            },
            UiKit.neonButton(activity, "Reboot Target", green) {
                val dev = findFastbootDevice(activity)
                if (dev == null) {
                    fbStatus.text = "No Fastboot device connected."
                    return@neonButton
                }
                val um = activity.getSystemService(Context.USB_SERVICE) as UsbManager
                if (!um.hasPermission(dev)) {
                    requestUsbPermission(activity, dev)
                    return@neonButton
                }
                AlertDialog.Builder(activity)
                    .setTitle("Reboot Fastboot Target?")
                    .setMessage("Send 'fastboot reboot' to connected device?")
                    .setPositiveButton("Reboot") { _, _ ->
                        Thread {
                            val res = runSingleFastbootCmd(um, dev, "reboot")
                            handler.post { fbStatus.text = "Reboot result: $res" }
                        }.start()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        ))
        parent.addView(fbCard)
    }

    // ==================== USB MASS STORAGE (SCSI BOT) ====================

    private fun findMassStorageDevice(ctx: Context): UsbDevice? {
        val um = ctx.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return null
        return um.deviceList.values.firstOrNull { dev ->
            (0 until dev.interfaceCount).any { i ->
                val intf = dev.getInterface(i)
                intf.interfaceClass == UsbConstants.USB_CLASS_MASS_STORAGE && intf.interfaceProtocol == 0x50
            }
        }
    }

    private fun startRawUsbFlash(
        activity: Activity,
        dev: UsbDevice,
        uri: Uri,
        imgSize: Long,
        statusTv: TextView,
        progBar: ProgressBar
    ) {
        if (imgSize <= 0L) {
            statusTv.text = "Cannot flash: the selected image size could not be verified."
            statusTv.setTextColor(UiKit.red())
            return
        }
        if (!isFlashing.compareAndSet(false, true)) return
        cancelFlash.set(false)
        progBar.progress = 0
        statusTv.text = "Opening USB Mass Storage interface..."

        Thread {
            var conn: UsbDeviceConnection? = null
            var intf: UsbInterface? = null
            try {
                val um = activity.getSystemService(Context.USB_SERVICE) as UsbManager
                intf = (0 until dev.interfaceCount).map { dev.getInterface(it) }
                    .first { it.interfaceClass == UsbConstants.USB_CLASS_MASS_STORAGE && it.interfaceProtocol == 0x50 }
                var epIn: UsbEndpoint? = null
                var epOut: UsbEndpoint? = null
                for (e in 0 until intf.endpointCount) {
                    val ep = intf.getEndpoint(e)
                    if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                        if (ep.direction == UsbConstants.USB_DIR_IN) epIn = ep else epOut = ep
                    }
                }
                if (epIn == null || epOut == null) throw Exception("Missing USB bulk endpoints")

                conn = um.openDevice(dev) ?: throw Exception("Failed to open USB device")
                if (!conn.claimInterface(intf, true)) throw Exception("Failed to claim USB Mass Storage interface")

                var tag = 1
                // SCSI READ CAPACITY (10)
                val capCdb = ByteArray(10).apply { this[0] = 0x25 }
                val capBuf = ByteArray(8)
                scsiTransfer(conn, epOut, epIn, tag++, capCdb, capBuf, true)
                val capBb = ByteBuffer.wrap(capBuf).order(ByteOrder.BIG_ENDIAN)
                val lastLba = capBb.int.toLong() and 0xFFFFFFFFL
                val blockSize = capBb.int
                if (blockSize <= 0 || blockSize > 65536) throw Exception("Unsupported USB block size: $blockSize")
                val diskBytes = (lastLba + 1L) * blockSize.toLong()
                if (imgSize > diskBytes) {
                    throw Exception("Image (${formatBytes(imgSize)}) is larger than USB drive (${formatBytes(diskBytes)})")
                }

                handler.post {
                    statusTv.text = "USB Drive Ready: ${formatBytes(diskBytes)} (${blockSize}B sectors)\nWriting $osImageName..."
                }

                val blocksPerChunk = (65536 / blockSize).coerceAtLeast(1)
                val chunkBytes = blocksPerChunk * blockSize
                val buf = ByteArray(chunkBytes)
                var lba = 0L
                var written = 0L
                val t0 = System.nanoTime()

                activity.contentResolver.openInputStream(uri)?.use { ins: InputStream ->
                    while (!cancelFlash.get()) {
                        var filled = 0
                        while (filled < chunkBytes) {
                            val r = ins.read(buf, filled, chunkBytes - filled)
                            if (r <= 0) break
                            filled += r
                        }
                        if (filled <= 0) break
                        if (written + filled > imgSize || written + filled > diskBytes) {
                            throw Exception("Image stream exceeds its reported size or USB drive capacity")
                        }
                        if (filled < chunkBytes) {
                            // Zero-pad final partial sector
                            val rem = filled % blockSize
                            val padded = if (rem == 0) filled else filled + (blockSize - rem)
                            if (written + padded > diskBytes) {
                                throw Exception("Final sector would exceed USB drive capacity")
                            }
                            for (z in filled until padded) buf[z] = 0
                            val blocks = padded / blockSize
                            writeScsi10(conn, epOut, epIn, tag++, lba, blocks, buf.copyOf(padded))
                            written += filled
                            break
                        } else {
                            writeScsi10(conn, epOut, epIn, tag++, lba, blocksPerChunk, buf)
                            lba += blocksPerChunk
                            written += filled
                        }

                        val dt = ((System.nanoTime() - t0) / 1e9).coerceAtLeast(0.1)
                        val mbSec = (written / (1024.0 * 1024.0)) / dt
                        val pct = if (imgSize > 0L) ((written * 100L) / imgSize).toInt().coerceIn(0, 100) else 0
                        handler.post {
                            progBar.progress = pct
                            statusTv.text = String.format(
                                Locale.US,
                                "Flashing: %d%%  •  %s / %s  •  %.1f MB/s",
                                pct, formatBytes(written), formatBytes(imgSize), mbSec
                            )
                        }
                    }
                } ?: throw Exception("Cannot open selected image stream")

                if (!cancelFlash.get() && written != imgSize) {
                    throw Exception("Image stream ended after ${formatBytes(written)}; expected ${formatBytes(imgSize)}")
                }

                // SCSI SYNCHRONIZE CACHE (10)
                val syncCdb = ByteArray(10).apply { this[0] = 0x35 }
                var syncWarning: String? = null
                try {
                    scsiTransfer(conn, epOut, epIn, tag++, syncCdb, ByteArray(0), false)
                } catch (e: Exception) {
                    syncWarning = e.message ?: "Unknown cache flush error"
                }

                handler.post {
                    if (cancelFlash.get()) {
                        statusTv.text = "USB Flash cancelled at ${formatBytes(written)}."
                        statusTv.setTextColor(UiKit.amber())
                    } else if (syncWarning != null) {
                        statusTv.text = "Image written, but cache flush failed: $syncWarning\nKeep the drive connected until its activity light stops."
                        statusTv.setTextColor(UiKit.amber())
                    } else {
                        progBar.progress = 100
                        statusTv.text = "FLASH COMPLETE! Wrote ${formatBytes(written)} cleanly.\nYou can safely unplug the bootable USB drive."
                        statusTv.setTextColor(UiKit.green())
                    }
                }
            } catch (e: Throwable) {
                handler.post {
                    statusTv.text = "USB Flash failed: ${e.message}"
                    statusTv.setTextColor(UiKit.red())
                }
            } finally {
                try { if (intf != null) conn?.releaseInterface(intf) } catch (_: Throwable) {}
                try { conn?.close() } catch (_: Throwable) {}
                isFlashing.set(false)
            }
        }.start()
    }

    private fun writeScsi10(
        conn: UsbDeviceConnection,
        epOut: UsbEndpoint,
        epIn: UsbEndpoint,
        tag: Int,
        lba: Long,
        blockCount: Int,
        data: ByteArray
    ) {
        val cdb = ByteArray(10)
        cdb[0] = 0x2A // WRITE(10)
        cdb[2] = ((lba shr 24) and 0xFF).toByte()
        cdb[3] = ((lba shr 16) and 0xFF).toByte()
        cdb[4] = ((lba shr 8) and 0xFF).toByte()
        cdb[5] = (lba and 0xFF).toByte()
        cdb[7] = ((blockCount shr 8) and 0xFF).toByte()
        cdb[8] = (blockCount and 0xFF).toByte()
        scsiTransfer(conn, epOut, epIn, tag, cdb, data, false)
    }

    private fun scsiTransfer(
        conn: UsbDeviceConnection,
        epOut: UsbEndpoint,
        epIn: UsbEndpoint,
        tag: Int,
        cdb: ByteArray,
        data: ByteArray,
        isRead: Boolean
    ) {
        val cbw = ByteBuffer.allocate(31).order(ByteOrder.LITTLE_ENDIAN)
        cbw.putInt(0x43425355) // 'USBC'
        cbw.putInt(tag)
        cbw.putInt(data.size)
        cbw.put(if (isRead) 0x80.toByte() else 0x00.toByte())
        cbw.put(0) // LUN 0
        cbw.put(cdb.size.toByte())
        cbw.put(cdb)
        val sentCbw = conn.bulkTransfer(epOut, cbw.array(), 31, 5000)
        if (sentCbw != 31) throw Exception("USB CBW transfer failed ($sentCbw)")

        if (data.isNotEmpty()) {
            var offset = 0
            while (offset < data.size) {
                val slice = min(16384, data.size - offset)
                val chunk = if (offset == 0 && slice == data.size) data else data.copyOfRange(offset, offset + slice)
                val xfer = if (isRead) {
                    val r = conn.bulkTransfer(epIn, chunk, slice, 10000)
                    if (r > 0 && chunk !== data) System.arraycopy(chunk, 0, data, offset, r)
                    r
                } else {
                    conn.bulkTransfer(epOut, chunk, slice, 10000)
                }
                if (xfer <= 0) throw Exception("USB bulk data transfer error ($xfer)")
                offset += xfer
            }
        }

        val csw = ByteArray(13)
        val rCsw = conn.bulkTransfer(epIn, csw, 13, 5000)
        if (rCsw != 13) throw Exception("USB CSW status read failed ($rCsw)")
        val cswBuf = ByteBuffer.wrap(csw).order(ByteOrder.LITTLE_ENDIAN)
        val signature = cswBuf.int
        val cswTag = cswBuf.int
        val residue = cswBuf.int
        val status = cswBuf.get().toInt() and 0xFF
        if (signature != 0x53425355) throw Exception("Invalid USB CSW signature")
        if (cswTag != tag) throw Exception("USB CSW tag mismatch")
        if (residue != 0) throw Exception("USB SCSI transfer incomplete ($residue bytes remain)")
        if (status != 0) throw Exception("USB SCSI command rejected (CSW status=$status)")
    }

    // ==================== OTG FASTBOOT PROTOCOL ====================

    private fun findFastbootDevice(ctx: Context): UsbDevice? {
        val um = ctx.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return null
        return um.deviceList.values.firstOrNull { dev ->
            (0 until dev.interfaceCount).any { i ->
                val intf = dev.getInterface(i)
                intf.interfaceClass == 0xFF && intf.interfaceSubclass == 0x42 && intf.interfaceProtocol == 0x03
            }
        }
    }

    private fun openFastboot(um: UsbManager, dev: UsbDevice): Triple<UsbDeviceConnection, UsbInterface, Pair<UsbEndpoint, UsbEndpoint>> {
        val intf = (0 until dev.interfaceCount).map { dev.getInterface(it) }
            .first { it.interfaceClass == 0xFF && it.interfaceSubclass == 0x42 && it.interfaceProtocol == 0x03 }
        var epIn: UsbEndpoint? = null
        var epOut: UsbEndpoint? = null
        for (e in 0 until intf.endpointCount) {
            val ep = intf.getEndpoint(e)
            if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                if (ep.direction == UsbConstants.USB_DIR_IN) epIn = ep else epOut = ep
            }
        }
        if (epIn == null || epOut == null) throw Exception("Missing Fastboot bulk endpoints")
        val conn = um.openDevice(dev) ?: throw Exception("Cannot open Fastboot USB device")
        if (!conn.claimInterface(intf, true)) {
            conn.close()
            throw Exception("Cannot claim Fastboot interface")
        }
        return Triple(conn, intf, Pair(epOut, epIn))
    }

    private fun sendFastbootCmd(conn: UsbDeviceConnection, epOut: UsbEndpoint, epIn: UsbEndpoint, cmd: String): String {
        val bytes = cmd.toByteArray(Charsets.US_ASCII)
        val w = conn.bulkTransfer(epOut, bytes, bytes.size, 5000)
        if (w != bytes.size) throw Exception("Fastboot send failed ($w/${bytes.size})")
        val respBuf = ByteArray(256)
        val infoLines = StringBuilder()
        while (true) {
            val r = conn.bulkTransfer(epIn, respBuf, respBuf.size, 15000)
            if (r <= 0) throw Exception("Fastboot timeout/no reply")
            val msg = String(respBuf, 0, r, Charsets.US_ASCII)
            when {
                msg.startsWith("INFO") -> infoLines.append(msg.removePrefix("INFO")).append("\n")
                msg.startsWith("OKAY") -> return (infoLines.toString() + msg.removePrefix("OKAY")).trim().ifEmpty { "OKAY" }
                msg.startsWith("DATA") -> return msg.trim()
                msg.startsWith("FAIL") -> throw Exception("Fastboot FAIL: ${msg.removePrefix("FAIL")}")
                else -> return msg.trim()
            }
        }
    }

    private fun queryFastbootInfo(um: UsbManager, dev: UsbDevice): String {
        return try {
            val (conn, intf, eps) = openFastboot(um, dev)
            try {
                val prod = sendFastbootCmd(conn, eps.first, eps.second, "getvar:product")
                val slot = try { sendFastbootCmd(conn, eps.first, eps.second, "getvar:current-slot") } catch (_: Throwable) { "N/A" }
                val unlk = try { sendFastbootCmd(conn, eps.first, eps.second, "getvar:unlocked") } catch (_: Throwable) { "Unknown" }
                val maxDl = try { sendFastbootCmd(conn, eps.first, eps.second, "getvar:max-download-size") } catch (_: Throwable) { "Unknown" }
                "Fastboot Connected!\nProduct: $prod  •  Slot: $slot\nUnlocked: $unlk  •  Max DL: $maxDl"
            } finally {
                conn.releaseInterface(intf)
                conn.close()
            }
        } catch (e: Throwable) {
            "Fastboot query error: ${e.message}"
        }
    }

    private fun runSingleFastbootCmd(um: UsbManager, dev: UsbDevice, cmd: String): String {
        return try {
            val (conn, intf, eps) = openFastboot(um, dev)
            try {
                sendFastbootCmd(conn, eps.first, eps.second, cmd)
            } finally {
                conn.releaseInterface(intf)
                conn.close()
            }
        } catch (e: Throwable) {
            "Error: ${e.message}"
        }
    }

    private fun flashFastbootPartition(
        ctx: Context,
        um: UsbManager,
        dev: UsbDevice,
        partition: String,
        uri: Uri,
        size: Long
    ): String {
        if (size !in 1..0xFFFF_FFFFL) return "Error: Image size is invalid or exceeds Fastboot's 4 GiB limit"
        if (!partition.matches(Regex("[A-Za-z0-9._-]{1,64}"))) return "Error: Invalid partition name"
        return try {
            val (conn, intf, eps) = openFastboot(um, dev)
            try {
                val dlCmd = String.format(Locale.US, "download:%08x", size)
                val ack = sendFastbootCmd(conn, eps.first, eps.second, dlCmd)
                if (!ack.startsWith("DATA")) throw Exception("Unexpected reply: $ack")
                val acceptedSize = ack.removePrefix("DATA").trim().toLongOrNull(16)
                    ?: throw Exception("Invalid Fastboot DATA size: $ack")
                if (acceptedSize != size) throw Exception("Device accepted $acceptedSize bytes, image size is $size")

                val buf = ByteArray(16384)
                ctx.contentResolver.openInputStream(uri)?.use { ins ->
                    var sent = 0L
                    while (sent < size) {
                        val n = ins.read(buf, 0, min(buf.size.toLong(), size - sent).toInt())
                        if (n < 0) throw Exception("Image ended after $sent of $size bytes")
                        if (n == 0) throw Exception("Image stream made no progress")
                        val x = conn.bulkTransfer(eps.first, buf, n, 15000)
                        if (x != n) throw Exception("Fastboot data transfer error ($x/$n)")
                        sent += x
                    }
                    if (ins.read() != -1) throw Exception("Image exceeds its reported size")
                } ?: throw Exception("Cannot open .img file")

                // Read download OKAY
                val resp = ByteArray(256)
                val r = conn.bulkTransfer(eps.second, resp, resp.size, 15000)
                val dlReply = if (r > 0) String(resp, 0, r, Charsets.US_ASCII) else ""
                if (!dlReply.startsWith("OKAY")) throw Exception("Download failed: $dlReply")

                val flashRes = sendFastbootCmd(conn, eps.first, eps.second, "flash:$partition")
                "SUCCESS: Flashed '$partition' ($flashRes)"
            } finally {
                conn.releaseInterface(intf)
                conn.close()
            }
        } catch (e: Throwable) {
            "Fastboot flash failed: ${e.message}"
        }
    }

    // ==================== HELPERS ====================

    private fun requestUsbPermission(activity: Activity, dev: UsbDevice) {
        val um = activity.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return
        val flags = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        val permissionIntent = Intent(ACTION_USB_PERM).setPackage(activity.packageName)
        val pi = PendingIntent.getBroadcast(activity, dev.deviceId, permissionIntent, flags)
        um.requestPermission(dev, pi)
    }

    private fun queryUriMeta(ctx: Context, uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment ?: "image.bin"
        var size = 0L
        try {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val si = c.getColumnIndex(OpenableColumns.SIZE)
                    if (ni >= 0) name = c.getString(ni) ?: name
                    if (si >= 0) size = c.getLong(si)
                }
            }
        } catch (_: Throwable) {}
        return Pair(name, size)
    }

    private fun computeSha256(ctx: Context, uri: Uri): String {
        return try {
            val md = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(65536)
            ctx.contentResolver.openInputStream(uri)?.use { ins ->
                while (true) {
                    val n = ins.read(buf)
                    if (n <= 0) break
                    md.update(buf, 0, n)
                }
            }
            md.digest().joinToString("") { String.format(Locale.US, "%02x", it) }
        } catch (e: Throwable) {
            "Error: ${e.message}"
        }
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            else -> String.format(Locale.US, "%.0f KB", kb)
        }
    }
}
