package com.fasttidy.gallery;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** Settings tab: permissions, storage location, organizer actions and move log. */
public class SettingsView extends ScrollView {
    public interface Listener {
        void onGrantAllFiles();
        void onMediaPermission();
        void onCopyPath(String path);
        void onRescan();
        void onClearCache();
        void onShowGuide();
        void onToggleLog(boolean enabled);
        void onOpenLog();
        void onClearLog();
        void onPickTheme(String themeId);
    }

    private final LinearLayout container;
    private final float density;
    private Listener listener;

    private boolean allFiles = false;
    private boolean mediaGranted = false;
    private boolean logEnabled = true;
    private int logCount = 0;
    private int mediaCount = 0;
    private String rootPath = "";
    private String version = "";

    public SettingsView(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        setFillViewport(false);
        setVerticalScrollBarEnabled(false);
        setOverScrollMode(View.OVER_SCROLL_NEVER);
        setClipToPadding(false);
        container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setClipToPadding(false);
        addView(container, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    private int dp(float v) {
        return Math.round(v * density);
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void setState(boolean allFiles, boolean mediaGranted, boolean logEnabled, int logCount,
                          int mediaCount, String rootPath, String version) {
        this.allFiles = allFiles;
        this.mediaGranted = mediaGranted;
        this.logEnabled = logEnabled;
        this.logCount = logCount;
        this.mediaCount = mediaCount;
        this.rootPath = rootPath == null ? "" : rootPath;
        this.version = version == null ? "" : version;
        rebuild();
    }

    private void rebuild() {
        Context c = getContext();
        container.removeAllViews();
        int side = dp(16);

        // Header
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(dp(20), dp(10), dp(20), dp(2));
        TextView title = Ui.text(c, "设置", 26f, Ui.TEXT, Ui.BOLD);
        head.addView(title, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        TextView sub = Ui.text(c, "主题、权限、移动日志与常用操作", 12.5f, Ui.TEXT2, Ui.MEDIUM);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(5);
        head.addView(sub, subLp);
        container.addView(head, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // ---- 存储与权限 ----
        addSection("存储与权限");
        LinearLayout card1 = newCard();
        addRow(card1, makeRow(R.drawable.ic_shield, Ui.PRIMARY, Ui.PRIMARY_SOFT,
                "免确认移动（所有文件访问权限）",
                allFiles ? "已开启：移动、建相册与删除都以静默方式完成，不再弹出系统确认框"
                        : "未开启：移动时会弹出系统确认框。开启后可静默移动，并在 DCIM/极速整理 下建立相册",
                allFiles ? "已开启" : "去开启", allFiles ? Ui.ACCENT : Ui.PRIMARY, !allFiles,
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (listener != null) listener.onGrantAllFiles();
                    }
                }));
        addDivider(card1);
        String countLine = rootPath + "（" + mediaCount + " 项媒体文件）\n相册会作为子文件夹放在这里，点击复制路径";
        addRow(card1, makeRow(R.drawable.ic_folder, Ui.ACCENT, Ui.ACCENT_SOFT,
                "存储位置", countLine, null, Ui.TEXT2, true,
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (listener != null) listener.onCopyPath(rootPath);
                    }
                }));
        addDivider(card1);
        addRow(card1, makeRow(R.drawable.ic_photo, Ui.PRIMARY, Ui.PRIMARY_SOFT,
                "照片和视频访问权限",
                mediaGranted ? "已授权，可读取本机图片与视频" : "未授权，无法读取本机图片与视频",
                mediaGranted ? "已授权" : "去授权", mediaGranted ? Ui.ACCENT : Ui.PRIMARY, true,
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (listener != null) listener.onMediaPermission();
                    }
                }));
        container.addView(card1, cardParams(side));

        // ---- 主题 ----
        addSection("主题");
        LinearLayout cardTheme = newCard();
        String curTheme = Ui.currentThemeId;
        for (int i = 0; i < Ui.THEMES.length; i++) {
            final Ui.ThemePreset t = Ui.THEMES[i];
            addRow(cardTheme, makeThemeRow(t, t.id.equals(curTheme)));
            if (i < Ui.THEMES.length - 1) addDivider(cardTheme);
        }
        container.addView(cardTheme, cardParams(side));

        // ---- 整理 ----
        addSection("整理");
        LinearLayout card2 = newCard();
        addRow(card2, makeRow(R.drawable.ic_refresh, Ui.PRIMARY, Ui.PRIMARY_SOFT,
                "重新扫描媒体库",
                "重新读取本机图片、视频以及 DCIM/极速整理 中的文件",
                null, Ui.TEXT2, true,
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (listener != null) listener.onRescan();
                    }
                }));
        addDivider(card2);
        addRow(card2, makeRow(R.drawable.ic_clean, 0xFFB45309, 0xFFFFF4E5,
                "清除缩略图缓存",
                "清理内存里的预览图，下次浏览时重新生成（不影响文件）",
                null, Ui.TEXT2, false,
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (listener != null) listener.onClearCache();
                    }
                }));
        addDivider(card2);
        addRow(card2, makeRow(R.drawable.ic_sparkle, Ui.PRIMARY, Ui.PRIMARY_SOFT,
                "重看新手引导",
                "再次查看左右滑动、点相册归档、上滑删除的说明",
                null, Ui.TEXT2, true,
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (listener != null) listener.onShowGuide();
                    }
                }));
        container.addView(card2, cardParams(side));

        // ---- 移动日志 ----
        addSection("移动日志");
        LinearLayout card3 = newCard();
        addRow(card3, makeSwitchRow("记录移动日志", "记录每次移动、撤销、删除与相册创建，方便回溯"));
        addDivider(card3);
        addRow(card3, makeRow(R.drawable.ic_log, Ui.ACCENT, Ui.ACCENT_SOFT,
                "查看移动日志",
                logCount > 0 ? "最近 " + logCount + " 条记录，按时间倒序" : "还没有记录",
                null, Ui.TEXT2, true,
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (listener != null) listener.onOpenLog();
                    }
                }));
        addDivider(card3);
        addRow(card3, makeRow(R.drawable.ic_trash, Ui.DANGER, Ui.DANGER_SOFT,
                "清空移动日志",
                logCount > 0 ? "删除全部日志记录，不会影响任何照片或视频" : "暂无日志可清空",
                null, Ui.TEXT2, false,
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (listener != null) listener.onClearLog();
                    }
                }));
        container.addView(card3, cardParams(side));

        // ---- 关于 ----
        addSection("关于");
        LinearLayout card4 = newCard();
        addRow(card4, makeRow(R.drawable.ic_info, Ui.PRIMARY, Ui.PRIMARY_SOFT,
                "版本", "极速整理 v" + version + " · 本地离线版", null, Ui.TEXT2, false, null));
        addDivider(card4);
        addRow(card4, makeRow(R.drawable.ic_shield, Ui.ACCENT, Ui.ACCENT_SOFT,
                "隐私说明", "不联网、不上传，图片和视频只在本机处理", null, Ui.TEXT2, false, null));
        container.addView(card4, cardParams(side));

        TextView foot = Ui.text(c, "DCIM/极速整理 内的文件默认视为已整理，不会再出现在整理卡片中", 11.5f, Ui.TEXT3, Ui.REGULAR);
        foot.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        footLp.topMargin = dp(14);
        footLp.leftMargin = dp(22);
        footLp.rightMargin = dp(22);
        container.addView(foot, footLp);

        TextView signature = Ui.text(c, "良辰易逝  誓言难寻", 11f, Ui.TEXT3, Ui.REGULAR);
        signature.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sigLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        sigLp.topMargin = dp(16);
        container.addView(signature, sigLp);

        View spacer = new View(c);
        container.addView(spacer, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(26)));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        // Center the settings column on tablets / wide freeform windows.
        int maxW = dp(620);
        int side = Math.max(0, (w - maxW) / 2);
        container.setPadding(side, 0, side, 0);
    }

    private void addSection(String label) {
        TextView tv = Ui.text(getContext(), label, 12.5f, Ui.TEXT2, Ui.MEDIUM);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(24);
        lp.rightMargin = dp(24);
        lp.topMargin = dp(18);
        lp.bottomMargin = dp(8);
        container.addView(tv, lp);
    }

    private LinearLayout newCard() {
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 20, getContext()));
        card.setElevation(dp(1.5f));
        card.setClipToOutline(true);
        return card;
    }

    private LinearLayout.LayoutParams cardParams(int side) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.leftMargin = side;
        lp.rightMargin = side;
        return lp;
    }

    private void addRow(LinearLayout card, View row) {
        card.addView(row, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    private void addDivider(LinearLayout card) {
        View d = new View(getContext());
        d.setBackgroundColor(Ui.STROKE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, dp(0.7f)));
        lp.leftMargin = dp(60);
        lp.rightMargin = dp(14);
        card.addView(d, lp);
    }

    private LinearLayout makeBaseRow(int iconRes, int tint, int bg, String title, String sub) {
        Context c = getContext();
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(12), dp(10), dp(12));
        row.setBackground(Ui.rippleBounded(14, c));

        FrameLayout iconBox = new FrameLayout(c);
        iconBox.setBackground(Ui.round(bg, 12, c));
        ImageView icon = Ui.icon(c, iconRes, tint, 19);
        iconBox.addView(icon, new FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER));
        row.addView(iconBox, new LinearLayout.LayoutParams(dp(38), dp(38)));

        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        tLp.leftMargin = dp(12);
        row.addView(texts, tLp);

        TextView titleView = Ui.text(c, title, 14.2f, Ui.TEXT, Ui.MEDIUM);
        texts.addView(titleView, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        if (sub != null && !sub.isEmpty()) {
            TextView subView = Ui.text(c, sub, 11.8f, Ui.TEXT2, Ui.REGULAR);
            subView.setLineSpacing(dp(1.8f), 1f);
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            sLp.topMargin = dp(3);
            texts.addView(subView, sLp);
        }
        return row;
    }

    private View makeRow(int iconRes, int tint, int bg, String title, String sub, String trailing,
                         int trailingColor, boolean chevron, OnClickListener click) {
        Context c = getContext();
        LinearLayout row = makeBaseRow(iconRes, tint, bg, title, sub);
        if (trailing != null && !trailing.isEmpty()) {
            TextView tv = Ui.text(c, trailing, 12f, trailingColor, Ui.MEDIUM);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(8);
            row.addView(tv, lp);
        }
        if (chevron) {
            ImageView ch = Ui.icon(c, R.drawable.ic_chevron_right, Ui.TEXT3, 16);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(16), dp(16));
            lp.leftMargin = dp(2);
            row.addView(ch, lp);
        }
        if (click != null) {
            row.setClickable(true);
            row.setOnClickListener(click);
        }
        return row;
    }

    private View makeThemeRow(final Ui.ThemePreset t, boolean selected) {
        Context c = getContext();
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        RippleDrawable ripple = new RippleDrawable(ColorStateList.valueOf(Ui.RIPPLE_STRONG),
                selected ? Ui.round(Ui.PRIMARY_SOFT, 14, c) : null,
                Ui.round(0xFFFFFFFF, 14, c));
        row.setBackground(ripple);
        row.setClickable(true);

        FrameLayout swatchBox = new FrameLayout(c);
        GradientDrawable sw = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{t.gradStart, t.primary, t.accent});
        sw.setShape(GradientDrawable.OVAL);
        swatchBox.setBackground(sw);
        swatchBox.setElevation(dp(1));
        row.addView(swatchBox, new LinearLayout.LayoutParams(dp(38), dp(38)));

        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        tLp.leftMargin = dp(12);
        row.addView(texts, tLp);

        TextView titleView = Ui.text(c, t.name, 14.2f, Ui.TEXT, Ui.MEDIUM);
        texts.addView(titleView, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        TextView subView = Ui.text(c, t.desc, 11.8f, Ui.TEXT2, Ui.REGULAR);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(3);
        texts.addView(subView, sLp);

        if (selected) {
            TextView tag = Ui.text(c, "使用中", 11.5f, Ui.PRIMARY, Ui.MEDIUM);
            LinearLayout.LayoutParams tagLp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            tagLp.leftMargin = dp(8);
            row.addView(tag, tagLp);
            ImageView ck = Ui.icon(c, R.drawable.ic_check, Ui.PRIMARY, 18);
            LinearLayout.LayoutParams ckLp = new LinearLayout.LayoutParams(dp(18), dp(18));
            ckLp.leftMargin = dp(4);
            row.addView(ck, ckLp);
        }
        row.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) listener.onPickTheme(t.id);
            }
        });
        return row;
    }

    private View makeSwitchRow(String title, String sub) {
        Context c = getContext();
        LinearLayout row = makeBaseRow(R.drawable.ic_log, Ui.PRIMARY, Ui.PRIMARY_SOFT, title, sub);
        final Switch sw = new Switch(c);
        sw.setChecked(logEnabled);
        sw.setClickable(true);
        row.addView(sw, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isChecked != logEnabled) {
                    logEnabled = isChecked;
                    if (listener != null) listener.onToggleLog(isChecked);
                }
            }
        });
        row.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                sw.toggle();
            }
        });
        return row;
    }
}
