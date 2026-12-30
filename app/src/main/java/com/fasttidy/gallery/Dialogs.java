package com.fasttidy.gallery;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.List;
import java.util.Locale;

/** Custom rounded dialogs used for delete confirmation and album creation. */
public final class Dialogs {
    public interface OnConfirm {
        void onConfirm();
    }

    public interface NameValidator {
        /** Returns an error message, or null when the name is valid. */
        String validate(String name);
    }

    public interface OnNameSubmitted {
        void onSubmitted(String name);
    }

    public interface OnAlbumPicked {
        void onPicked(String albumName);
    }

    private Dialogs() {}

    public static Dialog confirmDelete(Context ctx, int count, final OnConfirm onConfirm) {
        final Dialog dialog = createBaseDialog(ctx, WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        FrameLayout root = fullScreenRoot(ctx);
        dialog.setContentView(root);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(Ui.round(Ui.SURFACE, 26, ctx));
        card.setPadding(Ui.dp(ctx, 24), Ui.dp(ctx, 26), Ui.dp(ctx, 24), Ui.dp(ctx, 22));
        card.setClickable(true);
        int cardW = Math.min(ctx.getResources().getDisplayMetrics().widthPixels - Ui.dp(ctx, 56), Ui.dp(ctx, 360));
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(card, cardLp);

        FrameLayout iconBox = new FrameLayout(ctx);
        iconBox.setBackground(Ui.circle(Ui.DANGER_SOFT));
        ImageView trash = Ui.icon(ctx, R.drawable.ic_trash, Ui.DANGER, 27);
        iconBox.addView(trash, new FrameLayout.LayoutParams(Ui.dp(ctx, 27), Ui.dp(ctx, 27), Gravity.CENTER));
        card.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(ctx, 60), Ui.dp(ctx, 60)));

        TextView title = Ui.text(ctx, "确认删除这 " + count + " 项？", 19f, Ui.TEXT, Ui.BOLD);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = Ui.dp(ctx, 16);
        card.addView(title, titleLp);

        TextView message = Ui.text(ctx, "照片和视频将从本机永久删除，删除后无法恢复。", 13.5f, Ui.TEXT2, Ui.REGULAR);
        message.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams msgLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        msgLp.topMargin = Ui.dp(ctx, 9);
        card.addView(message, msgLp);

        LinearLayout buttons = new LinearLayout(ctx);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = Ui.dp(ctx, 22);
        card.addView(buttons, rowLp);

        TextView cancel = Ui.text(ctx, "再想想", 14.5f, Ui.TEXT2, Ui.MEDIUM);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(Ui.round(Ui.SOFT_BTN, 16, ctx));
        cancel.setClickable(true);
        Ui.pressable(cancel);
        cancel.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(0, Ui.dp(ctx, 50), 1f);
        buttons.addView(cancel, cancelLp);

        View gap = new View(ctx);
        LinearLayout.LayoutParams gapLp = new LinearLayout.LayoutParams(Ui.dp(ctx, 10), 1);
        buttons.addView(gap, gapLp);

        TextView confirm = Ui.text(ctx, "确认删除", 14.5f, Color.WHITE, Ui.BOLD);
        confirm.setGravity(Gravity.CENTER);
        confirm.setBackground(Ui.gradient(new int[]{0xFFF2555F, 0xFFE53E4D}, 16, GradientDrawable.Orientation.LEFT_RIGHT, ctx));
        confirm.setClickable(true);
        Ui.pressable(confirm);
        confirm.setOnClickListener(v -> {
            dialog.dismiss();
            onConfirm.onConfirm();
        });
        buttons.addView(confirm, new LinearLayout.LayoutParams(0, Ui.dp(ctx, 50), 1f));

        root.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
        return dialog;
    }

    /** Confirmation shown when a long-pressed album is about to be removed. */
    public static Dialog confirmRemoveAlbum(Context ctx, String albumName, int count, final OnConfirm onConfirm) {
        final Dialog dialog = createBaseDialog(ctx, WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        FrameLayout root = fullScreenRoot(ctx);
        dialog.setContentView(root);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(Ui.round(Ui.SURFACE, 26, ctx));
        card.setPadding(Ui.dp(ctx, 24), Ui.dp(ctx, 26), Ui.dp(ctx, 24), Ui.dp(ctx, 22));
        card.setClickable(true);
        int cardW = Math.min(ctx.getResources().getDisplayMetrics().widthPixels - Ui.dp(ctx, 56), Ui.dp(ctx, 360));
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(card, cardLp);

        FrameLayout iconBox = new FrameLayout(ctx);
        iconBox.setBackground(Ui.circle(Ui.DANGER_SOFT));
        ImageView icon = Ui.icon(ctx, R.drawable.ic_folder, Ui.DANGER, 27);
        iconBox.addView(icon, new FrameLayout.LayoutParams(Ui.dp(ctx, 27), Ui.dp(ctx, 27), Gravity.CENTER));
        card.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(ctx, 60), Ui.dp(ctx, 60)));

        TextView title = Ui.text(ctx, "删除相册「" + albumName + "」？", 18.5f, Ui.TEXT, Ui.BOLD);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = Ui.dp(ctx, 16);
        card.addView(title, titleLp);

        String msg;
        if (count > 0) {
            msg = "相册里的 " + count + " 项照片和视频不会被删除，会统一移到 "
                    + StorageLayout.UNSORTED_REL + " 文件夹，并重新出现在整理页。";
        } else {
            msg = "这是一个空相册，删除后只是移除文件夹，不会影响任何照片和视频。";
        }
        TextView message = Ui.text(ctx, msg, 13f, Ui.TEXT2, Ui.REGULAR);
        message.setGravity(Gravity.CENTER);
        message.setLineSpacing(Ui.dpF(ctx, 3f), 1f);
        LinearLayout.LayoutParams msgLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        msgLp.topMargin = Ui.dp(ctx, 9);
        card.addView(message, msgLp);

        LinearLayout buttons = new LinearLayout(ctx);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = Ui.dp(ctx, 22);
        card.addView(buttons, rowLp);

        TextView cancel = Ui.text(ctx, "再想想", 14.5f, Ui.TEXT2, Ui.MEDIUM);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(Ui.round(Ui.SOFT_BTN, 16, ctx));
        cancel.setClickable(true);
        Ui.pressable(cancel);
        cancel.setOnClickListener(v -> dialog.dismiss());
        buttons.addView(cancel, new LinearLayout.LayoutParams(0, Ui.dp(ctx, 50), 1f));

        View gap = new View(ctx);
        buttons.addView(gap, new LinearLayout.LayoutParams(Ui.dp(ctx, 10), 1));

        TextView confirm = Ui.text(ctx, "删除相册", 14.5f, Color.WHITE, Ui.BOLD);
        confirm.setGravity(Gravity.CENTER);
        confirm.setBackground(Ui.gradient(new int[]{0xFFF2555F, 0xFFE53E4D}, 16, GradientDrawable.Orientation.LEFT_RIGHT, ctx));
        confirm.setClickable(true);
        Ui.pressable(confirm);
        confirm.setOnClickListener(v -> {
            dialog.dismiss();
            onConfirm.onConfirm();
        });
        buttons.addView(confirm, new LinearLayout.LayoutParams(0, Ui.dp(ctx, 50), 1f));

        root.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
        return dialog;
    }

    public static Dialog newAlbum(Context ctx, final NameValidator validator, final OnNameSubmitted onSubmit) {
        final Dialog dialog = createBaseDialog(ctx, WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        FrameLayout root = fullScreenRoot(ctx);
        dialog.setContentView(root);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(Ui.round(Ui.SURFACE, 26, ctx));
        card.setPadding(Ui.dp(ctx, 24), Ui.dp(ctx, 24), Ui.dp(ctx, 24), Ui.dp(ctx, 22));
        card.setClickable(true);
        int cardW = Math.min(ctx.getResources().getDisplayMetrics().widthPixels - Ui.dp(ctx, 48), Ui.dp(ctx, 364));
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(card, cardLp);

        FrameLayout iconBox = new FrameLayout(ctx);
        iconBox.setBackground(Ui.circle(Ui.PRIMARY_SOFT));
        ImageView folder = Ui.icon(ctx, R.drawable.ic_folder, Ui.PRIMARY, 27);
        iconBox.addView(folder, new FrameLayout.LayoutParams(Ui.dp(ctx, 27), Ui.dp(ctx, 27), Gravity.CENTER));
        card.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(ctx, 58), Ui.dp(ctx, 58)));

        TextView title = Ui.text(ctx, "新建相册", 19f, Ui.TEXT, Ui.BOLD);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = Ui.dp(ctx, 14);
        card.addView(title, titleLp);

        TextView subtitle = Ui.text(ctx, "新相册会出现在下方，并自动移入当前照片或视频", 12.5f, Ui.TEXT2, Ui.REGULAR);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = Ui.dp(ctx, 8);
        card.addView(subtitle, subLp);

        final FrameLayout inputBox = new FrameLayout(ctx);
        inputBox.setBackground(Ui.roundStroke(Ui.SOFT_BTN, 16, Ui.STROKE, 1.5f, ctx));
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 54));
        boxLp.topMargin = Ui.dp(ctx, 18);
        card.addView(inputBox, boxLp);

        final EditText edit = new EditText(ctx);
        edit.setBackground(null);
        edit.setTextSize(16f);
        edit.setTextColor(Ui.TEXT);
        edit.setHintTextColor(Ui.TEXT3);
        edit.setHint("输入相册名称");
        edit.setSingleLine(true);
        edit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(20)});
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        edit.setImeOptions(EditorInfo.IME_ACTION_DONE);
        edit.setPadding(Ui.dp(ctx, 15), 0, Ui.dp(ctx, 15), 0);
        inputBox.addView(edit, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final TextView error = Ui.text(ctx, "", 11.5f, Ui.DANGER, Ui.MEDIUM);
        error.setVisibility(View.INVISIBLE);
        LinearLayout.LayoutParams errLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        errLp.topMargin = Ui.dp(ctx, 6);
        errLp.leftMargin = Ui.dp(ctx, 4);
        card.addView(error, errLp);

        LinearLayout buttons = new LinearLayout(ctx);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = Ui.dp(ctx, 10);
        card.addView(buttons, rowLp);

        TextView cancel = Ui.text(ctx, "取消", 14.5f, Ui.TEXT2, Ui.MEDIUM);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(Ui.round(Ui.SOFT_BTN, 16, ctx));
        cancel.setClickable(true);
        Ui.pressable(cancel);
        cancel.setOnClickListener(v -> dialog.dismiss());
        buttons.addView(cancel, new LinearLayout.LayoutParams(0, Ui.dp(ctx, 50), 1f));

        View gap = new View(ctx);
        buttons.addView(gap, new LinearLayout.LayoutParams(Ui.dp(ctx, 10), 1));

        final TextView confirm = Ui.text(ctx, "新建并移入", 14.5f, Color.WHITE, Ui.BOLD);
        confirm.setGravity(Gravity.CENTER);
        confirm.setBackground(Ui.primaryGradient(16, GradientDrawable.Orientation.LEFT_RIGHT, ctx));
        confirm.setClickable(true);
        Ui.pressable(confirm);
        buttons.addView(confirm, new LinearLayout.LayoutParams(0, Ui.dp(ctx, 50), 1f));

        edit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (error.getVisibility() == View.VISIBLE) {
                    error.setVisibility(View.INVISIBLE);
                    inputBox.setBackground(Ui.roundStroke(Ui.SOFT_BTN, 16, Ui.STROKE, 1.5f, ctx));
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
        edit.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) inputBox.setBackground(Ui.roundStroke(Ui.SURFACE, 16, Ui.PRIMARY, 1.8f, ctx));
            else inputBox.setBackground(Ui.roundStroke(Ui.SOFT_BTN, 16, Ui.STROKE, 1.5f, ctx));
        });

        final Runnable submit = () -> {
            String name = edit.getText().toString().trim();
            String msg = validator.validate(name);
            if (msg != null) {
                error.setText(msg);
                error.setVisibility(View.VISIBLE);
                inputBox.setBackground(Ui.roundStroke(Ui.SURFACE, 16, Ui.DANGER, 1.8f, ctx));
                return;
            }
            dialog.dismiss();
            onSubmit.onSubmitted(name);
        };
        confirm.setOnClickListener(v -> submit.run());
        edit.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                submit.run();
                return true;
            }
            return false;
        });

        root.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
        edit.requestFocus();
        edit.postDelayed(() -> {
            if (!dialog.isShowing()) return;
            InputMethodManager imm = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(edit, InputMethodManager.SHOW_IMPLICIT);
        }, 120);
        return dialog;
    }

    // ------------------------------------------------------------------
    // File information (viewer info button)
    // ------------------------------------------------------------------

    private static String formatOf(MediaItem it) {
        String mime = it.mimeType == null ? "" : it.mimeType.toLowerCase(Locale.ROOT);
        String label;
        if (mime.equals("image/jpeg") || mime.equals("image/jpg")) label = "JPEG 图片";
        else if (mime.equals("image/png")) label = "PNG 图片";
        else if (mime.equals("image/webp")) label = "WebP 图片";
        else if (mime.equals("image/gif")) label = "GIF 图片";
        else if (mime.equals("image/heif") || mime.equals("image/heic")) label = "HEIF 图片";
        else if (mime.equals("image/bmp")) label = "BMP 图片";
        else if (mime.startsWith("image/")) label = "图片";
        else if (mime.equals("video/mp4")) label = "MP4 视频";
        else if (mime.equals("video/quicktime")) label = "MOV 视频";
        else if (mime.equals("video/webm")) label = "WebM 视频";
        else if (mime.equals("video/x-matroska")) label = "MKV 视频";
        else if (mime.equals("video/3gpp")) label = "3GP 视频";
        else if (mime.startsWith("video/")) label = "视频";
        else label = it.isVideo ? "视频" : "图片";
        String name = it.displayName == null ? "" : it.displayName;
        int dot = name.lastIndexOf('.');
        if (dot > 0 && dot < name.length() - 1) {
            String ext = name.substring(dot + 1).toLowerCase(Locale.ROOT);
            if (ext.length() <= 6) label += "（." + ext + "）";
        }
        return label;
    }

    private static String formatDateTime(long ms) {
        if (ms <= 0) return "未知";
        return new java.text.SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA).format(new java.util.Date(ms));
    }

    private static View infoRow(Context ctx, String label, String value, int valueColor, float valueSp) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, Ui.dp(ctx, 8), 0, Ui.dp(ctx, 8));
        TextView l = Ui.text(ctx, label, 12.2f, Ui.TEXT3, Ui.REGULAR);
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(Ui.dp(ctx, 76), ViewGroup.LayoutParams.WRAP_CONTENT);
        row.addView(l, lLp);
        TextView v = Ui.text(ctx, value == null || value.isEmpty() ? "—" : value, valueSp, valueColor, Ui.MEDIUM);
        v.setLineSpacing(Ui.dpF(ctx, 2.5f), 1f);
        row.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private static void addDivider(Context ctx, LinearLayout parent) {
        View d = new View(ctx);
        d.setBackgroundColor(Ui.STROKE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(ctx, 0.7f)));
        parent.addView(d, lp);
    }

    /** Shows size, format, pixel size, location and organize state for a media item. */
    public static Dialog fileInfo(final Context ctx, final MediaItem it, int bmpW, int bmpH) {
        final Dialog dialog = createBaseDialog(ctx, WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        FrameLayout root = fullScreenRoot(ctx);
        dialog.setContentView(root);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 26, ctx));
        card.setPadding(Ui.dp(ctx, 22), Ui.dp(ctx, 20), Ui.dp(ctx, 22), Ui.dp(ctx, 18));
        card.setClickable(true);
        int cardW = Math.min(ctx.getResources().getDisplayMetrics().widthPixels - Ui.dp(ctx, 48), Ui.dp(ctx, 372));
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(card, cardLp);

        LinearLayout titleRow = new LinearLayout(ctx);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout iconBox = new FrameLayout(ctx);
        iconBox.setBackground(Ui.circle(Ui.PRIMARY_SOFT));
        ImageView icon = Ui.icon(ctx, R.drawable.ic_info, Ui.PRIMARY, 20);
        iconBox.addView(icon, new FrameLayout.LayoutParams(Ui.dp(ctx, 20), Ui.dp(ctx, 20), Gravity.CENTER));
        titleRow.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(ctx, 38), Ui.dp(ctx, 38)));
        TextView title = Ui.text(ctx, "文件信息", 18.5f, Ui.TEXT, Ui.BOLD);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.leftMargin = Ui.dp(ctx, 10);
        titleRow.addView(title, tLp);
        card.addView(titleRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout rows = new LinearLayout(ctx);
        rows.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rowsLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowsLp.topMargin = Ui.dp(ctx, 8);
        card.addView(rows, rowsLp);

        rows.addView(infoRow(ctx, "文件名", it.displayName, Ui.TEXT, 13f));
        addDivider(ctx, rows);
        rows.addView(infoRow(ctx, "文件格式", formatOf(it), Ui.TEXT, 13f));
        addDivider(ctx, rows);

        long size = it.size;
        if (size <= 0 && it.absolutePath != null && !it.absolutePath.isEmpty()) {
            try { size = new File(it.absolutePath).length(); } catch (Throwable ignored) {}
        }
        rows.addView(infoRow(ctx, "文件大小", Ui.formatSize(size), Ui.TEXT, 13f));
        addDivider(ctx, rows);

        int w = it.width > 0 ? it.width : bmpW;
        int h = it.height > 0 ? it.height : bmpH;
        String dims = (w > 0 && h > 0) ? (w + " × " + h + " 像素") : "未知";
        rows.addView(infoRow(ctx, "像素尺寸", dims, Ui.TEXT, 13f));
        addDivider(ctx, rows);

        if (it.isVideo) {
            rows.addView(infoRow(ctx, "视频时长", Ui.formatDuration(it.durationMs), Ui.TEXT, 13f));
            addDivider(ctx, rows);
        }
        rows.addView(infoRow(ctx, "文件时间", formatDateTime(it.dateMs), Ui.TEXT, 12.6f));
        addDivider(ctx, rows);

        String rel = it.relativePath == null || it.relativePath.isEmpty() ? "" : it.relativePath;
        String abs = it.absolutePath == null ? "" : it.absolutePath;
        String loc = (rel.isEmpty() ? "" : "相对路径：" + rel + "\n") + (abs.isEmpty() ? "" : abs);
        if (loc.isEmpty()) loc = "未知";
        rows.addView(infoRow(ctx, "文件位置", loc, Ui.TEXT, 11.8f));
        addDivider(ctx, rows);

        String album = StorageLayout.albumOf(it);
        String state;
        if (album != null) {
            state = "已整理 · 极速整理/" + album;
        } else if (it.bucketName != null && !it.bucketName.isEmpty()) {
            state = "待整理 · 当前位于「" + it.bucketName + "」";
        } else {
            state = "待整理";
        }
        rows.addView(infoRow(ctx, "整理状态", state, album != null ? Ui.ACCENT : Ui.PRIMARY, 12.6f));

        TextView ok = Ui.text(ctx, "知道了", 14.5f, Color.WHITE, Ui.BOLD);
        ok.setGravity(Gravity.CENTER);
        ok.setBackground(Ui.primaryGradient(16, GradientDrawable.Orientation.LEFT_RIGHT, ctx));
        ok.setClickable(true);
        Ui.pressable(ok);
        ok.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams okLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 48));
        okLp.topMargin = Ui.dp(ctx, 14);
        card.addView(ok, okLp);

        root.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
        return dialog;
    }

    // ------------------------------------------------------------------
    // Move log dialog
    // ------------------------------------------------------------------

    public static Dialog moveLog(final Context ctx, final List<String> lines) {
        final Dialog dialog = createBaseDialog(ctx, WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        FrameLayout root = fullScreenRoot(ctx);
        dialog.setContentView(root);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 24, ctx));
        card.setPadding(Ui.dp(ctx, 22), Ui.dp(ctx, 20), Ui.dp(ctx, 22), Ui.dp(ctx, 18));
        card.setClickable(true);
        card.setClipToOutline(true);
        card.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        card.setElevation(Ui.dp(ctx, 6));
        int cardW = Math.min(ctx.getResources().getDisplayMetrics().widthPixels - Ui.dp(ctx, 48), Ui.dp(ctx, 372));
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(card, cardLp);

        LinearLayout titleRow = new LinearLayout(ctx);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout iconBox = new FrameLayout(ctx);
        iconBox.setBackground(Ui.circle(Ui.PRIMARY_SOFT));
        ImageView icon = Ui.icon(ctx, R.drawable.ic_log, Ui.PRIMARY, 20);
        iconBox.addView(icon, new FrameLayout.LayoutParams(Ui.dp(ctx, 20), Ui.dp(ctx, 20), Gravity.CENTER));
        titleRow.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(ctx, 38), Ui.dp(ctx, 38)));
        TextView title = Ui.text(ctx, "移动日志", 18.5f, Ui.TEXT, Ui.BOLD);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.leftMargin = Ui.dp(ctx, 10);
        titleRow.addView(title, tLp);
        card.addView(titleRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView sub = Ui.text(ctx, "按时间倒序记录移动、撤销、删除与相册操作（共 " + lines.size() + " 条）", 12f, Ui.TEXT2, Ui.REGULAR);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = Ui.dp(ctx, 8);
        card.addView(sub, subLp);

        ScrollView sv = new ScrollView(ctx);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setBackground(Ui.round(Ui.SOFT_BTN, 16, ctx));
        sv.setClipToOutline(true);
        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(ctx, 14);
        list.setPadding(pad, pad / 2, pad, pad / 2);
        sv.addView(list, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (lines.isEmpty()) {
            TextView empty = Ui.text(ctx, "还没有记录。移动、撤销或删除后，这里会留下痕迹。", 12.5f, Ui.TEXT3, Ui.REGULAR);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Ui.dp(ctx, 26), 0, Ui.dp(ctx, 26));
            list.addView(empty, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            for (int i = 0; i < lines.size(); i++) {
                TextView row = Ui.text(ctx, lines.get(i), 12.2f, Ui.TEXT, Ui.REGULAR);
                row.setLineSpacing(Ui.dpF(ctx, 2.5f), 1f);
                row.setPadding(0, Ui.dp(ctx, 8), 0, Ui.dp(ctx, 8));
                list.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                if (i < lines.size() - 1) {
                    View d = new View(ctx);
                    d.setBackgroundColor(Ui.STROKE);
                    list.addView(d, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
                }
            }
        }
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 290));
        svLp.topMargin = Ui.dp(ctx, 12);
        card.addView(sv, svLp);

        TextView close = Ui.text(ctx, "关闭", 14f, Color.WHITE, Ui.BOLD);
        close.setGravity(Gravity.CENTER);
        close.setBackground(Ui.primaryGradient(16, GradientDrawable.Orientation.LEFT_RIGHT, ctx));
        close.setClickable(true);
        Ui.pressable(close);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 48));
        closeLp.topMargin = Ui.dp(ctx, 14);
        card.addView(close, closeLp);

        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        dialog.show();
        return dialog;
    }

    /** Second confirmation before wiping the whole move log. */
    public static Dialog confirmClearLog(Context ctx, int count, final OnConfirm onConfirm) {
        final Dialog dialog = createBaseDialog(ctx, WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        FrameLayout root = fullScreenRoot(ctx);
        dialog.setContentView(root);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(Ui.round(Ui.SURFACE, 26, ctx));
        card.setClipToOutline(true);
        card.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        card.setPadding(Ui.dp(ctx, 24), Ui.dp(ctx, 26), Ui.dp(ctx, 24), Ui.dp(ctx, 22));
        card.setClickable(true);
        int cardW = Math.min(ctx.getResources().getDisplayMetrics().widthPixels - Ui.dp(ctx, 56), Ui.dp(ctx, 360));
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(card, cardLp);

        FrameLayout iconBox = new FrameLayout(ctx);
        iconBox.setBackground(Ui.circle(Ui.DANGER_SOFT));
        ImageView icon = Ui.icon(ctx, R.drawable.ic_trash, Ui.DANGER, 27);
        iconBox.addView(icon, new FrameLayout.LayoutParams(Ui.dp(ctx, 27), Ui.dp(ctx, 27), Gravity.CENTER));
        card.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(ctx, 60), Ui.dp(ctx, 60)));

        TextView title = Ui.text(ctx, "清空移动日志？", 19f, Ui.TEXT, Ui.BOLD);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = Ui.dp(ctx, 16);
        card.addView(title, titleLp);

        TextView message = Ui.text(ctx, "将删除全部 " + count + " 条日志记录，不会影响任何照片或视频。此操作不可撤销。", 13.5f, Ui.TEXT2, Ui.REGULAR);
        message.setGravity(Gravity.CENTER);
        message.setLineSpacing(Ui.dpF(ctx, 3f), 1f);
        LinearLayout.LayoutParams msgLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        msgLp.topMargin = Ui.dp(ctx, 9);
        card.addView(message, msgLp);

        LinearLayout buttons = new LinearLayout(ctx);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = Ui.dp(ctx, 22);
        card.addView(buttons, rowLp);

        TextView cancel = Ui.text(ctx, "取消", 14.5f, Ui.TEXT2, Ui.MEDIUM);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(Ui.round(Ui.SOFT_BTN, 16, ctx));
        cancel.setClickable(true);
        Ui.pressable(cancel);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        buttons.addView(cancel, new LinearLayout.LayoutParams(0, Ui.dp(ctx, 50), 1f));

        View gap = new View(ctx);
        buttons.addView(gap, new LinearLayout.LayoutParams(Ui.dp(ctx, 10), 1));

        TextView confirm = Ui.text(ctx, "清空日志", 14.5f, Color.WHITE, Ui.BOLD);
        confirm.setGravity(Gravity.CENTER);
        confirm.setBackground(Ui.gradient(new int[]{0xFFF2555F, 0xFFE53E4D}, 16, GradientDrawable.Orientation.LEFT_RIGHT, ctx));
        confirm.setClickable(true);
        Ui.pressable(confirm);
        confirm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                if (onConfirm != null) onConfirm.onConfirm();
            }
        });
        buttons.addView(confirm, new LinearLayout.LayoutParams(0, Ui.dp(ctx, 50), 1f));

        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        dialog.show();
        return dialog;
    }

    /** Lets the user pick one of the existing albums; shown as album covers with the name below. */
    public static Dialog pickAlbum(Context ctx, final List<AlbumInfo> albums, final MediaRepository repo,
                                   int itemCount, final OnAlbumPicked cb) {
        final Dialog dialog = createBaseDialog(ctx, WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        FrameLayout root = fullScreenRoot(ctx);
        dialog.setContentView(root);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 24, ctx));
        card.setClipToOutline(true);
        card.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        card.setElevation(Ui.dp(ctx, 6));
        card.setPadding(Ui.dp(ctx, 20), Ui.dp(ctx, 20), Ui.dp(ctx, 20), Ui.dp(ctx, 18));
        card.setClickable(true);
        int cardW = Math.min(ctx.getResources().getDisplayMetrics().widthPixels - Ui.dp(ctx, 48), Ui.dp(ctx, 372));
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(card, cardLp);

        LinearLayout titleRow = new LinearLayout(ctx);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout iconBox = new FrameLayout(ctx);
        iconBox.setBackground(Ui.circle(Ui.PRIMARY_SOFT));
        ImageView icon = Ui.icon(ctx, R.drawable.ic_folder, Ui.PRIMARY, 20);
        iconBox.addView(icon, new FrameLayout.LayoutParams(Ui.dp(ctx, 20), Ui.dp(ctx, 20), Gravity.CENTER));
        titleRow.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(ctx, 38), Ui.dp(ctx, 38)));
        TextView title = Ui.text(ctx, "整理到相册", 18.5f, Ui.TEXT, Ui.BOLD);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.leftMargin = Ui.dp(ctx, 10);
        titleRow.addView(title, tLp);
        card.addView(titleRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView sub = Ui.text(ctx, "选择要归档到的相册（共 " + itemCount + " 项）", 12f, Ui.TEXT2, Ui.REGULAR);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = Ui.dp(ctx, 8);
        card.addView(sub, subLp);

        ScrollView sv = new ScrollView(ctx);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout grid = new LinearLayout(ctx);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, Ui.dp(ctx, 10), 0, Ui.dp(ctx, 4));
        sv.addView(grid, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final int cols = 3;
        int coverSize = Ui.dp(ctx, 68);
        int cellW = Math.min(Ui.dp(ctx, 100), (cardW - Ui.dp(ctx, 40)) / cols);
        for (int i = 0; i < albums.size(); i += cols) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.TOP);
            for (int c = 0; c < cols; c++) {
                final int idx = i + c;
                if (idx >= albums.size()) {
                    View filler = new View(ctx);
                    row.addView(filler, new LinearLayout.LayoutParams(cellW, 1));
                    continue;
                }
                final AlbumInfo album = albums.get(idx);
                LinearLayout cell = new LinearLayout(ctx);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                cell.setPadding(0, Ui.dp(ctx, 6), 0, Ui.dp(ctx, 8));
                cell.setClickable(true);
                Ui.pressable(cell);
                cell.setBackground(Ui.rippleBounded(14, ctx));
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        if (cb != null) cb.onPicked(album.name);
                    }
                });

                FrameLayout coverBox = new FrameLayout(ctx);
                coverBox.setBackground(Ui.roundStroke(Ui.PILL_BG, 18, Ui.STROKE, 1f, ctx));
                coverBox.setClipToOutline(true);
                coverBox.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
                cell.addView(coverBox, new LinearLayout.LayoutParams(coverSize, coverSize));

                ImageView ph = Ui.icon(ctx, R.drawable.ic_folder, Ui.PRIMARY, 26);
                ph.setAlpha(0.65f);
                coverBox.addView(ph, new FrameLayout.LayoutParams(Ui.dp(ctx, 26), Ui.dp(ctx, 26), Gravity.CENTER));

                ImageView cover = new ImageView(ctx);
                cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
                coverBox.addView(cover, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                if (album.cover != null && repo != null) {
                    repo.loadThumb(album.cover, 220, new MediaRepository.Callback<Bitmap>() {
                        @Override
                        public void onResult(Bitmap bmp) {
                            if (bmp == null || bmp.isRecycled()) return;
                            cover.setImageBitmap(bmp);
                        }
                    });
                }

                TextView name = Ui.text(ctx, album.name, 12f, Ui.TEXT, Ui.MEDIUM);
                name.setSingleLine(true);
                name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                name.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(cellW - Ui.dp(ctx, 10), ViewGroup.LayoutParams.WRAP_CONTENT);
                nLp.topMargin = Ui.dp(ctx, 6);
                cell.addView(name, nLp);
                row.addView(cell, new LinearLayout.LayoutParams(cellW, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            grid.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        int rowsCount = (albums.size() + cols - 1) / cols;
        int contentH = rowsCount * Ui.dp(ctx, 106) + Ui.dp(ctx, 16);
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Math.min(Ui.dp(ctx, 300), Math.max(Ui.dp(ctx, 112), contentH)));
        svLp.topMargin = Ui.dp(ctx, 8);
        card.addView(sv, svLp);

        TextView cancel = Ui.text(ctx, "取消", 14f, Ui.TEXT2, Ui.MEDIUM);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(Ui.round(Ui.SOFT_BTN, 16, ctx));
        cancel.setClickable(true);
        Ui.pressable(cancel);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 48));
        cancelLp.topMargin = Ui.dp(ctx, 10);
        card.addView(cancel, cancelLp);

        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        dialog.show();
        return dialog;
    }

    private static Dialog createBaseDialog(Context ctx, int softInputMode) {
        Dialog dialog = new Dialog(ctx);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(true);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0f);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.setSoftInputMode(softInputMode);
            if (android.os.Build.VERSION.SDK_INT >= 28) {
                WindowManager.LayoutParams lp = w.getAttributes();
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                w.setAttributes(lp);
            }
        }
        return dialog;
    }

    private static FrameLayout fullScreenRoot(Context ctx) {
        FrameLayout root = new FrameLayout(ctx);
        root.setBackgroundColor(0x990B1220);
        root.setClickable(true);
        return root;
    }
}
