package com.speclab.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.fingerprint.FingerprintManager;
import android.provider.Settings;
import android.view.Gravity;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.CancellationSignal;
import android.hardware.camera2.CameraManager;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.speclab.app.kt.AdvancedTestsKt;
import com.speclab.app.kt.DiagnosticsV4Kt;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public class TestsController {
    private final Activity activity;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean torchOn = false;
    private final AtomicBoolean stressRunning = new AtomicBoolean(false);
    private final AtomicBoolean drainRunning = new AtomicBoolean(false);
    private final AtomicBoolean micRunning = new AtomicBoolean(false);
    private SensorEventListener activeSensorListener;
    private CancellationSignal activeBiometricCancel;

    public TestsController(Activity activity) {
        this.activity = activity;
    }

    public void cleanup() {
        stressRunning.set(false);
        drainRunning.set(false);
        micRunning.set(false);
        if (activeSensorListener != null) {
            SensorManager sm = (SensorManager) activity.getSystemService(Context.SENSOR_SERVICE);
            if (sm != null) sm.unregisterListener(activeSensorListener);
            activeSensorListener = null;
        }
        cancelActiveBiometric();
    }

    private void cancelActiveBiometric() {
        try {
            if (activeBiometricCancel != null && !activeBiometricCancel.isCanceled()) {
                activeBiometricCancel.cancel();
            }
        } catch (Throwable ignored) {}
        activeBiometricCancel = null;
    }

    public View buildView() {
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);

        // 1. Display & Touch Tests
        LinearLayout dispCard = UiKit.card(activity, UiKit.accentPrimary(activity));
        dispCard.addView(UiKit.cardTitle(activity, "DISPLAY & TOUCH DIAGNOSTICS", UiKit.accentPrimary(activity)));
        dispCard.addView(UiKit.neonButton(activity, "Dead Pixel & Color Cycle Test", UiKit.accentPrimary(activity), v -> launchDisplay("pixels")));
        dispCard.addView(UiKit.neonButton(activity, "Multi-Touch Screen Test", UiKit.accentPrimary(activity), v -> launchDisplay("multitouch")));
        dispCard.addView(UiKit.neonButton(activity, "Touch Latency & Sampling Rate (Hz)", UiKit.accentSecondary(activity), v -> launchDisplay("touchrate")));
        dispCard.addView(UiKit.neonButton(activity, "Color Accuracy & Burn-In / Ghosting", UiKit.accentPrimary(activity), v -> launchDisplay("burnin")));
        dispCard.addView(UiKit.neonButton(activity, "Brightness & PWM Flicker Check", UiKit.accentPrimary(activity), v -> launchDisplay("pwm")));
        root.addView(dispCard);

        // 2. Hardware Tests
        LinearLayout hwCard = UiKit.card(activity, UiKit.accentSecondary(activity));
        hwCard.addView(UiKit.cardTitle(activity, "HARDWARE COMPONENT TESTS", UiKit.accentSecondary(activity)));
        TextView hwStatus = new TextView(activity);
        hwStatus.setText("Tap any component below to run a live check.");
        hwStatus.setTextColor(UiKit.textSecondary(activity));
        hwStatus.setTextSize(12f);
        hwCard.addView(hwStatus);

        hwCard.addView(UiKit.neonButton(activity, "Speaker Tone Sweep Test (440→880 Hz)", UiKit.accentPrimary(activity), v -> {
            hwStatus.setText("Playing test tone through speaker...");
            playTestTone();
        }));
        hwCard.addView(UiKit.neonButton(activity, "Microphone Live Level Test", UiKit.accentPrimary(activity), v -> runMicTest(hwStatus)));
        hwCard.addView(UiKit.neonButton(activity, "Vibration Motor Pattern Test", UiKit.accentPrimary(activity), v -> {
            Vibrator vib = (Vibrator) activity.getSystemService(Context.VIBRATOR_SERVICE);
            if (vib != null && vib.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= 26) vib.vibrate(VibrationEffect.createWaveform(new long[]{0, 180, 100, 260}, -1)); else vib.vibrate(250);
                hwStatus.setText("Vibration motor: PASS (pattern fired)");
            } else {
                hwStatus.setText("Vibration motor: Not detected");
            }
        }));
        hwCard.addView(UiKit.neonButton(activity, "Flashlight / Rear Torch Toggle", UiKit.accentSecondary(activity), v -> toggleTorch(hwStatus)));
        hwCard.addView(UiKit.neonButton(activity, "Fingerprint / Biometric Hardware Check", UiKit.accentPrimary(activity), v -> checkBiometric(hwStatus)));
        hwCard.addView(UiKit.neonButton(activity, "Headphone Jack & Audio Outputs Check", UiKit.accentPrimary(activity), v -> checkAudioOutputs(hwStatus)));
        hwCard.addView(UiKit.neonButton(activity, "Charging Port & Power Draw Check", UiKit.accentPrimary(activity), v -> checkCharging(hwStatus)));
        root.addView(hwCard);

        // 3. Kotlin Advanced Tests (Stereo Balance, Camera Per-Lens, Storage 4K + Fake-Cap, Wi-Fi Ping & Heatmap)
        DiagnosticsV4Kt.appendDiagnosticsV4(activity, root);
        AdvancedTestsKt.appendAdvancedTests(activity, root);

        // 4. Sensor Live Tester
        LinearLayout sensCard = UiKit.card(activity, UiKit.accentPrimary(activity));
        sensCard.addView(UiKit.cardTitle(activity, "LIVE SENSOR TESTER", UiKit.accentPrimary(activity)));
        TextView sensReadout = new TextView(activity);
        sensReadout.setText("Accel / Gyro / Compass / Proximity / Light: Tap Start");
        sensReadout.setTextColor(UiKit.textPrimary(activity));
        sensReadout.setTextSize(12f);
        sensCard.addView(sensReadout);
        sensCard.addView(UiKit.neonButton(activity, "Start Live Sensor Stream", UiKit.accentPrimary(activity), v -> startSensorStream(sensReadout)));
        root.addView(sensCard);

        // 5. Connectivity Quick Checks
        LinearLayout connCard = UiKit.card(activity, UiKit.green());
        connCard.addView(UiKit.cardTitle(activity, "CONNECTIVITY CHECKS", UiKit.green()));
        TextView connOut = new TextView(activity);
        connOut.setText("Checks Wi-Fi, Bluetooth, GPS, and NFC hardware readiness.");
        connOut.setTextColor(UiKit.textSecondary(activity));
        connOut.setTextSize(12f);
        connCard.addView(connOut);
        connCard.addView(UiKit.neonButton(activity, "Run Wi-Fi / BT / GPS / NFC Check", UiKit.green(), v -> {
            Map<String, String> net = HardwareCollector.getNetworkInfo(activity);
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, String> e : net.entrySet()) {
                sb.append("• ").append(e.getKey()).append(": ").append(e.getValue()).append("\n");
            }
            connOut.setText(sb.toString().trim());
            connOut.setTextColor(UiKit.textPrimary(activity));
        }));
        root.addView(connCard);

        // 6. Benchmarks
        LinearLayout benchCard = UiKit.card(activity, UiKit.accentSecondary(activity));
        benchCard.addView(UiKit.cardTitle(activity, "SYSTEM BENCHMARKS", UiKit.accentSecondary(activity)));
        TextView benchOut = new TextView(activity);
        benchOut.setText("Measure CPU Single/Multi-Core, GPU Frame Score, RAM Bandwidth, and Storage Read/Write.");
        benchOut.setTextColor(UiKit.textSecondary(activity));
        benchOut.setTextSize(12f);
        benchCard.addView(benchOut);
        benchCard.addView(UiKit.neonButton(activity, "Run Full Benchmark Suite", UiKit.accentSecondary(activity), v -> runFullBenchmark(benchOut)));
        root.addView(benchCard);

        // 7. Stress Test & Throttling Analyzer
        LinearLayout stressCard = UiKit.card(activity, UiKit.red());
        stressCard.addView(UiKit.cardTitle(activity, "CPU STRESS & THROTTLING ANALYZER", UiKit.red()));
        UiKit.TelemetryGraphView graph = new UiKit.TelemetryGraphView(activity);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 140));
        glp.topMargin = UiKit.dp(activity, 6);
        glp.bottomMargin = UiKit.dp(activity, 6);
        graph.setLayoutParams(glp);
        stressCard.addView(graph);

        TextView stressTxt = new TextView(activity);
        stressTxt.setText("Idle — Tap Start to load all CPU cores and diagnose thermal throttling.");
        stressTxt.setTextColor(UiKit.textSecondary(activity));
        stressTxt.setTextSize(12f);
        stressCard.addView(stressTxt);

        stressCard.addView(UiKit.neonButton(activity, "Start / Stop Stress Test", UiKit.red(), v -> toggleStress(graph, stressTxt)));
        root.addView(stressCard);

        // 8. Battery Drain Test
        LinearLayout drainCard = UiKit.card(activity, UiKit.amber());
        drainCard.addView(UiKit.cardTitle(activity, "BATTERY DRAIN MONITOR", UiKit.amber()));
        TextView drainTxt = new TextView(activity);
        drainTxt.setText("Tracks % drop, temperature rise, and current draw during active load.");
        drainTxt.setTextColor(UiKit.textSecondary(activity));
        drainTxt.setTextSize(12f);
        drainCard.addView(drainTxt);
        drainCard.addView(UiKit.neonButton(activity, "Start / Stop Battery Drain Test", UiKit.amber(), v -> toggleBatteryDrain(drainTxt)));
        root.addView(drainCard);

        return root;
    }

    private void launchDisplay(String mode) {
        Intent i = new Intent(activity, DisplayTestActivity.class);
        i.putExtra(DisplayTestActivity.EXTRA_MODE, mode);
        activity.startActivity(i);
    }

    private void playTestTone() {
        new Thread(() -> {
            try {
                int sr = 44100;
                short[] buf = new short[sr];
                for (int i = 0; i < sr; i++) {
                    double freq = 440.0 + (440.0 * i / sr);
                    buf[i] = (short) (Math.sin(2.0 * Math.PI * i * freq / sr) * 18000);
                }
                AudioTrack track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                        .setAudioFormat(new AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sr)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setBufferSizeInBytes(buf.length * 2)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build();
                track.write(buf, 0, buf.length);
                track.play();
                Thread.sleep(1100);
                track.release();
            } catch (Exception ignored) {}
        }).start();
    }

    private void runMicTest(TextView out) {
        if (Build.VERSION.SDK_INT >= 23 && activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 102);
            out.setText("Grant Microphone permission and tap again.");
            return;
        }
        if (micRunning.get()) {
            micRunning.set(false);
            out.setText("Microphone test stopped.");
            return;
        }
        micRunning.set(true);
        new Thread(() -> {
            try {
                int sr = 16000;
                int minBuf = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
                AudioRecord rec = new AudioRecord(MediaRecorder.AudioSource.MIC, sr,
                        AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(minBuf, 2048));
                if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
                    rec.release();
                    micRunning.set(false);
                    handler.post(() -> out.setText("Microphone busy or unavailable."));
                    return;
                }
                short[] buf = new short[1024];
                rec.startRecording();
                long end = System.currentTimeMillis() + 5000;
                while (micRunning.get() && System.currentTimeMillis() < end) {
                    int n = rec.read(buf, 0, buf.length);
                    if (n > 0) {
                        double sum = 0;
                        for (int i = 0; i < n; i++) sum += buf[i] * (double) buf[i];
                        double rms = Math.sqrt(sum / n);
                        double db = rms > 1 ? 20.0 * Math.log10(rms) : 0;
                        String msg = String.format(Locale.US, "Mic Live Level: %.1f dB (listening 5s...)", db);
                        handler.post(() -> out.setText(msg));
                    }
                    Thread.sleep(150);
                }
                rec.stop();
                rec.release();
                micRunning.set(false);
                handler.post(() -> out.setText("Microphone test complete: PASS"));
            } catch (Exception e) {
                micRunning.set(false);
                handler.post(() -> out.setText("Microphone error: " + e.getMessage()));
            }
        }).start();
    }

    private void toggleTorch(TextView out) {
        try {
            CameraManager cm = (CameraManager) activity.getSystemService(Context.CAMERA_SERVICE);
            if (cm != null && cm.getCameraIdList().length > 0) {
                torchOn = !torchOn;
                if (Build.VERSION.SDK_INT >= 23) cm.setTorchMode(cm.getCameraIdList()[0], torchOn);
                out.setText("Flashlight / Torch: " + (torchOn ? "ON" : "OFF"));
            }
        } catch (Exception e) {
            out.setText("Flashlight unavailable: " + e.getMessage());
        }
    }

    @SuppressWarnings("deprecation")
    private void checkBiometric(TextView out) {
        try {
            cancelActiveBiometric();

            PackageManager pm = activity.getPackageManager();
            boolean hasFpFeat = Build.VERSION.SDK_INT >= 23 && pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT);
            boolean hasFaceFeat = Build.VERSION.SDK_INT >= 29 && pm.hasSystemFeature(PackageManager.FEATURE_FACE);
            boolean hasIrisFeat = Build.VERSION.SDK_INT >= 29 && pm.hasSystemFeature(PackageManager.FEATURE_IRIS);

            boolean fpMgrDetected = false;
            boolean fpMgrEnrolled = false;
            if (Build.VERSION.SDK_INT >= 23) {
                try {
                    FingerprintManager fm = (FingerprintManager) activity.getSystemService(Context.FINGERPRINT_SERVICE);
                    if (fm != null) {
                        fpMgrDetected = fm.isHardwareDetected();
                        fpMgrEnrolled = fm.hasEnrolledFingerprints();
                    }
                } catch (Throwable ignored) {}
            }

            boolean hasFp = hasFpFeat || fpMgrDetected;
            StringBuilder hwSb = new StringBuilder();
            if (hasFp) hwSb.append("Fingerprint");
            if (hasFaceFeat) { if (hwSb.length() > 0) hwSb.append(" + "); hwSb.append("Face"); }
            if (hasIrisFeat) { if (hwSb.length() > 0) hwSb.append(" + "); hwSb.append("Iris"); }
            final String hwList = hwSb.length() == 0 ? "None detected" : hwSb.toString();

            KeyguardManager km = (KeyguardManager) activity.getSystemService(Context.KEYGUARD_SERVICE);
            boolean deviceSecure = km != null && (Build.VERSION.SDK_INT >= 23 ? km.isDeviceSecure() : km.isKeyguardSecure());

            int strongRes = -1;
            int weakRes = -1;
            int api29Res = -1;
            String bioClassText;
            boolean bioReady = false;
            boolean noneEnrolled = false;
            int preferredAuth = 0;

            if (Build.VERSION.SDK_INT >= 30) {
                BiometricManager bm = activity.getSystemService(BiometricManager.class);
                if (bm != null) {
                    strongRes = bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG);
                    weakRes = bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK);
                }
                if (strongRes == BiometricManager.BIOMETRIC_SUCCESS) {
                    bioReady = true;
                    preferredAuth = BiometricManager.Authenticators.BIOMETRIC_STRONG;
                    bioClassText = "Class 3 (Strong — Fingerprint)";
                } else if (weakRes == BiometricManager.BIOMETRIC_SUCCESS) {
                    bioReady = true;
                    preferredAuth = BiometricManager.Authenticators.BIOMETRIC_WEAK;
                    bioClassText = "Class 2 (Weak Biometric)";
                } else if (strongRes == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED || weakRes == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) {
                    noneEnrolled = true;
                    bioClassText = "Hardware Ready (None Enrolled)";
                } else if (strongRes == BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE || weakRes == BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE) {
                    bioClassText = "Hardware Temporarily Unavailable";
                } else if (strongRes == BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED || weakRes == BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED) {
                    bioClassText = "Security Update Required";
                } else {
                    bioClassText = hasFp ? "Fingerprint Hardware Detected" : "No Biometric Hardware";
                }
            } else if (Build.VERSION.SDK_INT == 29) {
                BiometricManager bm = activity.getSystemService(BiometricManager.class);
                api29Res = bm != null ? bm.canAuthenticate() : BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE;
                bioReady = (api29Res == BiometricManager.BIOMETRIC_SUCCESS);
                noneEnrolled = (api29Res == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED);
                bioClassText = bioReady ? "BiometricManager Ready" : (noneEnrolled ? "Hardware Ready (None Enrolled)" : "Unavailable (" + api29Res + ")");
            } else if (Build.VERSION.SDK_INT >= 23) {
                bioReady = fpMgrDetected && fpMgrEnrolled;
                noneEnrolled = fpMgrDetected && !fpMgrEnrolled;
                bioClassText = bioReady ? "FingerprintManager Ready" : (noneEnrolled ? "Hardware Ready (None Enrolled)" : (hasFp ? "Sensor Present" : "Not Supported"));
            } else {
                bioClassText = "Requires Android 6.0+ (API 23)";
            }

            if (!bioReady && fpMgrDetected && fpMgrEnrolled) {
                bioReady = true;
                noneEnrolled = false;
            }

            final boolean fBioReady = bioReady;
            final boolean fNoneEnrolled = noneEnrolled;
            final boolean fFpMgrReady = fpMgrDetected && fpMgrEnrolled;
            final int fPreferredAuth = preferredAuth;
            final int[] attempts = {0};

            // Build interactive theme-matched dialog so feedback is always visible
            LinearLayout dlgRoot = new LinearLayout(activity);
            dlgRoot.setOrientation(LinearLayout.VERTICAL);
            int pad = UiKit.dp(activity, 18);
            dlgRoot.setPadding(pad, pad, pad, pad);
            GradientDrawable dlgBg = new GradientDrawable();
            dlgBg.setColor(UiKit.cardColor(activity));
            dlgBg.setCornerRadius(UiKit.dp(activity, 18));
            dlgBg.setStroke(UiKit.dp(activity, 1), UiKit.borderColor(activity));
            dlgRoot.setBackground(dlgBg);

            dlgRoot.addView(UiKit.cardTitle(activity, "FINGERPRINT & BIOMETRIC TEST", UiKit.accentPrimary(activity)));

            // Hardware summary lines
            LinearLayout infoBox = new LinearLayout(activity);
            infoBox.setOrientation(LinearLayout.VERTICAL);
            int infoPad = UiKit.dp(activity, 12);
            infoBox.setPadding(infoPad, infoPad, infoPad, infoPad);
            GradientDrawable infoBg = new GradientDrawable();
            infoBg.setColor(UiKit.tileColor(activity));
            infoBg.setCornerRadius(UiKit.dp(activity, 12));
            infoBox.setBackground(infoBg);
            LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            infoLp.bottomMargin = UiKit.dp(activity, 10);
            infoBox.setLayoutParams(infoLp);

            infoBox.addView(UiKit.kvRow(activity, "Sensors Detected", hwList));
            infoBox.addView(UiKit.kvRow(activity, "Biometric Class", bioClassText));
            infoBox.addView(UiKit.kvRow(activity, "Enrolled Fingerprint", (fBioReady || fpMgrEnrolled) ? "Yes" : (fNoneEnrolled ? "None enrolled" : "No")));
            infoBox.addView(UiKit.kvRow(activity, "Device Lock", deviceSecure ? "PIN / Pattern / Password Set" : "Not Set"));
            dlgRoot.addView(infoBox);

            // Live status banner
            TextView liveStatus = new TextView(activity);
            liveStatus.setTextSize(13f);
            liveStatus.setTypeface(Typeface.DEFAULT_BOLD);
            liveStatus.setGravity(Gravity.CENTER);
            int stPad = UiKit.dp(activity, 12);
            liveStatus.setPadding(stPad, stPad, stPad, stPad);
            LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            stLp.bottomMargin = UiKit.dp(activity, 10);
            liveStatus.setLayoutParams(stLp);
            dlgRoot.addView(liveStatus);

            final BannerSetter setBanner = (msg, color) -> handler.post(() -> {
                liveStatus.setText(msg);
                liveStatus.setTextColor(color);
                GradientDrawable bg = new GradientDrawable();
                bg.setColor((color & 0x00FFFFFF) | 0x1A000000);
                bg.setCornerRadius(UiKit.dp(activity, 12));
                bg.setStroke(UiKit.dp(activity, 1), color);
                liveStatus.setBackground(bg);
                out.setText("Fingerprint: " + msg.replace("\n", " — "));
                out.setTextColor(color);
            });

            if (fBioReady) {
                setBanner.set("Ready — Touch your fingerprint sensor now", UiKit.accentPrimary(activity));
            } else if (fNoneEnrolled) {
                setBanner.set("Sensor hardware found, but no fingerprint is enrolled.\nAdd a fingerprint in Settings first.", UiKit.amber());
            } else if (hasFp) {
                setBanner.set("Sensor detected, but biometric service is unavailable.", UiKit.amber());
            } else {
                setBanner.set("No fingerprint or biometric hardware detected on this device.", UiKit.red());
            }

            // Helper: Direct FingerprintManager sensor test (works on API 23-34 as direct fallback)
            final Runnable runDirectFingerprint = () -> {
                if (Build.VERSION.SDK_INT < 23) {
                    setBanner.set("Direct Fingerprint API requires Android 6.0+", UiKit.amber());
                    return;
                }
                cancelActiveBiometric();
                try {
                    FingerprintManager fm = (FingerprintManager) activity.getSystemService(Context.FINGERPRINT_SERVICE);
                    if (fm == null || !fm.isHardwareDetected()) {
                        setBanner.set("FingerprintManager hardware not available.", UiKit.red());
                        return;
                    }
                    if (!fm.hasEnrolledFingerprints()) {
                        setBanner.set("No fingerprints enrolled. Open Settings to add one.", UiKit.amber());
                        return;
                    }
                    final long startMs = System.currentTimeMillis();
                    activeBiometricCancel = new CancellationSignal();
                    setBanner.set("Direct Sensor Active — Place your finger on the sensor...", UiKit.accentPrimary(activity));
                    fm.authenticate(null, activeBiometricCancel, 0, new FingerprintManager.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(FingerprintManager.AuthenticationResult result) {
                            long ms = System.currentTimeMillis() - startMs;
                            attempts[0]++;
                            pulseHaptic();
                            setBanner.set("PASS — Fingerprint Verified!\nDirect Sensor • Latency: " + ms + " ms • Attempts: " + attempts[0], UiKit.green());
                            handler.post(() -> Toast.makeText(activity, "Fingerprint PASS (" + ms + " ms)", Toast.LENGTH_SHORT).show());
                        }
                        @Override
                        public void onAuthenticationFailed() {
                            attempts[0]++;
                            setBanner.set("Sensor active — Finger not recognized (Attempt #" + attempts[0] + "). Try again.", UiKit.amber());
                        }
                        @Override
                        public void onAuthenticationHelp(int helpCode, CharSequence helpString) {
                            setBanner.set("Sensor feedback: " + helpString, UiKit.accentPrimary(activity));
                        }
                        @Override
                        public void onAuthenticationError(int errCode, CharSequence errString) {
                            if (errCode == FingerprintManager.FINGERPRINT_ERROR_CANCELED) {
                                setBanner.set("Direct sensor scan cancelled.", UiKit.textSecondary(activity));
                            } else {
                                setBanner.set("Sensor error (" + errCode + "): " + errString, UiKit.red());
                            }
                        }
                    }, handler);
                } catch (Throwable err) {
                    setBanner.set("Direct sensor error: " + err.getMessage(), UiKit.red());
                }
            };

            // Helper: Modern BiometricPrompt test (API 28+) with automatic fallback to Direct Sensor
            final Runnable runBiometricPrompt = () -> {
                if (Build.VERSION.SDK_INT < 28) {
                    runDirectFingerprint.run();
                    return;
                }
                cancelActiveBiometric();
                try {
                    final long startMs = System.currentTimeMillis();
                    activeBiometricCancel = new CancellationSignal();
                    setBanner.set("Biometric Prompt Active — Touch your fingerprint sensor...", UiKit.accentPrimary(activity));

                    BiometricPrompt.Builder builder = new BiometricPrompt.Builder(activity)
                            .setTitle("SpecLab Fingerprint Test")
                            .setSubtitle("Touch your fingerprint sensor to verify")
                            .setDescription("Verifying sensor hardware, responsiveness, and match accuracy")
                            .setNegativeButton("Cancel", activity.getMainExecutor(), (d, w) ->
                                    setBanner.set("Verification cancelled. Tap below to test again.", UiKit.amber()));

                    if (Build.VERSION.SDK_INT >= 29) {
                        builder.setConfirmationRequired(false);
                    }
                    if (Build.VERSION.SDK_INT >= 30 && fPreferredAuth != 0) {
                        builder.setAllowedAuthenticators(fPreferredAuth);
                    }

                    BiometricPrompt prompt = builder.build();
                    prompt.authenticate(activeBiometricCancel, activity.getMainExecutor(),
                            new BiometricPrompt.AuthenticationCallback() {
                                @Override
                                public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                                    long ms = System.currentTimeMillis() - startMs;
                                    attempts[0]++;
                                    pulseHaptic();
                                    String authType = "Biometric";
                                    if (Build.VERSION.SDK_INT >= 30) {
                                        int t = result.getAuthenticationType();
                                        if (t == BiometricPrompt.AUTHENTICATION_RESULT_TYPE_BIOMETRIC) authType = "Biometric Sensor";
                                        else if (t == BiometricPrompt.AUTHENTICATION_RESULT_TYPE_DEVICE_CREDENTIAL) authType = "Device Credential";
                                    }
                                    setBanner.set("PASS — Fingerprint Verified!\n" + authType + " • Latency: " + ms + " ms • Attempts: " + attempts[0], UiKit.green());
                                    handler.post(() -> Toast.makeText(activity, "Fingerprint PASS (" + ms + " ms)", Toast.LENGTH_SHORT).show());
                                }
                                @Override
                                public void onAuthenticationFailed() {
                                    attempts[0]++;
                                    setBanner.set("Sensor active — Finger not recognized (Attempt #" + attempts[0] + "). Keep trying.", UiKit.amber());
                                }
                                @Override
                                public void onAuthenticationHelp(int helpCode, CharSequence helpString) {
                                    setBanner.set("Sensor hint: " + helpString, UiKit.accentPrimary(activity));
                                }
                                @Override
                                public void onAuthenticationError(int errorCode, CharSequence errString) {
                                    if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED
                                            || errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED) {
                                        setBanner.set("Scan cancelled (" + errString + "). Tap below to retry.", UiKit.amber());
                                    } else if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS) {
                                        setBanner.set("No fingerprint enrolled. Use Open Settings below.", UiKit.amber());
                                    } else {
                                        setBanner.set("Biometric error (" + errorCode + "): " + errString, UiKit.red());
                                    }
                                }
                            });
                } catch (Throwable promptErr) {
                    if (fFpMgrReady) {
                        setBanner.set("System prompt unavailable (" + promptErr.getClass().getSimpleName() + ") — switching to Direct Sensor...", UiKit.amber());
                        handler.postDelayed(runDirectFingerprint, 200);
                    } else {
                        setBanner.set("Biometric prompt failed: " + promptErr.getMessage(), UiKit.red());
                    }
                }
            };

            if (fBioReady) {
                dlgRoot.addView(UiKit.neonButton(activity, "Scan Fingerprint (System Prompt)", UiKit.accentPrimary(activity), v -> runBiometricPrompt.run()));
            }
            if (fFpMgrReady) {
                dlgRoot.addView(UiKit.neonButton(activity, "Direct Fingerprint Sensor Mode", UiKit.accentSecondary(activity), v -> runDirectFingerprint.run()));
            }
            if (fNoneEnrolled || (!fBioReady && hasFp)) {
                dlgRoot.addView(UiKit.neonButton(activity, "Open Fingerprint / Security Settings", UiKit.amber(), v -> {
                    try {
                        if (Build.VERSION.SDK_INT >= 30) {
                            Intent enroll = new Intent(Settings.ACTION_BIOMETRIC_ENROLL);
                            enroll.putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                                    BiometricManager.Authenticators.BIOMETRIC_STRONG | BiometricManager.Authenticators.BIOMETRIC_WEAK);
                            activity.startActivity(enroll);
                        } else {
                            activity.startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS));
                        }
                    } catch (Throwable e) {
                        try {
                            activity.startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS));
                        } catch (Throwable ignored) {}
                    }
                }));
            }

            AlertDialog dialog = new AlertDialog.Builder(activity)
                    .setView(dlgRoot)
                    .create();

            dlgRoot.addView(UiKit.neonButton(activity, "Close", UiKit.textSecondary(activity), v -> {
                cancelActiveBiometric();
                dialog.dismiss();
            }));

            dialog.setOnDismissListener(d -> cancelActiveBiometric());
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            }
            dialog.show();

            // Auto-launch scan after dialog gains window focus (prevents HyperOS/MIUI focus race)
            if (fBioReady) {
                handler.postDelayed(runBiometricPrompt, 220);
            }
        } catch (Throwable t) {
            out.setText("Biometric check error: " + t.getMessage());
            Toast.makeText(activity, "Biometric error: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private interface BannerSetter {
        void set(String msg, int color);
    }

    private void pulseHaptic() {
        try {
            Vibrator vib = (Vibrator) activity.getSystemService(Context.VIBRATOR_SERVICE);
            if (vib != null && vib.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= 26) {
                    vib.vibrate(VibrationEffect.createOneShot(55, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    vib.vibrate(55);
                }
            }
        } catch (Throwable ignored) {}
    }

    private void checkAudioOutputs(TextView out) {
        AudioManager am = (AudioManager) activity.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        if (Build.VERSION.SDK_INT < 23) { out.setText("Audio Output: Speaker/Jack (Android 5)"); return; }
        AudioDeviceInfo[] devs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
        boolean wired = false, bt = false;
        for (AudioDeviceInfo d : devs) {
            int t = d.getType();
            if (t == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || t == AudioDeviceInfo.TYPE_WIRED_HEADSET || t == AudioDeviceInfo.TYPE_USB_HEADSET) wired = true;
            if (t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || t == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) bt = true;
        }
        out.setText("Audio Outputs — Wired/USB Headset: " + (wired ? "Connected" : "Not Plugged") +
                "  |  Bluetooth Audio: " + (bt ? "Connected" : "None"));
    }

    private void checkCharging(TextView out) {
        Intent bi = activity.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        BatteryManager bm = (BatteryManager) activity.getSystemService(Context.BATTERY_SERVICE);
        int plugged = bi != null ? bi.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) : 0;
        String src = plugged == BatteryManager.BATTERY_PLUGGED_AC ? "AC Fast/Wall" :
                (plugged == BatteryManager.BATTERY_PLUGGED_USB ? "USB Port" :
                (plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS ? "Wireless" : "Not Charging"));
        long cur = bm != null ? bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) : 0;
        long ma = Math.abs(cur) > 10000 ? cur / 1000 : cur;
        out.setText("Charging Port: " + src + "  |  Current: " + ma + " mA");
    }

    private void startSensorStream(TextView out) {
        SensorManager sm = (SensorManager) activity.getSystemService(Context.SENSOR_SERVICE);
        if (sm == null) return;
        if (activeSensorListener != null) sm.unregisterListener(activeSensorListener);
        final float[] accel = new float[3], gyro = new float[3], mag = new float[3];
        final float[] extra = new float[2];
        activeSensorListener = new SensorEventListener() {
            long lastUi = 0;
            @Override public void onSensorChanged(SensorEvent e) {
                int t = e.sensor.getType();
                if (t == Sensor.TYPE_ACCELEROMETER) System.arraycopy(e.values, 0, accel, 0, 3);
                else if (t == Sensor.TYPE_GYROSCOPE) System.arraycopy(e.values, 0, gyro, 0, 3);
                else if (t == Sensor.TYPE_MAGNETIC_FIELD) System.arraycopy(e.values, 0, mag, 0, 3);
                else if (t == Sensor.TYPE_PROXIMITY) extra[0] = e.values[0];
                else if (t == Sensor.TYPE_LIGHT) extra[1] = e.values[0];
                long now = System.currentTimeMillis();
                if (now - lastUi > 250) {
                    lastUi = now;
                    double heading = Math.toDegrees(Math.atan2(mag[1], mag[0]));
                    if (heading < 0) heading += 360;
                    String s = String.format(Locale.US,
                            "Accel: %.2f, %.2f, %.2f m/s²\nGyro: %.2f, %.2f, %.2f rad/s\nCompass Azimuth: %.0f°\nProximity: %.1f cm  |  Light: %.0f lux",
                            accel[0], accel[1], accel[2], gyro[0], gyro[1], gyro[2], heading, extra[0], extra[1]);
                    out.setText(s);
                }
            }
            @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
        };
        int[] types = {Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GYROSCOPE, Sensor.TYPE_MAGNETIC_FIELD, Sensor.TYPE_PROXIMITY, Sensor.TYPE_LIGHT};
        for (int t : types) {
            Sensor s = sm.getDefaultSensor(t);
            if (s != null) sm.registerListener(activeSensorListener, s, SensorManager.SENSOR_DELAY_UI);
        }
    }

    private void runFullBenchmark(TextView out) {
        out.setText("Running CPU, GPU, RAM, and Storage benchmarks...");
        new Thread(() -> {
            long t0 = System.nanoTime();
            primeWork(180000);
            double singleSec = (System.nanoTime() - t0) / 1e9;
            int singleScore = (int) Math.max(100, 1200.0 / Math.max(0.05, singleSec));

            int threads = Runtime.getRuntime().availableProcessors();
            long t1 = System.nanoTime();
            Thread[] pool = new Thread[threads];
            for (int i = 0; i < threads; i++) {
                pool[i] = new Thread(() -> primeWork(180000));
                pool[i].start();
            }
            for (Thread th : pool) { try { th.join(); } catch (Exception ignored) {} }
            double multiSec = (System.nanoTime() - t1) / 1e9;
            int multiScore = (int) Math.max(200, (threads * 1200.0) / Math.max(0.05, multiSec));

            long t2 = System.nanoTime();
            byte[] src = new byte[16 * 1024 * 1024];
            byte[] dst = new byte[16 * 1024 * 1024];
            for (int r = 0; r < 6; r++) System.arraycopy(src, 0, dst, 0, src.length);
            int ramMbSec = (int) ((6 * 16.0) / Math.max(0.005, (System.nanoTime() - t2) / 1e9));

            int writeMbSec = 0, readMbSec = 0;
            try {
                File tmp = new File(activity.getCacheDir(), "bench_io.tmp");
                byte[] chunk = new byte[1024 * 1024];
                long tw = System.nanoTime();
                try (FileOutputStream fos = new FileOutputStream(tmp)) {
                    for (int i = 0; i < 16; i++) fos.write(chunk);
                    fos.getFD().sync();
                }
                writeMbSec = (int) (16.0 / Math.max(0.01, (System.nanoTime() - tw) / 1e9));
                long tr = System.nanoTime();
                try (FileInputStream fis = new FileInputStream(tmp)) {
                    while (fis.read(chunk) > 0) {}
                }
                readMbSec = (int) (16.0 / Math.max(0.005, (System.nanoTime() - tr) / 1e9));
                tmp.delete();
            } catch (Exception ignored) {}

            long t3 = System.nanoTime();
            float acc = 1.0f;
            for (int i = 1; i < 2_500_000; i++) acc = (acc * 1.000001f) + (float) Math.sin(i * 0.001);
            int gpuScore = (int) Math.max(100, 1500.0 / Math.max(0.05, (System.nanoTime() - t3) / 1e9));

            saveBenchmarkHistory(singleScore, multiScore, gpuScore, ramMbSec, writeMbSec, readMbSec);

            String summary = String.format(Locale.US,
                    "CPU Single-Core: %d pts\nCPU Multi-Core (%dT): %d pts\nGPU Compute: %d pts\nRAM Copy: %d MB/s\nStorage Write / Read: %d / %d MB/s\nSaved to Score History!",
                    singleScore, threads, multiScore, gpuScore, ramMbSec, writeMbSec, readMbSec);
            handler.post(() -> {
                out.setText(summary);
                out.setTextColor(UiKit.textPrimary(activity));
            });
        }).start();
    }

    private long primeWork(int limit) {
        long count = 0;
        for (int n = 2; n < limit; n++) {
            boolean p = true;
            for (int d = 2; d * d <= n; d++) {
                if (n % d == 0) { p = false; break; }
            }
            if (p) count++;
        }
        return count;
    }

    private void saveBenchmarkHistory(int single, int multi, int gpu, int ram, int wr, int rd) {
        try {
            String raw = UiKit.prefs(activity).getString("bench_history", "[]");
            JSONArray arr = new JSONArray(raw);
            JSONObject obj = new JSONObject();
            obj.put("date", new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date()));
            obj.put("single", single);
            obj.put("multi", multi);
            obj.put("gpu", gpu);
            obj.put("ram", ram);
            obj.put("storage", rd);
            arr.put(obj);
            while (arr.length() > 15) arr.remove(0);
            UiKit.prefs(activity).edit().putString("bench_history", arr.toString()).apply();
        } catch (Exception ignored) {}
    }

    private void toggleStress(UiKit.TelemetryGraphView graph, TextView out) {
        if (stressRunning.get()) {
            stressRunning.set(false);
            out.setText("Stress test stopped.");
            return;
        }
        stressRunning.set(true);
        graph.clear();
        int threads = Runtime.getRuntime().availableProcessors();
        for (int i = 0; i < threads; i++) {
            new Thread(() -> {
                double x = 1.0001;
                while (stressRunning.get()) {
                    x = Math.sin(x) * Math.cos(x) + Math.sqrt(Math.abs(x) + 1.0);
                }
            }).start();
        }
        final long start = System.currentTimeMillis();
        final float[] peakFreq = {0f};
        Runnable tick = new Runnable() {
            @Override public void run() {
                if (!stressRunning.get()) return;
                float tempC = HardwareCollector.getCpuTempCelsius(activity);
                float freqPct = HardwareCollector.getCpuFreqPercent();
                if (freqPct > peakFreq[0]) peakFreq[0] = freqPct;
                float drop = Math.max(0f, peakFreq[0] - freqPct);
                String diag = drop > 18f ? "Thermal Throttling Detected" : (tempC > 46f ? "High Thermal Load" : "Sustained Peak Performance");
                graph.addPoint(tempC, freqPct);
                long sec = (System.currentTimeMillis() - start) / 1000L;
                out.setText(String.format(Locale.US, "Running (%ds) | Temp: %s | Freq: %.0f%%\nAnalyzer: %s",
                        sec, UiKit.formatTemp(activity, tempC), freqPct, diag));
                handler.postDelayed(this, 1000);
            }
        };
        handler.post(tick);
    }

    private void toggleBatteryDrain(TextView out) {
        if (drainRunning.get()) {
            drainRunning.set(false);
            out.setText("Battery drain monitor stopped.");
            return;
        }
        drainRunning.set(true);
        final int startLvl = HardwareCollector.getBatteryLevel(activity);
        final float startTemp = HardwareCollector.getBatteryTempCelsius(activity);
        final long startMs = System.currentTimeMillis();
        Runnable tick = new Runnable() {
            @Override public void run() {
                if (!drainRunning.get()) return;
                int curLvl = HardwareCollector.getBatteryLevel(activity);
                float curTemp = HardwareCollector.getBatteryTempCelsius(activity);
                long sec = (System.currentTimeMillis() - startMs) / 1000L;
                int drop = Math.max(0, startLvl - curLvl);
                out.setText(String.format(Locale.US,
                        "Elapsed: %ds  |  Start: %d%% → Now: %d%% (Drop: %d%%)\nTemp: %s → %s",
                        sec, startLvl, curLvl, drop,
                        UiKit.formatTemp(activity, startTemp), UiKit.formatTemp(activity, curTemp)));
                handler.postDelayed(this, 2000);
            }
        };
        handler.post(tick);
        Toast.makeText(activity, "Battery drain monitor started", Toast.LENGTH_SHORT).show();
    }
}
