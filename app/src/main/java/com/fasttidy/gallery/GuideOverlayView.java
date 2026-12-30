package com.fasttidy.gallery;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** First-run tutorial sheet explaining the three gestures. */
public class GuideOverlayView extends FrameLayout {
    public interface Listener {
        void onStart();
    }

    private final ScrollView scroll;
    private final FrameLayout inner;
    private boolean open = false;

    public GuideOverlayView(Context context) {
        super(context);
        setVisibility(GONE);
        setBackgroundColor(0x990B1220);
        setClickable(true);

        scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        inner = new FrameLayout(context);
        inner.setClickable(true);
        scroll.addView(inner, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    public boolean isOpen() {
        return open;
    }

    public void setInsets(int top, int bottom) {
        inner.setPadding(0, top + dp(18), 0, bottom + dp(18));
    }

    public void build(final Listener listener) {
        inner.removeAllViews();
        inner.setOnClickListener(v -> hide());
        final Context c = getContext();
        int cardW = Math.min(c.getResources().getDisplayMetrics().widthPixels - dp(34), dp(390));

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, 28, c));
        card.setPadding(dp(22), dp(18), dp(22), dp(20));
        card.setClickable(true);
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL);
        inner.addView(card, cardLp);

        FrameLayout topRow = new FrameLayout(c);
        card.addView(topRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView pill = Ui.text(c, "30 秒上手", 11.5f, Ui.PRIMARY, Ui.MEDIUM);
        pill.setBackground(Ui.round(Ui.PRIMARY_SOFT, 100, c));
        pill.setPadding(dp(11), dp(5), dp(11), dp(6));
        FrameLayout.LayoutParams pillLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL | Gravity.START);
        topRow.addView(pill, pillLp);

        FrameLayout close = new FrameLayout(c);
        close.setBackground(Ui.circle(Ui.SOFT_BTN));
        ImageView closeIcon = Ui.icon(c, R.drawable.ic_close, Ui.TEXT2, 15);
        close.addView(closeIcon, new FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER));
        close.setClickable(true);
        Ui.pressable(close);
        close.setOnClickListener(v -> hide());
        FrameLayout.LayoutParams closeLp = new FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER_VERTICAL | Gravity.END);
        topRow.addView(close, closeLp);

        TextView title = Ui.text(c, "三招整理你的相册", 22f, Ui.TEXT, Ui.BOLD);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = dp(13);
        card.addView(title, titleLp);

        TextView subtitle = Ui.text(c, "不删错、不费力，把回忆各归其位", 13f, Ui.TEXT2, Ui.REGULAR);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(6);
        card.addView(subtitle, subLp);

        GuideDemoView demo = new GuideDemoView(c);
        LinearLayout.LayoutParams illLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(152));
        illLp.topMargin = dp(10);
        card.addView(demo, illLp);

        card.addView(buildRow(c, R.drawable.ic_swap, Ui.PRIMARY, Ui.PRIMARY_SOFT,
                "左右滑动，切换照片和视频", "像翻卡片一样，查看上一张、下一张"), rowLp(c, 12));
        card.addView(buildRow(c, R.drawable.ic_folder, Ui.ACCENT, Ui.ACCENT_SOFT,
                "点一下下方相册，立即归档", "移入 DCIM/极速整理 下的相册，可一键撤销"), rowLp(c, 12));
        card.addView(buildRow(c, R.drawable.ic_trash, Ui.DANGER, Ui.DANGER_SOFT,
                "向上滑，放入待删除", "不会立刻删除，确认两次后才会从本机移除"), rowLp(c, 12));

        TextView start = Ui.text(c, "开始整理", 15.5f, Color.WHITE, Ui.BOLD);
        start.setGravity(Gravity.CENTER);
        start.setBackground(Ui.primaryGradient(17, GradientDrawable.Orientation.LEFT_RIGHT, c));
        start.setClickable(true);
        Ui.pressable(start);
        start.setOnClickListener(v -> {
            hide();
            if (listener != null) listener.onStart();
        });
        LinearLayout.LayoutParams startLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        startLp.topMargin = dp(20);
        card.addView(start, startLp);

        TextView footer = Ui.text(c, "可随时点右上角 ? 再看一次教程", 11.5f, Ui.TEXT3, Ui.REGULAR);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footLp.topMargin = dp(10);
        card.addView(footer, footLp);
    }

    private LinearLayout.LayoutParams rowLp(Context c, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topDp);
        return lp;
    }

    private View buildRow(Context c, int iconRes, int iconColor, int bgColor, String heading, String desc) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.TOP);

        FrameLayout badge = new FrameLayout(c);
        badge.setBackground(Ui.round(bgColor, 13, c));
        ImageView icon = Ui.icon(c, iconRes, iconColor, 20);
        badge.addView(icon, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(dp(40), dp(40));
        row.addView(badge, badgeLp);

        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textsLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textsLp.leftMargin = dp(12);
        row.addView(texts, textsLp);

        TextView h = Ui.text(c, heading, 14.5f, Ui.TEXT, Ui.MEDIUM);
        texts.addView(h, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView d = Ui.text(c, desc, 12.2f, Ui.TEXT2, Ui.REGULAR);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = dp(3);
        texts.addView(d, dLp);
        return row;
    }

    public void show(Listener listener) {
        build(listener);
        open = true;
        setVisibility(VISIBLE);
        setAlpha(0f);
        animate().alpha(1f).setDuration(220).start();
        View card = inner.getChildCount() > 0 ? inner.getChildAt(0) : null;
        if (card != null) {
            card.setTranslationY(dp(26));
            card.animate().translationY(0f).setDuration(320).setInterpolator(Ui.EASE_OUT).start();
        }
    }

    public void hide() {
        if (!open) return;
        open = false;
        animate().alpha(0f).setDuration(180).withEndAction(() -> {
            if (!open) setVisibility(GONE);
        }).start();
    }

    private int dp(int v) {
        return Ui.dp(getContext(), v);
    }
}
