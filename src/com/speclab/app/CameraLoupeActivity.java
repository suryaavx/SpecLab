package com.speclab.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Collections;
import java.util.Locale;

public class CameraLoupeActivity extends Activity {
    private TextureView textureView;
    private ImageView frozenView;
    private TextView zoomBadge;
    private CameraDevice cameraDevice;
    private CameraCaptureSession captureSession;
    private CaptureRequest.Builder previewBuilder;
    private HandlerThread bgThread;
    private Handler bgHandler;
    private Rect sensorRect;
    private float maxZoom = 6f;
    private float currentZoom = 2f;
    private boolean torchOn = false;
    private boolean frozen = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        textureView = new TextureView(this);
        root.addView(textureView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        frozenView = new ImageView(this);
        frozenView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frozenView.setVisibility(View.GONE);
        root.addView(frozenView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Top overlay bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setBackgroundColor(0x99080C16);
        int pad = UiKit.dp(this, 14);
        topBar.setPadding(pad, UiKit.dp(this, 36), pad, pad);

        TextView title = new TextView(this);
        title.setText("SpecLab Camera Loupe");
        title.setTextColor(Color.WHITE);
        title.setTextSize(16f);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        topBar.addView(title);

        zoomBadge = new TextView(this);
        zoomBadge.setText("2.0x");
        zoomBadge.setTextColor(UiKit.accentPrimary(this));
        zoomBadge.setTextSize(15f);
        zoomBadge.setPadding(0, 0, UiKit.dp(this, 14), 0);
        topBar.addView(zoomBadge);

        TextView closeBtn = UiKit.neonButton(this, "Close", UiKit.red(), v -> finish());
        topBar.addView(closeBtn);
        root.addView(topBar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        // Bottom control bar
        LinearLayout botBar = new LinearLayout(this);
        botBar.setOrientation(LinearLayout.VERTICAL);
        botBar.setBackgroundColor(0xBB080C16);
        botBar.setPadding(pad, pad, pad, UiKit.dp(this, 28));

        SeekBar zoomSeek = new SeekBar(this);
        zoomSeek.setMax(100);
        zoomSeek.setProgress(25);
        zoomSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                currentZoom = 1.0f + (maxZoom - 1.0f) * (progress / 100f);
                zoomBadge.setText(String.format(Locale.US, "%.1fx", currentZoom));
                applyZoomAndTorch();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        botBar.addView(zoomSeek);

        TextView torchBtn = UiKit.neonButton(this, "Torch: OFF", UiKit.amber(), v -> {
            torchOn = !torchOn;
            ((TextView) v).setText(torchOn ? "Torch: ON" : "Torch: OFF");
            applyZoomAndTorch();
        });
        TextView freezeBtn = UiKit.neonButton(this, "Freeze Frame", UiKit.accentPrimary(this), v -> {
            frozen = !frozen;
            if (frozen) {
                Bitmap bmp = textureView.getBitmap();
                if (bmp != null) {
                    frozenView.setImageBitmap(bmp);
                    frozenView.setVisibility(View.VISIBLE);
                }
                ((TextView) v).setText("Unfreeze");
            } else {
                frozenView.setVisibility(View.GONE);
                ((TextView) v).setText("Freeze Frame");
            }
        });
        botBar.addView(UiKit.buttonRow(this, torchBtn, freezeBtn));
        root.addView(botBar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

        setContentView(root);

        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 301);
            return;
        }
        setupTexture();
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (req == 301 && res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) {
            setupTexture();
        } else {
            Toast.makeText(this, "Camera permission required for Loupe", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void setupTexture() {
        textureView.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) { openCamera(); }
            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) {}
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { return true; }
            @Override public void onSurfaceTextureUpdated(SurfaceTexture st) {}
        });
        if (textureView.isAvailable()) openCamera();
    }

    @SuppressLint("MissingPermission")
    private void openCamera() {
        try {
            bgThread = new HandlerThread("LoupeCam");
            bgThread.start();
            bgHandler = new Handler(bgThread.getLooper());
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return;
            String backId = null;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    backId = id;
                    sensorRect = cc.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE);
                    Float mz = cc.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM);
                    if (mz != null && mz > 1f) maxZoom = Math.min(mz, 10f);
                    break;
                }
            }
            if (backId == null && cm.getCameraIdList().length > 0) backId = cm.getCameraIdList()[0];
            if (backId == null) return;
            cm.openCamera(backId, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice cam) {
                    cameraDevice = cam;
                    startPreview();
                }
                @Override public void onDisconnected(CameraDevice cam) { cam.close(); }
                @Override public void onError(CameraDevice cam, int err) { cam.close(); }
            }, bgHandler);
        } catch (Throwable t) {
            Toast.makeText(this, "Camera open error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void startPreview() {
        try {
            SurfaceTexture st = textureView.getSurfaceTexture();
            if (st == null || cameraDevice == null) return;
            st.setDefaultBufferSize(1280, 720);
            Surface surface = new Surface(st);
            previewBuilder = cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            previewBuilder.addTarget(surface);
            previewBuilder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            cameraDevice.createCaptureSession(Collections.singletonList(surface), new CameraCaptureSession.StateCallback() {
                @Override public void onConfigured(CameraCaptureSession session) {
                    captureSession = session;
                    applyZoomAndTorch();
                }
                @Override public void onConfigureFailed(CameraCaptureSession session) {}
            }, bgHandler);
        } catch (Throwable ignored) {}
    }

    private void applyZoomAndTorch() {
        try {
            if (captureSession == null || previewBuilder == null) return;
            if (sensorRect != null) {
                int cropW = (int) (sensorRect.width() / currentZoom);
                int cropH = (int) (sensorRect.height() / currentZoom);
                int dx = (sensorRect.width() - cropW) / 2;
                int dy = (sensorRect.height() - cropH) / 2;
                previewBuilder.set(CaptureRequest.SCALER_CROP_REGION, new Rect(dx, dy, dx + cropW, dy + cropH));
            }
            previewBuilder.set(CaptureRequest.FLASH_MODE, torchOn ? CaptureRequest.FLASH_MODE_TORCH : CaptureRequest.FLASH_MODE_OFF);
            captureSession.setRepeatingRequest(previewBuilder.build(), null, bgHandler);
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try { if (captureSession != null) captureSession.close(); } catch (Throwable ignored) {}
        try { if (cameraDevice != null) cameraDevice.close(); } catch (Throwable ignored) {}
        try { if (bgThread != null) bgThread.quitSafely(); } catch (Throwable ignored) {}
    }
}
