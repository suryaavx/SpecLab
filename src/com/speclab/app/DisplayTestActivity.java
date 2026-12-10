package com.speclab.app;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Build;
import android.os.Bundle;
import android.util.SparseArray;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.Locale;

public class DisplayTestActivity extends Activity {
    public static final String EXTRA_MODE = "mode";

    private int colorIdx = 0;
    private final int[] testColors = {
        Color.RED, Color.GREEN, Color.BLUE, Color.WHITE, Color.BLACK,
        Color.parseColor("#00F0FF"), Color.parseColor("#FF00E5"), Color.GRAY
    };
    private final String[] colorNames = {
        "RED — Tap for next (Back to exit)", "GREEN", "BLUE", "WHITE", "BLACK", "CYAN", "MAGENTA", "50% GRAY (Burn-in Check)"
    };

    private void enableTrueEdgeToEdge() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= 30
                    ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController ctrl = getWindow().getInsetsController();
            if (ctrl != null) {
                ctrl.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                ctrl.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String mode = getIntent().getStringExtra(EXTRA_MODE);
        if (mode == null) mode = "pixels";

        if ("multitouch".equals(mode)) {
            setContentView(new MultiTouchView(this));
        } else if ("touchrate".equals(mode)) {
            setContentView(new TouchRateView(this));
        } else if ("burnin".equals(mode)) {
            setContentView(new ColorAccuracyBurnInView(this));
        } else if ("brightness".equals(mode) || "pwm".equals(mode)) {
            FrameLayout root = new FrameLayout(this);
            root.setBackgroundColor(Color.WHITE);
            TextView label = new TextView(this);
            label.setText("pwm".equals(mode)
                    ? "PWM Flicker Check (20%–100%)\nPoint another camera (high shutter) at screen while sliding"
                    : "Brightness Test: 50%\nDrag slider to inspect backlight uniformity");
            label.setTextColor(Color.BLACK);
            label.setGravity(Gravity.CENTER);
            label.setPadding(32, 120, 32, 32);

            SeekBar sb = new SeekBar(this);
            sb.setMax(100);
            sb.setProgress("pwm".equals(mode) ? 20 : 50);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.CENTER;
            lp.leftMargin = 64;
            lp.rightMargin = 64;
            sb.setLayoutParams(lp);
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) {
                    float val = Math.max(0.02f, p / 100f);
                    WindowManager.LayoutParams wlp = getWindow().getAttributes();
                    wlp.screenBrightness = val;
                    getWindow().setAttributes(wlp);
                    label.setText("Brightness / PWM Level: " + p + "%\nPress Back to exit");
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
            root.addView(label);
            root.addView(sb);
            setContentView(root);
        } else {
            FrameLayout root = new FrameLayout(this);
            root.setBackgroundColor(testColors[0]);
            TextView hint = new TextView(this);
            hint.setText(colorNames[0]);
            hint.setTextColor(Color.WHITE);
            hint.setBackgroundColor(Color.argb(120, 0, 0, 0));
            hint.setPadding(24, 16, 24, 16);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            lp.bottomMargin = 80;
            hint.setLayoutParams(lp);
            root.addView(hint);
            root.setOnClickListener(v -> {
                colorIdx = (colorIdx + 1) % testColors.length;
                root.setBackgroundColor(testColors[colorIdx]);
                hint.setText(colorNames[colorIdx] + " (Tap to cycle)");
            });
            setContentView(root);
        }
        enableTrueEdgeToEdge();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) enableTrueEdgeToEdge();
    }

    private static class TouchRateView extends View {
        private long lastEventNs = 0;
        private double currentHz = 0, peakHz = 0, latencyMs = 0;
        private float cx = -1, cy = -1;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);

        TouchRateView(Activity a) {
            super(a);
            setBackgroundColor(Color.parseColor("#080C16"));
            paint.setColor(Color.parseColor("#00F0FF"));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(6f);
            text.setColor(Color.parseColor("#E8F4FA"));
            text.setTextSize(42f);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            cx = e.getX();
            cy = e.getY();
            long now = System.nanoTime();
            int hist = e.getHistorySize() + 1;
            if (e.getActionMasked() == MotionEvent.ACTION_MOVE && lastEventNs > 0) {
                double dtSec = (now - lastEventNs) / 1e9;
                if (dtSec > 0.0005) {
                    currentHz = hist / dtSec;
                    if (currentHz > peakHz && currentHz < 2000) peakHz = currentHz;
                    latencyMs = 1000.0 / Math.max(1.0, currentHz);
                }
            }
            lastEventNs = now;
            invalidate();
            return true;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.drawText("Swipe continuously across screen", UiKit.dp(getContext(), 20), UiKit.dp(getContext(), 64), text);
            canvas.drawText(String.format(Locale.US, "Touch Rate: %.0f Hz  |  Peak: %.0f Hz", currentHz, peakHz), 40, UiKit.dp(getContext(), 92), text);
            canvas.drawText(String.format(Locale.US, "Est. Sample Interval: %.2f ms", latencyMs), 40, UiKit.dp(getContext(), 118), text);
            if (cx >= 0) canvas.drawCircle(cx, cy, 80f, paint);
        }
    }

    private static class ColorAccuracyBurnInView extends View {
        private final Paint p = new Paint();
        private final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);

        ColorAccuracyBurnInView(Activity a) {
            super(a);
            t.setColor(Color.WHITE);
            t.setTextSize(34f);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth(), h = getHeight();
            int[] bars = {Color.RED, Color.GREEN, Color.BLUE, Color.CYAN, Color.MAGENTA, Color.YELLOW, Color.WHITE, Color.GRAY, Color.DKGRAY, Color.BLACK};
            float bw = w / (float) bars.length;
            for (int i = 0; i < bars.length; i++) {
                p.setColor(bars[i]);
                canvas.drawRect(i * bw, 0, (i + 1) * bw, h * 0.65f, p);
            }
            for (int i = 0; i < 16; i++) {
                int g = i * 17;
                p.setColor(Color.rgb(g, g, g));
                float gx = (w / 16f) * i;
                canvas.drawRect(gx, h * 0.65f, gx + (w / 16f) + 1, h, p);
            }
            canvas.drawText("Color Accuracy & Grayscale Burn-In Check", UiKit.dp(getContext(), 16), UiKit.dp(getContext(), 56), t);
        }
    }

    private static class MultiTouchView extends View {
        private final SparseArray<float[]> active = new SparseArray<>();
        private int maxSimultaneous = 0;
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] palette = {
            Color.parseColor("#00F0FF"), Color.parseColor("#FF00E5"),
            Color.parseColor("#00E68A"), Color.parseColor("#FFB800"), Color.WHITE
        };

        MultiTouchView(Activity a) {
            super(a);
            setBackgroundColor(Color.parseColor("#080C16"));
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(8f);
            text.setColor(Color.parseColor("#E8F4FA"));
            text.setTextSize(42f);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            int idx = event.getActionIndex();
            int id = event.getPointerId(idx);
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                active.put(id, new float[]{event.getX(idx), event.getY(idx)});
                if (active.size() > maxSimultaneous) maxSimultaneous = active.size();
            } else if (action == MotionEvent.ACTION_MOVE) {
                for (int i = 0; i < event.getPointerCount(); i++) {
                    active.put(event.getPointerId(i), new float[]{event.getX(i), event.getY(i)});
                }
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP || action == MotionEvent.ACTION_CANCEL) {
                active.remove(id);
            }
            invalidate();
            return true;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.drawText("Multi-Touch  |  Active: " + active.size() + "  |  Max: " + maxSimultaneous, UiKit.dp(getContext(), 20), UiKit.dp(getContext(), 64), text);
            for (int i = 0; i < active.size(); i++) {
                int id = active.keyAt(i);
                float[] pt = active.valueAt(i);
                ring.setColor(palette[id % palette.length]);
                canvas.drawCircle(pt[0], pt[1], 95f, ring);
                canvas.drawText("#" + (id + 1), pt[0] - 25f, pt[1] - 110f, text);
            }
        }
    }
}
