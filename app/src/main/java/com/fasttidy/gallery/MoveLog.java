package com.fasttidy.gallery;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Persistent, bounded log of move / undo / delete / album operations. */
public final class MoveLog {
    private static final String PREFS = "fasttidy_move_log";
    private static final String KEY = "entries_v1";
    private static final String KEY_ENABLED = "log_enabled";
    private static final String SEP = "\u001E";
    private static final String FIELD = "\u001F";
    private static final int MAX = 160;

    private MoveLog() {}

    public static boolean isEnabled(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true);
    }

    public static void setEnabled(Context ctx, boolean enabled) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    /**
     * @param action short verb shown in the log, e.g. 移动 / 撤销 / 删除 / 相册
     * @param detail human readable detail, e.g. "beach.jpg → 旅行相册"
     */
    public static void add(Context ctx, String action, String detail) {
        if (!isEnabled(ctx)) return;
        String time = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date());
        String line = time + FIELD + clean(action) + FIELD + clean(detail);
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY, "");
        String out = raw == null || raw.isEmpty() ? line : line + SEP + raw;
        // Keep at most MAX entries (newest first).
        String[] parts = out.split(SEP);
        if (parts.length > MAX) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < MAX; i++) {
                if (i > 0) sb.append(SEP);
                sb.append(parts[i]);
            }
            out = sb.toString();
        }
        sp.edit().putString(KEY, out).apply();
    }

    /** Newest first. */
    public static List<String> entries(Context ctx) {
        List<String> out = new ArrayList<>();
        String raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "");
        if (raw == null || raw.isEmpty()) return out;
        for (String line : raw.split(SEP)) {
            String[] f = line.split(FIELD);
            if (f.length >= 3) {
                out.add(f[0] + "  " + f[1] + "  " + f[2]);
            } else if (!line.isEmpty()) {
                out.add(line);
            }
        }
        return out;
    }

    public static int count(Context ctx) {
        return entries(ctx).size();
    }

    public static void clear(Context ctx) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply();
    }

    private static String clean(String s) {
        if (s == null) return "";
        return s.replace('\n', ' ').replace(SEP, " ").replace(FIELD, " ").trim();
    }
}
