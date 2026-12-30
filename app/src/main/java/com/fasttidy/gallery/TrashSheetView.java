package com.fasttidy.gallery;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Bottom sheet that previews the pending-delete tray with grid thumbnails. */
public class TrashSheetView extends FrameLayout {
    public interface Listener {
        void onRemoveOne(PendingEntry entry);
        void onRestoreAll();
        void onDeleteClicked();
        void onDismissed();
    }

    private final View dim;
    private final LinearLayout panel;
    private final TextView countBadge;
    private final TextView subtitle;
    private final TextView deleteBtn;
    private final TextView restoreAllBtn;
    private final ScrollView scroll;
    private final LinearLayout grid;
    private final LinearLayout emptyBox;
    private final int density;
    private final int screenW;
    private final int screenH;
    private final int cellSize;
    private final int maxScrollH;

    private List<PendingEntry> data = new ArrayList<>();
    private MediaRepository repository;
    private Listener listener;
    private boolean open = false;
    private int bottomInset = 0;

    public TrashSheetView(Context context) {
        super(context);
        density = Math.round(context.getResources().getDisplayMetrics().density);
        screenW = context.getResources().getDisplayMetrics().widthPixels;
        screenH = context.getResources().getDisplayMetrics().heightPixels;
        cellSize = (screenW - dp(36) - dp(16)) / 3;
        maxScrollH = Math.min(Math.round(screenH * 0.34f), Math.round(cellSize * 2.25f));
        setVisibility(GONE);
        setClickable(true);
        setFocusable(true);

        dim = new View(context);
        dim.setBackgroundColor(0x8C0B1220);
        dim.setAlpha(0f);
        dim.setOnClickListener(v -> dismiss());
        addView(dim, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(Ui.round(0xFFFFFFFF, 28, context));
        // Square off the bottom edge of the sheet background.
        panel.setBackground(topRounded(0xFFFFFFFF, 28));
        panel.setElevation(dp(18));
        panel.setClickable(true);
        LayoutParams panelLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        addView(panel, panelLp);

        View handle = new View(context);
        handle.setBackground(Ui.round(0xFFDCE3ED, 100, context));
        LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(dp(40), dp(4));
        handleLp.topMargin = dp(10);
        handleLp.gravity = Gravity.CENTER_HORIZONTAL;
        panel.addView(handle, handleLp);

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(22), dp(12), dp(18), dp(4));
        panel.addView(header, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        LinearLayout titleBox = new LinearLayout(context);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        header.addView(titleBox, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout titleRow = new LinearLayout(context);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleBox.addView(titleRow, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        TextView title = Ui.text(context, "待删除", 21f, Ui.TEXT, Ui.BOLD);
        titleRow.addView(title, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        countBadge = Ui.text(context, "0 项", 11.5f, Ui.DANGER_DARK, Ui.MEDIUM);
        countBadge.setBackground(Ui.round(Ui.DANGER_SOFT, 100, context));
        countBadge.setPadding(dp(8), dp(3), dp(8), dp(4));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        badgeLp.leftMargin = dp(8);
        titleRow.addView(countBadge, badgeLp);

        subtitle = Ui.text(context, "确认后会从本机永久删除，不会上传", 12f, Ui.TEXT2, Ui.REGULAR);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(5);
        titleBox.addView(subtitle, subLp);

        FrameLayout close = new FrameLayout(context);
        close.setBackground(Ui.circle(0xFFF2F5FA));
        ImageView closeIcon = Ui.icon(context, R.drawable.ic_close, Ui.TEXT2, 17);
        close.addView(closeIcon, new FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER));
        close.setClickable(true);
        Ui.pressable(close);
        close.setOnClickListener(v -> dismiss());
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(dp(38), dp(38));
        closeLp.leftMargin = dp(8);
        header.addView(close, closeLp);

        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        scroll.setClipToPadding(false);
        panel.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        FrameLayout content = new FrameLayout(context);
        scroll.addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        grid = new LinearLayout(context);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(18), dp(8), dp(18), dp(4));
        content.addView(grid, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        emptyBox = new LinearLayout(context);
        emptyBox.setOrientation(LinearLayout.VERTICAL);
        emptyBox.setGravity(Gravity.CENTER_HORIZONTAL);
        emptyBox.setPadding(0, dp(8), 0, dp(12));
        IllustrationView ill = new IllustrationView(context, IllustrationView.STYLE_TRASH);
        emptyBox.addView(ill, new LinearLayout.LayoutParams(dp(156), dp(112)));
        TextView emptyTitle = Ui.text(context, "待删除列表是空的", 15f, Ui.TEXT, Ui.MEDIUM);
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        etLp.topMargin = dp(2);
        emptyBox.addView(emptyTitle, etLp);
        TextView emptySub = Ui.text(context, "在卡片上向上滑，即可把照片或视频放进来", 12f, Ui.TEXT2, Ui.REGULAR);
        LinearLayout.LayoutParams esLp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        esLp.topMargin = dp(6);
        emptyBox.addView(emptySub, esLp);
        content.addView(emptyBox, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        LinearLayout footer = new LinearLayout(context);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setPadding(dp(18), dp(8), dp(18), dp(10));
        panel.addView(footer, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        deleteBtn = Ui.text(context, "确认删除", 15.5f, 0xFFFFFFFF, Ui.BOLD);
        deleteBtn.setGravity(Gravity.CENTER);
        deleteBtn.setBackground(Ui.gradient(new int[]{0xFFF2555F, 0xFFE53E4D}, 18, android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, context));
        deleteBtn.setClickable(true);
        Ui.pressable(deleteBtn);
        deleteBtn.setOnClickListener(v -> {
            if (listener != null && !data.isEmpty()) listener.onDeleteClicked();
        });
        footer.addView(deleteBtn, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(52)));

        restoreAllBtn = Ui.text(context, "全部恢复", 13.5f, Ui.TEXT2, Ui.MEDIUM);
        restoreAllBtn.setGravity(Gravity.CENTER);
        restoreAllBtn.setClickable(true);
        Ui.pressable(restoreAllBtn);
        restoreAllBtn.setOnClickListener(v -> {
            if (listener != null && !data.isEmpty()) listener.onRestoreAll();
        });
        LinearLayout.LayoutParams restoreLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(40));
        restoreLp.topMargin = dp(3);
        footer.addView(restoreAllBtn, restoreLp);
    }

    private android.graphics.drawable.GradientDrawable topRounded(int color, float radiusDp) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(color);
        float r = dpF(radiusDp);
        d.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return d;
    }

    private int dp(int v) {
        return v * density;
    }

    private float dpF(float v) {
        return v * density;
    }

    public boolean isOpen() {
        return open;
    }

    public void setBottomInset(int px) {
        bottomInset = Math.max(0, px);
        panel.setPadding(0, 0, 0, bottomInset);
    }

    public void show(List<PendingEntry> pending, MediaRepository repo, Listener l) {
        this.repository = repo;
        this.listener = l;
        this.data = new ArrayList<>(pending);
        this.open = true;
        setVisibility(VISIBLE);
        populate();
        dim.setAlpha(0f);
        dim.animate().alpha(1f).setDuration(220).start();
        panel.post(() -> {
            panel.setTranslationY(panel.getHeight() + bottomInset + dp(20));
            panel.animate().translationY(0f).setDuration(300).setInterpolator(Ui.EASE_OUT).start();
        });
    }

    public void update(List<PendingEntry> pending) {
        this.data = new ArrayList<>(pending);
        if (open) populate();
    }

    public void dismiss() {
        if (!open) return;
        open = false;
        dim.animate().alpha(0f).setDuration(200).start();
        panel.animate().translationY(panel.getHeight() + bottomInset + dp(20)).setDuration(220)
                .setInterpolator(new android.view.animation.AccelerateInterpolator(1.4f))
                .withEndAction(() -> {
                    setVisibility(GONE);
                    if (listener != null) listener.onDismissed();
                }).start();
    }

    private void populate() {
        int n = data.size();
        countBadge.setText(n + " 项");
        grid.removeAllViews();
        if (n == 0) {
            grid.setVisibility(GONE);
            emptyBox.setVisibility(VISIBLE);
            deleteBtn.setEnabled(false);
            deleteBtn.setClickable(false);
            deleteBtn.setText("确认删除");
            deleteBtn.setBackground(Ui.round(0xFFF0F3F8, 18, getContext()));
            deleteBtn.setTextColor(0xFFB0B9C8);
            restoreAllBtn.setVisibility(GONE);
            scroll.getLayoutParams().height = dp(206);
            scroll.requestLayout();
            return;
        }
        grid.setVisibility(VISIBLE);
        emptyBox.setVisibility(GONE);
        deleteBtn.setEnabled(true);
        deleteBtn.setClickable(true);
        deleteBtn.setText("确认删除 (" + n + ")");
        deleteBtn.setTextColor(0xFFFFFFFF);
        deleteBtn.setBackground(Ui.gradient(new int[]{0xFFF2555F, 0xFFE53E4D}, 18, android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, getContext()));
        restoreAllBtn.setVisibility(VISIBLE);
        restoreAllBtn.setText("全部恢复 (" + n + ")");

        int rows = (n + 2) / 3;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_HORIZONTAL);
            for (int c = 0; c < 3; c++) {
                int idx = r * 3 + c;
                LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(cellSize, cellSize);
                cellLp.leftMargin = dp(4);
                cellLp.rightMargin = dp(4);
                cellLp.topMargin = dp(4);
                cellLp.bottomMargin = dp(4);
                if (idx < n) row.addView(buildCell(data.get(idx)), cellLp);
                else row.addView(new View(getContext()), cellLp);
            }
            grid.addView(row, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }
        int gridH = rows * (cellSize + dp(8)) + dp(12);
        scroll.getLayoutParams().height = Math.min(maxScrollH, gridH);
        scroll.requestLayout();
        scroll.scrollTo(0, 0);
    }

    private View buildCell(final PendingEntry entry) {
        final MediaItem item = entry.item;
        FrameLayout cell = new FrameLayout(getContext());
        cell.setBackground(Ui.round(0xFFEEF2F8, 16, getContext()));
        cell.setOutlineProvider(VIEW_OUTLINE_ROUND);
        cell.setClipToOutline(true);

        ImageView iv = new ImageView(getContext());
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setAlpha(0f);
        cell.addView(iv, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        ImageView ph = Ui.icon(getContext(), R.drawable.ic_folder, 0xFFC0CCDD, 26);
        cell.addView(ph, new LayoutParams(dp(26), dp(26), Gravity.CENTER));

        if (item.isVideo) {
            TextView dur = Ui.text(getContext(), Ui.formatDuration(item.durationMs), 10f, 0xFFFFFFFF, Ui.MEDIUM);
            dur.setBackground(Ui.round(0x990B1220, 100, getContext()));
            dur.setPadding(dp(6), dp(2), dp(6), dp(3));
            LayoutParams dlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START);
            dlp.leftMargin = dp(7);
            dlp.bottomMargin = dp(7);
            cell.addView(dur, dlp);
        }

        final String key = "cell:" + item.cacheKey();
        iv.setTag(key);
        if (repository != null) {
            repository.loadThumb(item, 320, new MediaRepository.Callback<Bitmap>() {
                @Override
                public void onResult(Bitmap bmp) {
                    if (bmp == null || bmp.isRecycled()) return;
                    if (!key.equals(iv.getTag())) return;
                    iv.setImageBitmap(bmp);
                    ph.setVisibility(GONE);
                    iv.animate().alpha(1f).setDuration(180).start();
                }
            });
        }

        FrameLayout remove = new FrameLayout(getContext());
        remove.setBackground(Ui.circle(0xCC0B1220));
        ImageView x = Ui.icon(getContext(), R.drawable.ic_close, 0xFFFFFFFF, 13);
        remove.addView(x, new LayoutParams(dp(13), dp(13), Gravity.CENTER));
        remove.setClickable(true);
        LayoutParams rlp = new LayoutParams(dp(28), dp(28), Gravity.TOP | Gravity.END);
        rlp.topMargin = dp(6);
        rlp.rightMargin = dp(6);
        remove.setOnClickListener(v -> {
            if (listener != null) listener.onRemoveOne(entry);
        });
        cell.addView(remove, rlp);
        return cell;
    }

    private static final ViewOutlineProvider VIEW_OUTLINE_ROUND = new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, android.graphics.Outline outline) {
            outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), 16f * view.getResources().getDisplayMetrics().density);
        }
    };
}
