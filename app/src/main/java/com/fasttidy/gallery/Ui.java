package com.fasttidy.gallery;

import android.animation.TimeInterpolator;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Small UI helpers and the switchable color palette shared by all screens. */
public final class Ui {
    public static final String PREFS_NAME = "fasttidy_prefs";
    public static final String KEY_THEME_ID = "theme_id";

    // Mutable palette — refreshed by applyTheme() before any screen is built.
    public static int BG;
    public static int SURFACE;
    public static int PRIMARY;
    public static int PRIMARY_DARK;
    public static int PRIMARY_SOFT;
    public static int MINT = 0xFF16C79A;
    public static int TEXT;
    public static int TEXT2;
    public static int TEXT3;
    public static final int DANGER = 0xFFEF4444;
    public static final int DANGER_DARK = 0xFFD92D3A;
    public static final int DANGER_SOFT = 0xFFFFECEE;
    public static int STROKE;
    public static int GRAD_START;
    public static int GRAD_END;
    public static int ACCENT;
    public static int ACCENT_SOFT;
    public static int RIPPLE_COLOR;
    public static int RIPPLE_STRONG;
    public static int PILL_BG;
    public static int TRACK;
    public static int SOFT_BTN;
    public static int SNACK_ACTION;

    public static final Typeface REGULAR = Typeface.create("sans-serif", Typeface.NORMAL);
    public static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    public static final Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);

    public static final TimeInterpolator EASE_OUT = new DecelerateInterpolator(2.2f);

    /** One of the four preset color themes. */
    public static final class ThemePreset {
        public final String id;
        public final String name;
        public final String desc;
        public final int primary;
        public final int primaryDark;
        public final int primarySoft;
        public final int gradStart;
        public final int gradEnd;
        public final int accent;
        public final int accentSoft;
        public final int bg;
        public final int surface;
        public final int stroke;
        public final int text;
        public final int text2;
        public final int text3;

        ThemePreset(String id, String name, String desc, int primary, int primaryDark, int primarySoft,
                    int gradStart, int gradEnd, int accent, int accentSoft, int bg, int surface,
                    int stroke, int text, int text2, int text3) {
            this.id = id;
            this.name = name;
            this.desc = desc;
            this.primary = primary;
            this.primaryDark = primaryDark;
            this.primarySoft = primarySoft;
            this.gradStart = gradStart;
            this.gradEnd = gradEnd;
            this.accent = accent;
            this.accentSoft = accentSoft;
            this.bg = bg;
            this.surface = surface;
            this.stroke = stroke;
            this.text = text;
            this.text2 = text2;
            this.text3 = text3;
        }
    }

    public static final ThemePreset[] THEMES = new ThemePreset[]{
            new ThemePreset("wechat", "微信绿", "微信风格 · 清爽绿意",
                    0xFF07C160, 0xFF06AD56, 0xFFE8F8EF, 0xFF34D27B, 0xFF07C160,
                    0xFF10AEFF, 0xFFE7F5FF, 0xFFF1F2F4, 0xFFFFFFFF, 0xFFE6E8EB,
                    0xFF191919, 0xFF57606A, 0xFF9AA0A6),
            new ThemePreset("bilibili", "哔哩粉", "哔哩哔哩 · 甜心粉",
                    0xFFFB7299, 0xFFE05A82, 0xFFFFECF2, 0xFFFF8FB3, 0xFFFB7299,
                    0xFF00AEEC, 0xFFE6F7FD, 0xFFF4F5F7, 0xFFFFFFFF, 0xFFE9ECF0,
                    0xFF18191C, 0xFF61666D, 0xFF9499A0),
            new ThemePreset("pornhub", "经典橙", "橙黑撞色 · 高对比",
                    0xFFFF9000, 0xFFE57C00, 0xFFFFF2DF, 0xFFFFB03A, 0xFFFF9000,
                    0xFF1F1F1F, 0xFFEFEFEF, 0xFFF4F4F4, 0xFFFFFFFF, 0xFFE9E9E9,
                    0xFF1A1A1A, 0xFF5C5C5C, 0xFF9B9B9B),
            new ThemePreset("douyin", "霓虹红", "抖音霓虹 · 红青点缀",
                    0xFFFE2C55, 0xFFE01E46, 0xFFFFE9EE, 0xFFFF4D6E, 0xFFFE2C55,
                    0xFF25F4EE, 0xFFE2FCFB, 0xFFF3F4F8, 0xFFFFFFFF, 0xFFE8E9EF,
                    0xFF161823, 0xFF5A5D6B, 0xFF9599A6)
    };

    public static String currentThemeId = "wechat";

    static {
        applyThemeId("wechat");
    }

    private Ui() {}

    public static ThemePreset findTheme(String id) {
        if (id != null) {
            for (ThemePreset t : THEMES) {
                if (t.id.equals(id)) return t;
            }
        }
        return THEMES[0];
    }

    /** Reads the saved theme id and refreshes the whole palette. */
    public static void applyTheme(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        applyThemeId(p.getString(KEY_THEME_ID, "wechat"));
    }

    public static void saveTheme(Context c, String id) {
        c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_THEME_ID, id).apply();
        applyThemeId(id);
    }

    public static void applyThemeId(String id) {
        ThemePreset t = findTheme(id);
        currentThemeId = t.id;
        PRIMARY = t.primary;
        PRIMARY_DARK = t.primaryDark;
        PRIMARY_SOFT = t.primarySoft;
        GRAD_START = t.gradStart;
        GRAD_END = t.gradEnd;
        ACCENT = t.accent;
        ACCENT_SOFT = t.accentSoft;
        BG = t.bg;
        SURFACE = t.surface;
        STROKE = t.stroke;
        TEXT = t.text;
        TEXT2 = t.text2;
        TEXT3 = t.text3;
        RIPPLE_COLOR = withAlpha(t.primary, 0x33);
        RIPPLE_STRONG = withAlpha(t.primary, 0x42);
        PILL_BG = mix(t.surface, t.text, 0.09f);
        TRACK = mix(t.surface, t.text, 0.095f);
        SOFT_BTN = mix(t.surface, t.text, 0.055f);
        SNACK_ACTION = mix(t.primary, 0xFFFFFFFF, 0.45f);
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    public static int mix(int a, int b, float f) {
        float t = Math.max(0f, Math.min(1f, f));
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * t);
        int g = Math.round(ag + (bg - ag) * t);
        int bl = Math.round(ab + (bb - ab) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static float dpF(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    public static GradientDrawable round(int color, float radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dpF(c, radiusDp));
        return d;
    }

    public static GradientDrawable roundStroke(int color, float radiusDp, int strokeColor, float strokeDp, Context c) {
        GradientDrawable d = round(color, radiusDp, c);
        d.setStroke(dp(c, strokeDp), strokeColor);
        return d;
    }

    public static GradientDrawable gradient(int[] colors, float radiusDp, GradientDrawable.Orientation orientation, Context c) {
        GradientDrawable d = new GradientDrawable(orientation, colors);
        d.setCornerRadius(dpF(c, radiusDp));
        return d;
    }

    /** Brand gradient used by primary buttons in the active theme. */
    public static GradientDrawable primaryGradient(float radiusDp, GradientDrawable.Orientation orientation, Context c) {
        return gradient(new int[]{GRAD_START, GRAD_END}, radiusDp, orientation, c);
    }

    public static GradientDrawable circle(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    public static GradientDrawable circleStroke(int color, int strokeColor, float strokeDp, Context c) {
        GradientDrawable d = circle(color);
        d.setStroke(dp(c, strokeDp), strokeColor);
        return d;
    }

    public static TextView text(Context c, CharSequence s, float sp, int color, Typeface tf) {
        TextView tv = new TextView(c);
        tv.setText(s);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        tv.setTypeface(tf);
        tv.setIncludeFontPadding(false);
        tv.setLineSpacing(dpF(c, 2f), 1f);
        return tv;
    }

    public static ImageView icon(Context c, int res, int tint, int sizeDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(res);
        iv.setColorFilter(tint);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return iv;
    }

    /** Adds a subtle press-scale animation without consuming clicks. */
    public static void pressable(View v) {
        Object tag = v.getTag(R.id.tag_pressable);
        if (tag != null) return;
        v.setTag(R.id.tag_pressable, Boolean.TRUE);
        v.setOnTouchListener((view, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    view.animate().cancel();
                    view.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    view.animate().cancel();
                    view.animate().scaleX(1f).scaleY(1f).setDuration(150).setInterpolator(EASE_OUT).start();
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    public static void setRippleBackground(View v, Drawable content, int rippleColor) {
        RippleDrawable ripple = new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
        v.setBackground(ripple);
    }

    /** Unbounded ripple placeholder (prefer rippleBounded for list rows). */
    public static RippleDrawable ripple() {
        return new RippleDrawable(ColorStateList.valueOf(RIPPLE_COLOR), null, null);
    }

    /** Bounded, clearly visible ripple that stays inside the pressed row only. */
    public static RippleDrawable rippleBounded(float radiusDp, Context c) {
        return new RippleDrawable(ColorStateList.valueOf(RIPPLE_STRONG), null, round(0xFFFFFFFF, radiusDp, c));
    }

    /** Bounded rectangular ripple (no rounded corners). */
    public static RippleDrawable rippleBoundedRect() {
        return new RippleDrawable(ColorStateList.valueOf(RIPPLE_STRONG), null, new ColorDrawable(0xFFFFFFFF));
    }

    public static int darker(int color, float factor) {
        return Color.rgb((int) (Color.red(color) * factor), (int) (Color.green(color) * factor), (int) (Color.blue(color) * factor));
    }

    public static String formatDuration(long ms) {
        if (ms <= 0) return "00:00";
        long total = ms / 1000L;
        long h = total / 3600L;
        long m = (total % 3600L) / 60L;
        long s = total % 60L;
        if (h > 0) return String.format(Locale.CHINA, "%d:%02d:%02d", h, m, s);
        return String.format(Locale.CHINA, "%02d:%02d", m, s);
    }

    public static String formatDate(long ms) {
        if (ms <= 0) return "";
        return new SimpleDateFormat("yyyy年M月d日", Locale.CHINA).format(new Date(ms));
    }

    public static String formatSize(long bytes) {
        if (bytes <= 0) return "0 B";
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.CHINA, "%.0f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.CHINA, "%.1f MB", mb);
        return String.format(Locale.CHINA, "%.2f GB", mb / 1024.0);
    }

    public static String formatCount(int n) {
        return String.format(Locale.CHINA, "%,d", n);
    }

    public static int statusBarHeight(Context c) {
        int id = c.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? c.getResources().getDimensionPixelSize(id) : dp(c, 24);
    }

    public static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
