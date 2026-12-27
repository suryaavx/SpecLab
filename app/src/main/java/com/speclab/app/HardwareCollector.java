package com.speclab.app;

import android.app.ActivityManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.nfc.NfcAdapter;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.telephony.TelephonyManager;
import android.util.DisplayMetrics;
import android.util.Size;
import android.view.Display;
import android.view.WindowManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class HardwareCollector {

    public static String readFirstLine(String path) {
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line = br.readLine();
            return line == null ? "" : line.trim();
        } catch (Exception e) {
            return "";
        }
    }

    public static String getProp(String key) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"getprop", key});
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line = br.readLine();
                return line == null ? "" : line.trim();
            }
        } catch (Exception e) {
            return "";
        }
    }

    // 1. CPU
    public static Map<String, String> getCpuInfo(Context ctx) {
        Map<String, String> map = new LinkedHashMap<>();
        String soc = "";
        if (Build.VERSION.SDK_INT >= 31) {
            soc = Build.SOC_MANUFACTURER + " " + Build.SOC_MODEL;
        }
        if (soc.trim().isEmpty() || soc.contains("unknown")) {
            soc = Build.HARDWARE + " (" + Build.BOARD + ")";
        }
        map.put("SoC / Hardware", soc.trim());
        int cores = Runtime.getRuntime().availableProcessors();
        map.put("CPU Cores", String.valueOf(cores));
        map.put("Supported ABIs", Arrays.toString(Build.SUPPORTED_ABIS));

        // Clusters by max frequency
        Map<Long, Integer> clusters = new LinkedHashMap<>();
        StringBuilder freqs = new StringBuilder();
        String governor = "";
        for (int i = 0; i < cores; i++) {
            String cur = readFirstLine("/sys/devices/system/cpu/cpu" + i + "/cpufreq/scaling_cur_freq");
            String max = readFirstLine("/sys/devices/system/cpu/cpu" + i + "/cpufreq/cpuinfo_max_freq");
            if (governor.isEmpty()) {
                governor = readFirstLine("/sys/devices/system/cpu/cpu" + i + "/cpufreq/scaling_governor");
            }
            long curMHz = parseKHzToMHz(cur);
            long maxMHz = parseKHzToMHz(max);
            if (maxMHz > 0) {
                clusters.put(maxMHz, clusters.getOrDefault(maxMHz, 0) + 1);
            }
            if (i > 0) freqs.append(" | ");
            freqs.append("C").append(i).append(":").append(curMHz > 0 ? curMHz + "MHz" : "idle");
        }
        StringBuilder clusterStr = new StringBuilder();
        for (Map.Entry<Long, Integer> e : clusters.entrySet()) {
            if (clusterStr.length() > 0) clusterStr.append(" + ");
            clusterStr.append(e.getValue()).append("x @ ").append(e.getKey()).append(" MHz");
        }
        map.put("Clusters", clusterStr.length() > 0 ? clusterStr.toString() : cores + " cores");
        map.put("Governor", governor.isEmpty() ? "Restricted (SELinux)" : governor);
        map.put("CPU Temp", UiKit.formatTemp(ctx, getCpuTempCelsius(ctx)));
        
        return map;
    }

    
    public static long[][] getPerCoreFreqs() {
        int cores = Runtime.getRuntime().availableProcessors();
        long[][] res = new long[cores][2];
        for (int i = 0; i < cores; i++) {
            res[i][0] = parseKHzToMHz(readFirstLine("/sys/devices/system/cpu/cpu" + i + "/cpufreq/scaling_cur_freq"));
            res[i][1] = parseKHzToMHz(readFirstLine("/sys/devices/system/cpu/cpu" + i + "/cpufreq/cpuinfo_max_freq"));
        }
        return res;
    }

    public static int getStorageUsedPercent() {
        StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
        long total = Math.max(1L, sf.getTotalBytes());
        return (int) (100L * (total - sf.getAvailableBytes()) / total);
    }

    public static long getAvgCpuMHz() {
        int cores = Runtime.getRuntime().availableProcessors();
        long sum = 0;
        int cnt = 0;
        for (int i = 0; i < cores; i++) {
            long m = parseKHzToMHz(readFirstLine("/sys/devices/system/cpu/cpu" + i + "/cpufreq/scaling_cur_freq"));
            if (m > 0) { sum += m; cnt++; }
        }
        return cnt > 0 ? sum / cnt : 0;
    }

    public static float getCpuFreqPercent() {
        int cores = Runtime.getRuntime().availableProcessors();
        float sumPct = 0f;
        int cnt = 0;
        for (int i = 0; i < cores; i++) {
            long cur = parseKHzToMHz(readFirstLine("/sys/devices/system/cpu/cpu" + i + "/cpufreq/scaling_cur_freq"));
            long max = parseKHzToMHz(readFirstLine("/sys/devices/system/cpu/cpu" + i + "/cpufreq/cpuinfo_max_freq"));
            if (max <= 0) {
                max = parseKHzToMHz(readFirstLine("/sys/devices/system/cpu/cpu" + i + "/cpufreq/scaling_max_freq"));
            }
            if (cur > 0 && max > 0) {
                sumPct += Math.min(100f, (100f * cur / max));
                cnt++;
            }
        }
        return cnt > 0 ? (sumPct / cnt) : 0f;
    }

    public static float getCpuTempCelsius(Context ctx) {
        float fallbackZone = -1f;
        for (int i = 0; i < 55; i++) {
            String type = readFirstLine("/sys/class/thermal/thermal_zone" + i + "/type").toLowerCase(Locale.US);
            String temp = readFirstLine("/sys/class/thermal/thermal_zone" + i + "/temp");
            if (temp.isEmpty()) continue;
            try {
                float v = Float.parseFloat(temp);
                if (v > 1000f) v /= 1000f;
                else if (v > 200f) v /= 10f;
                if (v < 15f || v > 115f) continue;
                if (type.contains("cpu") || type.contains("soc") || type.contains("mtkts_cpu")
                        || type.contains("ap_ntc") || type.contains("big") || type.contains("tsens")) {
                    return v;
                }
                if (fallbackZone < 0f && !type.contains("batt") && !type.contains("chg")) {
                    fallbackZone = v;
                }
            } catch (Exception ignored) {}
        }
        if (fallbackZone > 0f) return fallbackZone;
        return getBatteryTempCelsius(ctx);
    }

    private static long parseKHzToMHz(String s) {
        try { return Long.parseLong(s.trim()) / 1000L; } catch (Exception e) { return 0L; }
    }

    // 2. GPU (EGL14 probe)
    private static String cachedRenderer = null, cachedVendor = null, cachedGlVersion = null;
    public static Map<String, String> getGpuInfo(Context ctx) {
        Map<String, String> map = new LinkedHashMap<>();
        if (cachedRenderer == null) {
            probeOpenGL();
        }
        map.put("GPU Renderer", cachedRenderer != null ? cachedRenderer : "Unavailable");
        map.put("GPU Vendor", cachedVendor != null ? cachedVendor : "Unavailable");
        String glRaw = cachedGlVersion != null ? cachedGlVersion : "OpenGL ES 3.x";
        String glShort = glRaw;
        String glDriver = "";
        int vIdx = glRaw.indexOf(" v1.");
        if (vIdx > 0) {
            glShort = glRaw.substring(0, vIdx).trim();
            String drv = glRaw.substring(vIdx + 1).trim();
            int dot2 = drv.indexOf('.', drv.indexOf('.') + 1);
            glDriver = dot2 > 0 ? drv.substring(0, dot2) : drv;
        }
        map.put("OpenGL ES", glShort);
        if (!glDriver.isEmpty()) map.put("GPU Driver", glDriver);
        PackageManager pm = ctx.getPackageManager();
        boolean vulkan = pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION);
        boolean vulkan11 = pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, 0x401000);
        boolean vulkan13 = pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, 0x403000);
        String vk = vulkan13 ? "Vulkan 1.3+" : (vulkan11 ? "Vulkan 1.1+" : (vulkan ? "Vulkan 1.0" : "Not Supported"));
        map.put("Vulkan Support", vk);
        return map;
    }

    private static void probeOpenGL() {
        try {
            EGLDisplay dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
            int[] ver = new int[2];
            EGL14.eglInitialize(dpy, ver, 0, ver, 1);
            int[] cfgAttr = {
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_NONE
            };
            EGLConfig[] cfgs = new EGLConfig[1];
            int[] numCfg = new int[1];
            EGL14.eglChooseConfig(dpy, cfgAttr, 0, cfgs, 0, 1, numCfg, 0);
            int[] surfAttr = { EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE };
            EGLSurface surf = EGL14.eglCreatePbufferSurface(dpy, cfgs[0], surfAttr, 0);
            int[] ctxAttr = { EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE };
            EGLContext ectx = EGL14.eglCreateContext(dpy, cfgs[0], EGL14.EGL_NO_CONTEXT, ctxAttr, 0);
            EGL14.eglMakeCurrent(dpy, surf, surf, ectx);
            cachedRenderer = GLES20.glGetString(GLES20.GL_RENDERER);
            cachedVendor = GLES20.glGetString(GLES20.GL_VENDOR);
            cachedGlVersion = GLES20.glGetString(GLES20.GL_VERSION);
            EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
            EGL14.eglDestroySurface(dpy, surf);
            EGL14.eglDestroyContext(dpy, ectx);
            EGL14.eglTerminate(dpy);
        } catch (Exception e) {
            cachedRenderer = "Probe error";
            cachedVendor = "Unknown";
            cachedGlVersion = "Unknown";
        }
    }

    // 3. Device
    public static Map<String, String> getDeviceInfo() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("Model", Build.MANUFACTURER + " " + Build.MODEL);
        map.put("Brand / Device", Build.BRAND + " / " + Build.DEVICE);
        map.put("Android Version", "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        map.put("Security Patch", Build.VERSION.SDK_INT >= 23 ? Build.VERSION.SECURITY_PATCH : "Android 5.x");
        map.put("Build ID", Build.DISPLAY);
        map.put("Product / Board", Build.PRODUCT + " / " + Build.BOARD);
        map.put("Hardware / ABI", Build.HARDWARE + " (" + (Build.SUPPORTED_64_BIT_ABIS.length > 0 ? "64-bit" : "32-bit") + ")");
        map.put("Bootloader", Build.BOOTLOADER != null && !Build.BOOTLOADER.isEmpty() ? Build.BOOTLOADER : "Unknown");
        map.put("Kernel", System.getProperty("os.version", "Unknown"));
        map.put("Java / ART VM", System.getProperty("java.vm.name", "ART") + " " + System.getProperty("java.vm.version", ""));
        long upSec = android.os.SystemClock.elapsedRealtime() / 1000L;
        map.put("System Uptime", (upSec / 3600) + "h " + ((upSec % 3600) / 60) + "m");
        String treble = getProp("ro.treble.enabled");
        String dynPart = getProp("ro.boot.dynamic_partitions");
        map.put("Treble / Dynamic", ("true".equals(treble) ? "Treble Yes" : "Treble N/A") + " • " + ("true".equals(dynPart) ? "Dynamic" : "Standard"));
        map.put("Root Status", isRooted() ? "Rooted (su/test-keys detected)" : "Not Rooted");
        String vb = getProp("ro.boot.verifiedbootstate");
        map.put("Verified Boot", vb.isEmpty() ? "Locked / Unknown" : vb.toUpperCase(Locale.US));
        map.put("Locale / Timezone", Locale.getDefault().toString() + " • " + java.util.TimeZone.getDefault().getID());
        return map;
    }

    public static boolean isRooted() {
        if (Build.TAGS != null && Build.TAGS.contains("test-keys")) return true;
        String[] paths = {"/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su", "/data/local/xbin/su"};
        for (String p : paths) {
            if (new File(p).exists()) return true;
        }
        return false;
    }

    // 4. Memory & Storage
    public static Map<String, String> getMemoryInfo(Context ctx) {
        Map<String, String> map = new LinkedHashMap<>();
        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        long totalRam = mi.totalMem;
        long freeRam = mi.availMem;
        long usedRam = totalRam - freeRam;
        map.put("Total RAM", formatBytes(totalRam));
        map.put("Used RAM", formatBytes(usedRam) + " (" + (100 * usedRam / Math.max(1, totalRam)) + "%)");
        map.put("Available RAM", formatBytes(freeRam));
        map.put("Low Memory State", mi.lowMemory ? "Yes" : "No");

        StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
        long totalSto = sf.getTotalBytes();
        long freeSto = sf.getAvailableBytes();
        long usedSto = totalSto - freeSto;
        map.put("Internal Storage", formatBytes(totalSto));
        map.put("Storage Used", formatBytes(usedSto) + " (" + (100 * usedSto / Math.max(1, totalSto)) + "%)");
        map.put("Storage Free", formatBytes(freeSto));
        return map;
    }

    public static int getRamUsedPercent(Context ctx) {
        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return (int) (100L * (mi.totalMem - mi.availMem) / Math.max(1L, mi.totalMem));
    }

    // 5. Display
    public static Map<String, String> getDisplayInfo(Context ctx) {
        Map<String, String> map = new LinkedHashMap<>();
        WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
        Display display = wm.getDefaultDisplay();
        DisplayMetrics dm = new DisplayMetrics();
        display.getRealMetrics(dm);
        map.put("Resolution", dm.widthPixels + " × " + dm.heightPixels + " px");
        map.put("Density (DPI)", dm.densityDpi + " dpi (" + String.format(Locale.US, "%.2fx", dm.density) + ")");
        double inches = Math.hypot(dm.widthPixels / (double) dm.xdpi, dm.heightPixels / (double) dm.ydpi);
        map.put("Physical Size", String.format(Locale.US, "%.2f in", inches));
        map.put("Refresh Rate", String.format(Locale.US, "%.1f Hz", display.getRefreshRate()));
        Display.HdrCapabilities hdr = Build.VERSION.SDK_INT >= 24 ? display.getHdrCapabilities() : null;
        if (hdr != null && hdr.getSupportedHdrTypes().length > 0) {
            List<String> types = new ArrayList<>();
            for (int t : hdr.getSupportedHdrTypes()) {
                if (t == Display.HdrCapabilities.HDR_TYPE_HDR10) types.add("HDR10");
                else if (t == Display.HdrCapabilities.HDR_TYPE_HLG) types.add("HLG");
                else if (t == Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION) types.add("Dolby Vision");
                else if (t == Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS) types.add("HDR10+");
            }
            map.put("HDR Support", types.isEmpty() ? "Supported" : String.join(", ", types));
        } else {
            map.put("HDR Support", "SDR Only");
        }
        map.put("Wide Color Gamut", (Build.VERSION.SDK_INT >= 26 && display.isWideColorGamut()) ? "Yes (DCI-P3 / 10-bit)" : "Standard sRGB (8-bit)");
        return map;
    }

    // 6. Battery
    public static float getBatteryTempCelsius(Context ctx) {
        Intent bi = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (bi == null) return 0f;
        return bi.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;
    }

    public static int getBatteryLevel(Context ctx) {
        Intent bi = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (bi == null) return 0;
        int lvl = bi.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = bi.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        return (int) (100f * lvl / Math.max(1, scale));
    }

    public static Map<String, String> getBatteryInfo(Context ctx) {
        Map<String, String> map = new LinkedHashMap<>();
        Intent bi = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        BatteryManager bm = (BatteryManager) ctx.getSystemService(Context.BATTERY_SERVICE);
        if (bi != null) {
            int lvl = getBatteryLevel(ctx);
            int status = bi.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            String statusStr = status == BatteryManager.BATTERY_STATUS_CHARGING ? "Charging" :
                    (status == BatteryManager.BATTERY_STATUS_FULL ? "Full" : "Discharging");
            int plugged = bi.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            String plugStr = plugged == BatteryManager.BATTERY_PLUGGED_AC ? "AC" :
                    (plugged == BatteryManager.BATTERY_PLUGGED_USB ? "USB" :
                    (plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS ? "Wireless" : "Unplugged"));
            int health = bi.getIntExtra(BatteryManager.EXTRA_HEALTH, -1);
            String healthStr = health == BatteryManager.BATTERY_HEALTH_GOOD ? "Good" :
                    (health == BatteryManager.BATTERY_HEALTH_OVERHEAT ? "Overheat" :
                    (health == BatteryManager.BATTERY_HEALTH_DEAD ? "Dead" : "Normal"));
            float tempC = bi.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;
            int volt = bi.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
            String tech = bi.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);

            map.put("Level", lvl + "% (" + statusStr + ")");
            map.put("Power Source", plugStr);
            map.put("Health", healthStr);
            map.put("Temperature", UiKit.formatTemp(ctx, tempC));
            map.put("Voltage", volt + " mV");
            map.put("Technology", tech != null ? tech : "Li-ion");
        }
        if (bm != null) {
            long curUa = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            long curMa = Math.abs(curUa) > 10000 ? curUa / 1000 : curUa;
            map.put("Current Draw", curMa + " mA");
            long cc = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
            int lvl = getBatteryLevel(ctx);
            if (cc > 0 && lvl > 5) {
                long estMah = (cc / 1000L) * 100L / lvl;
                map.put("Est. Capacity", estMah + " mAh");
            } else {
                map.put("Est. Capacity", "System Restricted");
            }
        }
        return map;
    }

    // 7. Sensors
    public static List<Sensor> getAllSensors(Context ctx) {
        SensorManager sm = (SensorManager) ctx.getSystemService(Context.SENSOR_SERVICE);
        return sm != null ? sm.getSensorList(Sensor.TYPE_ALL) : new ArrayList<>();
    }

    // 8. Camera2
    public static List<Map<String, String>> getCameraInfos(Context ctx) {
        List<Map<String, String>> list = new ArrayList<>();
        try {
            CameraManager cm = (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return list;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                Map<String, String> m = new LinkedHashMap<>();
                Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                String faceStr = facing != null && facing == CameraCharacteristics.LENS_FACING_FRONT ? "Front" :
                        (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK ? "Rear" : "External");
                m.put("Camera ID", "ID " + id + " (" + faceStr + ")");
                Size px = cc.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE);
                if (px != null) {
                    double mp = (px.getWidth() * (double) px.getHeight()) / 1_000_000.0;
                    m.put("Resolution", String.format(Locale.US, "%.1f MP (%dx%d)", mp, px.getWidth(), px.getHeight()));
                }
                float[] aps = cc.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES);
                if (aps != null && aps.length > 0) m.put("Aperture", "f/" + aps[0]);
                float[] fls = cc.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
                if (fls != null && fls.length > 0) m.put("Focal Length", fls[0] + " mm");
                Integer hw = cc.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL);
                String hwStr = "LIMITED";
                if (hw != null) {
                    if (hw == CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3) hwStr = "LEVEL_3 (Pro)";
                    else if (hw == CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL) hwStr = "FULL";
                    else if (hw == CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY) hwStr = "LEGACY";
                }
                m.put("Camera2 Level", hwStr);
                list.add(m);
            }
        } catch (Exception ignored) {}
        return list;
    }

    // 9. Network
    public static Map<String, String> getNetworkInfo(Context ctx) {
        Map<String, String> map = new LinkedHashMap<>();
        ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm != null) {
            Network net = Build.VERSION.SDK_INT >= 23 ? cm.getActiveNetwork() : null;
            NetworkCapabilities nc = net != null ? cm.getNetworkCapabilities(net) : null;
            if (nc != null) {
                String type = nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? "Wi-Fi" :
                        (nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? "Cellular" :
                        (nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? "Ethernet" : "Other"));
                map.put("Active Connection", type);
                map.put("Downstream Est.", (nc.getLinkDownstreamBandwidthKbps() / 1000) + " Mbps");
            } else {
                map.put("Active Connection", "Offline");
            }
        }
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null && wm.isWifiEnabled()) {
                WifiInfo wi = wm.getConnectionInfo();
                map.put("Wi-Fi Link Speed", wi.getLinkSpeed() + " Mbps (" + wi.getFrequency() + " MHz)");
                if (Build.VERSION.SDK_INT >= 30) {
                    int std = wi.getWifiStandard();
                    String stdStr = std == 6 ? "Wi-Fi 6 (802.11ax)" : (std == 5 ? "Wi-Fi 5 (802.11ac)" :
                            (std == 4 ? "Wi-Fi 4 (802.11n)" : (std == 8 ? "Wi-Fi 7 (802.11be)" : "Standard " + std)));
                    map.put("Wi-Fi Standard", stdStr);
                }
            } else {
                map.put("Wi-Fi Status", "Disabled");
            }
        } catch (Exception e) {
            map.put("Wi-Fi Status", "Permission Needed");
        }
        try {
            TelephonyManager tm = (TelephonyManager) ctx.getSystemService(Context.TELEPHONY_SERVICE);
            if (tm != null) {
                String op = tm.getNetworkOperatorName();
                map.put("SIM / Carrier", (op == null || op.isEmpty()) ? "No SIM / Unknown" : op);
            }
        } catch (Exception ignored) {}
        try {
            BluetoothManager bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
            BluetoothAdapter ba = bm != null ? bm.getAdapter() : null;
            boolean ble = ctx.getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE);
            map.put("Bluetooth", (ba != null && ba.isEnabled() ? "ON" : "OFF") + (ble ? " (BLE Supported)" : ""));
        } catch (Exception e) {
            map.put("Bluetooth", "Available");
        }
        NfcAdapter nfc = NfcAdapter.getDefaultAdapter(ctx);
        map.put("NFC", nfc == null ? "Not Present" : (nfc.isEnabled() ? "ON" : "OFF"));
        boolean gps = ctx.getPackageManager().hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS);
        map.put("GPS Hardware", gps ? "Present" : "Not Present");
        return map;
    }

    // 10. Installed Apps
    public static List<String[]> getInstalledApps(Context ctx) {
        List<String[]> rows = new ArrayList<>();
        PackageManager pm = ctx.getPackageManager();
        List<PackageInfo> pkgs = pm.getInstalledPackages(PackageManager.GET_PERMISSIONS);
        for (PackageInfo pi : pkgs) {
            boolean isSys = (pi.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            if (isSys) continue; // Show user apps first for clarity
            String label = pi.applicationInfo.loadLabel(pm).toString();
            int permCount = pi.requestedPermissions != null ? pi.requestedPermissions.length : 0;
            rows.add(new String[]{
                label,
                pi.packageName,
                "Target SDK " + pi.applicationInfo.targetSdkVersion + " • " + permCount + " perms"
            });
        }
        return rows;
    }

    // Fake-Hardware Checker
    public static List<String[]> runFakeHardwareAudit(Context ctx) {
        List<String[]> checks = new ArrayList<>();
        // 1. RAM Consistency
        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        double ramGb = mi.totalMem / (1024.0 * 1024.0 * 1024.0);
        checks.add(new String[]{
            "Real Kernel RAM",
            String.format(Locale.US, "%.2f GB actual", ramGb),
            ramGb >= 1.5 ? "PASS" : "WARN"
        });
        // 2. Storage Consistency
        StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
        double stoGb = sf.getTotalBytes() / (1024.0 * 1024.0 * 1024.0);
        checks.add(new String[]{
            "Real Partition Storage",
            String.format(Locale.US, "%.1f GB usable", stoGb),
            stoGb >= 8.0 ? "PASS" : "WARN"
        });
        // 3. Build Fingerprint vs Brand/Model
        boolean testKeys = Build.TAGS != null && Build.TAGS.contains("test-keys");
        checks.add(new String[]{
            "ROM Signing Keys",
            testKeys ? "Unofficial test-keys" : "Official release-keys",
            testKeys ? "WARN" : "PASS"
        });
        // 4. Verified Boot
        String vb = getProp("ro.boot.verifiedbootstate");
        boolean vbOk = vb.isEmpty() || vb.equalsIgnoreCase("green");
        checks.add(new String[]{
            "Verified Boot State",
            vb.isEmpty() ? "Green / Standard" : vb.toUpperCase(Locale.US),
            vbOk ? "PASS" : "WARN"
        });
        // 5. Sensor Count (Fake clones often omit gyro/magnetometer)
        int sensors = getAllSensors(ctx).size();
        checks.add(new String[]{
            "Hardware Sensor Array",
            sensors + " sensors detected",
            sensors >= 8 ? "PASS" : "WARN"
        });
        // 6. GPU vs SoC sanity
        if (cachedRenderer == null) probeOpenGL();
        boolean swRender = cachedRenderer != null && (cachedRenderer.toLowerCase(Locale.US).contains("swiftshader") || cachedRenderer.toLowerCase(Locale.US).contains("llvmpipe"));
        checks.add(new String[]{
            "Hardware GPU Silicon",
            cachedRenderer != null ? cachedRenderer : "Unknown",
            swRender ? "WARN" : "PASS"
        });
        return checks;
    }

    // Export Reports (TXT, JSON, PDF)
    public static File exportReport(Context ctx, String format) throws Exception {
        File dir = new File(ctx.getCacheDir(), "reports");
        if (!dir.exists()) dir.mkdirs();
        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());

        Map<String, Map<String, String>> sections = new LinkedHashMap<>();
        sections.put("Device", getDeviceInfo());
        sections.put("CPU", getCpuInfo(ctx));
        sections.put("GPU", getGpuInfo(ctx));
        sections.put("Memory & Storage", getMemoryInfo(ctx));
        sections.put("Display", getDisplayInfo(ctx));
        sections.put("Battery", getBatteryInfo(ctx));
        sections.put("Network", getNetworkInfo(ctx));

        if ("json".equalsIgnoreCase(format)) {
            JSONObject root = new JSONObject();
            root.put("app", "SpecLab v" + UiKit.appVersionName(ctx));
            root.put("generatedAt", ts);
            for (Map.Entry<String, Map<String, String>> sec : sections.entrySet()) {
                JSONObject o = new JSONObject();
                for (Map.Entry<String, String> kv : sec.getValue().entrySet()) {
                    o.put(kv.getKey(), kv.getValue());
                }
                root.put(sec.getKey(), o);
            }
            JSONArray cams = new JSONArray();
            for (Map<String, String> cm : getCameraInfos(ctx)) {
                cams.put(new JSONObject(cm));
            }
            root.put("Cameras", cams);
            File out = new File(dir, "SpecLab_Report_" + ts + ".json");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                fos.write(root.toString(2).getBytes("UTF-8"));
            }
            return out;
        } else if ("txt".equalsIgnoreCase(format)) {
            StringBuilder sb = new StringBuilder();
            sb.append("=== SPECLAB v").append(UiKit.appVersionName(ctx)).append(" HARDWARE REPORT ===\nGenerated: ").append(ts).append("\n\n");
            for (Map.Entry<String, Map<String, String>> sec : sections.entrySet()) {
                sb.append("[").append(sec.getKey().toUpperCase(Locale.US)).append("]\n");
                for (Map.Entry<String, String> kv : sec.getValue().entrySet()) {
                    sb.append("  ").append(kv.getKey()).append(": ").append(kv.getValue()).append("\n");
                }
                sb.append("\n");
            }
            File out = new File(dir, "SpecLab_Report_" + ts + ".txt");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                fos.write(sb.toString().getBytes("UTF-8"));
            }
            return out;
        } else {
            // Native PDF via PdfDocument
            PdfDocument pdf = new PdfDocument();
            int pageW = 595, pageH = 842;
            int pageNum = 1;
            PdfDocument.Page page = pdf.startPage(new PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create());
            Canvas c = page.getCanvas();
            Paint bg = new Paint();
            bg.setColor(Color.parseColor("#0A0E1A"));
            c.drawRect(0, 0, pageW, pageH, bg);

            Paint titleP = new Paint(Paint.ANTI_ALIAS_FLAG);
            titleP.setColor(Color.parseColor("#00F0FF"));
            titleP.setTextSize(20f);
            titleP.setFakeBoldText(true);

            Paint secP = new Paint(Paint.ANTI_ALIAS_FLAG);
            secP.setColor(Color.parseColor("#FF00E5"));
            secP.setTextSize(13f);
            secP.setFakeBoldText(true);

            Paint bodyP = new Paint(Paint.ANTI_ALIAS_FLAG);
            bodyP.setColor(Color.parseColor("#E8F4FA"));
            bodyP.setTextSize(10f);

            int y = 44;
            c.drawText("SpecLab Hardware Diagnostics Report", 32, y, titleP);
            y += 18;
            c.drawText("Device: " + Build.MANUFACTURER + " " + Build.MODEL + "  |  " + ts, 32, y, bodyP);
            y += 24;

            for (Map.Entry<String, Map<String, String>> sec : sections.entrySet()) {
                if (y > pageH - 80) {
                    pdf.finishPage(page);
                    pageNum++;
                    page = pdf.startPage(new PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create());
                    c = page.getCanvas();
                    c.drawRect(0, 0, pageW, pageH, bg);
                    y = 44;
                }
                c.drawText(sec.getKey().toUpperCase(Locale.US), 32, y, secP);
                y += 16;
                for (Map.Entry<String, String> kv : sec.getValue().entrySet()) {
                    if (y > pageH - 40) {
                        pdf.finishPage(page);
                        pageNum++;
                        page = pdf.startPage(new PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create());
                        c = page.getCanvas();
                        c.drawRect(0, 0, pageW, pageH, bg);
                        y = 44;
                    }
                    String line = kv.getKey() + ": " + kv.getValue();
                    if (line.length() > 92) line = line.substring(0, 89) + "...";
                    c.drawText(line, 40, y, bodyP);
                    y += 14;
                }
                y += 10;
            }
            pdf.finishPage(page);
            File out = new File(dir, "SpecLab_Report_" + ts + ".pdf");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                pdf.writeTo(fos);
            }
            pdf.close();
            return out;
        }
    }

    public static String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb);
        return String.format(Locale.US, "%.2f GB", mb / 1024.0);
    }
}
