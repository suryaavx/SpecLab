package com.speclab.app;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.text.TextUtils;
import android.view.Window;
import android.view.WindowManager;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.animation.ValueAnimator;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.view.animation.DecelerateInterpolator;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class UiKit {
    public static final String PREFS = "devicelens_prefs";
    public static volatile boolean isLiveTick = false;

    public static int bgColor(Context ctx) {
        int theme = prefs(ctx).getInt("theme_mode", 2);
        if (theme == 1) return Color.parseColor("#000000"); // AMOLED Black
        if (theme == 2) return Color.parseColor("#F6F4EF"); // Studio Paper Light
        if (theme == 3) return Color.parseColor("#0F172A"); // Midnight Slate
        return Color.parseColor("#0B0E13"); // Obsidian Studio Dark
    }

    public static int cardColor(Context ctx) {
        int theme = prefs(ctx).getInt("theme_mode", 2);
        if (theme == 1) return Color.parseColor("#0A0E15");
        if (theme == 2) return Color.parseColor("#FFFFFF");
        if (theme == 3) return Color.parseColor("#1A2234");
        return Color.parseColor("#141922");
    }

    public static int tileColor(Context ctx) {
        int theme = prefs(ctx).getInt("theme_mode", 2);
        if (theme == 1) return Color.parseColor("#111622");
        if (theme == 2) return Color.parseColor("#EFECE6");
        if (theme == 3) return Color.parseColor("#232E44");
        return Color.parseColor("#1C2330");
    }

    public static int borderColor(Context ctx) {
        int theme = prefs(ctx).getInt("theme_mode", 2);
        if (theme == 1) return Color.parseColor("#1C2333");
        if (theme == 2) return Color.parseColor("#E3DFD7");
        if (theme == 3) return Color.parseColor("#2E3B52");
        return Color.parseColor("#242D3D");
    }

    public static int dividerColor(Context ctx) {
        int theme = prefs(ctx).getInt("theme_mode", 2);
        if (theme == 2) return Color.parseColor("#ECE8E0");
        if (theme == 3) return Color.parseColor("#2B384E");
        return Color.parseColor("#19243D");
    }

    public static boolean isLight(Context ctx) {
        return prefs(ctx).getInt("theme_mode", 2) == 2;
    }

    public static boolean isCompact(Context ctx) {
        return prefs(ctx).getBoolean("compact_ui", false);
    }

    public static int accentPrimary(Context ctx) {
        int a = prefs(ctx).getInt("accent_idx", 0);
        if (a == 1) return isLight(ctx) ? Color.parseColor("#059669") : Color.parseColor("#00FF9D");
        if (a == 2) return isLight(ctx) ? Color.parseColor("#EA580C") : Color.parseColor("#FF7A00");
        if (a == 3) return isLight(ctx) ? Color.parseColor("#7C3AED") : Color.parseColor("#A855F7");
        if (a == 4) return isLight(ctx) ? Color.parseColor("#E11D48") : Color.parseColor("#FF2E88");
        if (a == 5) return isLight(ctx) ? Color.parseColor("#D97706") : Color.parseColor("#F59E0B");
        if (a == 6) return isLight(ctx) ? Color.parseColor("#0284C7") : Color.parseColor("#38BDF8");
        if (a == 7) return isLight(ctx) ? Color.parseColor("#4D7C0F") : Color.parseColor("#84CC16");
        return isLight(ctx) ? Color.parseColor("#0D9488") : Color.parseColor("#2DD4BF");
    }

    public static int accentSecondary(Context ctx) {
        int a = prefs(ctx).getInt("accent_idx", 0);
        boolean lt = isLight(ctx);
        if (a == 1) return lt ? Color.parseColor("#0284C7") : Color.parseColor("#38BDF8"); // Emerald -> Sky
        if (a == 2) return lt ? Color.parseColor("#D97706") : Color.parseColor("#FBBF24"); // Orange -> Gold
        if (a == 3) return lt ? Color.parseColor("#4F46E5") : Color.parseColor("#818CF8"); // Violet -> Indigo
        if (a == 4) return lt ? Color.parseColor("#9333EA") : Color.parseColor("#C084FC"); // Rose -> Orchid
        if (a == 5) return lt ? Color.parseColor("#0284C7") : Color.parseColor("#38BDF8"); // Gold -> Sky
        if (a == 6) return lt ? Color.parseColor("#4F46E5") : Color.parseColor("#818CF8"); // Sky -> Indigo
        if (a == 7) return lt ? Color.parseColor("#059669") : Color.parseColor("#34D399"); // Lime -> Mint
        return lt ? Color.parseColor("#EA580C") : Color.parseColor("#FB923C"); // Teal -> Warm Coral
    }

    public static float fontScale(Context ctx) {
        int fs = prefs(ctx).getInt("font_scale_idx", 1);
        if (fs == 0) return 0.90f;
        if (fs == 2) return 1.12f;
        return 1.0f;
    }

    public static void applySystemBars(Activity act) {
        try {
            Window w = act.getWindow();
            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            w.setStatusBarColor(bgColor(act));
            w.setNavigationBarColor(bgColor(act));
            if (prefs(act).getBoolean("keep_screen_on", false)) {
                w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            } else {
                w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }
            if (Build.VERSION.SDK_INT >= 23) {
                View decor = w.getDecorView();
                int flags = decor.getSystemUiVisibility();
                if (isLight(act)) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                } else {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    if (Build.VERSION.SDK_INT >= 26) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
                decor.setSystemUiVisibility(flags);
            }
        } catch (Exception ignored) {}
    }

    public static TextView subLabel(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text.toUpperCase(Locale.US));
        tv.setTextColor(textSecondary(ctx));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(ctx, isCompact(ctx) ? 12 : 16);
        lp.bottomMargin = dp(ctx, 6);
        tv.setLayoutParams(lp);
        return tv;
    }

    public static int cyan() { return Color.parseColor("#00F0FF"); }
    public static int magenta() { return Color.parseColor("#FF00E5"); }
    public static int green() { return Color.parseColor("#00E68A"); }
    public static int amber() { return Color.parseColor("#FFB800"); }
    public static int red() { return Color.parseColor("#FF4778"); }
    public static int textPrimary() { return Color.parseColor("#FFFFFF"); }
    public static int textSecondary() { return Color.parseColor("#9AA9C7"); }

    public static int textPrimary(Context ctx) {
        return isLight(ctx) ? Color.parseColor("#12151C") : Color.parseColor("#F8FAFC");
    }

    public static int textSecondary(Context ctx) {
        return isLight(ctx) ? Color.parseColor("#5E6673") : Color.parseColor("#94A3B8");
    }

    public static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean useFahrenheit(Context ctx) {
        return prefs(ctx).getBoolean("use_fahrenheit", false);
    }

    public static int refreshMs(Context ctx) {
        return prefs(ctx).getInt("refresh_ms", 1500);
    }

    public static String formatTemp(Context ctx, float celsius) {
        if (Float.isNaN(celsius) || celsius < -50f || celsius > 150f) return "N/A";
        if (useFahrenheit(ctx)) {
            float f = celsius * 9f / 5f + 32f;
            return String.format(Locale.US, "%.1f °F", f);
        }
        return String.format(Locale.US, "%.1f °C", celsius);
    }

    public static int dp(Context ctx, int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, ctx.getResources().getDisplayMetrics());
    }

    public static GradientDrawable roundedRect(int fillColor, int strokeColor, int radiusDp, int strokeDp, Context ctx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dp(ctx, radiusDp));
        if (strokeDp > 0) d.setStroke(dp(ctx, strokeDp), strokeColor);
        return d;
    }

    public static LinearLayout card(Context ctx, int accentColor) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(roundedRect(cardColor(ctx), borderColor(ctx), 22, 1, ctx));
        box.setElevation(dp(ctx, isLight(ctx) ? 3 : 0));
        box.setClipChildren(false);
        box.setClipToPadding(false);
        int p = dp(ctx, isCompact(ctx) ? 14 : 18);
        int vp = dp(ctx, isCompact(ctx) ? 12 : 16);
        box.setPadding(p, vp, p, vp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, isCompact(ctx) ? 12 : 16);
        box.setLayoutParams(lp);
        return box;
    }

    public static LinearLayout cardTitle(Context ctx, String title, int color) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = dp(ctx, isCompact(ctx) ? 8 : 12);
        row.setLayoutParams(rlp);

        int resolved = adaptColor(ctx, color);

        View bar = new View(ctx);
        bar.setBackground(roundedRect(resolved, 0, 6, 0, ctx));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(ctx, 8), dp(ctx, 8));
        blp.rightMargin = dp(ctx, 9);
        bar.setLayoutParams(blp);

        TextView tv = new TextView(ctx);
        tv.setText(title);
        tv.setContentDescription(title);
        tv.setTextColor(textPrimary(ctx));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f * fontScale(ctx));
        tv.setLetterSpacing(0.08f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);

        row.addView(bar);
        row.addView(tv);
        return row;
    }

    public static View divider(Context ctx) {
        View v = new View(ctx);
        v.setBackgroundColor(dividerColor(ctx));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.topMargin = dp(ctx, 4);
        lp.bottomMargin = dp(ctx, 4);
        v.setLayoutParams(lp);
        return v;
    }

    public static LinearLayout kvRow(Context ctx, String key, String value) {
        return kvRow(ctx, key, value, textPrimary(ctx));
    }

    public static LinearLayout kvRow(Context ctx, String key, String value, int valueColor) {
        String safeVal = (value == null || value.isEmpty()) ? "N/A" : value;
        boolean longVal = safeVal.length() > 34 || safeVal.contains("\n");
        float fs = fontScale(ctx);
        int vp = dp(ctx, isCompact(ctx) ? 4 : 6);

        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);

        int col = (isLight(ctx) && valueColor == textPrimary()) ? textPrimary(ctx) : adaptColor(ctx, valueColor);

        if (longVal) {
            LinearLayout colBox = new LinearLayout(ctx);
            colBox.setOrientation(LinearLayout.VERTICAL);
            colBox.setPadding(0, vp, 0, vp);
            colBox.setContentDescription(key + ": " + safeVal);

            TextView k = new TextView(ctx);
            k.setText(key);
            k.setTextColor(textSecondary(ctx));
            k.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f * fs);

            TextView v = new TextView(ctx);
            v.setText(safeVal);
            v.setTextColor(col);
            v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f * fs);
            v.setLineSpacing(0f, 1.15f);
            v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vlp.topMargin = dp(ctx, 2);
            v.setLayoutParams(vlp);

            colBox.addView(k);
            colBox.addView(v);
            wrap.addView(colBox);
        } else {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, vp, 0, vp);
            row.setContentDescription(key + ": " + safeVal);

            TextView k = new TextView(ctx);
            k.setText(key);
            k.setTextColor(textSecondary(ctx));
            k.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f * fs);
            k.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.45f));

            TextView v = new TextView(ctx);
            v.setText(safeVal);
            v.setTextColor(col);
            v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f * fs);
            v.setGravity(Gravity.END);
            v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            v.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.55f));

            row.addView(k);
            row.addView(v);
            wrap.addView(row);
        }
        wrap.addView(divider(ctx));
        return wrap;
    }

    public static TextView badgePill(Context ctx, String text, int color) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4));
        tv.setBackground(roundedRect(
                Color.argb(30, Color.red(color), Color.green(color), Color.blue(color)),
                Color.argb(120, Color.red(color), Color.green(color), Color.blue(color)), 20, 1, ctx));
        return tv;
    }

    public static LinearLayout kpiTile(Context ctx, String label, String value, int accentColor) {
        LinearLayout tile = new LinearLayout(ctx);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setBackground(roundedRect(tileColor(ctx), borderColor(ctx), 16, 1, ctx));
        int p = dp(ctx, 12);
        tile.setPadding(p, dp(ctx, 10), p, dp(ctx, 10));

        TextView l = new TextView(ctx);
        l.setText(label.toUpperCase(Locale.US));
        l.setTextColor(textSecondary(ctx));
        l.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        l.setLetterSpacing(0.06f);
        l.setTypeface(Typeface.DEFAULT_BOLD);

        TextView v = new TextView(ctx);
        v.setText(value);
        int col = adaptColor(ctx, accentColor);
        v.setTextColor(col);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setSingleLine(true);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = dp(ctx, 4);
        v.setLayoutParams(vlp);

        tile.addView(l);
        tile.addView(v);
        return tile;
    }

    public static int adaptColor(Context ctx, int c) {
        if (!isLight(ctx)) return c;
        if (c == cyan()) return Color.parseColor("#0284C7");
        if (c == green()) return Color.parseColor("#059669");
        if (c == magenta()) return Color.parseColor("#C026D3");
        if (c == amber()) return Color.parseColor("#D97706");
        return c;
    }

    public static TextView neonButton(Context ctx, String label, int accentColor, View.OnClickListener onClick) {
        TextView b = new TextView(ctx);
        b.setText(label);
        b.setContentDescription(label);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        int displayColor = adaptColor(ctx, accentColor);
        b.setTextColor(displayColor);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact(ctx) ? 12 : 13);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        int alphaFill = isLight(ctx) ? 24 : 32;
        int alphaStroke = isLight(ctx) ? 160 : 145;
        GradientDrawable bg = roundedRect(
                Color.argb(alphaFill, Color.red(displayColor), Color.green(displayColor), Color.blue(displayColor)),
                Color.argb(alphaStroke, Color.red(displayColor), Color.green(displayColor), Color.blue(displayColor)), 22, 1, ctx);
        RippleDrawable ripple = new RippleDrawable(
                ColorStateList.valueOf(Color.argb(70, Color.red(displayColor), Color.green(displayColor), Color.blue(displayColor))),
                bg, null);
        b.setBackground(ripple);
        int vp = dp(ctx, isCompact(ctx) ? 10 : 12);
        b.setPadding(dp(ctx, 10), vp, dp(ctx, 10), vp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(ctx, 6);
        b.setLayoutParams(lp);
        b.setClickable(true);
        b.setFocusable(true);
        b.setOnTouchListener((v, ev) -> {
            if (!prefs(ctx).getBoolean("smooth_animations", true)) return false;
            int act = ev.getActionMasked();
            if (act == android.view.MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(65).withLayer().start();
            } else if (act == android.view.MotionEvent.ACTION_UP || act == android.view.MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(220)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(2.0f)).withLayer().start();
            }
            return false;
        });
        b.setOnClickListener(v -> {
            if (prefs(ctx).getBoolean("haptic_feedback", true)) {
                v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
            }
            if (onClick != null) onClick.onClick(v);
        });
        return b;
    }

    public static LinearLayout buttonRow(Context ctx, View... buttons) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(ctx, isCompact(ctx) ? 8 : 10);
        rlp.bottomMargin = dp(ctx, 2);
        row.setLayoutParams(rlp);
        for (int i = 0; i < buttons.length; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            if (i > 0) lp.leftMargin = dp(ctx, 10);
            buttons[i].setLayoutParams(lp);
            row.addView(buttons[i]);
        }
        return row;
    }

    public static View progressBar(Context ctx, int progress, int max, int color) {
        NeonBarView bar = new NeonBarView(ctx, progress, max, color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 8));
        lp.topMargin = dp(ctx, 4);
        lp.bottomMargin = dp(ctx, 8);
        bar.setLayoutParams(lp);
        return bar;
    }

    public static class NeonBarView extends View {
        private final float ratio;
        private float animRatio;
        private final int color;
        private final boolean light;
        private final Context ctx;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private android.animation.ValueAnimator barAnim;

        private final int trackCol;
        public NeonBarView(Context ctx, int progress, int max, int color) {
            super(ctx);
            this.ctx = ctx;
            this.ratio = Math.max(0f, Math.min(1f, progress / (float) Math.max(1, max)));
            this.animRatio = (!isLiveTick && prefs(ctx).getBoolean("smooth_animations", true)) ? 0f : this.ratio;
            this.color = adaptColor(ctx, color);
            this.light = isLight(ctx);
            this.trackCol = light ? Color.parseColor("#E2E8F0") : borderColor(ctx);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (!isLiveTick && animRatio < ratio && prefs(ctx).getBoolean("smooth_animations", true) && ratio > 0.01f) {
                barAnim = android.animation.ValueAnimator.ofFloat(0f, ratio);
                barAnim.setDuration(420L);
                barAnim.setInterpolator(new android.view.animation.DecelerateInterpolator(2.0f));
                barAnim.addUpdateListener(a -> {
                    animRatio = (Float) a.getAnimatedValue();
                    postInvalidateOnAnimation();
                });
                barAnim.start();
            } else {
                animRatio = ratio;
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            if (barAnim != null) { barAnim.cancel(); barAnim = null; }
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), r = h / 2f;
            p.setShader(null);
            p.setColor(trackCol);
            c.drawRoundRect(0, 0, w, h, r, r, p);
            float fw = Math.max(h, w * animRatio);
            p.setColor(color);
            c.drawRoundRect(0, 0, fw, h, r, r, p);
        }
    }

    public static class RadialGaugeView extends View {
        private static final java.util.HashMap<String, Float> LAST_PERCENTS = new java.util.HashMap<>();
        private final float targetPercent;
        private float animatedPercent;
        private final String centerText;
        private final String subLabel;
        private final int color;
        private final Context ctx;
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint txtVal = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint txtLbl = new Paint(Paint.ANTI_ALIAS_FLAG);

        public RadialGaugeView(Context ctx, float percent, String centerText, String subLabel, int color) {
            super(ctx);
            this.ctx = ctx;
            this.targetPercent = Math.max(0f, Math.min(100f, percent));
            Float prev = LAST_PERCENTS.get(subLabel);
            this.animatedPercent = prev != null ? prev : 0f;
            LAST_PERCENTS.put(subLabel, this.targetPercent);
            this.centerText = centerText;
            this.subLabel = subLabel;
            this.color = adaptColor(ctx, color);

            track.setStyle(Paint.Style.STROKE);
            track.setStrokeWidth(dp(ctx, 7));
            track.setStrokeCap(Paint.Cap.ROUND);
            track.setColor(isLight(ctx) ? Color.parseColor("#E2E8F0") : borderColor(ctx));

            arc.setStyle(Paint.Style.STROKE);
            arc.setStrokeWidth(dp(ctx, 7));
            arc.setStrokeCap(Paint.Cap.ROUND);
            arc.setColor(this.color);

            txtVal.setColor(textPrimary(ctx));
            txtVal.setTextSize(dp(ctx, 14));
            txtVal.setTypeface(Typeface.DEFAULT_BOLD);
            txtVal.setTextAlign(Paint.Align.CENTER);

            txtLbl.setColor(textSecondary(ctx));
            txtLbl.setTextSize(dp(ctx, 10));
            txtLbl.setTypeface(Typeface.DEFAULT_BOLD);
            txtLbl.setTextAlign(Paint.Align.CENTER);
        }

        private android.animation.ValueAnimator sweepAnim;

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (prefs(ctx).getBoolean("smooth_animations", true) && Math.abs(targetPercent - animatedPercent) >= 2.0f) {
                sweepAnim = android.animation.ValueAnimator.ofFloat(animatedPercent, targetPercent);
                sweepAnim.setDuration(300L);
                sweepAnim.setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f));
                sweepAnim.addUpdateListener(a -> {
                    animatedPercent = (Float) a.getAnimatedValue();
                    postInvalidateOnAnimation();
                });
                sweepAnim.start();
            } else {
                animatedPercent = targetPercent;
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            if (sweepAnim != null) {
                sweepAnim.cancel();
                sweepAnim = null;
            }
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float size = Math.min(w, h - dp(ctx, 18));
            float pad = dp(ctx, 10);
            float left = (w - size) / 2f + pad;
            float top = pad;
            RectF oval = new RectF(left, top, left + size - 2 * pad, top + size - 2 * pad);
            canvas.drawArc(oval, 135f, 270f, false, track);
            canvas.drawArc(oval, 135f, 270f * (animatedPercent / 100f), false, arc);
            canvas.drawText(centerText, w / 2f, oval.centerY() + dp(ctx, 5), txtVal);
            canvas.drawText(subLabel, w / 2f, h - dp(ctx, 4), txtLbl);
        }
    }

    public static class NavIconView extends View {
        private final int type; // 0=Chip, 1=Bolt/Tests, 2=Tools, 3=Settings
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        public NavIconView(Context ctx, int type, int color) {
            super(ctx);
            this.type = type;
            p.setColor(color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(ctx, 2));
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f, r = Math.min(w, h) * 0.34f;
            if (type == 0) { // CPU Chip
                c.drawRoundRect(cx - r, cy - r, cx + r, cy + r, r * 0.25f, r * 0.25f, p);
                c.drawRect(cx - r * 0.38f, cy - r * 0.38f, cx + r * 0.38f, cy + r * 0.38f, p);
                c.drawLine(cx - r * 1.4f, cy - r * 0.4f, cx - r, cy - r * 0.4f, p);
                c.drawLine(cx - r * 1.4f, cy + r * 0.4f, cx - r, cy + r * 0.4f, p);
                c.drawLine(cx + r, cy - r * 0.4f, cx + r * 1.4f, cy - r * 0.4f, p);
                c.drawLine(cx + r, cy + r * 0.4f, cx + r * 1.4f, cy + r * 0.4f, p);
            } else if (type == 1) { // Pulse / Diagnostics
                Path path = new Path();
                path.moveTo(cx - r * 1.3f, cy);
                path.lineTo(cx - r * 0.55f, cy);
                path.lineTo(cx - r * 0.2f, cy - r * 0.9f);
                path.lineTo(cx + r * 0.25f, cy + r * 0.85f);
                path.lineTo(cx + r * 0.6f, cy);
                path.lineTo(cx + r * 1.3f, cy);
                c.drawPath(path, p);
            } else if (type == 2) { // Sliders / Tools
                c.drawLine(cx - r * 1.1f, cy - r * 0.6f, cx + r * 1.1f, cy - r * 0.6f, p);
                c.drawLine(cx - r * 1.1f, cy, cx + r * 1.1f, cy, p);
                c.drawLine(cx - r * 1.1f, cy + r * 0.6f, cx + r * 1.1f, cy + r * 0.6f, p);
                c.drawCircle(cx - r * 0.35f, cy - r * 0.6f, r * 0.22f, p);
                c.drawCircle(cx + r * 0.4f, cy, r * 0.22f, p);
                c.drawCircle(cx - r * 0.1f, cy + r * 0.6f, r * 0.22f, p);
            } else { // Crisp 8-tooth Settings Gear
                Path gear = new Path();
                int teeth = 8;
                float rOuter = r * 1.18f;
                float rInner = r * 0.84f;
                for (int i = 0; i < teeth * 4; i++) {
                    double a = (Math.PI * 2.0 * i) / (teeth * 4.0) - Math.PI / 2.0;
                    int phase = i % 4;
                    float rad = (phase == 1 || phase == 2) ? rOuter : rInner;
                    float gx = cx + (float) (rad * Math.cos(a));
                    float gy = cy + (float) (rad * Math.sin(a));
                    if (i == 0) gear.moveTo(gx, gy);
                    else gear.lineTo(gx, gy);
                }
                gear.close();
                c.drawPath(gear, p);
                c.drawCircle(cx, cy, r * 0.36f, p);
            }
        }
    }

    public static class TelemetryGraphView extends View {
        private final List<Float> seriesA = new ArrayList<>();
        private final List<Float> seriesB = new ArrayList<>();
        private final Paint paintA = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paintB = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillA = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillB = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint vGridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint framePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint avgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint crossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint subStatPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint axisPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint peakPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint badgeBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint badgeTxtPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path pathTmp = new Path();
        private final Path areaTmp = new Path();
        private final Path peakDiamond = new Path();
        private final RectF badgeRect = new RectF();

        private String labelA = "Temp";
        private String labelB = "Freq %";
        private String unitA = "";
        private String unitB = "%";
        private String xStart = "-60s";
        private String xMid = "-30s";
        private String xEnd = "Now";
        private float clampLoA = 10f, clampHiA = 110f;
        private float clampLoB = 0f, clampHiB = 100f;
        private boolean animateReveal = false;
        private float revealFrac = 1f;
        private ValueAnimator revealAnim;
        private float cachedPlotH = -1f, cachedPadTop = -1f;

        // Interactive touch-to-inspect crosshair state
        private float touchX = -1f;
        private float downX = 0f, downY = 0f;

        private final Context gCtx;
        private final int colA;
        private final int colB;

        public TelemetryGraphView(Context ctx) {
            super(ctx);
            this.gCtx = ctx;
            this.colA = adaptColor(ctx, accentSecondary(ctx));
            this.colB = adaptColor(ctx, accentPrimary(ctx));
            float fs = fontScale(ctx);

            paintA.setColor(colA);
            paintA.setStyle(Paint.Style.STROKE);
            paintA.setStrokeCap(Paint.Cap.ROUND);
            paintA.setStrokeJoin(Paint.Join.ROUND);
            paintA.setStrokeWidth(dp(ctx, 2));

            paintB.setColor(colB);
            paintB.setStyle(Paint.Style.STROKE);
            paintB.setStrokeCap(Paint.Cap.ROUND);
            paintB.setStrokeJoin(Paint.Join.ROUND);
            paintB.setStrokeWidth(dp(ctx, 2) + 0.5f);

            fillA.setStyle(Paint.Style.FILL);
            fillB.setStyle(Paint.Style.FILL);

            gridPaint.setColor(Color.argb(isLight(ctx) ? 50 : 38, 139, 158, 192));
            gridPaint.setStrokeWidth(1f);

            framePaint.setColor(Color.argb(isLight(ctx) ? 70 : 52, 139, 158, 192));
            framePaint.setStyle(Paint.Style.STROKE);
            framePaint.setStrokeWidth(1f);

            vGridPaint.setColor(Color.argb(isLight(ctx) ? 45 : 32, 139, 158, 192));
            vGridPaint.setStyle(Paint.Style.STROKE);
            vGridPaint.setStrokeWidth(1f);
            vGridPaint.setPathEffect(new DashPathEffect(new float[]{dp(ctx, 3), dp(ctx, 4)}, 0f));

            avgPaint.setColor(Color.argb(150, Color.red(colB), Color.green(colB), Color.blue(colB)));
            avgPaint.setStyle(Paint.Style.STROKE);
            avgPaint.setStrokeWidth(1.2f);
            avgPaint.setPathEffect(new DashPathEffect(new float[]{dp(ctx, 4), dp(ctx, 3)}, 0f));

            crossPaint.setColor(Color.argb(190, Color.red(textPrimary(ctx)), Color.green(textPrimary(ctx)), Color.blue(textPrimary(ctx))));
            crossPaint.setStyle(Paint.Style.STROKE);
            crossPaint.setStrokeWidth(1.3f);
            crossPaint.setPathEffect(new DashPathEffect(new float[]{dp(ctx, 3), dp(ctx, 3)}, 0f));

            textPaint.setColor(textSecondary(ctx));
            textPaint.setTextSize(dp(ctx, 10) * fs);
            textPaint.setTypeface(Typeface.DEFAULT_BOLD);

            subStatPaint.setColor(textSecondary(ctx));
            subStatPaint.setTextSize(dp(ctx, 8) * fs + 1f);
            subStatPaint.setTypeface(Typeface.MONOSPACE);

            tickPaint.setTextSize(dp(ctx, 9) * fs);
            tickPaint.setTypeface(Typeface.DEFAULT_BOLD);

            axisPaint.setColor(textSecondary(ctx));
            axisPaint.setTextSize(dp(ctx, 9) * fs);
            axisPaint.setTypeface(Typeface.MONOSPACE);

            dotPaint.setStyle(Paint.Style.FILL);
            haloPaint.setStyle(Paint.Style.FILL);
            peakPaint.setStyle(Paint.Style.FILL);
            peakPaint.setColor(amber());

            badgeBgPaint.setStyle(Paint.Style.FILL);
            badgeTxtPaint.setColor(Color.WHITE);
            badgeTxtPaint.setTextSize(dp(ctx, 9) * fs);
            badgeTxtPaint.setTypeface(Typeface.DEFAULT_BOLD);
            badgeTxtPaint.setTextAlign(Paint.Align.CENTER);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (seriesB.size() < 2 && seriesA.size() < 2) return super.onTouchEvent(event);
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getX();
                    downY = event.getY();
                    touchX = Math.max(0f, Math.min(getWidth(), downX));
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = Math.abs(event.getX() - downX);
                    float dy = Math.abs(event.getY() - downY);
                    if (dx > dy && getParent() != null) {
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    touchX = Math.max(0f, Math.min(getWidth(), event.getX()));
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                    touchX = -1f;
                    invalidate();
                    return true;
            }
            return super.onTouchEvent(event);
        }

        public void setLabels(String a, String b) {
            this.labelA = a;
            this.labelB = b;
            invalidate();
        }

        public void setUnits(String uA, String uB) {
            this.unitA = uA != null ? uA : "";
            this.unitB = uB != null ? uB : "";
            invalidate();
        }

        public void setXLabels(String start, String mid, String end) {
            this.xStart = start != null ? start : "";
            this.xMid = mid != null ? mid : "";
            this.xEnd = end != null ? end : "";
            invalidate();
        }

        public void setClampBounds(float loA, float hiA, float loB, float hiB) {
            this.clampLoA = loA;
            this.clampHiA = hiA;
            this.clampLoB = loB;
            this.clampHiB = hiB;
            invalidate();
        }

        public void setAnimateReveal(boolean enabled) {
            this.animateReveal = enabled;
        }

        public void addPoint(float aVal, float bVal) {
            seriesA.add(aVal);
            seriesB.add(bVal);
            if (seriesA.size() > 60) seriesA.remove(0);
            if (seriesB.size() > 60) seriesB.remove(0);
            invalidate();
        }

        public void setHistory(List<Float> a, List<Float> b) {
            seriesA.clear();
            seriesB.clear();
            if (a != null) seriesA.addAll(a);
            if (b != null) seriesB.addAll(b);
            if (animateReveal && prefs(gCtx).getBoolean("smooth_animations", true) && (seriesA.size() >= 2 || seriesB.size() >= 2)) {
                startRevealAnimation();
            } else {
                revealFrac = 1f;
                invalidate();
            }
        }

        private void startRevealAnimation() {
            if (revealAnim != null) revealAnim.cancel();
            revealFrac = 0.05f;
            revealAnim = ValueAnimator.ofFloat(0.05f, 1f);
            revealAnim.setDuration(300L);
            revealAnim.setInterpolator(new DecelerateInterpolator(1.8f));
            revealAnim.addUpdateListener(a -> {
                revealFrac = (float) a.getAnimatedValue();
                postInvalidateOnAnimation();
            });
            revealAnim.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            if (revealAnim != null) {
                revealAnim.cancel();
                revealAnim = null;
            }
            super.onDetachedFromWindow();
        }

        public void clear() {
            seriesA.clear();
            seriesB.clear();
            invalidate();
        }

        // returns [min, avg, max, last, delta, peakIdx]
        private float[] stats(List<Float> pts) {
            int n = pts.size();
            if (n == 0) return null;
            float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE, sum = 0f;
            int peakIdx = 0;
            for (int i = 0; i < n; i++) {
                float v = pts.get(i);
                if (v < lo) lo = v;
                if (v > hi) { hi = v; peakIdx = i; }
                sum += v;
            }
            float delta = pts.get(n - 1) - pts.get(0);
            return new float[]{lo, sum / n, hi, pts.get(n - 1), delta, (float) peakIdx};
        }

        private String fmtVal(float v, String unit) {
            if (Math.abs(v) >= 100f || "%".equals(unit) || " MB/s".equals(unit)) {
                return String.format(Locale.US, "%.0f%s", v, unit);
            }
            return String.format(Locale.US, "%.1f%s", v, unit);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float padTop = dp(gCtx, 50);
            float padBot = dp(gCtx, 20);
            float legendY = dp(gCtx, 12);
            float statsY1 = dp(gCtx, 26);
            float statsY2 = dp(gCtx, 39);
            float plotH = Math.max(18f, h - padTop - padBot);

            if (cachedPlotH != plotH || cachedPadTop != padTop) {
                cachedPlotH = plotH;
                cachedPadTop = padTop;
                fillB.setShader(new LinearGradient(0, padTop, 0, padTop + plotH,
                        Color.argb(66, Color.red(colB), Color.green(colB), Color.blue(colB)),
                        Color.argb(0, Color.red(colB), Color.green(colB), Color.blue(colB)), Shader.TileMode.CLAMP));
                fillA.setShader(new LinearGradient(0, padTop, 0, padTop + plotH,
                        Color.argb(28, Color.red(colA), Color.green(colA), Color.blue(colA)),
                        Color.argb(0, Color.red(colA), Color.green(colA), Color.blue(colA)), Shader.TileMode.CLAMP));
            }

            // Plot border + horizontal & vertical grid
            canvas.drawRect(0.5f, padTop, w - 0.5f, padTop + plotH, framePaint);
            for (int i = 1; i <= 3; i++) {
                float y = padTop + (plotH * i / 4f);
                canvas.drawLine(0, y, w, y, gridPaint);
            }
            for (int i = 1; i <= 3; i++) {
                float x = w * i / 4f;
                canvas.drawLine(x, padTop, x, padTop + plotH, vGridPaint);
            }

            // Legend row + sample count
            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setColor(colA);
            canvas.drawText("● " + labelA, dp(gCtx, 2), legendY, textPaint);
            textPaint.setColor(colB);
            canvas.drawText("● " + labelB, w * 0.46f, legendY, textPaint);
            int ptsCnt = Math.max(seriesA.size(), seriesB.size());
            subStatPaint.setTextAlign(Paint.Align.RIGHT);
            subStatPaint.setColor(textSecondary(gCtx));
            canvas.drawText(ptsCnt + " pts", w - dp(gCtx, 2), legendY, subStatPaint);

            // Dual-Series Min / Avg / Peak + Delta stats header
            float[] stA = stats(seriesA);
            float[] stB = stats(seriesB);
            subStatPaint.setTextAlign(Paint.Align.LEFT);
            if (stB != null) {
                String arrow = stB[4] > 0.2f ? "▲" : (stB[4] < -0.2f ? "▼" : "•");
                subStatPaint.setColor(colB);
                canvas.drawText(
                        "B: Min " + fmtVal(stB[0], unitB) + " • Avg " + fmtVal(stB[1], unitB)
                                + " • Pk " + fmtVal(stB[2], unitB) + " • " + arrow + fmtVal(Math.abs(stB[4]), unitB),
                        dp(gCtx, 2), statsY1, subStatPaint);
            }
            if (stA != null) {
                String arrowA = stA[4] > 0.2f ? "▲" : (stA[4] < -0.2f ? "▼" : "•");
                subStatPaint.setColor(colA);
                canvas.drawText(
                        "A: Min " + fmtVal(stA[0], unitA) + " • Avg " + fmtVal(stA[1], unitA)
                                + " • Pk " + fmtVal(stA[2], unitA) + " • " + arrowA + fmtVal(Math.abs(stA[4]), unitA),
                        dp(gCtx, 2), statsY2, subStatPaint);
            }

            float[] bBounds = autoRange(seriesB, 5f, clampLoB, clampHiB);
            float[] aBounds = autoRange(seriesA, 2.5f, clampLoA, clampHiA);

            // Dashed Average reference line for primary series B
            if (stB != null && seriesB.size() >= 2) {
                float avgNorm = (stB[1] - bBounds[0]) / Math.max(0.5f, (bBounds[1] - bBounds[0]));
                avgNorm = Math.max(0f, Math.min(1f, avgNorm));
                float avgY = padTop + plotH * (1f - avgNorm);
                canvas.drawLine(0, avgY, w, avgY, avgPaint);
            }

            canvas.save();
            if (revealFrac < 0.999f) {
                canvas.clipRect(0f, padTop - dp(gCtx, 4), w * revealFrac, padTop + plotH + dp(gCtx, 4));
            }
            drawSeries(canvas, seriesB, paintB, fillB, colB, true, w, padTop, plotH, bBounds[0], bBounds[1], unitB, true, stB);
            drawSeries(canvas, seriesA, paintA, fillA, colA, true, w, padTop, plotH, aBounds[0], aBounds[1], unitA, false, null);
            canvas.restore();

            // Y-axis ticks (Top / Mid / Bottom)
            tickPaint.setTextAlign(Paint.Align.LEFT);
            tickPaint.setColor(colA);
            float midA = (aBounds[0] + aBounds[1]) * 0.5f;
            canvas.drawText(fmtVal(aBounds[1], unitA), dp(gCtx, 3), padTop + dp(gCtx, 10), tickPaint);
            canvas.drawText(fmtVal(midA, unitA), dp(gCtx, 3), padTop + plotH * 0.5f - dp(gCtx, 2), tickPaint);
            canvas.drawText(fmtVal(aBounds[0], unitA), dp(gCtx, 3), padTop + plotH - dp(gCtx, 3), tickPaint);

            tickPaint.setTextAlign(Paint.Align.RIGHT);
            tickPaint.setColor(colB);
            float midB = (bBounds[0] + bBounds[1]) * 0.5f;
            canvas.drawText(fmtVal(bBounds[1], unitB), w - dp(gCtx, 3), padTop + dp(gCtx, 10), tickPaint);
            canvas.drawText(fmtVal(midB, unitB), w - dp(gCtx, 3), padTop + plotH * 0.5f - dp(gCtx, 2), tickPaint);
            canvas.drawText(fmtVal(bBounds[0], unitB), w - dp(gCtx, 3), padTop + plotH - dp(gCtx, 3), tickPaint);

            // Interactive touch-to-inspect crosshair overlay
            if (touchX >= 0f && ptsCnt >= 2) {
                float frac = Math.max(0f, Math.min(1f, touchX / w));
                canvas.drawLine(touchX, padTop, touchX, padTop + plotH, crossPaint);
                int idxB = seriesB.size() >= 2 ? Math.round(frac * (seriesB.size() - 1)) : -1;
                int idxA = seriesA.size() >= 2 ? Math.round(frac * (seriesA.size() - 1)) : -1;
                StringBuilder tip = new StringBuilder();
                if (idxA >= 0) {
                    float vA = seriesA.get(idxA);
                    float yA = padTop + plotH * (1f - Math.max(0f, Math.min(1f, (vA - aBounds[0]) / Math.max(0.5f, aBounds[1] - aBounds[0]))));
                    dotPaint.setColor(colA);
                    canvas.drawCircle(touchX, yA, dp(gCtx, 4), dotPaint);
                    tip.append(fmtVal(vA, unitA));
                }
                if (idxB >= 0) {
                    float vB = seriesB.get(idxB);
                    float yB = padTop + plotH * (1f - Math.max(0f, Math.min(1f, (vB - bBounds[0]) / Math.max(0.5f, bBounds[1] - bBounds[0]))));
                    dotPaint.setColor(colB);
                    canvas.drawCircle(touchX, yB, dp(gCtx, 4), dotPaint);
                    if (tip.length() > 0) tip.append("  |  ");
                    tip.append(fmtVal(vB, unitB));
                }
                String tipStr = tip.toString();
                float tw = badgeTxtPaint.measureText(tipStr) + dp(gCtx, 14);
                float th = dp(gCtx, 18);
                float bx = Math.max(dp(gCtx, 4), Math.min(w - tw - dp(gCtx, 4), touchX - tw * 0.5f));
                float by = padTop + dp(gCtx, 3);
                badgeRect.set(bx, by, bx + tw, by + th);
                badgeBgPaint.setColor(Color.argb(230, 15, 23, 42));
                canvas.drawRoundRect(badgeRect, dp(gCtx, 5), dp(gCtx, 5), badgeBgPaint);
                canvas.drawText(tipStr, bx + tw * 0.5f, by + th - dp(gCtx, 5), badgeTxtPaint);
            }

            // X-axis time labels
            float xAxisY = h - dp(gCtx, 4);
            axisPaint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(xStart, dp(gCtx, 2), xAxisY, axisPaint);
            axisPaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(xMid, w * 0.5f, xAxisY, axisPaint);
            axisPaint.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(xEnd, w - dp(gCtx, 2), xAxisY, axisPaint);
        }

        private float[] autoRange(List<Float> pts, float minSpan, float clampLo, float clampHi) {
            if (pts.isEmpty()) return new float[]{clampLo, clampHi};
            float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
            for (int i = 0; i < pts.size(); i++) {
                float v = pts.get(i);
                if (v < lo) lo = v;
                if (v > hi) hi = v;
            }
            float span = hi - lo;
            if (span < minSpan) {
                float mid = (lo + hi) / 2f;
                lo = mid - minSpan / 2f;
                hi = mid + minSpan / 2f;
            } else {
                float pad = span * 0.16f;
                lo -= pad;
                hi += pad;
            }
            lo = Math.max(clampLo, lo);
            hi = Math.min(clampHi, Math.max(lo + 1f, hi));
            return new float[]{lo, hi};
        }

        private void drawSeries(Canvas canvas, List<Float> pts, Paint strokePaint, Paint fillPaint, int dotCol,
                                boolean drawFill, float w, float padTop, float plotH, float minV, float maxV,
                                String unit, boolean drawCallout, float[] st) {
            int n = pts.size();
            if (n < 2) return;
            pathTmp.reset();
            float prevX = 0f, prevY = 0f;
            float lastX = 0f, lastY = 0f;
            float denom = Math.max(0.5f, maxV - minV);
            for (int i = 0; i < n; i++) {
                float x = (w * i) / Math.max(1, n - 1);
                float norm = (pts.get(i) - minV) / denom;
                if (norm < 0f) norm = 0f;
                else if (norm > 1f) norm = 1f;
                float y = padTop + plotH * (1f - norm);
                if (i == 0) {
                    pathTmp.moveTo(x, y);
                } else {
                    float midX = (prevX + x) * 0.5f;
                    pathTmp.cubicTo(midX, prevY, midX, y, x, y);
                }
                prevX = x; prevY = y;
                lastX = x; lastY = y;
            }
            if (drawFill) {
                areaTmp.reset();
                areaTmp.addPath(pathTmp);
                areaTmp.lineTo(w, padTop + plotH);
                areaTmp.lineTo(0, padTop + plotH);
                areaTmp.close();
                canvas.drawPath(areaTmp, fillPaint);
            }
            canvas.drawPath(pathTmp, strokePaint);

            // Peak marker diamond on primary series
            if (st != null && n >= 3 && revealFrac > 0.95f) {
                int pIdx = (int) st[5];
                if (pIdx > 0 && pIdx < n - 1) {
                    float px = (w * pIdx) / Math.max(1, n - 1);
                    float pNorm = Math.max(0f, Math.min(1f, (pts.get(pIdx) - minV) / denom));
                    float py = padTop + plotH * (1f - pNorm);
                    float r = dp(gCtx, 4);
                    peakDiamond.reset();
                    peakDiamond.moveTo(px, py - r);
                    peakDiamond.lineTo(px + r, py);
                    peakDiamond.lineTo(px, py + r);
                    peakDiamond.lineTo(px - r, py);
                    peakDiamond.close();
                    canvas.drawPath(peakDiamond, peakPaint);
                }
            }

            // Glowing live endpoint halo + crisp dot
            float dotX = lastX - dp(gCtx, 2);
            haloPaint.setColor(Color.argb(65, Color.red(dotCol), Color.green(dotCol), Color.blue(dotCol)));
            canvas.drawCircle(dotX, lastY, dp(gCtx, 6), haloPaint);
            dotPaint.setColor(dotCol);
            canvas.drawCircle(dotX, lastY, dp(gCtx, 3), dotPaint);

            // Compact live callout pill near endpoint for primary series
            if (drawCallout && revealFrac > 0.95f && touchX < 0f) {
                String tag = fmtVal(pts.get(n - 1), unit);
                float tw = badgeTxtPaint.measureText(tag) + dp(gCtx, 10);
                float th = dp(gCtx, 15);
                float bx = Math.max(dp(gCtx, 4), Math.min(w - tw - dp(gCtx, 4), dotX - tw - dp(gCtx, 6)));
                float by = Math.max(padTop + dp(gCtx, 2), Math.min(padTop + plotH - th - dp(gCtx, 2), lastY - th * 0.5f));
                badgeRect.set(bx, by, bx + tw, by + th);
                badgeBgPaint.setColor(Color.argb(215, Color.red(dotCol), Color.green(dotCol), Color.blue(dotCol)));
                canvas.drawRoundRect(badgeRect, dp(gCtx, 4), dp(gCtx, 4), badgeBgPaint);
                canvas.drawText(tag, bx + tw * 0.5f, by + th - dp(gCtx, 4), badgeTxtPaint);
            }
        }
    }

    /**
     * Zero-lag GPU-animated horizontal bar chart for benchmark stages + exact timing in seconds.
     */
    public static class BenchBarChartView extends View {
        public static class BarItem {
            public final String label;
            public final String valueText;
            public final String timeText;
            public final float fraction; // 0..1
            public final int color;

            public BarItem(String label, String valueText, String timeText, float fraction, int color) {
                this.label = label;
                this.valueText = valueText;
                this.timeText = timeText;
                this.fraction = Math.max(0.04f, Math.min(1f, fraction));
                this.color = color;
            }
        }

        private final List<BarItem> items = new ArrayList<>();
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint valPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint timePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rectTmp = new RectF();
        private final Context bCtx;
        private float animFrac = 1f;
        private ValueAnimator anim;

        public BenchBarChartView(Context ctx) {
            super(ctx);
            this.bCtx = ctx;
            float fs = fontScale(ctx);
            trackPaint.setColor(Color.argb(isLight(ctx) ? 28 : 38, 148, 163, 184));
            trackPaint.setStyle(Paint.Style.FILL);
            barPaint.setStyle(Paint.Style.FILL);

            labelPaint.setColor(textPrimary(ctx));
            labelPaint.setTextSize(dp(ctx, 11) * fs);
            labelPaint.setTypeface(Typeface.DEFAULT_BOLD);

            valPaint.setTextSize(dp(ctx, 11) * fs);
            valPaint.setTypeface(Typeface.MONOSPACE);
            valPaint.setTextAlign(Paint.Align.RIGHT);

            timePaint.setColor(textSecondary(ctx));
            timePaint.setTextSize(dp(ctx, 10) * fs);
            timePaint.setTypeface(Typeface.MONOSPACE);
            timePaint.setTextAlign(Paint.Align.RIGHT);
        }

        public void setItems(List<BarItem> list) {
            items.clear();
            if (list != null) items.addAll(list);
            int rowH = dp(bCtx, 42);
            int totalH = Math.max(dp(bCtx, 48), items.size() * rowH + dp(bCtx, 8));
            ViewGroup.LayoutParams lp = getLayoutParams();
            if (lp != null) {
                lp.height = totalH;
                setLayoutParams(lp);
            } else {
                setMinimumHeight(totalH);
            }
            if (prefs(bCtx).getBoolean("smooth_animations", true) && !items.isEmpty()) {
                if (anim != null) anim.cancel();
                animFrac = 0f;
                anim = ValueAnimator.ofFloat(0f, 1f);
                anim.setDuration(420L);
                anim.setInterpolator(new DecelerateInterpolator(2.0f));
                anim.addUpdateListener(a -> {
                    animFrac = (float) a.getAnimatedValue();
                    postInvalidateOnAnimation();
                });
                anim.start();
            } else {
                animFrac = 1f;
                invalidate();
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            if (anim != null) {
                anim.cancel();
                anim = null;
            }
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            if (w <= 0 || items.isEmpty()) return;
            float rowH = dp(bCtx, 42);
            float barH = dp(bCtx, 10);
            float rad = dp(bCtx, 5);
            float padX = dp(bCtx, 2);
            float barW = w - padX * 2f;

            for (int i = 0; i < items.size(); i++) {
                BarItem it = items.get(i);
                float top = i * rowH + dp(bCtx, 4);
                float textY = top + dp(bCtx, 13);

                labelPaint.setTextAlign(Paint.Align.LEFT);
                canvas.drawText(it.label, padX, textY, labelPaint);

                // Right side: Value + (Time)
                String rightStr = (it.timeText != null && !it.timeText.isEmpty())
                        ? (it.valueText + "  (" + it.timeText + ")")
                        : it.valueText;
                valPaint.setColor(adaptColor(bCtx, it.color));
                canvas.drawText(rightStr, w - padX, textY, valPaint);

                float barTop = top + dp(bCtx, 20);
                rectTmp.set(padX, barTop, padX + barW, barTop + barH);
                canvas.drawRoundRect(rectTmp, rad, rad, trackPaint);

                float fillW = Math.max(barH, barW * it.fraction * animFrac);
                rectTmp.set(padX, barTop, padX + fillW, barTop + barH);
                barPaint.setColor(adaptColor(bCtx, it.color));
                canvas.drawRoundRect(rectTmp, rad, rad, barPaint);
            }
        }
    }

    // --- Pro Settings UI Components (v1.0.0.2) ---

    public static LinearLayout themePreviewCard(Context ctx, String label, int previewBg, int previewCard,
                                                int previewAccent, boolean selected, int activeAccent,
                                                View.OnClickListener onClick) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        int border = selected ? activeAccent : borderColor(ctx);
        int fill = selected
                ? Color.argb(isLight(ctx) ? 22 : 34, Color.red(activeAccent), Color.green(activeAccent), Color.blue(activeAccent))
                : tileColor(ctx);
        box.setBackground(roundedRect(fill, border, 14, selected ? 2 : 1, ctx));
        int p = dp(ctx, 10);
        box.setPadding(p, p, p, p);

        // Mini screen mockup
        LinearLayout screen = new LinearLayout(ctx);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setBackground(roundedRect(previewBg, Color.argb(70, 128, 128, 128), 8, 1, ctx));
        screen.setPadding(dp(ctx, 6), dp(ctx, 6), dp(ctx, 6), dp(ctx, 6));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 44));
        screen.setLayoutParams(slp);

        // Mini accent bar inside mockup
        View bar = new View(ctx);
        bar.setBackground(roundedRect(previewAccent, 0, 3, 0, ctx));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(ctx, 26), dp(ctx, 4));
        blp.bottomMargin = dp(ctx, 5);
        bar.setLayoutParams(blp);
        screen.addView(bar);

        // Mini card block inside mockup
        View miniCard = new View(ctx);
        miniCard.setBackground(roundedRect(previewCard, 0, 4, 0, ctx));
        miniCard.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 18)));
        screen.addView(miniCard);
        box.addView(screen);

        TextView tv = new TextView(ctx);
        tv.setText((selected ? "✓ " : "") + label);
        tv.setSingleLine(true);
        tv.setTextColor(selected ? adaptColor(ctx, activeAccent) : textPrimary(ctx));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f * fontScale(ctx));
        tv.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(ctx, 6);
        tv.setLayoutParams(tlp);
        box.addView(tv);

        box.setClickable(true);
        box.setFocusable(true);
        box.setOnClickListener(v -> {
            if (prefs(ctx).getBoolean("haptic_feedback", true)) {
                v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
            }
            if (onClick != null) onClick.onClick(v);
        });
        return box;
    }

    public static LinearLayout colorSwatch(Context ctx, String label, int swatchColor, boolean selected,
                                           View.OnClickListener onClick) {
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(ctx, 4), dp(ctx, 6), dp(ctx, 4), dp(ctx, 6));

        // Outer ring
        LinearLayout ring = new LinearLayout(ctx);
        ring.setGravity(Gravity.CENTER);
        int ringSize = dp(ctx, 38);
        ring.setLayoutParams(new LinearLayout.LayoutParams(ringSize, ringSize));
        GradientDrawable ringBg = new GradientDrawable();
        ringBg.setShape(GradientDrawable.OVAL);
        ringBg.setColor(Color.TRANSPARENT);
        ringBg.setStroke(dp(ctx, selected ? 2 : 1), selected ? swatchColor : Color.argb(60, Color.red(swatchColor), Color.green(swatchColor), Color.blue(swatchColor)));
        ring.setBackground(ringBg);

        // Inner filled circle
        TextView dot = new TextView(ctx);
        int dotSize = dp(ctx, selected ? 28 : 26);
        dot.setLayoutParams(new LinearLayout.LayoutParams(dotSize, dotSize));
        dot.setGravity(Gravity.CENTER);
        dot.setText(selected ? "✓" : "");
        dot.setTextColor(Color.parseColor("#080C16"));
        dot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        dot.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(swatchColor);
        dot.setBackground(dotBg);
        ring.addView(dot);
        col.addView(ring);

        TextView lbl = new TextView(ctx);
        lbl.setText(label);
        lbl.setSingleLine(true);
        lbl.setTextColor(selected ? adaptColor(ctx, swatchColor) : textSecondary(ctx));
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f * fontScale(ctx));
        lbl.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = dp(ctx, 4);
        lbl.setLayoutParams(llp);
        col.addView(lbl);

        col.setClickable(true);
        col.setFocusable(true);
        col.setOnClickListener(v -> {
            if (prefs(ctx).getBoolean("haptic_feedback", true)) {
                v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
            }
            if (onClick != null) onClick.onClick(v);
        });
        return col;
    }

    public interface OnSegmentSelected { void onSelected(int index); }

    public static LinearLayout segmentedControl(Context ctx, String[] labels, int selectedIdx, int accent,
                                                final OnSegmentSelected onSelect) {
        LinearLayout track = new LinearLayout(ctx);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBackground(roundedRect(tileColor(ctx), borderColor(ctx), 12, 1, ctx));
        int p = dp(ctx, 3);
        track.setPadding(p, p, p, p);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(ctx, 4);
        tlp.bottomMargin = dp(ctx, 6);
        track.setLayoutParams(tlp);

        int dispAcc = adaptColor(ctx, accent);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            boolean sel = (i == selectedIdx);
            TextView seg = new TextView(ctx);
            seg.setText(labels[i]);
            seg.setSingleLine(true);
            seg.setEllipsize(TextUtils.TruncateAt.END);
            seg.setGravity(Gravity.CENTER);
            seg.setTextSize(TypedValue.COMPLEX_UNIT_SP, (isCompact(ctx) ? 11.5f : 12f) * fontScale(ctx));
            seg.setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            seg.setTextColor(sel ? (isLight(ctx) ? Color.WHITE : Color.parseColor("#080C16")) : textSecondary(ctx));
            seg.setPadding(dp(ctx, 4), dp(ctx, isCompact(ctx) ? 7 : 9), dp(ctx, 4), dp(ctx, isCompact(ctx) ? 7 : 9));
            if (sel) {
                seg.setBackground(roundedRect(dispAcc, 0, 9, 0, ctx));
            }
            seg.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            seg.setClickable(true);
            seg.setOnClickListener(v -> {
                if (prefs(ctx).getBoolean("haptic_feedback", true)) {
                    v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
                }
                if (onSelect != null) onSelect.onSelected(idx);
            });
            track.addView(seg);
        }
        return track;
    }

    public static LinearLayout settingToggleRow(Context ctx, String title, String subtitle, boolean checked,
                                                int accent, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int vp = dp(ctx, isCompact(ctx) ? 10 : 13);
        row.setPadding(dp(ctx, 2), vp, dp(ctx, 2), vp);

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvTitle = new TextView(ctx);
        tvTitle.setText(title);
        tvTitle.setTextColor(textPrimary(ctx));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f * fontScale(ctx));
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        textCol.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(ctx);
            tvSub.setText(subtitle);
            tvSub.setTextColor(textSecondary(ctx));
            tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f * fontScale(ctx));
            textCol.addView(tvSub);
        }
        row.addView(textCol);

        // Custom sleek pill toggle switch
        int dispAcc = adaptColor(ctx, accent);
        LinearLayout sw = new LinearLayout(ctx);
        sw.setOrientation(LinearLayout.HORIZONTAL);
        sw.setGravity(checked ? (Gravity.CENTER_VERTICAL | Gravity.END) : (Gravity.CENTER_VERTICAL | Gravity.START));
        int swW = dp(ctx, 44), swH = dp(ctx, 24);
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(swW, swH);
        swLp.leftMargin = dp(ctx, 12);
        sw.setLayoutParams(swLp);
        sw.setPadding(dp(ctx, 3), dp(ctx, 3), dp(ctx, 3), dp(ctx, 3));
        sw.setBackground(roundedRect(
                checked ? dispAcc : (isLight(ctx) ? Color.parseColor("#CBD5E1") : Color.parseColor("#28354E")),
                0, 14, 0, ctx));

        View thumb = new View(ctx);
        int tSz = dp(ctx, 18);
        thumb.setLayoutParams(new LinearLayout.LayoutParams(tSz, tSz));
        GradientDrawable thumbBg = new GradientDrawable();
        thumbBg.setShape(GradientDrawable.OVAL);
        thumbBg.setColor(checked && !isLight(ctx) ? Color.parseColor("#080C16") : Color.WHITE);
        thumb.setBackground(thumbBg);
        sw.addView(thumb);
        row.addView(sw);

        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> {
            if (prefs(ctx).getBoolean("haptic_feedback", true)) {
                v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
            }
            if (onClick != null) onClick.onClick(v);
        });
        return row;
    }

    public static View rowDivider(Context ctx) {
        View d = new View(ctx);
        d.setBackgroundColor(dividerColor(ctx));
        d.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        return d;
    }


    public static android.app.AlertDialog.Builder dialogBuilder(Context ctx) {
        int themeRes = isLight(ctx)
                ? android.R.style.Theme_Material_Light_Dialog_Alert
                : android.R.style.Theme_Material_Dialog_Alert;
        return new android.app.AlertDialog.Builder(ctx, themeRes);
    }

    public static boolean isActivityAlive(android.app.Activity a) {
        if (a == null || a.isFinishing()) return false;
        if (Build.VERSION.SDK_INT >= 17 && a.isDestroyed()) return false;
        return true;
    }

    public static String appVersionName(Context ctx) {
        try {
            String vn = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName;
            if (vn != null && !vn.trim().isEmpty()) return vn.trim();
        } catch (Throwable ignored) {}
        return "2.2.1";
    }

    public static String appVersionShort(Context ctx) {
        String vn = appVersionName(ctx);
        String[] parts = vn.split("\\.");
        if (parts.length >= 2) return parts[0] + "." + parts[1];
        return vn;
    }
}
