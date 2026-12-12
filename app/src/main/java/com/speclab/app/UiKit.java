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
import android.graphics.Color;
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
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class UiKit {
    public static final String PREFS = "devicelens_prefs";

    public static int bgColor(Context ctx) {
        int theme = prefs(ctx).getInt("theme_mode", 2);
        if (theme == 1) return Color.parseColor("#000000"); // AMOLED Black
        if (theme == 2) return Color.parseColor("#F4F7FB"); // Clean Light
        if (theme == 3) return Color.parseColor("#0F172A"); // Midnight Slate
        return Color.parseColor("#080C16"); // Neon Dark
    }

    public static int cardColor(Context ctx) {
        int theme = prefs(ctx).getInt("theme_mode", 2);
        if (theme == 1) return Color.parseColor("#0A0E15");
        if (theme == 2) return Color.parseColor("#FFFFFF");
        if (theme == 3) return Color.parseColor("#1E293B");
        return Color.parseColor("#101728");
    }

    public static int tileColor(Context ctx) {
        int theme = prefs(ctx).getInt("theme_mode", 2);
        if (theme == 1) return Color.parseColor("#111622");
        if (theme == 2) return Color.parseColor("#EEF2F7");
        if (theme == 3) return Color.parseColor("#273449");
        return Color.parseColor("#162038");
    }

    public static int borderColor(Context ctx) {
        int theme = prefs(ctx).getInt("theme_mode", 2);
        if (theme == 1) return Color.parseColor("#1C2333");
        if (theme == 2) return Color.parseColor("#D8E1EC");
        if (theme == 3) return Color.parseColor("#334155");
        return Color.parseColor("#1E2C4A");
    }

    public static int dividerColor(Context ctx) {
        int theme = prefs(ctx).getInt("theme_mode", 2);
        if (theme == 2) return Color.parseColor("#E8EEF5");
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
        return isLight(ctx) ? Color.parseColor("#0284C7") : Color.parseColor("#00F0FF");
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
        return lt ? Color.parseColor("#7C3AED") : Color.parseColor("#A855F7"); // Cyan -> Violet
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
        return isLight(ctx) ? Color.parseColor("#000000") : Color.parseColor("#FFFFFF");
    }

    public static int textSecondary(Context ctx) {
        return isLight(ctx) ? Color.parseColor("#475569") : Color.parseColor("#9AA9C7");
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
        box.setBackground(roundedRect(cardColor(ctx), borderColor(ctx), 16, 1, ctx));
        box.setElevation(dp(ctx, isLight(ctx) ? 2 : 4));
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
        bar.setBackground(roundedRect(resolved, 0, 3, 0, ctx));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(ctx, 3), dp(ctx, 14));
        blp.rightMargin = dp(ctx, 8);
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
        tile.setBackground(roundedRect(tileColor(ctx), borderColor(ctx), 12, 1, ctx));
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
                Color.argb(alphaStroke, Color.red(displayColor), Color.green(displayColor), Color.blue(displayColor)), 12, 1, ctx);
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
            int act = ev.getActionMasked();
            if (act == android.view.MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.965f).scaleY(0.965f).setDuration(85).start();
            } else if (act == android.view.MotionEvent.ACTION_UP || act == android.view.MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(140)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(1.5f)).start();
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
        private final int color;
        private final boolean light;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        private final int trackCol;
        public NeonBarView(Context ctx, int progress, int max, int color) {
            super(ctx);
            this.ratio = Math.max(0f, Math.min(1f, progress / (float) Math.max(1, max)));
            this.color = adaptColor(ctx, color);
            this.light = isLight(ctx);
            this.trackCol = light ? Color.parseColor("#E2E8F0") : borderColor(ctx);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), r = h / 2f;
            p.setShader(null);
            p.setColor(trackCol);
            c.drawRoundRect(0, 0, w, h, r, r, p);
            float fw = Math.max(h, w * ratio);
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

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (Math.abs(targetPercent - animatedPercent) > 0.5f) {
                android.animation.ValueAnimator va = android.animation.ValueAnimator.ofFloat(animatedPercent, targetPercent);
                va.setDuration(420L);
                va.setInterpolator(new android.view.animation.DecelerateInterpolator(1.8f));
                va.addUpdateListener(a -> {
                    animatedPercent = (Float) a.getAnimatedValue();
                    invalidate();
                });
                va.start();
            } else {
                animatedPercent = targetPercent;
            }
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
        private final Paint fillB = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String labelA = "Temp";
        private String labelB = "Freq %";

        private final Context gCtx;
        private final int colA;
        private final int colB;

        public TelemetryGraphView(Context ctx) {
            super(ctx);
            this.gCtx = ctx;
            this.colA = adaptColor(ctx, accentSecondary(ctx));
            this.colB = adaptColor(ctx, accentPrimary(ctx));

            paintA.setColor(colA);
            paintA.setStyle(Paint.Style.STROKE);
            paintA.setStrokeCap(Paint.Cap.ROUND);
            paintA.setStrokeJoin(Paint.Join.ROUND);
            paintA.setStrokeWidth(dp(ctx, 2));

            paintB.setColor(colB);
            paintB.setStyle(Paint.Style.STROKE);
            paintB.setStrokeCap(Paint.Cap.ROUND);
            paintB.setStrokeJoin(Paint.Join.ROUND);
            paintB.setStrokeWidth(dp(ctx, 2));

            fillB.setStyle(Paint.Style.FILL);
            gridPaint.setColor(Color.argb(isLight(ctx) ? 55 : 42, 139, 158, 192));
            gridPaint.setStrokeWidth(1f);

            textPaint.setColor(textSecondary(ctx));
            textPaint.setTextSize(dp(ctx, 11) * fontScale(ctx));
            textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        }

        public void setLabels(String a, String b) {
            this.labelA = a;
            this.labelB = b;
            invalidate();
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
            seriesA.addAll(a);
            seriesB.addAll(b);
            invalidate();
        }

        public void clear() {
            seriesA.clear();
            seriesB.clear();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            float padTop = dp(gCtx, 28);
            float padBot = dp(gCtx, 8);
            float legendY = dp(gCtx, 15);
            float plotH = Math.max(10f, h - padTop - padBot);

            for (int i = 0; i <= 4; i++) {
                float y = padTop + (plotH * i / 4f);
                canvas.drawLine(0, y, w, y, gridPaint);
            }

            textPaint.setColor(colA);
            canvas.drawText("● " + labelA, dp(gCtx, 2), legendY, textPaint);
            textPaint.setColor(colB);
            canvas.drawText("● " + labelB, w * 0.50f, legendY, textPaint);

            float[] bBounds = autoRange(seriesB, 5f, 0f, 100f);
            float[] aBounds = autoRange(seriesA, 2.5f, 10f, 110f);

            drawSeries(canvas, seriesB, paintB, colB, true, w, padTop, plotH, bBounds[0], bBounds[1]);
            drawSeries(canvas, seriesA, paintA, colA, false, w, padTop, plotH, aBounds[0], aBounds[1]);

            // Accurate Y-axis scale ticks (Left = Series A, Right = Series B)
            Paint tickP = new Paint(Paint.ANTI_ALIAS_FLAG);
            tickP.setTextSize(dp(gCtx, 9));
            tickP.setTypeface(Typeface.DEFAULT_BOLD);
            tickP.setColor(colA);
            canvas.drawText(String.format(Locale.US, "%.1f", aBounds[1]), dp(gCtx, 2), padTop + dp(gCtx, 10), tickP);
            canvas.drawText(String.format(Locale.US, "%.1f", aBounds[0]), dp(gCtx, 2), padTop + plotH - dp(gCtx, 2), tickP);
            tickP.setColor(colB);
            tickP.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(String.format(Locale.US, "%.0f%%", bBounds[1]), w - dp(gCtx, 2), padTop + dp(gCtx, 10), tickP);
            canvas.drawText(String.format(Locale.US, "%.0f%%", bBounds[0]), w - dp(gCtx, 2), padTop + plotH - dp(gCtx, 2), tickP);
        }

        private float[] autoRange(List<Float> pts, float minSpan, float clampLo, float clampHi) {
            if (pts.isEmpty()) return new float[]{clampLo, clampHi};
            float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
            for (float v : pts) {
                if (v < lo) lo = v;
                if (v > hi) hi = v;
            }
            float span = hi - lo;
            if (span < minSpan) {
                float mid = (lo + hi) / 2f;
                lo = mid - minSpan / 2f;
                hi = mid + minSpan / 2f;
            } else {
                float pad = span * 0.18f;
                lo -= pad;
                hi += pad;
            }
            lo = Math.max(clampLo, lo);
            hi = Math.min(clampHi, Math.max(lo + 1f, hi));
            return new float[]{lo, hi};
        }

        private void drawSeries(Canvas canvas, List<Float> pts, Paint paint, int dotCol, boolean fill, float w, float padTop, float plotH, float minV, float maxV) {
            if (pts.size() < 2) return;
            Path path = new Path();
            float prevX = 0f, prevY = 0f;
            float lastX = 0f, lastY = 0f;
            for (int i = 0; i < pts.size(); i++) {
                float x = (w * i) / Math.max(1, pts.size() - 1);
                float norm = (pts.get(i) - minV) / Math.max(0.5f, (maxV - minV));
                norm = Math.max(0f, Math.min(1f, norm));
                float y = padTop + plotH * (1f - norm);
                if (i == 0) {
                    path.moveTo(x, y);
                } else {
                    float midX = (prevX + x) / 2f;
                    path.cubicTo(midX, prevY, midX, y, x, y);
                }
                prevX = x; prevY = y;
                lastX = x; lastY = y;
            }
            if (fill) {
                Path area = new Path(path);
                area.lineTo(w, padTop + plotH);
                area.lineTo(0, padTop + plotH);
                area.close();
                fillB.setShader(new LinearGradient(0, padTop, 0, padTop + plotH,
                        Color.argb(62, Color.red(colB), Color.green(colB), Color.blue(colB)),
                        Color.argb(0, Color.red(colB), Color.green(colB), Color.blue(colB)), Shader.TileMode.CLAMP));
                canvas.drawPath(area, fillB);
            }
            canvas.drawPath(path, paint);
            Paint dotP = new Paint(Paint.ANTI_ALIAS_FLAG);
            dotP.setColor(dotCol);
            canvas.drawCircle(lastX - dp(gCtx, 2), lastY, dp(gCtx, 3), dotP);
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

}
